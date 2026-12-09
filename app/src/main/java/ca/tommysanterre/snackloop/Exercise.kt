package ca.tommysanterre.snackloop

import androidx.annotation.DrawableRes

enum class UnitType { REPS, SECONDS, REPS_PER_SIDE, SECONDS_PER_SIDE }

data class MovementArtwork(
    @param:DrawableRes @get:DrawableRes val baseDrawable: Int,
    @param:DrawableRes @get:DrawableRes val superSaiyanDrawable: Int = baseDrawable,
    val splitNumerator: Int = 1,
    val splitDenominator: Int = 2
) {
    init {
        require(splitNumerator in 1 until splitDenominator) {
            "Split ratio must lie strictly between 0 and 1: $splitNumerator/$splitDenominator"
        }
    }

    @DrawableRes
    fun drawable(superSaiyan: Boolean): Int =
        if (superSaiyan) superSaiyanDrawable else baseDrawable

    fun splitX(imageWidth: Int): Int = imageWidth * splitNumerator / splitDenominator
}

data class Exercise(
    val id: String,
    val name: String,
    val target: String,
    val unit: UnitType,
    val description: String,
    val artwork: MovementArtwork,
    val video: MovementVideo,
    val amounts: List<Int> = (5..30 step 5).toList()
) {
    fun recordingAmounts(): List<Int> = listOf(0) + amounts

    fun recordingActionDescription(amount: Int): String =
        if (amount == 0) "Skip $name and go to next exercise"
        else "Record $amount ${unit.historyLabel(amount)} and go to next exercise"
}

fun UnitType.inputLabel() = when (this) {
    UnitType.REPS -> "Reps completed"
    UnitType.SECONDS -> "Seconds held"
    UnitType.REPS_PER_SIDE -> "Reps per side"
    UnitType.SECONDS_PER_SIDE -> "Seconds per side"
}

fun UnitType.historyLabel(amount: Int) = when (this) {
    UnitType.REPS -> if (amount == 1) "rep" else "reps"
    UnitType.SECONDS -> if (amount == 1) "second" else "seconds"
    UnitType.REPS_PER_SIDE -> if (amount == 1) "rep per side" else "reps per side"
    UnitType.SECONDS_PER_SIDE -> if (amount == 1) "second per side" else "seconds per side"
}

/**
 * Current daily movement snack routine.
 * Increment [VERSION] whenever the routine changes so exported reports reflect the active routine.
 */
object RoutineCatalog {
    const val VERSION = 6

