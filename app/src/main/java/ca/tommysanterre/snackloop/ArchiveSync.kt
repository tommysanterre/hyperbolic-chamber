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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URI
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException

private val ARCHIVE_ZONE: ZoneId = ZoneId.of("America/Toronto")
private val TOKEN_CHAR_REGEX = Regex("[A-Za-z0-9_-]+")
private val SYNC_TIME_SAME_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm:ss a", Locale.US)
private val SYNC_TIME_OTHER_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, h:mm:ss a", Locale.US)

internal sealed interface ArchiveConnectionValidation {
    data class Valid(val connection: ArchiveConnection) : ArchiveConnectionValidation
    data class Invalid(
        val addressError: String? = null,
        val tokenError: String? = null
    ) : ArchiveConnectionValidation
}

internal enum class ArchiveSyncVisualState {
    OFF,
    PENDING,
    SYNCED,
    FAILED
}

internal data class ArchiveSyncSummary(
    val visualState: ArchiveSyncVisualState,
    val statusMessage: String,
    val lastSyncedAtMs: Long?
)

internal fun formatArchiveSyncedStatus(
    syncedAtMs: Long,
    nowMs: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault()
): String {
    val synced = Instant.ofEpochMilli(syncedAtMs).atZone(zone)
    val now = Instant.ofEpochMilli(nowMs).atZone(zone)
    return if (synced.toLocalDate() == now.toLocalDate()) {
        "Synced today at ${synced.format(SYNC_TIME_SAME_DAY)}"
    } else {
        "Synced ${synced.format(SYNC_TIME_OTHER_DAY)}"
    }
}

internal data class ArchiveConnection(val origin: String, val token: String) {
    companion object {
        fun parse(origin: String, token: String): ArchiveConnection? {
            if (token != token.trim()) return null
            return (validate(origin, token) as? ArchiveConnectionValidation.Valid)?.connection
        }

        fun validate(
            origin: String,
            token: String,
            existing: ArchiveConnection? = null
        ): ArchiveConnectionValidation {
            val trimmedOrigin = origin.trim()
            val trimmedToken = token.trim()

            var normalizedOrigin: String? = null
            val addressError = if (trimmedOrigin.isEmpty()) {
                "Enter the archive HTTPS address."
            } else {
                val uri = runCatching { URI(trimmedOrigin) }.getOrNull()
                when {
                    uri == null -> "Enter a valid URL like https://workouts.home.delkai.com."
                    !uri.scheme.equals("https", ignoreCase = true) -> "Address must start with https://."
                    uri.host == null -> "Enter a valid host name (e.g. https://workouts.home.delkai.com)."
                    uri.userInfo != null -> "Remove any username or password from the address."
                    uri.port != -1 && uri.port !in 1..65535 -> "Port must be between 1 and 65535."
                    uri.rawPath !in listOf("", "/") || uri.rawQuery != null || uri.rawFragment != null ->
                        "Use the origin only, without a path, query, or fragment."
                    else -> {
                        normalizedOrigin = "https://${uri.rawAuthority.lowercase()}"
                        null
                    }
                }
            }

            var resolvedToken: String? = null
            val tokenError = if (trimmedToken.isEmpty()) {
                when {
                    existing == null -> "Enter the upload token."
                    normalizedOrigin != null && normalizedOrigin != existing.origin ->
                        "Enter the upload token for this new address."
                    else -> {
                        resolvedToken = existing.token
                        null
                    }
                }
            } else {
                when {
                    !trimmedToken.matches(TOKEN_CHAR_REGEX) ->
                        "Use only letters, numbers, hyphens (-), and underscores (_)."
                    trimmedToken.length !in 32..128 ->
                        "Token must be 32–128 characters (currently ${trimmedToken.length})."
                    else -> {
                        resolvedToken = trimmedToken
                        null
                    }
                }
            }

            return if (addressError == null && tokenError == null && normalizedOrigin != null && resolvedToken != null) {
                ArchiveConnectionValidation.Valid(ArchiveConnection(normalizedOrigin, resolvedToken))
            } else {
                ArchiveConnectionValidation.Invalid(addressError = addressError, tokenError = tokenError)
            }
        }
    }
}

