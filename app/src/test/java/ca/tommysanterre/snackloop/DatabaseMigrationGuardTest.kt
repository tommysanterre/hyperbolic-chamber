package ca.tommysanterre.snackloop

import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteDatabaseLockedException
import android.database.sqlite.SQLiteDiskIOException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DatabaseMigrationGuardTest {
    private val zone = ZoneId.of("America/Toronto")
    private val now = ZonedDateTime.of(2026, 12, 4, 8, 30, 0, 0, zone)
    private val appMigrations = SnackLoopDatabase.migrationEdges()

    @Test
    fun `migration path graph resolves multi-step upgrades and detects gaps`() {
        assertTrue(hasMigrationPath(8, 8, appMigrations))
        assertTrue(hasMigrationPath(5, 8, appMigrations))
        assertTrue(hasMigrationPath(6, 8, appMigrations))
        assertTrue(hasMigrationPath(7, 8, appMigrations))

        assertFalse(hasMigrationPath(4, 8, appMigrations))
        assertFalse(hasMigrationPath(1, 8, appMigrations))
        assertFalse(hasMigrationPath(8, 9, appMigrations))
        assertFalse(hasMigrationPath(9, 8, appMigrations))
    }

    @Test
    fun `migration path handles cycles and explicit downgrade edges safely`() {
        val cyclic = listOf(
            MigrationEdge(1, 2),
            MigrationEdge(2, 1),
            MigrationEdge(2, 3)
        )
        assertTrue(hasMigrationPath(1, 3, cyclic))
        assertTrue(hasMigrationPath(2, 1, cyclic))
        assertFalse(hasMigrationPath(1, 4, cyclic))
        assertFalse(hasMigrationPath(3, 1, cyclic))
    }

    @Test
    fun `evaluates stored database versions accurately`() {
        assertNull(evaluateStoredDatabaseVersion(0, hasUserTables = false, targetVersion = 8, migrations = appMigrations))
        assertEquals(
            DatabaseWipeReason.INCOMPATIBLE_UPGRADE,
            evaluateStoredDatabaseVersion(0, hasUserTables = true, targetVersion = 8, migrations = appMigrations)
        )
        assertNull(evaluateStoredDatabaseVersion(5, hasUserTables = true, targetVersion = 8, migrations = appMigrations))
        assertNull(evaluateStoredDatabaseVersion(8, hasUserTables = true, targetVersion = 8, migrations = appMigrations))
        assertEquals(
            DatabaseWipeReason.INCOMPATIBLE_UPGRADE,
            evaluateStoredDatabaseVersion(4, hasUserTables = true, targetVersion = 8, migrations = appMigrations)
        )
        assertEquals(
            DatabaseWipeReason.DOWNGRADE,
            evaluateStoredDatabaseVersion(9, hasUserTables = true, targetVersion = 8, migrations = appMigrations)
        )
    }

    @Test
    fun `recovery export preserves finished data, unfinished strength sets, and extra tables`() {
        val started = now.minusMinutes(25).toInstant().toEpochMilli()
        val finished = now.minusMinutes(5).toInstant().toEpochMilli()
        val recovered = RecoveredHistory(
            completions = listOf(
                Completion(1, "dead_hang", 25, started)
            ),
            strengthSessions = listOf(
                StrengthSession(1, StrengthCatalog.STRENGTH_A_ID, started, finished, "Solid session"),
                StrengthSession(2, StrengthCatalog.STRENGTH_B_ID, finished, null, "Interrupted by update")
            ),
            strengthSetLogs = listOf(
                StrengthSetLog(1, 1, 0, "strength_incline_pushups", 1, 12, "93 cm", started + 60_000),
                StrengthSetLog(2, 2, 0, "strength_single_leg_rdl", 1, 8, "Light support", finished + 60_000)
            ),
            exerciseNotes = listOf(
                ExerciseNote(1, "dead_hang", "Dead hang", null, "", "Left shoulder felt loose", started)
            ),
            cardioSessions = listOf(
                CardioSession(
                    id = 1,
                    activityType = "Treadmill",
                    startedAt = started,
                    endedAt = finished,
                    durationMinutes = 20,
                    avgBpm = 130
                )
            ),
            fallbackSections = listOf("legacy_table (1 rows):\n  id=1, label=test"),
            extraTableRows = 1
        )

        val summary = recovered.summary()
        assertEquals(1, summary.strengthSessions)
        assertEquals(1, summary.unfinishedStrengthSessions)
        assertEquals(1, summary.cardioSessions)
        assertEquals(1, summary.snackCompletions)
        assertEquals(1, summary.exerciseNotes)
        assertEquals(1, summary.extraTableRows)
        assertTrue(summary.hasExportableData)

        val export = buildRecoveryLogExport(recovered, now)
        assertTrue(export.contains("[strength]"))
        assertTrue(export.contains("[cardio]"))
        assertTrue(export.contains("[notes]"))
        assertTrue(export.contains("[snacks]"))
        assertTrue(export.contains("[in_progress_strength]"))
        assertTrue(export.contains("Strength B (unfinished)"))
        assertTrue(export.contains("single_leg_rdl: 8"))
        assertTrue(export.contains("note: Interrupted by update"))
        assertTrue(export.contains("[extra_tables]"))
        assertTrue(export.contains("legacy_table (1 rows):"))
    }

    @Test
    fun `classifies schema and corruption errors without flagging transient io failures`() {
        assertTrue(
            isSchemaOrCorruptionError(
                IllegalStateException("A migration from 4 to 8 was required but not found."),
                storedVersion = 4,
                targetVersion = 8
            )
        )
        assertTrue(
            isSchemaOrCorruptionError(
                IllegalStateException("Room cannot verify the data integrity. Looks like you've changed schema."),
                storedVersion = 8,
                targetVersion = 8
            )
        )
        assertTrue(
            isSchemaOrCorruptionError(
                SQLiteDatabaseCorruptException("database disk image is malformed"),
                storedVersion = 8,
                targetVersion = 8
            )
        )
        assertTrue(
            isSchemaOrCorruptionError(
                object : SQLiteException() {
                    override val message: String = "no such column: foo"
                },
                storedVersion = 8,
                targetVersion = 8
            )
        )
        assertTrue(
            isSchemaOrCorruptionError(
                SQLiteException(),
                storedVersion = 7,
                targetVersion = 8
            )
        )

        assertFalse(isSchemaOrCorruptionError(SQLiteFullException("disk full"), 8, 8))
        assertFalse(isSchemaOrCorruptionError(SQLiteDiskIOException("io error"), 8, 8))
        assertFalse(isSchemaOrCorruptionError(SQLiteDatabaseLockedException("locked"), 8, 8))
        assertFalse(isSchemaOrCorruptionError(IllegalStateException("Unrelated state error"), 8, 8))
    }

    @Test
    fun `formats suggested log filename and wipe reason descriptions cleanly`() {
        assertEquals("hyperbolic-chamber-log-2026-12-04.txt", suggestedLogFileName(now))
        assertTrue(
            describeWipeReason(DatabaseWipeReason.INCOMPATIBLE_UPGRADE, 4, 8)
                .contains("v4 -> v8")
        )
        assertTrue(
            describeWipeReason(DatabaseWipeReason.DOWNGRADE, 9, 8)
                .contains("v9")
        )
        assertTrue(
            describeWipeReason(DatabaseWipeReason.CORRUPTED, null, 8)
                .contains("damaged", ignoreCase = true)
        )
    }
}
