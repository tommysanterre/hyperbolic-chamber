package ca.tommysanterre.snackloop

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class RotationLogicTest {
    private val zone = ZoneId.of("America/Toronto")
    private val today = LocalDate.of(2026, 9, 30)
    private val exercises = RoutineCatalog.exercises

    @Test
    fun `exercise advances in order, wraps after the last movement, and counts snacks completed today`() {
        val empty = state(emptyList())
        assertEquals(0, empty.currentIndex)
        assertEquals(0, empty.completedOnDate)

        val history = mutableListOf<Completion>()
        exercises.forEachIndexed { index, exercise ->
            history += completion(exercise, index)
            val current = state(history)
            assertEquals((index + 1) % exercises.size, current.currentIndex)
            assertEquals(index + 1, current.completedOnDate)
        }
    }

    @Test
    fun `queue position reconstructs from persisted ordered history`() {
        val history = (0 until exercises.size + 2).map { offset ->
            completion(exercises[offset % exercises.size], offset)
        }

        assertEquals(2, state(history).currentIndex)
        assertEquals(exercises.size + 2, state(history).completedOnDate)
    }

    @Test
    fun `activity before 4 AM stays in the previous workout day`() {
        val beforeMidnight = completion(exercises[0], 0, LocalDate.of(2026, 9, 29), 23)
        val afterMidnight = completion(exercises[1], 1, today, 0)

        assertEquals(0, state(listOf(beforeMidnight, afterMidnight)).completedOnDate)
        assertEquals(2, rotationState(listOf(beforeMidnight, afterMidnight), today.minusDays(1), zone).completedOnDate)
        assertEquals(2, state(listOf(beforeMidnight, afterMidnight)).currentIndex)
    }

    @Test
    fun `queue position persists across 4 AM while daily snack count resets`() {
        val beforeBoundary = exercises.take(3).mapIndexed { index, exercise ->
            completion(exercise, index, today, 3)
        }
        val afterBoundary = completion(exercises[3], 0, today, 4)

        val beforeState = state(beforeBoundary)
        assertEquals(3, beforeState.currentIndex)
        assertEquals(0, beforeState.completedOnDate)

        val afterState = state(beforeBoundary + afterBoundary)
        assertEquals(4, afterState.currentIndex)
        assertEquals(1, afterState.completedOnDate)
    }

    @Test
    fun `workout day changes exactly at 4 AM local time`() {
        assertEquals(today.minusDays(1), workoutDate(today.atTime(3, 59, 59).atZone(zone)))
        assertEquals(today, workoutDate(today.atTime(4, 0).atZone(zone)))
        assertEquals(today, workoutDate(today.plusDays(1).atTime(3, 59, 59).atZone(zone)))
        assertEquals(today.atTime(4, 0).atZone(zone), nextWorkoutDayStart(today.atTime(3, 59).atZone(zone)))
        assertEquals(today.plusDays(1).atTime(4, 0).atZone(zone), nextWorkoutDayStart(today.atTime(4, 0).atZone(zone)))
    }

    @Test
    fun `4 AM boundary follows local time through daylight saving changes`() {
        listOf(LocalDate.of(2026, 3, 8), LocalDate.of(2026, 11, 1)).forEach { date ->
            val beforeBoundary = date.atTime(3, 30).atZone(zone)
            assertEquals(date.minusDays(1), workoutDate(beforeBoundary))
            assertEquals(date.atTime(4, 0).atZone(zone), nextWorkoutDayStart(beforeBoundary))
            assertEquals(date, workoutDate(date.atTime(4, 0).atZone(zone)))
        }
    }

    @Test
    fun `undo moves queue back and decrements today count`() {
        val threeSnacks = exercises.take(3).mapIndexed { index, exercise -> completion(exercise, index) }

        val afterUndo = state(threeSnacks.dropLast(1))

        assertEquals(2, afterUndo.currentIndex)
        assertEquals(2, afterUndo.completedOnDate)
    }

    @Test
    fun `zero amounts advance every exercise without counting as completed and undo restores the skipped movement`() {
        val history = mutableListOf<Completion>()
        exercises.forEachIndexed { index, exercise ->
            history += completion(exercise, index).copy(amount = 0)
            assertEquals((index + 1) % exercises.size, state(history).currentIndex)
            assertEquals(index, state(history.dropLast(1)).currentIndex)
            assertEquals(0, state(history).completedOnDate)
        }

        assertEquals(0, state(history.reversed()).completedOnDate)
    }

    @Test
    fun `skips and completed movements reconstruct the same queue after restart`() {
        val history = exercises.mapIndexed { index, exercise ->
            completion(exercise, index).copy(amount = if (index % 2 == 0) 0 else 5)
        }

        assertEquals(0, state(history.reversed()).currentIndex)
        assertEquals(exercises.size / 2, state(history.reversed()).completedOnDate)
        assertEquals(exercises.lastIndex, state(history.dropLast(1)).currentIndex)
    }

    @Test
    fun `unknown exercise IDs are safely ignored`() {
        val unknown = Completion(id = 1, exerciseId = "retired_movement", amount = 5, completedAt = timestamp(today, 12, 0))
        assertEquals(0, state(listOf(unknown)).currentIndex)
        assertEquals(0, state(listOf(unknown)).completedOnDate)
    }

    private fun state(history: List<Completion>) = rotationState(history, today, zone)

    private fun completion(
        exercise: Exercise,
        offsetMinutes: Int,
        date: LocalDate = today,
        hour: Int = 12
    ) = Completion(
        id = offsetMinutes.toLong() + 1,
        exerciseId = exercise.id,
        amount = 5,
        completedAt = timestamp(date, hour, offsetMinutes)
    )

    private fun timestamp(date: LocalDate, hour: Int, offsetMinutes: Int): Long =
        ZonedDateTime.of(date.atTime(hour, 0).plusMinutes(offsetMinutes.toLong()), zone)
            .toInstant()
            .toEpochMilli()
}