internal data class ArchiveWorkout(
    val id: String,
    val kind: String,
    val revision: Long,
    val startedAt: String,
    val report: String?
) {
    val contentHash: String = sha256Hex(
        if (report == null) "$kind|withdrawn"
        else "$kind|$startedAt|$report"
    )
}

internal data class SyncedArchiveRecord(
    val hash: String,
    val revision: Long,
    val kind: String,
    val startedAt: String,
    val withdrawn: Boolean
)

internal fun buildArchiveWorkouts(
    strengthSessions: List<StrengthSession>,
    strengthSetLogs: List<StrengthSetLog>,
    cardioSessions: List<CardioSession>,
    completions: List<Completion>,
    exerciseNotes: List<ExerciseNote>,
    zone: ZoneId = ARCHIVE_ZONE
): List<ArchiveWorkout> {
    val workouts = mutableListOf<ArchiveWorkout>()

    val finishedStrength = strengthSessions
        .filter { it.finishedAt != null }
        .sortedWith(compareBy<StrengthSession> { it.startedAt }.thenBy { it.id })
    val finishedSessionIds = finishedStrength.map { it.id }.toSet()
    val logsBySession = strengthSetLogs
        .sortedWith(compareBy<StrengthSetLog> { it.stepIndex }.thenBy { it.id })
        .groupBy { it.sessionId }
    val orderedNotes = exerciseNotes.sortedWith(compareBy<ExerciseNote> { it.createdAt }.thenBy { it.id })
    val notesBySession = orderedNotes
        .filter { it.sessionId != null && it.sessionId in finishedSessionIds }
        .groupBy { it.sessionId!! }

    for (session in finishedStrength) {
        val finishedAt = checkNotNull(session.finishedAt)
        val sessionNotes = notesBySession[session.id].orEmpty()
        val revision = maxOf(finishedAt, sessionNotes.maxOfOrNull { it.createdAt } ?: 0L).coerceAtLeast(1L)
        val id = "strength-${session.startedAt}-${session.id}"
        val report = historyExport(
            completions = emptyList(),
            generatedAt = Instant.ofEpochMilli(finishedAt).atZone(zone),
            strengthSessions = listOf(session),
            strengthSetLogs = logsBySession[session.id].orEmpty(),
            exerciseNotes = sessionNotes
        )
        workouts += ArchiveWorkout(
            id = id,
            kind = "strength",
            revision = revision,
            startedAt = Instant.ofEpochMilli(session.startedAt).toString(),
            report = report
        )
    }

    val orderedCardio = cardioSessions.sortedWith(compareBy<CardioSession> { it.startedAt }.thenBy { it.id })
    for (session in orderedCardio) {
        val revision = maxOf(session.endedAt, session.startedAt).coerceAtLeast(1L)
        val id = "cardio-${session.startedAt}-${session.id}"
        val report = historyExport(
            completions = emptyList(),
            generatedAt = Instant.ofEpochMilli(session.endedAt).atZone(zone),
            cardioSessions = listOf(session)
        )
        workouts += ArchiveWorkout(
            id = id,
            kind = "cardio",
            revision = revision,
            startedAt = Instant.ofEpochMilli(session.startedAt).toString(),
            report = report
        )
    }

    val orderedSnacks = completions.sortedWith(compareBy<Completion> { it.completedAt }.thenBy { it.id })
    val standaloneNotes = orderedNotes.filter { it.sessionId == null || it.sessionId !in finishedSessionIds }
    val snacksByDay = orderedSnacks.groupBy { workoutDate(Instant.ofEpochMilli(it.completedAt).atZone(zone)) }
    val notesByDay = standaloneNotes.groupBy { workoutDate(Instant.ofEpochMilli(it.createdAt).atZone(zone)) }
    for (day in (snacksByDay.keys + notesByDay.keys).sorted()) {
        val daySnacks = snacksByDay[day].orEmpty()
        val dayNotes = notesByDay[day].orEmpty()
        val timestamps = daySnacks.map { it.completedAt } + dayNotes.map { it.createdAt }
        if (timestamps.isEmpty()) continue
        val firstAt = timestamps.min()
        val lastAt = timestamps.max()
        val report = historyExport(
            completions = daySnacks,
            generatedAt = Instant.ofEpochMilli(lastAt).atZone(zone),
            exerciseNotes = dayNotes
        )
        workouts += ArchiveWorkout(
            id = "snack-$day",
            kind = "snack",
            revision = lastAt.coerceAtLeast(1L),
            startedAt = Instant.ofEpochMilli(firstAt).toString(),
            report = report
        )
    }

    return workouts
}

