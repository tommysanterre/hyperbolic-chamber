package ca.tommysanterre.snackloop

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrengthLogicTest {
    @Test
    fun `strength templates flatten into 18 alternating superset steps with rest intervals`() {
        StrengthCatalog.templates.forEach { template ->
            val steps = buildStrengthSteps(template)
            assertEquals(18, steps.size)
            assertEquals(template.totalWorkingSets, steps.size)

            // Pair A rounds 1..3 alternate A1 and A2
            assertEquals(template.pairs[0].first.id, steps[0].exercise.id)
            assertEquals(1, steps[0].setNumber)
            assertEquals(45, steps[0].restAfterSeconds)

            assertEquals(template.pairs[0].second.id, steps[1].exercise.id)
            assertEquals(1, steps[1].setNumber)
            assertEquals(60, steps[1].restAfterSeconds)

            assertEquals(template.pairs[0].first.id, steps[2].exercise.id)
            assertEquals(2, steps[2].setNumber)

            // Final set of the session has no trailing rest timer
            assertEquals(0, steps.last().restAfterSeconds)
            assertEquals(3, steps.last().setNumber)
            assertEquals(template.pairs.last().second.id, steps.last().exercise.id)
        }
    }

    @Test
    fun `recommended template alternates between Strength A and Strength B`() {
        assertEquals(StrengthCatalog.strengthA, recommendedNextTemplate(emptyList()))

        val finishedA = StrengthSession(id = 1, templateId = StrengthCatalog.STRENGTH_A_ID, startedAt = 1000L, finishedAt = 2000L)
        assertEquals(StrengthCatalog.strengthB, recommendedNextTemplate(listOf(finishedA)))

        val finishedB = StrengthSession(id = 2, templateId = StrengthCatalog.STRENGTH_B_ID, startedAt = 3000L, finishedAt = 4000L)
        assertEquals(StrengthCatalog.strengthA, recommendedNextTemplate(listOf(finishedA, finishedB)))

        // Unfinished session does not change next recommendation
        val inProgressA = StrengthSession(id = 3, templateId = StrengthCatalog.STRENGTH_A_ID, startedAt = 5000L, finishedAt = null)
        assertEquals(StrengthCatalog.strengthA, recommendedNextTemplate(listOf(finishedA, finishedB, inProgressA)))
    }

    @Test
    fun `active strength session reconstructs step progress, rest timer, and undo cleanly`() {
        val session = StrengthSession(id = 10, templateId = StrengthCatalog.STRENGTH_A_ID, startedAt = 1_000L, finishedAt = null)
        val steps = buildStrengthSteps(StrengthCatalog.strengthA)

        val initial = activeStrengthSessionState(listOf(session), emptyList())!!
        assertEquals(0, initial.nextStepIndex)
        assertFalse(initial.isReadyToFinish)
        assertNull(initial.lastRestSeconds)

        val log0 = StrengthSetLog(id = 1, sessionId = 10, stepIndex = 0, exerciseId = steps[0].exercise.id, setNumber = 1, amount = 10, setting = "3s lower", completedAt = 2_000L)
        val log1 = StrengthSetLog(id = 2, sessionId = 10, stepIndex = 1, exerciseId = steps[1].exercise.id, setNumber = 1, amount = 8, setting = "86 cm", completedAt = 3_000L)

        val afterTwo = activeStrengthSessionState(listOf(session), listOf(log0, log1))!!
        assertEquals(2, afterTwo.nextStepIndex)
        assertEquals(60, afterTwo.lastRestSeconds)
        assertEquals(3_000L, afterTwo.lastCompletedAt)
        assertEquals(2, afterTwo.completedSetsCount)

        // Undo returns cleanly to step 1 with step 0's rest duration
        val afterUndo = activeStrengthSessionState(listOf(session), listOf(log0))!!
        assertEquals(1, afterUndo.nextStepIndex)
        assertEquals(45, afterUndo.lastRestSeconds)

        // All 18 sets marks session ready for cooldown & finish
        val allLogs = steps.mapIndexed { idx, step ->
            StrengthSetLog(
                id = idx.toLong() + 1,
                sessionId = 10,
                stepIndex = idx,
                exerciseId = step.exercise.id,
                setNumber = step.setNumber,
                amount = 10,
                setting = step.exercise.defaultSetting,
                completedAt = 2_000L + idx * 1_000L
            )
        }
        val ready = activeStrengthSessionState(listOf(session), allLogs)!!
        assertTrue(ready.isReadyToFinish)
        assertNull(ready.currentStep)
        assertNull(ready.lastRestSeconds)
    }

    @Test
    fun `double progression triggers only when all 3 sets hit targetTop at the same setting`() {
        val afterPlan = Instant.parse("2026-12-10T12:00:00Z").toEpochMilli()
        val session = StrengthSession(id = 1, templateId = StrengthCatalog.STRENGTH_A_ID, startedAt = afterPlan - 1_500_000L, finishedAt = afterPlan)
        val pushups = StrengthCatalog.exerciseForId("strength_incline_pushups")!!

        val belowTopLogs = listOf(
            StrengthSetLog(id = 1, sessionId = 1, stepIndex = 1, exerciseId = pushups.id, setNumber = 1, amount = 12, setting = "86 cm"),
            StrengthSetLog(id = 2, sessionId = 1, stepIndex = 3, exerciseId = pushups.id, setNumber = 2, amount = 12, setting = "86 cm"),
            StrengthSetLog(id = 3, sessionId = 1, stepIndex = 5, exerciseId = pushups.id, setNumber = 3, amount = 11, setting = "86 cm")
        )
        val notReady = lastPerformanceByExercise(listOf(session), belowTopLogs)[pushups.id]!!
        assertEquals("86 cm", notReady.setting)
        assertEquals(listOf(12, 12, 11), notReady.amounts)
        assertFalse(notReady.readyToProgress)
        assertNull(notReady.suggestedNextSetting)

        val topLogs = listOf(
            StrengthSetLog(id = 1, sessionId = 1, stepIndex = 1, exerciseId = pushups.id, setNumber = 1, amount = 12, setting = "86 cm"),
            StrengthSetLog(id = 2, sessionId = 1, stepIndex = 3, exerciseId = pushups.id, setNumber = 2, amount = 12, setting = "86 cm"),
            StrengthSetLog(id = 3, sessionId = 1, stepIndex = 5, exerciseId = pushups.id, setNumber = 3, amount = 12, setting = "86 cm")
        )
        val ready = lastPerformanceByExercise(listOf(session), topLogs)[pushups.id]!!
        assertTrue(ready.readyToProgress)
        assertEquals("79 cm", ready.suggestedNextSetting)

        // Setting resolution prefers current session first, then previous finished session (when newer than plannedSetting), then default
        assertEquals("86 cm", defaultSettingForExercise(pushups, emptyList(), mapOf(pushups.id to ready)))
        val inSessionOverride = listOf(
            StrengthSetLog(id = 4, sessionId = 2, stepIndex = 1, exerciseId = pushups.id, setNumber = 1, amount = 8, setting = "79 cm")
        )
        assertEquals("79 cm", defaultSettingForExercise(pushups, inSessionOverride, mapOf(pushups.id to ready)))
        assertEquals("93 cm", defaultSettingForExercise(pushups, emptyList(), emptyMap()))
    }

    @Test
    fun `each exercise suggests its next setting only after every prescribed set reaches its target`() {
        val sessions = StrengthCatalog.templates.mapIndexed { index, template ->
            StrengthSession(
                id = index + 1L,
                templateId = template.id,
                startedAt = 1_000L,
                finishedAt = 2_000L
            )
        }
        val topLogs = StrengthCatalog.templates.flatMapIndexed { index, template ->
            buildStrengthSteps(template).map { step ->
                StrengthSetLog(
                    sessionId = sessions[index].id,
                    stepIndex = step.stepIndex,
                    exerciseId = step.exercise.id,
                    setNumber = step.setNumber,
                    amount = step.exercise.targetTop,
                    setting = step.exercise.defaultSetting
                )
            }
        }
        val ready = lastPerformanceByExercise(sessions, topLogs)
        val duplicateLogs = topLogs.map { log ->
            if (log.setNumber == 3) log.copy(setNumber = 2) else log
        }
        val skippedLogs = topLogs.map { log ->
            if (log.setNumber == 3) log.copy(amount = 0) else log
        }
        val duplicates = lastPerformanceByExercise(sessions, duplicateLogs)
        val skipped = lastPerformanceByExercise(sessions, skippedLogs)

        StrengthCatalog.templates.flatMap { it.exercises }.forEach { exercise ->
            assertEquals(exercise.settings.getOrNull(1), ready.getValue(exercise.id).suggestedNextSetting)
            assertNull(duplicates.getValue(exercise.id).suggestedNextSetting)
            assertNull(skipped.getValue(exercise.id).suggestedNextSetting)
        }
    }

    @Test
    fun `planned setting pre-selects coached variants for next Strength A and yields after a newer session`() {
        val nov29Finish = Instant.parse("2026-11-29T20:00:00Z").toEpochMilli()
        val prevSession = StrengthSession(
            id = 1,
            templateId = StrengthCatalog.STRENGTH_A_ID,
            startedAt = nov29Finish - 1_620_000L,
            finishedAt = nov29Finish
        )
        val prevLogs = listOf(
            StrengthSetLog(1, 1, 0, "strength_tempo_squat", 1, 10, "3s lower"),
            StrengthSetLog(2, 1, 1, "strength_incline_pushups", 1, 12, "93 cm"),
            StrengthSetLog(3, 1, 3, "strength_incline_pushups", 2, 12, "93 cm"),
            StrengthSetLog(4, 1, 5, "strength_incline_pushups", 3, 14, "93 cm"),
            StrengthSetLog(5, 1, 6, "strength_parallel_bar_rows", 1, 10, "93 cm bent"),
            StrengthSetLog(6, 1, 7, "strength_heel_dig_bridges", 1, 12, "Heels close"),
            StrengthSetLog(7, 1, 9, "strength_heel_dig_bridges", 2, 12, "Heels close"),
            StrengthSetLog(8, 1, 11, "strength_heel_dig_bridges", 3, 12, "Heels close"),
            StrengthSetLog(9, 1, 12, "strength_band_pull_aparts", 1, 14, "Red (wide)"),
            StrengthSetLog(10, 1, 13, "strength_ab_wheel_rollouts", 1, 11, "Medium range"),
            StrengthSetLog(11, 1, 15, "strength_ab_wheel_rollouts", 2, 8, "Medium range"),
            StrengthSetLog(12, 1, 17, "strength_ab_wheel_rollouts", 3, 9, "Medium range")
        )
        val lastPerf = lastPerformanceByExercise(listOf(prevSession), prevLogs)

        val pushups = StrengthCatalog.exerciseForId("strength_incline_pushups")!!
        val rows = StrengthCatalog.exerciseForId("strength_parallel_bar_rows")!!
        val bridges = StrengthCatalog.exerciseForId("strength_heel_dig_bridges")!!
        val abWheel = StrengthCatalog.exerciseForId("strength_ab_wheel_rollouts")!!

        // Coached next-session variants are pre-selected automatically
        assertEquals("93 cm", defaultSettingForExercise(pushups, emptyList(), lastPerf))
        assertEquals("93 cm", pushups.activePlannedSetting(lastPerf[pushups.id]))
        assertEquals("93 cm bent", defaultSettingForExercise(rows, emptyList(), lastPerf))
        assertEquals("Heels mid", defaultSettingForExercise(bridges, emptyList(), lastPerf))
        assertEquals("Short range", defaultSettingForExercise(abWheel, emptyList(), lastPerf))

        // Mid-session adjustment overrides plannedSetting for remaining sets in that session
        val set1Override = listOf(
            StrengthSetLog(20, 2, 7, bridges.id, 1, 10, "Heels far")
        )
        assertEquals("Heels far", defaultSettingForExercise(bridges, set1Override, lastPerf))

        // Once a newer Strength A session finishes, plannedSetting yields to the newly logged setting
        val dec06Finish = Instant.parse("2026-12-06T20:00:00Z").toEpochMilli()
        val newerSession = StrengthSession(
            id = 2,
            templateId = StrengthCatalog.STRENGTH_A_ID,
            startedAt = dec06Finish - 1_620_000L,
            finishedAt = dec06Finish
        )
        val newerLogs = listOf(
            StrengthSetLog(21, 2, 7, bridges.id, 1, 10, "Heels far"),
            StrengthSetLog(22, 2, 9, bridges.id, 2, 10, "Heels far"),
            StrengthSetLog(23, 2, 11, bridges.id, 3, 10, "Heels far")
        )
        val updatedPerf = lastPerformanceByExercise(listOf(prevSession, newerSession), prevLogs + newerLogs)
        assertNull(bridges.activePlannedSetting(updatedPerf[bridges.id]))
        assertEquals("Heels far", defaultSettingForExercise(bridges, emptyList(), updatedPerf))
    }

    @Test
    fun `dumbbell exercises default to coached starting weights and step cleanly in 5 and 10 lb increments`() {
        val goblet = StrengthCatalog.exerciseForId("strength_goblet_squat")!!
        val carry = StrengthCatalog.exerciseForId("strength_suitcase_carry")!!
        val rdl = StrengthCatalog.exerciseForId("strength_dumbbell_rdl")!!
        val press = StrengthCatalog.exerciseForId("strength_db_overhead_press")!!

        assertEquals("20 lb", defaultSettingForExercise(goblet, emptyList(), emptyMap()))
        assertEquals("25 lb", defaultSettingForExercise(carry, emptyList(), emptyMap()))
        assertEquals("20 lb/hand", defaultSettingForExercise(rdl, emptyList(), emptyMap()))
        assertEquals("10 lb/hand", defaultSettingForExercise(press, emptyList(), emptyMap()))

        // Standard numeric ladder steps (-10, -5, +5, +10)
        val midSteps = loadStepActions(goblet.settings, "20 lb")
        assertEquals(listOf("−10", "−5", "+5", "+10"), midSteps.map { it.label })
        assertEquals(listOf("10 lb", "15 lb", "25 lb", "30 lb"), midSteps.map { it.targetSetting })

        // Lower bound disables decrements
        val minSteps = loadStepActions(goblet.settings, "10 lb")
        assertEquals(listOf(null, null, "15 lb", "20 lb"), minSteps.map { it.targetSetting })

        // Near upper bound and at upper bound disable out-of-range increments
        val nearMaxSteps = loadStepActions(goblet.settings, "80 lb")
        assertEquals(listOf("70 lb", "75 lb", "85 lb", null), nearMaxSteps.map { it.targetSetting })
        val maxSteps = loadStepActions(goblet.settings, "85 lb")
        assertEquals(listOf("75 lb", "80 lb", null, null), maxSteps.map { it.targetSetting })

        // Bodyweight leading entry uses explicit target labels instead of misleading +/-5 labels
        val bodyweightLoadSettings = listOf("Bodyweight") + rdl.settings
        val bwSteps = loadStepActions(bodyweightLoadSettings, "Bodyweight")
        assertEquals(listOf(null, null, "10 lb/hand", "15 lb/hand"), bwSteps.map { it.targetSetting })
        assertEquals(listOf("−10", "−5", "10 lb", "15 lb"), bwSteps.map { it.label })

        val fromTenSteps = loadStepActions(bodyweightLoadSettings, "10 lb/hand")
        assertEquals(listOf("−10", "BW", "+5", "+10"), fromTenSteps.map { it.label })
        assertEquals(listOf(null, "Bodyweight", "15 lb/hand", "20 lb/hand"), fromTenSteps.map { it.targetSetting })

        val fromFifteenSteps = loadStepActions(bodyweightLoadSettings, "15 lb/hand")
        assertEquals(listOf("BW", "−5", "+5", "+10"), fromFifteenSteps.map { it.label })
        assertEquals(listOf("Bodyweight", "10 lb/hand", "20 lb/hand", "25 lb/hand"), fromFifteenSteps.map { it.targetSetting })
    }

    @Test
    fun `Strength B logs supported static split squats and slow supported calf raises separately from retired slots`() {
        val b2 = StrengthCatalog.strengthB.exercises.single { it.slotLabel == "B2" }
        assertEquals("strength_supported_split_squat", b2.id)
        assertEquals(UnitType.REPS_PER_SIDE, b2.unit)
        assertEquals(6, b2.targetTop)
        assertEquals("Bodyweight", b2.defaultSetting)
        assertTrue(b2.recordingAmounts().containsAll(listOf(0, 3, 4, 6)))
        assertEquals(R.drawable.movement_supported_split_squat, b2.artwork.drawable(false))
        assertEquals(R.drawable.movement_supported_split_squat_ssj, b2.artwork.drawable(true))

        val c1 = StrengthCatalog.strengthB.exercises.single { it.slotLabel == "C1" }
        assertEquals("strength_supported_calf_raises", c1.id)
        assertEquals(UnitType.REPS, c1.unit)
        assertEquals(15, c1.targetTop)
        assertEquals(listOf("Two-leg (flat)", "Two-leg (soft-knee)", "Single-leg (flat)"), c1.settings)
        assertEquals("Two-leg (flat)", c1.defaultSetting)
        assertTrue(c1.recordingAmounts().containsAll(listOf(0, 8, 10, 12, 15)))
        assertEquals(R.drawable.movement_supported_calf_raises, c1.artwork.drawable(false))
        assertEquals(R.drawable.movement_supported_calf_raises_ssj, c1.artwork.drawable(true))

        val c2 = StrengthCatalog.strengthB.exercises.single { it.slotLabel == "C2" }
        assertEquals("strength_ab_wheel_rollouts", c2.id)
        assertEquals("Short range", defaultSettingForExercise(c2, emptyList(), emptyMap()))

        assertEquals(UnitType.REPS_PER_SIDE, StrengthCatalog.unitForId("strength_reverse_lunges"))
        assertEquals(UnitType.REPS_PER_SIDE, StrengthCatalog.unitForId("strength_supported_reverse_lunge"))
        assertEquals(UnitType.SECONDS, StrengthCatalog.unitForId("strength_tuck_l_sit"))
        assertTrue(StrengthCatalog.isKnownExerciseId("strength_reverse_lunges"))
        assertTrue(StrengthCatalog.isKnownExerciseId("strength_supported_reverse_lunge"))
        assertTrue(StrengthCatalog.isKnownExerciseId("strength_tuck_l_sit"))
    }

    @Test
    fun `retired bodyweight strength IDs retain unit metadata for historical exports`() {
        assertEquals(UnitType.REPS, StrengthCatalog.unitForId("strength_tempo_squat"))
        assertEquals(UnitType.REPS_PER_SIDE, StrengthCatalog.unitForId("strength_single_leg_rdl"))
        assertEquals(UnitType.REPS_PER_SIDE, StrengthCatalog.unitForId("strength_reverse_lunges"))
        assertEquals(UnitType.REPS_PER_SIDE, StrengthCatalog.unitForId("strength_supported_reverse_lunge"))
        assertEquals(UnitType.REPS_PER_SIDE, StrengthCatalog.unitForId("strength_bear_plank_taps"))
        assertEquals(UnitType.SECONDS, StrengthCatalog.unitForId("strength_bear_plank_hold"))
        assertEquals(UnitType.SECONDS, StrengthCatalog.unitForId("strength_tuck_l_sit"))
        assertTrue(StrengthCatalog.isKnownExerciseId("strength_single_leg_rdl"))
        assertTrue(StrengthCatalog.isKnownExerciseId("strength_supported_reverse_lunge"))
        assertTrue(StrengthCatalog.isKnownExerciseId("strength_tuck_l_sit"))
        assertEquals(UnitType.SECONDS_PER_SIDE, StrengthCatalog.unitForId("strength_suitcase_carry"))
    }

    @Test
    fun `activeRestTimer returns timer details only between working sets and tracks expiration`() {
        val session = StrengthSession(id = 20, templateId = StrengthCatalog.STRENGTH_A_ID, startedAt = 1_000L, finishedAt = null)
        val steps = buildStrengthSteps(StrengthCatalog.strengthA)

        // No active session or before first logged set -> no rest timer
        assertNull(activeRestTimer(null))
        val initial = activeStrengthSessionState(listOf(session), emptyList())!!
        assertNull(activeRestTimer(initial))

        // After A1 Set 1 -> 45s rest heading into A2 Set 1
        val log0 = StrengthSetLog(
            id = 1,
            sessionId = 20,
            stepIndex = 0,
            exerciseId = steps[0].exercise.id,
            setNumber = 1,
            amount = 10,
            setting = "3s lower",
            completedAt = 10_000L
        )
        val afterFirst = activeStrengthSessionState(listOf(session), listOf(log0))!!
        val timer = activeRestTimer(afterFirst)
        assertNotNull(timer)
        assertEquals(10_000L, timer!!.startedAtMs)
        assertEquals(45, timer.durationSeconds)
        assertEquals(55_000L, timer.endMs)
        assertEquals("A2", timer.nextSlotLabel)
        assertEquals(steps[1].exercise.name, timer.nextExerciseName)
        assertEquals(1, timer.setNumber)
        assertEquals(3, timer.totalSets)
        assertTrue(timer.isRunning(25_000L))
        assertEquals(30_000L, timer.remainingMs(25_000L))
        assertFalse(timer.isRunning(55_000L))
        assertEquals(0L, timer.remainingMs(60_000L))

        // After final set (cooldown) -> no rest timer
        val allLogs = steps.mapIndexed { idx, step ->
            StrengthSetLog(
                id = idx.toLong() + 1,
                sessionId = 20,
                stepIndex = idx,
                exerciseId = step.exercise.id,
                setNumber = step.setNumber,
                amount = 10,
                setting = step.exercise.defaultSetting,
                completedAt = 10_000L + idx * 1_000L
            )
        }
        val ready = activeStrengthSessionState(listOf(session), allLogs)!!
        assertNull(activeRestTimer(ready))
    }

    @Test
    fun `strength exercises and guide items have valid targets, positive amounts, and distinct artwork transformations`() {
        val allExercises = StrengthCatalog.templates.flatMap { it.exercises }
        assertEquals(12, allExercises.size)
        allExercises.forEach { exercise ->
            assertNotNull(StrengthCatalog.exerciseForId(exercise.id))
            assertTrue(exercise.amounts.isNotEmpty() && exercise.amounts.all { it > 0 })
            assertEquals(0, exercise.recordingAmounts().first())
            val art = exercise.artwork
            assertTrue("${exercise.id} must transform in Super Saiyan mode", art.drawable(false) != art.drawable(true))
            assertTrue(art.splitX(1536) in 1 until 1536)
        }
        StrengthCatalog.templates.forEach { template ->
            val warmupMovements = template.warmupItems.dropLast(1)
            assertTrue(warmupMovements.isNotEmpty())
            assertTrue(warmupMovements.all { it.artwork != null && !it.instructions.isNullOrBlank() })
            assertTrue(template.cooldownItems.all { it.artwork != null && !it.instructions.isNullOrBlank() })
            (template.warmupItems + template.cooldownItems).mapNotNull { it.artwork }.forEach { art ->
                assertTrue(art.drawable(false) != art.drawable(true))
                assertTrue(art.splitX(1536) in 1 until 1536)
            }
        }
    }

    @Test
    fun `estimateStrengthSessionDurationMinutes tracks active workout time and ignores stale idle gaps`() {
        val minute = 60_000L
        val steps = buildStrengthSteps(StrengthCatalog.strengthA)

        // Normal continuous 25-minute workout: 1 min to first set, 22 min across 18 sets, 2 min cooldown
        val normalStart = 1_000_000L
        val normalLogs = steps.mapIndexed { idx, step ->
            StrengthSetLog(
                id = idx.toLong() + 1,
                sessionId = 1,
                stepIndex = idx,
                exerciseId = step.exercise.id,
                setNumber = step.setNumber,
                amount = 10,
                setting = step.exercise.defaultSetting,
                completedAt = normalStart + 1 * minute + idx * 78_000L
            )
        }
        val normalFinish = normalLogs.last().completedAt + 2 * minute
        val normalSession = StrengthSession(
            id = 1,
            templateId = StrengthCatalog.STRENGTH_A_ID,
            startedAt = normalStart,
            finishedAt = normalFinish
        )
        assertEquals(25L, estimateStrengthSessionDurationMinutes(normalSession, normalLogs))

        // Session opened ~42 hours before Set 1 (reproducing the ~2531 min bug) -> ignores stale pre-start wait
        val staleStartSession = normalSession.copy(
            id = 2,
            startedAt = normalStart - 2_506 * minute
        )
        val staleStartLogs = normalLogs.map { it.copy(sessionId = 2) }
        assertEquals(25L, estimateStrengthSessionDurationMinutes(staleStartSession, staleStartLogs))

        // Session left on cooldown screen for 3 hours before tapping Finish -> clamps cooldown tail to 2 min
        val forgottenFinishSession = normalSession.copy(
            id = 3,
            finishedAt = normalLogs.last().completedAt + 180 * minute
        )
        val forgottenFinishLogs = normalLogs.map { it.copy(sessionId = 3) }
        assertEquals(25L, estimateStrengthSessionDurationMinutes(forgottenFinishSession, forgottenFinishLogs))

        // Session with a 2-hour mid-workout interruption between sets 6 and 7 -> replaces idle gap with typical set interval
        val pausedLogs = normalLogs.mapIndexed { idx, log ->
            val shift = if (idx >= 6) 120 * minute else 0L
            log.copy(sessionId = 4, completedAt = log.completedAt + shift)
        }
        val pausedSession = StrengthSession(
            id = 4,
            templateId = StrengthCatalog.STRENGTH_A_ID,
            startedAt = normalStart,
            finishedAt = pausedLogs.last().completedAt + 2 * minute
        )
        assertEquals(25L, estimateStrengthSessionDurationMinutes(pausedSession, pausedLogs))

        // Session with no logged sets falls back to elapsed time (minimum 1 min)
        val emptySession = StrengthSession(
            id = 5,
            templateId = StrengthCatalog.STRENGTH_A_ID,
            startedAt = normalStart,
            finishedAt = normalStart + 20_000L
        )
        assertEquals(1L, estimateStrengthSessionDurationMinutes(emptySession, emptyList()))
    }
}
