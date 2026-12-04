package ca.tommysanterre.snackloop

import android.content.Context
import android.database.Cursor
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteAccessPermException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteDatabaseLockedException
import android.database.sqlite.SQLiteDiskIOException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import android.util.Log
import java.io.File
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

private const val GUARD_TAG = "DatabaseMigrationGuard"
private const val RECOVERY_CACHE_PREFIX = "db_recovery_"
private const val MAX_FALLBACK_ROWS_PER_TABLE = 500
private val LOG_FILE_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

private val INTERNAL_SQLITE_TABLES = setOf(
    "android_metadata",
    "sqlite_sequence",
    "room_master_table"
)

private val KNOWN_WORKOUT_TABLES = setOf(
    "completions",
    "strength_sessions",
    "strength_set_logs",
    "exercise_notes",
    "cardio_sessions"
)

private val NO_OP_DB_ERROR_HANDLER = DatabaseErrorHandler {
    // Intentionally do not auto-delete the database file on corruption.
}

internal data class MigrationEdge(
    val startVersion: Int,
    val endVersion: Int
)

enum class DatabaseWipeReason {
    INCOMPATIBLE_UPGRADE,
    DOWNGRADE,
    SCHEMA_MISMATCH,
    CORRUPTED
}

data class RecoveredHistorySummary(
    val strengthSessions: Int = 0,
    val unfinishedStrengthSessions: Int = 0,
    val cardioSessions: Int = 0,
    val snackCompletions: Int = 0,
    val exerciseNotes: Int = 0,
    val extraTableRows: Int = 0
) {
    val totalRecords: Int
        get() = strengthSessions +
            unfinishedStrengthSessions +
            cardioSessions +
            snackCompletions +
            exerciseNotes +
            extraTableRows

    val hasExportableData: Boolean get() = totalRecords > 0
}

internal data class RecoveredHistory(
    val completions: List<Completion> = emptyList(),
    val strengthSessions: List<StrengthSession> = emptyList(),
    val strengthSetLogs: List<StrengthSetLog> = emptyList(),
    val exerciseNotes: List<ExerciseNote> = emptyList(),
    val cardioSessions: List<CardioSession> = emptyList(),
    val fallbackSections: List<String> = emptyList(),
    val extraTableRows: Int = 0
) {
    fun summary(): RecoveredHistorySummary {
        val finishedCount = strengthSessions.count { it.finishedAt != null }
        val unfinishedIds = strengthSessions.filter { it.finishedAt == null }.map { it.id }.toSet()
        val unfinishedWithData = unfinishedIds.count { sessionId ->
            strengthSetLogs.any { it.sessionId == sessionId } ||
                exerciseNotes.any { it.sessionId == sessionId } ||
                strengthSessions.firstOrNull { it.id == sessionId }?.note?.isNotBlank() == true
        }
        return RecoveredHistorySummary(
            strengthSessions = finishedCount,
            unfinishedStrengthSessions = unfinishedWithData,
            cardioSessions = cardioSessions.size,
            snackCompletions = completions.size,
            exerciseNotes = exerciseNotes.size,
            extraTableRows = extraTableRows
        )
    }
}

data class PendingDatabaseWipe(
    val reason: DatabaseWipeReason,
    val storedVersion: Int?,
    val targetVersion: Int,
    val detail: String,
    val summary: RecoveredHistorySummary,
    val exportedLog: String?,
    val hasExported: Boolean = false,
    val exportStatusNote: String? = null,
    val isWiping: Boolean = false,
    val errorMessage: String? = null
)

sealed interface DatabaseOpenResult {
    data class Ready(val database: SnackLoopDatabase) : DatabaseOpenResult
    data class WipeRequired(val pending: PendingDatabaseWipe) : DatabaseOpenResult
    data class Unavailable(val error: Throwable) : DatabaseOpenResult
}

