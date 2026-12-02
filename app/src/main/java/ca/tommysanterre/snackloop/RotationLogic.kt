package ca.tommysanterre.snackloop

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** The local workout day runs from 4 AM until 4 AM the following calendar day. */
fun workoutDate(time: ZonedDateTime): LocalDate =
    time.toLocalDate().minusDays(if (time.hour < 4) 1 else 0)

fun nextWorkoutDayStart(time: ZonedDateTime): ZonedDateTime =
    workoutDate(time).plusDays(1).atTime(4, 0).atZone(time.zone)

data class RotationState(
    val currentIndex: Int,
    val completedOnDate: Int = 0
)

/** Reconstructs the next snack in the queue and daily completed count from persisted history. */
fun rotationState(
    completions: List<Completion>,
    date: LocalDate,
    zoneId: ZoneId,
    exercises: List<Exercise> = RoutineCatalog.exercises
): RotationState {
    if (exercises.isEmpty()) return RotationState(0, 0)
    var currentIndex = 0
    var completedOnDate = 0

    completions
        .sortedWith(compareBy<Completion> { it.completedAt }.thenBy { it.id })
        .forEach { completion ->
            val completedIndex = exercises.indexOfFirst { it.id == completion.exerciseId }
            if (completedIndex < 0) return@forEach
            val completionDate = workoutDate(
                Instant.ofEpochMilli(completion.completedAt).atZone(zoneId)
            )
            if (completion.amount > 0 && completionDate == date) {
                completedOnDate++
            }
            currentIndex = (completedIndex + 1) % exercises.size
        }

    return RotationState(currentIndex, completedOnDate)
}