    val exercises: List<Exercise> = listOf(
        Exercise(
            id = "dead_hang",
            name = "Dead hang",
            target = "20–30 seconds",
            unit = UnitType.SECONDS,
            description = "Hang from the bar with straight arms and let your shoulders settle comfortably without shrugging forcefully. Breathe steadily and step down well before your grip fails.",
            artwork = MovementArtwork(R.drawable.movement_dead_hang),
            video = MovementVideo.DEAD_HANG,
            amounts = listOf(5, 10, 15, 20, 25, 30)
        ),
        Exercise(
            id = "deep_squat",
            name = "Deep squat hold",
            target = "20–30 seconds",
            unit = UnitType.SECONDS,
            description = "Sink into a comfortable deep squat with both feet planted and hold the bottom position while breathing steadily. Keep your chest upright and hold a light support if your heels lift.",
            artwork = MovementArtwork(R.drawable.movement_deep_squat),
            video = MovementVideo.DEEP_SQUAT_HOLD,
            amounts = listOf(5, 10, 15, 20, 25, 30)
        ),
        Exercise(
            id = "band_pull_aparts",
            name = "Band pull-aparts",
            target = "10–15 reps",
            unit = UnitType.REPS,
            description = "Stand tall holding a single strand of a light resistance band straight out at chest height with straight arms and shoulders relaxed down. Pull your hands wide until the band touches your chest, squeezing your shoulder blades together, then return slowly with control.",
            artwork = MovementArtwork(R.drawable.movement_band_pull_aparts),
            video = MovementVideo.BAND_PULL_APARTS,
            amounts = (5..15).toList()
        ),
        Exercise(
            id = "three_point_bridge",
            name = "Three-point bridge",
            target = "3–5 reps per side",
            unit = UnitType.REPS_PER_SIDE,
            description = "Sit with knees bent, feet flat and one hand planted behind you. Press through both feet and the supporting hand to lift your hips, gently turn your chest upward and reach your free arm overhead. Lower with control, then repeat on the other side. Use a comfortable, pain-free range.",
            artwork = MovementArtwork(R.drawable.movement_three_point_bridge),
            video = MovementVideo.THREE_POINT_BRIDGE,
            amounts = (3..5).toList()
        ),
        Exercise(
            id = "scapular_pullups",
            name = "Scapular pull-ups",
            target = "3–5 reps",
            unit = UnitType.REPS,
            description = "Grip the bar with palms facing away, about shoulder-width apart, and hang with straight elbows. Draw your shoulders smoothly down away from your ears to lift your body a few centimetres, pause briefly, then lower slowly without swinging. Keep these sets easy and well short of failure.",
            artwork = MovementArtwork(R.drawable.movement_scapular_pullups),
            video = MovementVideo.SCAPULAR_PULL_UPS,
            amounts = (1..8).toList()
        ),
        Exercise(
            id = "lunge_hamstring_rock_back",
            name = "Kneeling lunge → hamstring rock-back",
            target = "5–6 reps per side",
            unit = UnitType.REPS_PER_SIDE,
            description = "Start half-kneeling with your back knee on a foam pad. Gently tuck your pelvis and shift forward into a comfortable hip-flexor stretch for a breath, then rock your hips back while straightening your front leg (toes pulled up, long back) into a hamstring and calf stretch. Repeat slowly on each side.",
            artwork = MovementArtwork(R.drawable.movement_lunge_hamstring_rock_back),
            video = MovementVideo.LUNGE_HAMSTRING_ROCK_BACK,
            amounts = (3..8).toList()
        ),
        Exercise(
            id = "hip_90_90_switches",
            name = "90/90 hip switches",
            target = "6–8 reps",
            unit = UnitType.REPS,
            description = "Sit tall on the floor with both knees bent around 90 degrees—front shin across in front of you and back shin out to the side. Place hands lightly behind you for support (or lift them as control improves) and smoothly rotate both knees over to the opposite side without slouching.",
            artwork = MovementArtwork(R.drawable.movement_hip_90_90_switches),
            video = MovementVideo.HIP_SWITCHES,
            amounts = (4..10).toList()
        ),
        Exercise(
            id = "bear_plank",
            name = "Bear plank hold",
            target = "10–15 seconds",
            unit = UnitType.SECONDS,
            description = "Start on hands (or low parallettes for neutral wrists) and knees, wrists under shoulders and knees under hips. Tuck your toes, press the floor away, and hover your knees just a few centimetres with a level back. Breathe normally and stop well before form breaks.",
            artwork = MovementArtwork(R.drawable.movement_bear_plank),
            video = MovementVideo.BEAR_PLANK_HOLD,
            amounts = (1..15).toList()
        )
    )

    private val byId: Map<String, Exercise> = exercises.associateBy { it.id }

    init {
        check(exercises.isNotEmpty()) { "Routine must not be empty" }
        check(byId.size == exercises.size) { "Duplicate exercise ID in routine" }
        exercises.forEach { exercise ->
            check(exercise.amounts.isNotEmpty() && exercise.amounts.all { it > 0 }) {
                "Recording amounts for ${exercise.id} must be positive"
            }
        }
    }

    fun exerciseAt(index: Int): Exercise =
        exercises.getOrElse(index) { exercises.first() }

    fun exerciseForId(id: String): Exercise? = byId[id]
}