internal fun hasMigrationPath(
    fromVersion: Int,
    toVersion: Int,
    migrations: List<MigrationEdge>
): Boolean {
    if (fromVersion == toVersion) return true
    val isUpgrade = toVersion > fromVersion
    val visited = mutableSetOf(fromVersion)
    val queue = ArrayDeque<Int>()
    queue.add(fromVersion)

    while (queue.isNotEmpty()) {
        val current = queue.removeFirst()
        for (edge in migrations) {
            if (edge.startVersion != current) continue
            val validDirection = if (isUpgrade) {
                edge.endVersion > current && edge.endVersion <= toVersion
            } else {
                edge.endVersion < current && edge.endVersion >= toVersion
            }
            if (!validDirection) continue
            if (edge.endVersion == toVersion) return true
            if (visited.add(edge.endVersion)) {
                queue.add(edge.endVersion)
            }
        }
    }
    return false
}

internal fun evaluateStoredDatabaseVersion(
    storedVersion: Int,
    hasUserTables: Boolean,
    targetVersion: Int,
    migrations: List<MigrationEdge>
): DatabaseWipeReason? {
    if (storedVersion == 0 && !hasUserTables) return null
    if (storedVersion == targetVersion) return null
    if (storedVersion > 0 && hasMigrationPath(storedVersion, targetVersion, migrations)) {
        return null
    }
    return if (storedVersion > targetVersion) {
        DatabaseWipeReason.DOWNGRADE
    } else {
        DatabaseWipeReason.INCOMPATIBLE_UPGRADE
    }
}

internal fun describeWipeReason(
    reason: DatabaseWipeReason,
    storedVersion: Int?,
    targetVersion: Int
): String = when (reason) {
    DatabaseWipeReason.INCOMPATIBLE_UPGRADE -> if (storedVersion != null && storedVersion > 0) {
        "This update changed the local database format (v$storedVersion -> v$targetVersion) and can't migrate your previous data automatically."
    } else {
        "This update changed the local database format and can't migrate your previous data automatically."
    }

    DatabaseWipeReason.DOWNGRADE -> if (storedVersion != null) {
        "Your saved data uses a newer database format (v$storedVersion) than this app version (v$targetVersion)."
    } else {
        "Your saved data uses a newer database format than this app version supports."
    }

    DatabaseWipeReason.SCHEMA_MISMATCH -> if (storedVersion != null && storedVersion != targetVersion) {
        "Migrating your local database (v$storedVersion -> v$targetVersion) failed because the saved schema isn't compatible with this update."
    } else {
        "Your saved database structure doesn't match what this update expects."
    }

    DatabaseWipeReason.CORRUPTED ->
        "Your saved database file appears to be damaged and couldn't be opened after this update."
}

internal fun suggestedLogFileName(generatedAt: ZonedDateTime = ZonedDateTime.now()): String =
    "hyperbolic-chamber-log-${generatedAt.format(LOG_FILE_DATE_FORMAT)}.txt"

internal fun isSchemaOrCorruptionError(
    error: Throwable,
    storedVersion: Int?,
    targetVersion: Int
): Boolean {
    var current: Throwable? = error
    while (current != null) {
        when (current) {
            is SQLiteFullException,
            is SQLiteDiskIOException,
            is SQLiteAccessPermException,
            is SQLiteDatabaseLockedException -> return false

            is SQLiteDatabaseCorruptException -> return true

            is IllegalStateException -> {
                val msg = current.message.orEmpty()
                if (msg.contains("migration", ignoreCase = true) ||
                    msg.contains("schema", ignoreCase = true) ||
                    msg.contains("integrity", ignoreCase = true) ||
                    msg.contains("downgrade", ignoreCase = true) ||
                    msg.contains("Room cannot verify", ignoreCase = true)
                ) {
                    return true
                }
            }

            is SQLiteException -> {
                val msg = current.message.orEmpty()
                if (msg.contains("not a database", ignoreCase = true) ||
                    msg.contains("malformed", ignoreCase = true) ||
                    msg.contains("corrupt", ignoreCase = true) ||
                    msg.contains("no such column", ignoreCase = true) ||
                    msg.contains("no such table", ignoreCase = true) ||
                    msg.contains("duplicate column", ignoreCase = true) ||
                    (storedVersion != null && storedVersion != targetVersion)
                ) {
                    return true
                }
            }
        }
        current = current.cause
    }
    return false
}