internal fun planArchiveUploads(
    current: List<ArchiveWorkout>,
    synced: Map<String, SyncedArchiveRecord>
): List<ArchiveWorkout> {
    val planned = mutableListOf<ArchiveWorkout>()
    val currentIds = HashSet<String>(current.size)

    for (workout in current) {
        currentIds += workout.id
        val prev = synced[workout.id]
        if (prev != null && !prev.withdrawn && prev.hash == workout.contentHash) continue
        val revision = if (prev != null) maxOf(workout.revision, prev.revision + 1L) else workout.revision
        planned += workout.copy(revision = revision)
    }

    for ((id, prev) in synced.entries.sortedBy { it.key }) {
        if (id in currentIds || prev.withdrawn) continue
        planned += ArchiveWorkout(
            id = id,
            kind = prev.kind,
            revision = prev.revision + 1L,
            startedAt = prev.startedAt,
            report = null
        )
    }

    return planned
}

private fun sha256Hex(value: String): String =
    MessageDigest.getInstance("SHA-256")
        .digest(value.encodeToByteArray())
        .joinToString("") { "%02x".format(it) }

internal object ArchiveSync {
    private const val WORK_NOW = "workout-archive-sync"
    private const val WORK_RETRY = "workout-archive-reconcile"
    private const val STATUS = "status"
    private const val FAILED = "sync_failed"
    private const val FAILURE_PENDING = "failure_pending"
    private const val PENDING = "sync_pending"
    private const val LAST_SYNCED_AT = "last_synced_at"

    private fun configFile(context: Context) = AtomicFile(File(context.noBackupFilesDir, "workout-archive.json"))

    fun connection(context: Context): ArchiveConnection? = runCatching {
        val stored = JSONObject(configFile(context).readFully().decodeToString())
        ArchiveConnection.parse(stored.getString("origin"), stored.getString("token"))
    }.getOrNull()

    @Synchronized
    fun save(context: Context, connection: ArchiveConnection) {
        val previousOrigin = connection(context)?.origin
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
        markPending(context, clearLastSync = previousOrigin != connection.origin)
        schedule(context, ExistingWorkPolicy.REPLACE)
    }

    @Synchronized
    fun syncNow(context: Context): Boolean {
        if (connection(context) == null) return false
        markPending(context)
        schedule(context, ExistingWorkPolicy.REPLACE)
        return true
    }

    @Synchronized
    fun disable(context: Context) {
        configFile(context).delete()
        preferences(context).edit {
            putString(STATUS, "Workout sync is off")
            remove(FAILED)
            remove(FAILURE_PENDING)
            remove(PENDING)
            remove(LAST_SYNCED_AT)
        }
        val manager = WorkManager.getInstance(context)
        manager.cancelUniqueWork(WORK_NOW)
        manager.cancelUniqueWork(WORK_RETRY)
    }

