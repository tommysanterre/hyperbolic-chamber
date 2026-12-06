package ca.tommysanterre.snackloop

import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteException
import android.util.AtomicFile
import android.util.Log
import androidx.core.content.edit
import androidx.room.withTransaction
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URI
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLHandshakeException

internal data class ArchiveConnection(val origin: String, val token: String) {
    companion object {
        fun parse(origin: String, token: String): ArchiveConnection? {
            val uri = runCatching { URI(origin.trim()) }.getOrNull() ?: return null
            if (!uri.scheme.equals("https", ignoreCase = true) || uri.host == null || uri.userInfo != null ||
                uri.rawPath !in listOf("", "/") || uri.rawQuery != null || uri.rawFragment != null ||
                (uri.port != -1 && uri.port !in 1..65535) || !token.matches(Regex("[A-Za-z0-9_-]{32,128}"))
            ) return null
            return ArchiveConnection("https://${uri.rawAuthority.lowercase()}", token)
        }
    }
}

internal object ArchiveSync {
    private const val WORK_NOW = "workout-archive-sync"
    private const val WORK_RETRY = "workout-archive-reconcile"
    private const val STATUS = "status"
    private const val FAILED = "sync_failed"
    private const val FAILURE_PENDING = "failure_pending"

    private fun configFile(context: Context) = AtomicFile(File(context.noBackupFilesDir, "workout-archive.json"))

    fun connection(context: Context): ArchiveConnection? = runCatching {
        val stored = JSONObject(configFile(context).readFully().decodeToString())
        ArchiveConnection.parse(stored.getString("origin"), stored.getString("token"))
    }.getOrNull()

    fun save(context: Context, connection: ArchiveConnection) {
        val file = configFile(context)
        val stream = file.startWrite()
        try {
            val stored = JSONObject().put("origin", connection.origin).put("token", connection.token)
            stream.write(stored.toString().encodeToByteArray())
            file.finishWrite(stream)
        } catch (error: IOException) {
            file.failWrite(stream)
            throw error
        }
        status(context, "Waiting to sync")
        schedule(context, ExistingWorkPolicy.REPLACE)
    }

    fun disable(context: Context) {
        configFile(context).delete()
        status(context, "Workout sync is off")
        val manager = WorkManager.getInstance(context)
        manager.cancelUniqueWork(WORK_NOW)
        manager.cancelUniqueWork(WORK_RETRY)
    }

    fun schedule(context: Context, policy: ExistingWorkPolicy) {
        if (connection(context) == null) return
        try {
            val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            val manager = WorkManager.getInstance(context)
            manager.enqueueUniqueWork(
                WORK_NOW, policy,
                OneTimeWorkRequestBuilder<ArchiveWorker>().setConstraints(online).build()
            )
            manager.enqueueUniquePeriodicWork(
                WORK_RETRY, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ArchiveWorker>(6, TimeUnit.HOURS).setConstraints(online).build()
            )
        } catch (error: IllegalStateException) {
            Log.w("ArchiveSync", "Could not schedule workout sync", error)
            reportFailure(context, "Android couldn’t start workout sync. Try reopening the app.")
        }
    }

    private fun preferences(context: Context) = context.getSharedPreferences("workout_archive", Context.MODE_PRIVATE)
    fun status(context: Context): String? = preferences(context).getString(STATUS, null)

    @Synchronized
    fun status(context: Context, message: String) = preferences(context).edit {
        putString(STATUS, message)
        remove(FAILED)
        remove(FAILURE_PENDING)
    }

    @Synchronized
    private fun reportFailure(context: Context, message: String) {
        val prefs = preferences(context)
        val firstFailure = !prefs.getBoolean(FAILED, false)
        prefs.edit {
            putString(STATUS, message)
            if (firstFailure) {
                putBoolean(FAILED, true)
                putBoolean(FAILURE_PENDING, true)
            }
        }
    }

    fun statusChanges(context: Context): Flow<Unit> = callbackFlow {
        val prefs = preferences(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == STATUS || key == FAILURE_PENDING) trySend(Unit)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(Unit)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate()

    @Synchronized
    fun takeFailureNotice(context: Context): Boolean {
        val prefs = preferences(context)
        if (!prefs.getBoolean(FAILURE_PENDING, false)) return false
        prefs.edit { remove(FAILURE_PENDING) }
        return true
    }

    @Synchronized
    fun reportFailureFor(context: Context, settings: ArchiveConnection, message: String) {
        if (connection(context) == settings) reportFailure(context, message)
    }

    fun sentRevision(context: Context, origin: String, id: String): Long = preferences(context).getLong(key(origin, id), 0)
    fun acknowledge(context: Context, origin: String, id: String, revision: Long) =
        preferences(context).edit { putLong(key(origin, id), revision) }

    private fun key(origin: String, id: String): String = "$origin/$id"
}

class ArchiveWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val context = applicationContext
        val settings = ArchiveSync.connection(context) ?: return@withContext Result.success()