internal fun buildRecoveryLogExport(
    recovered: RecoveredHistory,
    generatedAt: ZonedDateTime = ZonedDateTime.now()
): String = buildString {
    val baseExport = historyExport(
        completions = recovered.completions,
        generatedAt = generatedAt,
        strengthSessions = recovered.strengthSessions,
        strengthSetLogs = recovered.strengthSetLogs,
        exerciseNotes = recovered.exerciseNotes,
        cardioSessions = recovered.cardioSessions
    )
    append(baseExport)

    val zone = generatedAt.zone
    val unfinishedSessions = recovered.strengthSessions
        .filter { it.finishedAt == null }
        .sortedWith(compareBy<StrengthSession> { it.startedAt }.thenBy { it.id })
    val logsBySession = recovered.strengthSetLogs
        .sortedWith(compareBy<StrengthSetLog> { it.stepIndex }.thenBy { it.id })
        .groupBy { it.sessionId }
    val unfinishedWithEntries = unfinishedSessions.filter { session ->
        logsBySession[session.id].orEmpty().isNotEmpty() || session.note.isNotBlank()
    }

    if (unfinishedWithEntries.isNotEmpty()) {
        appendLine()
        appendLine()
        appendLine("[in_progress_strength]")
        unfinishedWithEntries.forEach { session ->
            val templateName = StrengthCatalog.templateForId(session.templateId)?.name ?: session.templateId
            val day = workoutDate(Instant.ofEpochMilli(session.startedAt).atZone(zone))
            appendLine("$day ${templateName.cleanLine()} (unfinished)")
            val sessionLogs = logsBySession[session.id].orEmpty()
            sessionLogs.groupBy { it.exerciseId }.forEach { (exerciseId, entries) ->
                val label = exerciseId.removePrefix("strength_").cleanLine()
                val setsText = entries.joinToString(",") { entry ->
                    if (entry.amount == 0) "skip" else entry.amount.toString()
                }
                appendLine("  $label: $setsText")
            }
            if (session.note.isNotBlank()) {
                appendLine("  note: ${session.note.cleanLine()}")
            }
        }
    }

    if (recovered.fallbackSections.isNotEmpty()) {
        appendLine()
        appendLine()
        appendLine("[extra_tables]")
        recovered.fallbackSections.forEach { section ->
            appendLine(section)
        }
    }
}.trimEnd()

internal fun openDatabaseSafely(context: Context): DatabaseOpenResult {
    SnackLoopDatabase.existingOpenInstance()?.let { openDb ->
        return DatabaseOpenResult.Ready(openDb)
    }

    val appContext = context.applicationContext
    cleanupStaleRecoveryDirs(appContext)

    val dbFile = appContext.getDatabasePath(SnackLoopDatabase.DATABASE_NAME)
    var inspectedVersion: Int? = null

    if (dbFile.exists() && dbFile.length() > 0L) {
        val inspection = inspectExistingDatabase(appContext, dbFile)
        inspectedVersion = inspection.storedVersion
        val preflightReason = when {
            inspection.corrupted -> DatabaseWipeReason.CORRUPTED
            inspection.storedVersion != null -> evaluateStoredDatabaseVersion(
                storedVersion = inspection.storedVersion,
                hasUserTables = inspection.hasUserTables,
                targetVersion = SnackLoopDatabase.VERSION,
                migrations = SnackLoopDatabase.migrationEdges()
            )
            else -> null
        }

        if (preflightReason != null) {
            return DatabaseOpenResult.WipeRequired(
                buildPendingWipe(
                    context = appContext,
                    dbFile = dbFile,
                    reason = preflightReason,
                    storedVersion = inspection.storedVersion
                )
            )
        }
    }

    return try {
        val db = SnackLoopDatabase.get(appContext)
        // Force SQLite open + Room migration/schema validation right now on IO thread.
        db.openHelper.writableDatabase
        DatabaseOpenResult.Ready(db)
    } catch (error: Throwable) {
        Log.e(GUARD_TAG, "Failed to open Room database safely", error)
        SnackLoopDatabase.closeAndClearInstance()

        if (dbFile.exists() && isSchemaOrCorruptionError(error, inspectedVersion, SnackLoopDatabase.VERSION)) {
            val reason = classifyOpenFailureReason(error, inspectedVersion, SnackLoopDatabase.VERSION)
            DatabaseOpenResult.WipeRequired(
                buildPendingWipe(
                    context = appContext,
                    dbFile = dbFile,
                    reason = reason,
                    storedVersion = inspectedVersion
                )
            )
        } else {
            DatabaseOpenResult.Unavailable(error)
        }
    }
}