    @Synchronized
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
    @Synchronized
    fun summary(context: Context): ArchiveSyncSummary {
        val prefs = preferences(context)
        if (connection(context) == null) {
            return ArchiveSyncSummary(
                visualState = ArchiveSyncVisualState.OFF,
                statusMessage = "Workout sync is off",
                lastSyncedAtMs = null
            )
        }
        val failed = prefs.getBoolean(FAILED, false)
        val pending = prefs.getBoolean(PENDING, false)
        val lastSyncedAt = prefs.getLong(LAST_SYNCED_AT, -1L).takeIf { it > 0L }
        val rawStatus = prefs.getString(STATUS, null)
        val visualState = when {
            failed -> ArchiveSyncVisualState.FAILED
            pending -> ArchiveSyncVisualState.PENDING
            lastSyncedAt != null || rawStatus == "Workout history synced" -> ArchiveSyncVisualState.SYNCED
            else -> ArchiveSyncVisualState.PENDING
        }
        val message = when (visualState) {
            ArchiveSyncVisualState.FAILED -> rawStatus ?: "Workout sync failed."
            ArchiveSyncVisualState.PENDING -> rawStatus ?: "Waiting to sync"
            ArchiveSyncVisualState.SYNCED ->
                lastSyncedAt?.let { formatArchiveSyncedStatus(it) } ?: rawStatus ?: "Workout history synced"
            ArchiveSyncVisualState.OFF -> "Workout sync is off"
        }
        return ArchiveSyncSummary(
            visualState = visualState,
            statusMessage = message,
            lastSyncedAtMs = lastSyncedAt
        )
    }

    fun summaryFlow(context: Context): Flow<ArchiveSyncSummary> =
        statusChanges(context)
            .map { summary(context) }
            .flowOn(Dispatchers.IO)

    private fun markPending(context: Context, clearLastSync: Boolean = false) = preferences(context).edit {
        putString(STATUS, "Waiting to sync")
        putBoolean(PENDING, true)
        if (clearLastSync) remove(LAST_SYNCED_AT)
        remove(FAILED)
        remove(FAILURE_PENDING)
    }

    @Synchronized
    fun markSyncedFor(context: Context, settings: ArchiveConnection, syncedAtMs: Long = System.currentTimeMillis()) {
        if (connection(context) != settings) return
        preferences(context).edit {
            putString(STATUS, formatArchiveSyncedStatus(syncedAtMs))
            putLong(LAST_SYNCED_AT, syncedAtMs)
            remove(PENDING)
            remove(FAILED)
            remove(FAILURE_PENDING)
        }
    }

    @Synchronized
    private fun reportFailure(context: Context, message: String) {
        val prefs = preferences(context)
        val firstFailure = !prefs.getBoolean(FAILED, false)
        prefs.edit {
            putString(STATUS, message)
            remove(PENDING)
            if (firstFailure) {
                putBoolean(FAILED, true)
                putBoolean(FAILURE_PENDING, true)
            }
        }
    }