        fun fail(message: String, result: Result): Result {
            coroutineContext.ensureActive()
            ArchiveSync.reportFailureFor(context, settings, message)
            return result
        }

        val database = when (val opened = openDatabaseSafely(context)) {
            is DatabaseOpenResult.Ready -> opened.database
            is DatabaseOpenResult.Unavailable -> return@withContext fail("Workout history is unavailable. Sync will retry.", Result.retry())
            is DatabaseOpenResult.WipeRequired -> return@withContext fail("Workout history needs recovery before it can sync.", Result.failure())
        }

        val workouts = try {
            workoutsToSync(database, settings)
        } catch (_: SQLiteException) {
            return@withContext fail("Workout history is unavailable. Sync will retry.", Result.retry())
        }

        var rejected = false
        for (workout in workouts) {
            coroutineContext.ensureActive()
            if (ArchiveSync.connection(context) != settings) return@withContext Result.success()
            if (ArchiveSync.sentRevision(context, settings.origin, workout.id) >= workout.revision) continue
            val status = try {
                uploadWorkout(settings, workout)
            } catch (_: SSLHandshakeException) {
                return@withContext fail("The archive certificate isn’t trusted by this phone.", Result.failure())
            } catch (_: IOException) {
                return@withContext fail("Archive unreachable. Sync will retry.", Result.retry())
            }
            when (status) {
                201, 204 -> ArchiveSync.acknowledge(context, settings.origin, workout.id, workout.revision)
                401, 403 -> return@withContext fail("Archive access refused. Check the address and upload token.", Result.failure())
                408, 429, in 500..599 -> return@withContext fail("Archive temporarily unavailable. Sync will retry.", Result.retry())
                else -> rejected = true
            }
        }
        if (rejected) return@withContext fail("The archive rejected one or more workouts.", Result.failure())
        if (ArchiveSync.connection(context) == settings) ArchiveSync.status(context, "Strength history synced")
        Result.success()
    }

    private suspend fun workoutsToSync(database: SnackLoopDatabase, settings: ArchiveConnection): List<ArchiveWorkout> =
        database.withTransaction {
            val strength = database.strengthDao()
            val notes = database.exerciseNoteDao()
            strength.completedSessions().mapNotNull { session ->
                val finishedAt = checkNotNull(session.finishedAt)
                val sessionNotes = notes.notesForSession(session.id)
                val revision = maxOf(finishedAt, sessionNotes.maxOfOrNull { it.createdAt } ?: 0L)
                val id = "strength-${session.startedAt}-${session.id}"
                if (ArchiveSync.sentRevision(applicationContext, settings.origin, id) >= revision) return@mapNotNull null
                val report = historyExport(
                    completions = emptyList(),
                    generatedAt = Instant.ofEpochMilli(finishedAt).atZone(ZoneId.of("America/Toronto")),
                    strengthSessions = listOf(session),
                    strengthSetLogs = strength.setLogsForSession(session.id),
                    exerciseNotes = sessionNotes
                )
                ArchiveWorkout(id, revision, Instant.ofEpochMilli(session.startedAt).toString(), report)
            }
        }
}

private data class ArchiveWorkout(val id: String, val revision: Long, val startedAt: String, val report: String)

private fun uploadWorkout(settings: ArchiveConnection, workout: ArchiveWorkout): Int {
    val body = JSONObject()
        .put("schema_version", 1)
        .put("athlete", "tommy")
        .put("workout_id", workout.id)
        .put("kind", "strength")
        .put("revision", workout.revision)
        .put("started_at", workout.startedAt)
        .put("payload", JSONObject().put("report", workout.report))
        .toString().encodeToByteArray()
    val connection = URI("${settings.origin}/v1/workouts/tommy/${workout.id}").toURL().openConnection() as HttpsURLConnection
    try {
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 10_000
        connection.readTimeout = 15_000
        connection.requestMethod = "PUT"
        connection.doOutput = true
        connection.setRequestProperty("Authorization", "Bearer ${settings.token}")
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        connection.setFixedLengthStreamingMode(body.size)
        connection.outputStream.use { it.write(body) }
        return connection.responseCode
    } finally {
        connection.disconnect()
    }
}