/**
 * Deletes the existing incompatible database files and opens a clean Room database at the current
 * version. Must only be invoked after explicit user confirmation.
 */
internal fun wipeAndReopenDatabase(context: Context): SnackLoopDatabase {
    val appContext = context.applicationContext
    SnackLoopDatabase.closeAndClearInstance()
    cleanupStaleRecoveryDirs(appContext)

    appContext.deleteDatabase(SnackLoopDatabase.DATABASE_NAME)
    val dbFile = appContext.getDatabasePath(SnackLoopDatabase.DATABASE_NAME)
    listOf(
        dbFile,
        File("${dbFile.path}-wal"),
        File("${dbFile.path}-shm"),
        File("${dbFile.path}-journal")
    ).forEach { file ->
        if (file.exists()) {
            file.delete()
        }
    }

    val freshDb = SnackLoopDatabase.get(appContext)
    freshDb.openHelper.writableDatabase
    return freshDb
}

private fun classifyOpenFailureReason(
    error: Throwable,
    storedVersion: Int?,
    targetVersion: Int
): DatabaseWipeReason {
    var current: Throwable? = error
    while (current != null) {
        if (current is SQLiteDatabaseCorruptException) return DatabaseWipeReason.CORRUPTED
        val msg = current.message.orEmpty()
        if (msg.contains("not a database", ignoreCase = true) ||
            msg.contains("malformed", ignoreCase = true) ||
            msg.contains("corrupt", ignoreCase = true)
        ) {
            return DatabaseWipeReason.CORRUPTED
        }
        if (msg.contains("downgrade", ignoreCase = true)) {
            return DatabaseWipeReason.DOWNGRADE
        }
        current = current.cause
    }
    if (storedVersion != null && storedVersion > targetVersion) return DatabaseWipeReason.DOWNGRADE
    return DatabaseWipeReason.SCHEMA_MISMATCH
}

private data class DatabaseInspection(
    val storedVersion: Int? = null,
    val hasUserTables: Boolean = false,
    val corrupted: Boolean = false
)

private fun inspectExistingDatabase(context: Context, dbFile: File): DatabaseInspection {
    val walFile = File("${dbFile.path}-wal")
    val needsSnapshot = walFile.exists() && walFile.length() > 0L

    if (!needsSnapshot) {
        try {
            val db = SQLiteDatabase.openDatabase(
                dbFile.path,
                null,
                SQLiteDatabase.OPEN_READONLY,
                NO_OP_DB_ERROR_HANDLER
            )
            return db.use { readInspectionMetadata(it) }
        } catch (corrupt: SQLiteDatabaseCorruptException) {
            Log.w(GUARD_TAG, "Database appears corrupted during read-only inspection", corrupt)
            return DatabaseInspection(corrupted = true)
        } catch (error: SQLiteException) {
            if (isCorruptionMessage(error.message)) {
                return DatabaseInspection(corrupted = true)
            }
            // Fall through to snapshot copy (e.g. WAL without SHM)
            Log.w(GUARD_TAG, "Direct read-only inspection failed; retrying on snapshot", error)
        } catch (error: Throwable) {
            Log.w(GUARD_TAG, "Unexpected error inspecting database directly", error)
            return DatabaseInspection()
        }
    }

    return withDatabaseSnapshot(context, dbFile) { snapshotFile ->
        try {
            val db = openSnapshotSqlite(snapshotFile)
            db.use { readInspectionMetadata(it) }
        } catch (corrupt: SQLiteDatabaseCorruptException) {
            DatabaseInspection(corrupted = true)
        } catch (error: SQLiteException) {
            if (isCorruptionMessage(error.message)) {
                DatabaseInspection(corrupted = true)
            } else {
                DatabaseInspection()
            }
        }
    } ?: DatabaseInspection()
}