    fun statusChanges(context: Context): Flow<Unit> = callbackFlow {
        val prefs = preferences(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == STATUS || key == FAILED || key == FAILURE_PENDING || key == PENDING || key == LAST_SYNCED_AT) {
                trySend(Unit)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(Unit)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate()

    @Synchronized
    fun takeFailureMessage(context: Context): String? {
        val prefs = preferences(context)
        if (!prefs.getBoolean(FAILURE_PENDING, false)) return null
        val message = prefs.getString(STATUS, null) ?: "Workout sync failed."
        prefs.edit { remove(FAILURE_PENDING) }
        return message
    }

    @Synchronized
    fun reportFailureFor(context: Context, settings: ArchiveConnection, message: String) {
        if (connection(context) == settings) reportFailure(context, message)
    }

    @Synchronized
    fun syncedRecords(context: Context, origin: String): Map<String, SyncedArchiveRecord> {
        val prefs = preferences(context)
        val ids = prefs.getStringSet(trackedKey(origin), emptySet()).orEmpty()
        return buildMap(ids.size) {
            for (id in ids) {
                readRecord(prefs, origin, id)?.let { put(id, it) }
            }
        }
    }

    @Synchronized
    fun syncedRecord(context: Context, origin: String, id: String): SyncedArchiveRecord? =
        readRecord(preferences(context), origin, id)

    @Synchronized
    fun acknowledge(context: Context, origin: String, workout: ArchiveWorkout) {
        val prefs = preferences(context)
        val tracked = prefs.getStringSet(trackedKey(origin), emptySet()).orEmpty().toMutableSet()
        tracked += workout.id
        val encoded = JSONObject()
            .put("hash", workout.contentHash)
            .put("rev", workout.revision)
            .put("kind", workout.kind)
            .put("startedAt", workout.startedAt)
            .put("withdrawn", workout.report == null)
            .toString()
        prefs.edit {
            putStringSet(trackedKey(origin), tracked)
            putString(recordKey(origin, workout.id), encoded)
        }
    }

    private fun readRecord(prefs: SharedPreferences, origin: String, id: String): SyncedArchiveRecord? {
        val raw = prefs.getString(recordKey(origin, id), null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            SyncedArchiveRecord(
                hash = json.getString("hash"),
                revision = json.getLong("rev"),
                kind = json.getString("kind"),
                startedAt = json.getString("startedAt"),
                withdrawn = json.optBoolean("withdrawn", false)
            )
        }.getOrNull()
    }

    private fun trackedKey(origin: String): String = "tracked:$origin"
    private fun recordKey(origin: String, id: String): String = "record:$origin/$id"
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

        val current = try {
            loadCurrentWorkouts(database)
        } catch (_: SQLiteException) {
            return@withContext fail("Workout history is unavailable. Sync will retry.", Result.retry())
        }
        val workouts = planArchiveUploads(current, ArchiveSync.syncedRecords(context, settings.origin))

        var rejected = false
        for (workout in workouts) {
            coroutineContext.ensureActive()
            if (ArchiveSync.connection(context) != settings) return@withContext Result.success()
            val latest = ArchiveSync.syncedRecord(context, settings.origin, workout.id)
            if (latest != null && latest.hash == workout.contentHash && latest.withdrawn == (workout.report == null)) {
                continue
            }
            val status = try {
                uploadWorkout(settings, workout)
            } catch (_: SSLException) {
                return@withContext fail("The archive certificate isn’t trusted by this phone.", Result.failure())
            } catch (_: IOException) {
                return@withContext fail("Archive unreachable. Sync will retry.", Result.retry())
            }
            when (status) {
                201, 204 -> ArchiveSync.acknowledge(context, settings.origin, workout)
                401, 403 -> return@withContext fail("Archive access refused. Check the address and upload token.", Result.failure())
                408, 429, in 500..599 -> return@withContext fail("Archive temporarily unavailable. Sync will retry.", Result.retry())
                else -> rejected = true
            }
        }
        if (rejected) return@withContext fail("The archive rejected one or more workouts.", Result.failure())
        coroutineContext.ensureActive()
        ArchiveSync.markSyncedFor(context, settings)
        Result.success()
    }

    private suspend fun loadCurrentWorkouts(database: SnackLoopDatabase): List<ArchiveWorkout> =
        database.withTransaction {
            val strength = database.strengthDao()
            val sessions = strength.completedSessions()
            val setLogs = sessions.flatMap { strength.setLogsForSession(it.id) }
            buildArchiveWorkouts(
                strengthSessions = sessions,
                strengthSetLogs = setLogs,
                cardioSessions = database.cardioDao().allSessions(),
                completions = database.completionDao().allCompletions(),
                exerciseNotes = database.exerciseNoteDao().allNotes()
            )
        }
}

private fun uploadWorkout(settings: ArchiveConnection, workout: ArchiveWorkout): Int {
    val payload: Any = workout.report?.let { JSONObject().put("report", it) } ?: JSONObject.NULL
    val body = JSONObject()
        .put("schema_version", 1)
        .put("athlete", "tommy")
        .put("workout_id", workout.id)
        .put("kind", workout.kind)
        .put("revision", workout.revision)
        .put("started_at", workout.startedAt)
        .put("payload", payload)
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
