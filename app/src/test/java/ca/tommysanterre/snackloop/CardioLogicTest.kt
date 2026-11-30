package ca.tommysanterre.snackloop

import androidx.health.connect.client.records.ExerciseSessionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardioLogicTest {
    @Test
    fun `maps Health Connect cardio types and filters non-cardio workouts`() {
        assertEquals("Treadmill", cardioLabelForHealthConnect(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL, null))
        assertEquals("Walking", cardioLabelForHealthConnect(ExerciseSessionRecord.EXERCISE_TYPE_WALKING, null))
        assertEquals("Treadmill", cardioLabelForHealthConnect(ExerciseSessionRecord.EXERCISE_TYPE_WALKING, "Treadmill walk"))
        assertEquals("Rowing", cardioLabelForHealthConnect(ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE, null))
        assertEquals("Cycling", cardioLabelForHealthConnect(ExerciseSessionRecord.EXERCISE_TYPE_BIKING, null))
        assertEquals("Treadmill", cardioLabelForHealthConnect(ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT, "ProForm Treadmill"))
        assertNull(cardioLabelForHealthConnect(ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, "Strength A"))
        assertNull(cardioLabelForHealthConnect(ExerciseSessionRecord.EXERCISE_TYPE_YOGA, null))
        assertNull(cardioLabelForHealthConnect(ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT, "Mobility"))
    }

    @Test
    fun `minimum import duration filters brief accidental walks`() {
        val start = 1_700_000_000_000L
        assertFalse(shouldImportCardioSession(start, start + 4 * 60_000L + 59_000L))
        assertTrue(shouldImportCardioSession(start, start + 5 * 60_000L))
        assertEquals(30, roundedDurationMinutes(start, start + 30 * 60_000L - 10_000L))
        assertEquals(1, roundedDurationMinutes(start, start + 15_000L))
    }

    @Test
    fun `summarizes raw heart rate samples and ignores out-of-range values`() {
        val summary = summarizeHeartRateSamples(listOf(0L, 125L, 130L, 141L, 300L))
        assertEquals(HeartRateSummary(avgBpm = 132, maxBpm = 141), summary)
        assertNull(summarizeHeartRateSamples(listOf(0L, 15L)))
    }

    @Test
    fun `formats distance bpm and optional treadmill details cleanly`() {
        assertNull(formatDistanceMeters(null))
        assertNull(formatDistanceMeters(0))
        assertEquals("850 m", formatDistanceMeters(850))
        assertEquals("2.45 km", formatDistanceMeters(2450))

        assertEquals("132 avg bpm (max 144)", formatBpmSummary(132, 144))
        assertEquals("132 avg bpm", formatBpmSummary(132, 132))
        assertEquals("132 avg bpm", formatBpmSummary(132, null))
        assertNull(formatBpmSummary(null, null))

        val session = CardioSession(
            activityType = "Treadmill",
            startedAt = 1000L,
            endedAt = 2000L,
            durationMinutes = 30,
            inclinePercent = "5%",
            speedSetting = "3.0 mph",
            effort = "Zone 2"
        )
        assertEquals("5% incline · 3.0 mph · Zone 2", formatTreadmillDetails(session))
    }
}