private fun readInspectionMetadata(db: SQLiteDatabase): DatabaseInspection {
    val version = db.version
    val tables = listTables(db)
    val hasUserTables = tables.any { it.lowercase() !in INTERNAL_SQLITE_TABLES }
    return DatabaseInspection(
        storedVersion = version,
        hasUserTables = hasUserTables,
        corrupted = false
    )
}

private fun buildPendingWipe(
    context: Context,
    dbFile: File,
    reason: DatabaseWipeReason,
    storedVersion: Int?
): PendingDatabaseWipe {
    val recovered = if (reason == DatabaseWipeReason.CORRUPTED) {
        // Still try best-effort snapshot extraction in case some tables remain readable.
        runCatching { extractHistoryFromSnapshot(context, dbFile) }.getOrNull()
    } else {
        runCatching { extractHistoryFromSnapshot(context, dbFile) }.getOrNull()
    }

    val summary = recovered?.summary() ?: RecoveredHistorySummary()
    val exportedLog = recovered?.let { buildRecoveryLogExport(it) }
    val detail = describeWipeReason(reason, storedVersion, SnackLoopDatabase.VERSION)

    return PendingDatabaseWipe(
        reason = reason,
        storedVersion = storedVersion,
        targetVersion = SnackLoopDatabase.VERSION,
        detail = detail,
        summary = summary,
        exportedLog = exportedLog
    )
}

private fun extractHistoryFromSnapshot(context: Context, dbFile: File): RecoveredHistory? =
    withDatabaseSnapshot(context, dbFile) { snapshotFile ->
        val db = openSnapshotSqlite(snapshotFile)
        db.use { sqlite ->
            extractHistoryFromSqlite(sqlite)
        }
    }

private fun <T> withDatabaseSnapshot(
    context: Context,
    dbFile: File,
    block: (File) -> T
): T? {
    val tempDir = File(context.cacheDir, "$RECOVERY_CACHE_PREFIX${UUID.randomUUID()}")
    if (!tempDir.mkdirs()) return null
    return try {
        val snapshotDb = File(tempDir, dbFile.name)
        dbFile.copyTo(snapshotDb, overwrite = true)
        listOf("-wal", "-shm", "-journal").forEach { suffix ->
            val sidecar = File("${dbFile.path}$suffix")
            if (sidecar.exists()) {
                sidecar.copyTo(File(tempDir, "${dbFile.name}$suffix"), overwrite = true)
            }
        }
        block(snapshotDb)
    } catch (error: Throwable) {
        Log.e(GUARD_TAG, "Failed to read database snapshot", error)
        null
    } finally {
        tempDir.deleteRecursively()
    }
}

private fun openSnapshotSqlite(snapshotFile: File): SQLiteDatabase = try {
    SQLiteDatabase.openDatabase(
        snapshotFile.path,
        null,
        SQLiteDatabase.OPEN_READWRITE,
        NO_OP_DB_ERROR_HANDLER
    )
} catch (_: SQLiteException) {
    SQLiteDatabase.openDatabase(
        snapshotFile.path,
        null,
        SQLiteDatabase.OPEN_READONLY,
        NO_OP_DB_ERROR_HANDLER
    )
}

private fun cleanupStaleRecoveryDirs(context: Context) {
    runCatching {
        context.cacheDir.listFiles()?.forEach { file ->
            if (file.isDirectory && file.name.startsWith(RECOVERY_CACHE_PREFIX)) {
                file.deleteRecursively()
            }
        }
    }
}

