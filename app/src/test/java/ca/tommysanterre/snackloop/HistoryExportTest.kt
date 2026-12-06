package ca.tommysanterre.snackloop

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryExportTest {
    private val zone = ZoneId.of("America/Toronto")
    private val now = ZonedDateTime.of(2026, 11, 26, 12, 0, 0, 0, zone)

    @Test
    fun `empty export outputs compact header with zero boilerplate`() {
        val report = historyExport(emptyList(), now)

        assertEquals(
            "HTC v${RoutineCatalog.VERSION} | 2026-11-26T12:00-05:00 (America/Toronto) | strength:0 cardio:0 snacks:0",
            report
        )
        assertFalse(report.contains("Current routine"))
        assertFalse(report.contains("Current movement instructions"))
        assertFalse(report.contains("Context to add"))
    }

    @Test
    fun `snacks group by workout day with compact units skips and chronology`() {
        val report = historyExport(
            listOf(
                entry(3, "lunge_hamstring_rock_back", 6, now.withHour(14).withMinute(56)),
                entry(2, "scapular_pullups", 0, now.withHour(14).withMinute(54)),
                entry(1, "dead_hang", 20, now.minusDays(1).withHour(10).withMinute(16)),
                entry(4, "scapular_pullups", 5, now.withHour(21).withMinute(10))
            ),
            now
        )

        assertTrue(report.contains("snacks:3(1skip)"))
        assertTrue(report.contains("[snacks]"))
        assertTrue(report.contains("2026-11-25: dead_hang 20s@10:16"))
        assertTrue(
            report.contains(
                "2026-11-26: scapular_pullups skip@14:54, lunge_hamstring_rock_back 6/side@14:56, scapular_pullups 5@21:10"
            )
        )
        val snacks = report.substringAfter("[snacks]")
        assertTrue(snacks.indexOf("2026-11-25:") < snacks.indexOf("2026-11-26:"))
    }

    @Test
    fun `snacks respect 4 AM workout day boundary`() {
        val beforeFour = now.withMonth(10).withDayOfMonth(29).withHour(3).withMinute(59)
        val afterFour = now.withMonth(10).withDayOfMonth(29).withHour(4).withMinute(0)
        val report = historyExport(
            listOf(
                entry(1, "scapular_pullups", 1, beforeFour),
                entry(2, "scapular_pullups", 3, afterFour)
            ),
            now
        )

        assertTrue(report.contains("2026-10-28: scapular_pullups 1@03:59"))
        assertTrue(report.contains("2026-10-29: scapular_pullups 3@04:00"))
    }

    @Test
    fun `recent export keeps complete sessions and filters snacks cardio and standalone notes by workout day`() {
        val cutoff = now.minusDays(89).withHour(4)
        val oldMs = cutoff.minusMinutes(1).toInstant().toEpochMilli()
        val recentMs = cutoff.toInstant().toEpochMilli()
        val oldSession = StrengthSession(1, StrengthCatalog.STRENGTH_A_ID, oldMs - 60_000, oldMs)
        val recentSession = StrengthSession(2, StrengthCatalog.STRENGTH_B_ID, oldMs, recentMs)
        val sessions = listOf(oldSession, recentSession)
        val logs = listOf(StrengthSetLog(1, 2, 0, "strength_single_leg_rdl", 1, 6, "Light support", oldMs))
        val snacks = listOf(entry(1, "dead_hang", 5, cutoff.minusMinutes(1)), entry(2, "dead_hang", 0, cutoff))
        val notes = listOf(
            ExerciseNote(1, "dead_hang", "Dead hang", note = "old standalone", createdAt = oldMs),
            ExerciseNote(2, "dead_hang", "Dead hang", note = "recent standalone", createdAt = recentMs),
            ExerciseNote(3, "strength_single_leg_rdl", "RDL", 2, note = "keep with session", createdAt = oldMs),
            ExerciseNote(4, "strength_tempo_squat", "Squat", 1, note = "belongs to old session", createdAt = recentMs)
        )
        val cardio = listOf(
            CardioSession(id = 1, activityType = "Old cardio", startedAt = oldMs, endedAt = recentMs, durationMinutes = 1),
            CardioSession(id = 2, activityType = "Recent cardio", startedAt = recentMs, endedAt = recentMs + 60_000, durationMinutes = 1)
        )

        val recent = historyExport(snacks, now, sessions, logs, notes, cardio, HistoryRange.RECENT)
        val full = historyExport(snacks, now, sessions, logs, notes, cardio, HistoryRange.ALL)

        assertTrue(recent.contains("strength:1 cardio:1 snacks:0(1skip) | since:${cutoff.toLocalDate()}"))
        assertTrue(recent.contains("${cutoff.toLocalDate()} Strength B"))
        assertTrue(recent.contains("single_leg_rdl @ Light support: 6 /side | note: keep with session"))
        assertTrue(recent.contains("recent standalone"))
        assertTrue(recent.contains("Recent cardio"))
        assertFalse(recent.contains("old standalone"))
        assertFalse(recent.contains("belongs to old session"))
        assertFalse(recent.contains("Old cardio"))
        assertFalse(recent.contains("dead_hang 5s"))
        assertTrue(full.contains("strength:2 cardio:2 snacks:1(1skip)"))
        assertTrue(full.contains("belongs to old session"))
    }

    @Test
    fun `unknown movement ids and multiline strings stay single-line`() {
        val report = historyExport(listOf(entry(1, "unknown_move\nline2", 7)), now)

        assertTrue(report.contains("2026-11-26: unknown_move line2 7@12:00"))
        assertFalse(report.contains("unknown_move\nline2"))
    }

    @Test
    fun `strength sessions export compactly with mixed settings units and inline notes`() {
        val started = now.minusMinutes(27).toInstant().toEpochMilli()
        val finished = now.toInstant().toEpochMilli()
        val session = StrengthSession(
            id = 1,
            templateId = StrengthCatalog.STRENGTH_A_ID,
            startedAt = started,
            finishedAt = finished,
            note = "Shoulders felt solid, RIR 2"
        )
        val logs = listOf(
            StrengthSetLog(1, 1, 0, "strength_incline_pushups", 1, 12, "93 cm", started + 60_000),
            StrengthSetLog(2, 1, 2, "strength_incline_pushups", 2, 12, "93 cm", started + 180_000),
            StrengthSetLog(3, 1, 4, "strength_incline_pushups", 3, 14, "93 cm", started + 300_000),
            StrengthSetLog(4, 1, 6, "strength_ab_wheel_rollouts", 1, 11, "Short range", started + 420_000),
            StrengthSetLog(5, 1, 8, "strength_ab_wheel_rollouts", 2, 8, "Medium range", started + 540_000),
            StrengthSetLog(6, 1, 10, "strength_ab_wheel_rollouts", 3, 9, "Medium range", started + 660_000)
        )
        val notes = listOf(
            ExerciseNote(
                id = 2,
                exerciseId = "strength_incline_pushups",
                exerciseName = "Incline Push-ups",
                sessionId = 1,
                setting = "93 cm",
                note = "Easy RIR 3\nFelt deep",
                createdAt = started + 90_000
            )
        )

        val report = historyExport(emptyList(), now, listOf(session), logs, notes)

        assertTrue(report.contains("strength:1 cardio:0 snacks:0"))
        assertTrue(report.contains("[strength]"))
        assertTrue(report.contains("2026-11-26 Strength A (~27m)"))
        assertTrue(report.contains("  incline_pushups @ 93 cm: 12,12,14 | note: Easy RIR 3 Felt deep"))
        assertTrue(report.contains("  ab_wheel_rollouts: 11 (Short range), 8 (Medium range), 9 (Medium range)"))
        assertTrue(report.contains("  note: Shoulders felt solid, RIR 2"))
        // Session notes are inline only—no duplicate [notes] section.
        assertFalse(report.contains("[notes]"))
    }

    @Test
    fun `standalone notes export once without duplicating finished strength session notes`() {
        val started = now.minusMinutes(25).toInstant().toEpochMilli()
        val finished = now.toInstant().toEpochMilli()
        val session = StrengthSession(
            id = 4,
            templateId = StrengthCatalog.STRENGTH_A_ID,
            startedAt = started,
            finishedAt = finished
        )
        val logs = listOf(
            StrengthSetLog(1, 4, 1, "strength_incline_pushups", 1, 10, "86 cm", started + 60_000)
        )
        val notes = listOf(
            ExerciseNote(
                id = 2,
                exerciseId = "strength_incline_pushups",
                exerciseName = "Incline Push-ups",
                sessionId = 4,
                setting = "86 cm",
                note = "Session note",
                createdAt = started + 90_000
            ),
            ExerciseNote(
                id = 1,
                exerciseId = "dead_hang",
                exerciseName = "Dead hang",
                note = "Left shoulder felt tight",
                createdAt = started - 600_000
            ),
            ExerciseNote(
                id = 3,
                exerciseId = "retired_move",
                exerciseName = "Wall Angels",
                note = "Felt good on upper back",
                createdAt = finished + 60_000
            )
        )

        val report = historyExport(
            completions = emptyList(),
            generatedAt = now,
            strengthSessions = listOf(session),
            strengthSetLogs = logs,
            exerciseNotes = notes
        )

        assertTrue(report.contains("  incline_pushups @ 86 cm: 10 | note: Session note"))
        assertTrue(report.contains("[notes]"))
        val notesSection = report.substringAfter("[notes]")
        assertFalse(notesSection.contains("Session note"))
        assertTrue(notesSection.contains("2026-11-26 11:25 dead_hang: Left shoulder felt tight"))
        assertTrue(notesSection.contains("2026-11-26 12:01 Wall Angels (retired_move): Felt good on upper back"))
        assertTrue(notesSection.indexOf("dead_hang") < notesSection.indexOf("Wall Angels"))
    }

    @Test
    fun `strength B preserves per-side and second unit suffixes`() {
        val started = now.minusMinutes(26).toInstant().toEpochMilli()
        val finished = now.toInstant().toEpochMilli()
        val session = StrengthSession(
            id = 2,
            templateId = StrengthCatalog.STRENGTH_B_ID,
            startedAt = started,
            finishedAt = finished
        )
        val logs = listOf(
            StrengthSetLog(1, 2, 0, "strength_single_leg_rdl", 1, 8, "Light support", started + 60_000),
            StrengthSetLog(2, 2, 2, "strength_single_leg_rdl", 2, 8, "Light support", started + 180_000),
            StrengthSetLog(3, 2, 12, "strength_tuck_l_sit", 1, 15, "Corength tall", started + 900_000),
            StrengthSetLog(4, 2, 14, "strength_tuck_l_sit", 2, 18, "Corength tall", started + 1_020_000)
        )

        val report = historyExport(emptyList(), now, listOf(session), logs)

        assertTrue(report.contains("  single_leg_rdl @ Light support: 8,8 /side"))
        assertTrue(report.contains("  tuck_l_sit @ Corength tall: 15,18 s"))
    }

    @Test
    fun `report estimates active duration when a session was opened days before Set 1`() {
        val finished = now.toInstant().toEpochMilli()
        val firstSetAt = now.minusMinutes(24).toInstant().toEpochMilli()
        val openedTwoDaysEarly = now.minusMinutes(2_531).toInstant().toEpochMilli()
        val session = StrengthSession(
            id = 9,
            templateId = StrengthCatalog.STRENGTH_A_ID,
            startedAt = openedTwoDaysEarly,
            finishedAt = finished
        )
        val steps = buildStrengthSteps(StrengthCatalog.strengthA)
        val logs = steps.mapIndexed { idx, step ->
            StrengthSetLog(
                id = idx.toLong() + 1,
                sessionId = 9,
                stepIndex = idx,
                exerciseId = step.exercise.id,
                setNumber = step.setNumber,
                amount = 10,
                setting = step.exercise.defaultSetting,
                completedAt = firstSetAt + idx * 78_000L
            )
        }

        val report = historyExport(emptyList(), now, listOf(session), logs)

        assertTrue(report.contains("2026-11-26 Strength A (~25m)"))
        assertFalse(report.contains("~2531m"))
    }

    @Test
    fun `cardio sessions export as single compact lines`() {
        val started = now.minusMinutes(30).toInstant().toEpochMilli()
        val ended = now.toInstant().toEpochMilli()
        val synced = CardioSession(
            id = 1,
            externalId = "hc-1",
            source = CARDIO_SOURCE_HEALTH_CONNECT,
            activityType = "Treadmill",
            startedAt = started,
            endedAt = ended,
            durationMinutes = 30,
            avgBpm = 132,
            maxBpm = 144,
            distanceMeters = 2410,
            caloriesKcal = 215,
            inclinePercent = "5%",
            speedSetting = "3.0 mph",
            effort = "Zone 2",
            note = "Steady talk test"
        )

        val report = historyExport(emptyList(), now, cardioSessions = listOf(synced))

        assertTrue(report.contains("cardio:1"))
        assertTrue(report.contains("[cardio]"))
        assertTrue(
            report.contains(
                "2026-11-26 Treadmill 30m (HC) | 132/144bpm 2.41 km 215kcal | 5% 3.0 mph Zone 2 | note: Steady talk test"
            )
        )
    }

    private fun entry(id: Long, exerciseId: String, amount: Int, at: ZonedDateTime = now) = Completion(
        id = id,
        exerciseId = exerciseId,
        amount = amount,
        completedAt = at.toInstant().toEpochMilli()
    )
}
