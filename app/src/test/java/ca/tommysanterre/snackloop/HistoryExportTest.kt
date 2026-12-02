package ca.tommysanterre.snackloop

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryExportTest {
    private val zone = ZoneId.of("America/Toronto")
    private val now = ZonedDateTime.of(2026, 11, 26, 12, 0, 0, 0, zone)

    @Test
    fun `summary excludes skips from averages and preserves per-side units`() {
        val report = historyExport(listOf(
            entry(1, "scapular_pullups", 3),
            entry(2, "scapular_pullups", 0),
            entry(3, "scapular_pullups", 5),
            entry(4, "lunge_hamstring_rock_back", 6)
        ), now)

        assertTrue(report.contains("Completed snacks (all time): 3."))
        assertFalse(report.contains("Completed loops"))
        assertTrue(report.contains("Completed movements: 3. Skips: 1. Days with a completed movement: 1."))
        assertTrue(report.contains("| Scapular pull-ups | reps | 2 | 1 | 4.0 | 3–5 |"))
        assertTrue(report.contains("2026-11-26: 3; 2026-11-26: skip; 2026-11-26: 5"))
        assertTrue(report.contains("| Kneeling lunge → hamstring rock-back | reps per side | 1 | 0 | 6.0 | 6–6 |"))
        assertTrue(report.contains("| 90/90 hip switches | reps | 0 | 0 | — | — | — |"))
    }

    @Test
    fun `recent window uses workout days and retains older records in full log`() {
        val beforeFour = now.withHour(3)
        // Before 4 AM on Nov 26, the 28-day window is Oct 29 through Nov 25.
        val oldest = beforeFour.withMonth(10).withDayOfMonth(29).withHour(3).withMinute(59)
        val included = oldest.withHour(4).withMinute(0)
        val boundary = now.withHour(4).withMinute(0)
        val report = historyExport(listOf(
            entry(1, "scapular_pullups", 1, oldest),
            entry(2, "scapular_pullups", 3, included),
            entry(3, "scapular_pullups", 5, beforeFour.minusMinutes(1)),
            entry(4, "scapular_pullups", 4, boundary)
        ), beforeFour)

        assertTrue(report.contains("2026-10-29 through 2026-11-25 (28 workout days)"))
        assertTrue(report.contains("| Scapular pull-ups | reps | 2 | 0 | 4.0 | 3–5 |"))
        assertTrue(report.contains("| 1 | 2026-10-29T03:59:00-04:00 | 2026-10-28 |"))
        assertTrue(report.contains("| 4 | 2026-11-26T04:00:00-05:00 | 2026-11-26 |"))
    }

    @Test
    fun `full log preserves deterministic chronology`() {
        val report = historyExport(listOf(
            entry(3, "band_pull_aparts", 12),
            entry(2, "scapular_pullups", 4),
            entry(1, "dead_hang", 0, now.minusDays(30))
        ), now)

        assertTrue(report.contains("| Dead hang | dead_hang | 0 | seconds | Skipped |"))
        assertTrue(report.contains("| Scapular pull-ups | scapular_pullups | 4 | reps | Completed |"))
        assertTrue(report.contains("| Band pull-aparts | band_pull_aparts | 12 | reps | Completed |"))
        val log = report.substringAfter("## Complete saved log")
        assertTrue(log.indexOf("| 1 |") < log.indexOf("| 2 |"))
        assertTrue(log.indexOf("| 2 |") < log.indexOf("| 3 |"))
        assertTrue(report.contains("Saved records: 3."))
    }

    @Test
    fun `unknown movements remain exportable without breaking table rows`() {
        val report = historyExport(listOf(entry(1, "unknown|movement\nname", 7)), now)

        assertTrue(report.contains("unknown\\|movement name"))
        assertTrue(report.contains("| 7 | units | Completed |"))
        assertFalse(report.contains("unknown|movement\nname"))
    }

    @Test
    fun `report includes routine targets recording limits and missing effort context even without history`() {
        val report = historyExport(emptyList(), now)

        assertTrue(report.contains("| Dead hang | 20–30 seconds | 5, 10, 15, 20, 25, 30 seconds; 0 = skip |"))
        assertTrue(report.contains("| Band pull-aparts | 10–15 reps | 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15 reps; 0 = skip |"))
        assertTrue(report.contains("| Scapular pull-ups | 3–5 reps | 1, 2, 3, 4, 5, 6, 7, 8 reps; 0 = skip |"))
        assertTrue(report.contains("| Bear plank hold | 10–15 seconds |"))
        assertTrue(report.contains("how many more clean reps or seconds"))
        assertTrue(report.contains("any assistance, setup changes or discomfort"))
        assertTrue(report.contains("Per-side amounts are recorded per side, not combined."))
        assertTrue(report.contains("No saved movements yet."))
    }

    @Test
    fun `report includes completed strength sessions with progression hints and notes`() {
        val started = now.minusMinutes(29).toInstant().toEpochMilli()
        val finished = now.toInstant().toEpochMilli()
        val session = StrengthSession(
            id = 1,
            templateId = StrengthCatalog.STRENGTH_A_ID,
            startedAt = started,
            finishedAt = finished,
            note = "Shoulders felt solid, RIR 2"
        )
        val logs = listOf(
            StrengthSetLog(id = 1, sessionId = 1, stepIndex = 1, exerciseId = "strength_incline_pushups", setNumber = 1, amount = 12, setting = "86 cm", completedAt = started + 60_000),
            StrengthSetLog(id = 2, sessionId = 1, stepIndex = 3, exerciseId = "strength_incline_pushups", setNumber = 2, amount = 12, setting = "86 cm", completedAt = started + 180_000),
            StrengthSetLog(id = 3, sessionId = 1, stepIndex = 5, exerciseId = "strength_incline_pushups", setNumber = 3, amount = 12, setting = "86 cm", completedAt = started + 300_000)
        )

        val report = historyExport(emptyList(), now, listOf(session), logs)

        assertTrue(report.contains("Completed strength sessions (all time): 1."))
        assertTrue(report.contains("## Strength sessions (oldest first)"))
        assertTrue(report.contains("### 2026-11-26 — Strength A (~29 min)"))
        assertTrue(report.contains("- Incline Push-ups @ 86 cm: 12, 12, 12 reps *(hit top of range — consider progressing to 79 cm)*"))
        assertTrue(report.contains("- Notes: Shoulders felt solid, RIR 2"))
    }

    @Test
    fun `report exports exercise notes for snacks and strength sessions with exercise names`() {
        val started = now.minusMinutes(25).toInstant().toEpochMilli()
        val finished = now.toInstant().toEpochMilli()
        val session = StrengthSession(
            id = 4,
            templateId = StrengthCatalog.STRENGTH_A_ID,
            startedAt = started,
            finishedAt = finished
        )
        val logs = listOf(
            StrengthSetLog(id = 1, sessionId = 4, stepIndex = 1, exerciseId = "strength_incline_pushups", setNumber = 1, amount = 10, setting = "86 cm", completedAt = started + 60_000)
        )
        val notes = listOf(
            ExerciseNote(
                id = 2,
                exerciseId = "strength_incline_pushups",
                exerciseName = "Incline Push-ups",
                sessionId = 4,
                setting = "86 cm",
                note = "Easy RIR 3\nReady to drop bar height",
                createdAt = started + 90_000
            ),
            ExerciseNote(
                id = 1,
                exerciseId = "dead_hang",
                exerciseName = "Dead hang",
                note = "Left shoulder felt tight | stopped at 20s",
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

        assertTrue(report.contains("Saved exercise notes: 3."))
        assertTrue(report.contains("  - Note: Easy RIR 3 Ready to drop bar height"))
        assertTrue(report.contains("## Exercise notes (oldest first)"))
        assertTrue(report.contains("| 1 | 2026-11-26T11:25:00-05:00 | 2026-11-26 | Dead hang | dead_hang | Snacks | Left shoulder felt tight \\| stopped at 20s |"))
        assertTrue(report.contains("| 2 | 2026-11-26T11:36:30-05:00 | 2026-11-26 | Incline Push-ups | strength_incline_pushups | Strength A (86 cm) | Easy RIR 3 Ready to drop bar height |"))
        assertTrue(report.contains("| 3 | 2026-11-26T12:01:00-05:00 | 2026-11-26 | Wall Angels | retired_move | Snacks | Felt good on upper back |"))
        val notesSection = report.substringAfter("## Exercise notes (oldest first)")
        assertTrue(notesSection.indexOf("| 1 |") < notesSection.indexOf("| 2 |"))
        assertTrue(notesSection.indexOf("| 2 |") < notesSection.indexOf("| 3 |"))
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

        assertTrue(report.contains("### 2026-11-26 — Strength A (~25 min)"))
        assertFalse(report.contains("~2531 min"))
    }

    @Test
    fun `report includes synced and manual cardio sessions with bpm and optional treadmill details`() {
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

        assertTrue(report.contains("Completed cardio sessions (all time): 1."))
        assertTrue(report.contains("## Cardio sessions (oldest first)"))
        assertTrue(report.contains("### 2026-11-26 — Treadmill (30 min · Health Connect)"))
        assertTrue(report.contains("- Metrics: 132 avg bpm (max 144) · 2.41 km · 215 kcal"))
        assertTrue(report.contains("- Treadmill / Effort: 5% incline · 3.0 mph · Zone 2"))
        assertTrue(report.contains("- Notes: Steady talk test"))
    }

    private fun entry(id: Long, exerciseId: String, amount: Int, at: ZonedDateTime = now) = Completion(
        id = id,
        exerciseId = exerciseId,
        amount = amount,
        completedAt = at.toInstant().toEpochMilli()
    )
}