private fun extractHistoryFromSqlite(db: SQLiteDatabase): RecoveredHistory {
    val allTables = listTables(db)
    val tablesByLower = allTables.associateBy { it.lowercase() }
    val fallbackSections = mutableListOf<String>()
    var extraRows = 0

    val completions = tablesByLower["completions"]?.let { tableName ->
        readCompletions(db, tableName) ?: run {
            val (section, rows) = dumpRawTable(db, tableName)
            if (section != null) {
                fallbackSections += section
                extraRows += rows
            }
            emptyList()
        }
    }.orEmpty()

    val strengthSessions = tablesByLower["strength_sessions"]?.let { tableName ->
        readStrengthSessions(db, tableName) ?: run {
            val (section, rows) = dumpRawTable(db, tableName)
            if (section != null) {
                fallbackSections += section
                extraRows += rows
            }
            emptyList()
        }
    }.orEmpty()

    val strengthSetLogs = tablesByLower["strength_set_logs"]?.let { tableName ->
        readStrengthSetLogs(db, tableName) ?: run {
            val (section, rows) = dumpRawTable(db, tableName)
            if (section != null) {
                fallbackSections += section
                extraRows += rows
            }
            emptyList()
        }
    }.orEmpty()

    val exerciseNotes = tablesByLower["exercise_notes"]?.let { tableName ->
        readExerciseNotes(db, tableName) ?: run {
            val (section, rows) = dumpRawTable(db, tableName)
            if (section != null) {
                fallbackSections += section
                extraRows += rows
            }
            emptyList()
        }
    }.orEmpty()

    val cardioSessions = tablesByLower["cardio_sessions"]?.let { tableName ->
        readCardioSessions(db, tableName) ?: run {
            val (section, rows) = dumpRawTable(db, tableName)
            if (section != null) {
                fallbackSections += section
                extraRows += rows
            }
            emptyList()
        }
    }.orEmpty()

    allTables
        .filter { table ->
            val lower = table.lowercase()
            lower !in INTERNAL_SQLITE_TABLES && lower !in KNOWN_WORKOUT_TABLES
        }
        .forEach { unknownTable ->
            val (section, rows) = dumpRawTable(db, unknownTable)
            if (section != null) {
                fallbackSections += section
                extraRows += rows
            }
        }

    return RecoveredHistory(
        completions = completions,
        strengthSessions = strengthSessions,
        strengthSetLogs = strengthSetLogs,
        exerciseNotes = exerciseNotes,
        cardioSessions = cardioSessions,
        fallbackSections = fallbackSections,
        extraTableRows = extraRows
    )
}

private fun listTables(db: SQLiteDatabase): List<String> {
    val result = mutableListOf<String>()
    db.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table'", null).use { cursor ->
        while (cursor.moveToNext()) {
            val name = cursor.getString(0)
            if (!name.isNullOrBlank()) result += name
        }
    }
    return result
}

private fun readCompletions(db: SQLiteDatabase, tableName: String): List<Completion>? = runCatching {
    val quoted = quoteIdentifier(tableName)
    db.rawQuery("SELECT * FROM $quoted", null).use { cursor ->
        val cols = cursor.columnIndexMap()
        val exerciseIdx = cols["exerciseid"] ?: return null
        val amountIdx = cols["amount"] ?: return null
        val completedAtIdx = cols["completedat"] ?: return null
        val idIdx = cols["id"]

        val items = mutableListOf<Completion>()
        while (cursor.moveToNext()) {
            items += Completion(
                id = idIdx?.let { cursor.optLong(it) } ?: (items.size + 1L),
                exerciseId = cursor.optString(exerciseIdx),
                amount = cursor.optInt(amountIdx),
                completedAt = cursor.optLong(completedAtIdx)
            )
        }
        items
    }
}.getOrNull()

private fun readStrengthSessions(db: SQLiteDatabase, tableName: String): List<StrengthSession>? = runCatching {
    val quoted = quoteIdentifier(tableName)
    db.rawQuery("SELECT * FROM $quoted", null).use { cursor ->
        val cols = cursor.columnIndexMap()
        val idIdx = cols["id"] ?: return null
        val templateIdx = cols["templateid"] ?: return null
        val startedIdx = cols["startedat"] ?: return null
        val finishedIdx = cols["finishedat"]
        val noteIdx = cols["note"]

        val items = mutableListOf<StrengthSession>()
        while (cursor.moveToNext()) {
            items += StrengthSession(
                id = cursor.optLong(idIdx),
                templateId = cursor.optString(templateIdx),
                startedAt = cursor.optLong(startedIdx),
                finishedAt = finishedIdx?.let { cursor.optNullableLong(it) },
                note = noteIdx?.let { cursor.optString(it) }.orEmpty()
            )
        }
        items
    }
}.getOrNull()

