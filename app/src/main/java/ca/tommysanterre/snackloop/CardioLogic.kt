package ca.tommysanterre.snackloop

import androidx.health.connect.client.records.ExerciseSessionRecord
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

object CardioCatalog {
    const val MIN_IMPORT_DURATION_MINUTES = 5

    val activityTypes = listOf(
        "Treadmill",
        "Walking",
        "Running",
        "Cycling",
        "Rowing"
    )

    val durationPresets = listOf(15, 20, 25, 30, 35, 45)

    val inclinePresets = listOf(
        "0%",
        "2%",
        "3%",
        "4%",
        "5%",
        "6%",
        "8%",
        "10%",
        "Intervals"
    )

    val speedPresetsMph = listOf(
        "2.5 mph",
        "2.8 mph",
        "3.0 mph",
        "3.2 mph",
        "3.5 mph",
        "4.0 mph"
    )

    val speedPresetsKmh = listOf(
        "4.0 km/h",
        "4.5 km/h",
        "5.0 km/h",
        "5.5 km/h",
        "6.0 km/h",
        "6.5 km/h"
    )

    val effortPresets = listOf(
        "Easy",
        "Zone 2",
        "Hard"
    )
}

data class HeartRateSummary(
    val avgBpm: Int,
    val maxBpm: Int
)

/**
 * Maps a Health Connect [ExerciseSessionRecord] type + optional title to a human-readable
 * cardio label, or returns null when the session is not a cardio workout (e.g. strength, yoga).
 */
fun cardioLabelForHealthConnect(exerciseType: Int, title: String?): String? {
    val cleanTitle = title?.trim().orEmpty()
    val lowered = cleanTitle.lowercase(Locale.ROOT)
    return when (exerciseType) {
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Treadmill"
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING ->
            if (lowered.contains("treadmill")) "Treadmill" else "Walking"
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING ->
            if (lowered.contains("treadmill")) "Treadmill" else "Running"
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Hiking"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Cycling"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Stationary Bike"
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> "Rowing"
        ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> "Elliptical"
        ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING,
        ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE -> "Stair Climber"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Swimming"
        ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT -> when {
            lowered.contains("treadmill") -> "Treadmill"
            lowered.contains("walk") || lowered.contains("ruck") -> "Walking"
            lowered.contains("row") -> "Rowing"
            lowered.contains("run") || lowered.contains("jog") -> "Running"
            lowered.contains("bike") || lowered.contains("cycl") -> "Cycling"
            lowered.contains("cardio") -> "Cardio"
            else -> null
        }
        else -> null
    }
}

/** Rounds an elapsed duration in milliseconds to whole minutes (minimum 1 if positive). */
fun roundedDurationMinutes(startedAtMs: Long, endedAtMs: Long): Int {
    val elapsedMs = max(0L, endedAtMs - startedAtMs)
    if (elapsedMs == 0L) return 0
    return max(1, ((elapsedMs + 30_000L) / 60_000L).toInt())
}

/** Returns true if a Health Connect session is long enough to count as structured cardio. */
fun shouldImportCardioSession(startedAtMs: Long, endedAtMs: Long): Boolean {
    val elapsedMs = endedAtMs - startedAtMs
    return elapsedMs >= CardioCatalog.MIN_IMPORT_DURATION_MINUTES * 60_000L
}

/** Computes rounded average and maximum BPM from raw heart-rate samples. */
fun summarizeHeartRateSamples(bpmSamples: List<Long>): HeartRateSummary? {
    val valid = bpmSamples.filter { it in 30L..250L }
    if (valid.isEmpty()) return null
    return HeartRateSummary(
        avgBpm = valid.average().roundToInt(),
        maxBpm = valid.max().toInt()
    )
}

/** Formats meters into a concise metric distance string (e.g. "2.41 km" or "850 m"). */
fun formatDistanceMeters(meters: Int?): String? {
    if (meters == null || meters <= 0) return null
    return if (meters >= 1000) {
        String.format(Locale.ROOT, "%.2f km", meters / 1000.0)
    } else {
        "$meters m"
    }
}

/** Formats BPM summary cleanly (e.g. "132 avg bpm (max 144)"). */
fun formatBpmSummary(avgBpm: Int?, maxBpm: Int?): String? = when {
    avgBpm != null && maxBpm != null && maxBpm > avgBpm -> "$avgBpm avg bpm (max $maxBpm)"
    avgBpm != null -> "$avgBpm avg bpm"
    maxBpm != null -> "max $maxBpm bpm"
    else -> null
}

/** Formats optional treadmill and effort details into a single bullet-separated string. */
fun formatTreadmillDetails(session: CardioSession): String? {
    val parts = buildList {
        if (session.inclinePercent.isNotBlank()) add("${session.inclinePercent} incline")
        if (session.speedSetting.isNotBlank()) add(session.speedSetting)
        if (session.effort.isNotBlank()) add(session.effort)
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}