private fun readStrengthSetLogs(db: SQLiteDatabase, tableName: String): List<StrengthSetLog>? = runCatching {
    val quoted = quoteIdentifier(tableName)
    db.rawQuery("SELECT * FROM $quoted", null).use { cursor ->
        val cols = cursor.columnIndexMap()
        val sessionIdx = cols["sessionid"] ?: return null
        val exerciseIdx = cols["exerciseid"] ?: return null
        val amountIdx = cols["amount"] ?: return null
        val idIdx = cols["id"]
        val stepIdx = cols["stepindex"]
        val setNumberIdx = cols["setnumber"]
        val settingIdx = cols["setting"]
        val completedAtIdx = cols["completedat"]

        val items = mutableListOf<StrengthSetLog>()
        while (cursor.moveToNext()) {
            val rowNum = items.size
            items += StrengthSetLog(
                id = idIdx?.let { cursor.optLong(it) } ?: (rowNum + 1L),
                sessionId = cursor.optLong(sessionIdx),
                stepIndex = stepIdx?.let { cursor.optInt(it) } ?: rowNum,
                exerciseId = cursor.optString(exerciseIdx),
                setNumber = setNumberIdx?.let { cursor.optInt(it) } ?: 1,
                amount = cursor.optInt(amountIdx),
                setting = settingIdx?.let { cursor.optString(it) }.orEmpty(),
                completedAt = completedAtIdx?.let { cursor.optLong(it) } ?: 0L
            )
        }
        items
    }
}.getOrNull()

private fun readExerciseNotes(db: SQLiteDatabase, tableName: String): List<ExerciseNote>? = runCatching {
    val quoted = quoteIdentifier(tableName)
    db.rawQuery("SELECT * FROM $quoted", null).use { cursor ->
        val cols = cursor.columnIndexMap()
        val exerciseIdIdx = cols["exerciseid"] ?: return null
        val noteIdx = cols["note"] ?: return null
        val createdAtIdx = cols["createdat"] ?: return null
        val idIdx = cols["id"]
        val exerciseNameIdx = cols["exercisename"]
        val sessionIdIdx = cols["sessionid"]
        val settingIdx = cols["setting"]

        val items = mutableListOf<ExerciseNote>()
        while (cursor.moveToNext()) {
            val exId = cursor.optString(exerciseIdIdx)
            items += ExerciseNote(
                id = idIdx?.let { cursor.optLong(it) } ?: (items.size + 1L),
                exerciseId = exId,
                exerciseName = exerciseNameIdx?.let { cursor.optString(it) }.takeUnless { it.isNullOrBlank() } ?: exId,
                sessionId = sessionIdIdx?.let { cursor.optNullableLong(it) },
                setting = settingIdx?.let { cursor.optString(it) }.orEmpty(),
                note = cursor.optString(noteIdx),
                createdAt = cursor.optLong(createdAtIdx)
            )
        }
        items
    }
}.getOrNull()

private fun readCardioSessions(db: SQLiteDatabase, tableName: String): List<CardioSession>? = runCatching {
    val quoted = quoteIdentifier(tableName)
    db.rawQuery("SELECT * FROM $quoted", null).use { cursor ->
        val cols = cursor.columnIndexMap()
        val activityTypeIdx = cols["activitytype"] ?: return null
        val startedAtIdx = cols["startedat"] ?: return null
        val durationIdx = cols["durationminutes"] ?: return null
        val idIdx = cols["id"]
        val externalIdIdx = cols["externalid"]
        val sourceIdx = cols["source"]
        val titleIdx = cols["title"]
        val endedAtIdx = cols["endedat"]
        val avgBpmIdx = cols["avgbpm"]
        val maxBpmIdx = cols["maxbpm"]
        val distanceIdx = cols["distancemeters"]
        val caloriesIdx = cols["calorieskcal"]
        val speedIdx = cols["speedsetting"]
        val inclineIdx = cols["inclinepercent"]
        val effortIdx = cols["effort"]
        val noteIdx = cols["note"]

        val items = mutableListOf<CardioSession>()
        while (cursor.moveToNext()) {
            val started = cursor.optLong(startedAtIdx)
            val duration = cursor.optInt(durationIdx)
            items += CardioSession(
                id = idIdx?.let { cursor.optLong(it) } ?: (items.size + 1L),
                externalId = externalIdIdx?.let { cursor.optNullableString(it) },
                source = sourceIdx?.let { cursor.optString(it) }.takeUnless { it.isNullOrBlank() }
                    ?: CARDIO_SOURCE_MANUAL,
                activityType = cursor.optString(activityTypeIdx),
                title = titleIdx?.let { cursor.optString(it) }.orEmpty(),
                startedAt = started,
                endedAt = endedAtIdx?.let { cursor.optLong(it) } ?: (started + duration * 60_000L),
                durationMinutes = duration,
                avgBpm = avgBpmIdx?.let { cursor.optNullableInt(it) },
                maxBpm = maxBpmIdx?.let { cursor.optNullableInt(it) },
                distanceMeters = distanceIdx?.let { cursor.optNullableInt(it) },
                caloriesKcal = caloriesIdx?.let { cursor.optNullableInt(it) },
                speedSetting = speedIdx?.let { cursor.optString(it) }.orEmpty(),
                inclinePercent = inclineIdx?.let { cursor.optString(it) }.orEmpty(),
                effort = effortIdx?.let { cursor.optString(it) }.orEmpty(),
                note = noteIdx?.let { cursor.optString(it) }.orEmpty()
            )
        }
        items
    }
}.getOrNull()

private fun dumpRawTable(db: SQLiteDatabase, tableName: String): Pair<String?, Int> = runCatching {
    val quoted = quoteIdentifier(tableName)
    db.rawQuery("SELECT * FROM $quoted LIMIT ${MAX_FALLBACK_ROWS_PER_TABLE + 1}", null).use { cursor ->
        val columnNames = cursor.columnNames
        val lines = mutableListOf<String>()
        var count = 0
        var truncated = false
        while (cursor.moveToNext()) {
            if (count >= MAX_FALLBACK_ROWS_PER_TABLE) {
                truncated = true
                break
            }
            val row = columnNames.indices.joinToString(", ") { idx ->
                val value = when (cursor.getType(idx)) {
                    Cursor.FIELD_TYPE_NULL -> "null"
                    Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(idx).toString()
                    Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(idx).toString()
                    Cursor.FIELD_TYPE_STRING -> cursor.getString(idx).cleanLine()
                    Cursor.FIELD_TYPE_BLOB -> "<blob:${cursor.getBlob(idx).size}B>"
                    else -> ""
                }
                "${columnNames[idx]}=$value"
            }
            lines += "  $row"
            count++
        }
        if (count == 0) return@runCatching null to 0
        val section = buildString {
            appendLine("${tableName.cleanLine()} ($count${if (truncated) "+" else ""} rows):")
            lines.forEach(::appendLine)
        }.trimEnd()
        section to count
    }
}.getOrDefault(null to 0)

private fun quoteIdentifier(name: String): String = "\"${name.replace("\"", "\"\"")}\""

private fun Cursor.columnIndexMap(): Map<String, Int> =
    columnNames.mapIndexed { index, name -> name.lowercase() to index }.toMap()

private fun Cursor.optString(index: Int): String = if (isNull(index)) "" else getString(index).orEmpty()

private fun Cursor.optNullableString(index: Int): String? = if (isNull(index)) null else getString(index)

private fun Cursor.optInt(index: Int): Int = if (isNull(index)) 0 else getInt(index)

private fun Cursor.optNullableInt(index: Int): Int? = if (isNull(index)) null else getInt(index)

private fun Cursor.optLong(index: Int): Long = if (isNull(index)) 0L else getLong(index)

private fun Cursor.optNullableLong(index: Int): Long? = if (isNull(index)) null else getLong(index)

private fun isCorruptionMessage(message: String?): Boolean {
    val msg = message.orEmpty()
    return msg.contains("not a database", ignoreCase = true) ||
        msg.contains("malformed", ignoreCase = true) ||
        msg.contains("corrupt", ignoreCase = true)
}

private fun String.cleanLine(): String = replace(Regex("[\\r\\n]+"), " ").trim()
