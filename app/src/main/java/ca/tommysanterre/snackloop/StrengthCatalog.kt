package ca.tommysanterre.snackloop

import java.time.Instant

/**
 * An explicit coached setting override for the athlete's next session on an exercise.
 * Applies whenever no finished session exists at or after [effectiveAtMs], and yields
 * once a newer session completes or a set is logged in the current session.
 */
data class PlannedSetting(
    val setting: String,
    val effectiveAtMs: Long
)

// These legacy values are stored in workout history and used for progression.
internal fun String.strengthSettingLabel(): String = when (this) {
    "Knee (Bitor)" -> "Knee (low parallettes)"
    "Full (Bitor)" -> "Full (low parallettes)"
    "Corength tall" -> "Tall parallel bars"
    "Bitor low" -> "Low parallettes"
    else -> this
}

data class StrengthGuideItem(
    val title: String,
    val detail: String? = null,
    val instructions: String? = null,
    val artwork: MovementArtwork? = null,
    val video: MovementVideo? = null
)

data class StrengthExercise(
    val id: String,
    val slotLabel: String,
    val name: String,
    val target: String,
    val targetTop: Int,
    val unit: UnitType,
    val description: String,
    val formCue: String,
    val artwork: MovementArtwork,
    val video: MovementVideo,
    val amounts: List<Int>,
    val settings: List<String>,
    val plannedSetting: PlannedSetting? = null
) {
    val defaultSetting: String get() = settings.first()

    fun recordingAmounts(): List<Int> = listOf(0) + amounts

    fun recordingActionDescription(amount: Int): String =
        if (amount == 0) "Skip $name set and move to next set"
        else "Record $amount ${unit.historyLabel(amount)} for $name and move to next set"

    fun nextSetting(currentSetting: String): String? {
        val index = settings.indexOf(currentSetting)
        return if (index in 0 until settings.lastIndex) settings[index + 1] else null
    }

    fun activePlannedSetting(lastPerf: ExerciseLastPerformance?): String? {
        val planned = plannedSetting ?: return null
        if (planned.setting !in settings) return null
        return if (lastPerf == null || lastPerf.finishedAtMs < planned.effectiveAtMs) {
            planned.setting
        } else {
            null
        }
    }
}

data class SupersetPair(
    val label: String,
    val first: StrengthExercise,
    val second: StrengthExercise,
    val rounds: Int = 3,
    val restAfterFirstSeconds: Int = 45,
    val restAfterSecondSeconds: Int = 60
)

data class StrengthTemplate(
    val id: String,
    val name: String,
    val subtitle: String,
    val warmupItems: List<StrengthGuideItem>,
    val pairs: List<SupersetPair>,
    val cooldownItems: List<StrengthGuideItem>
) {
    val exercises: List<StrengthExercise> = pairs.flatMap { listOf(it.first, it.second) }

    val totalWorkingSets: Int = pairs.sumOf { it.rounds * 2 }
}

/**
 * Active 2x30-minute full-body strength program (owned gear only),
 * mirroring docs/athletes/tommy/training-plan.md.
 */
object StrengthCatalog {
    const val STRENGTH_A_ID = "strength_a"
    const val STRENGTH_B_ID = "strength_b"

    /** Timestamp of the 2026-12-02 Strength A coaching review. */
    private val PLAN_2026_12_02_MS: Long = Instant.parse("2026-12-03T02:45:00Z").toEpochMilli()

    /** Timestamp of the 2026-12-08 adjustable dumbbell program activation. */
    private val PLAN_2026_12_08_MS: Long = Instant.parse("2026-12-08T12:00:00Z").toEpochMilli()

    /** Timestamp of the 2026-12-22 Strength B coaching adjustment. */
    private val PLAN_2026_12_22_MS: Long = Instant.parse("2026-12-22T15:07:00Z").toEpochMilli()

    /** Balanced 10–85 lb dumbbell load ladder in 5 lb increments. */
    private fun dumbbellLoadSettings(unitSuffix: String): List<String> =
        (10..85 step 5).map { pounds -> "$pounds $unitSuffix" }

    val strengthA = StrengthTemplate(
        id = STRENGTH_A_ID,
        name = "Strength A",
        subtitle = "Squat · Push · Row · Hinge · Posture · Carry",
        warmupItems = listOf(
            StrengthGuideItem(
                title = "Arm circles",
                detail = "10 forward + 10 backward",
                instructions = "Stand tall with ribs tucked and shoulders relaxed down. Reach both arms out wide and trace smooth, controlled circles—10 forward, then 10 backward—gradually opening your range without shrugging.",
                artwork = MovementArtwork(R.drawable.movement_arm_circles, R.drawable.movement_arm_circles_ssj),
                video = MovementVideo.ARM_CIRCLES
            ),
            StrengthGuideItem(
                title = "Light hip hinges",
                detail = "8–10 smooth reps",
                instructions = "Stand hip-width with soft knees and hands at your hips. Push your hips smoothly backward while keeping shins nearly vertical and a long, flat back, then squeeze your glutes to stand tall.",
                artwork = MovementArtwork(R.drawable.movement_hip_hinges, R.drawable.movement_hip_hinges_ssj),
                video = MovementVideo.HIP_HINGE
            ),
            StrengthGuideItem(
                title = "5 easy bodyweight squats",
                instructions = "Lower smoothly to comfortable, pain-free depth with your chest tall and knees tracking over your toes, then stand up easily to wake up your hips and knees.",
                artwork = MovementArtwork(R.drawable.movement_squats, R.drawable.movement_squats_ssj),
                video = MovementVideo.BODYWEIGHT_SQUAT
            ),
            StrengthGuideItem(
                title = "10 light band pull-aparts",
                detail = "Red band, single strand",
                instructions = "Hold a single strand at chest height with straight arms and shoulders down. Pull your hands wide smoothly without arching your lower back, then control the return.",
                artwork = MovementArtwork(R.drawable.movement_band_pull_aparts, R.drawable.movement_band_pull_aparts_ssj),
                video = MovementVideo.BAND_PULL_APARTS
            ),
            StrengthGuideItem(
                title = "3–5 easy scapular pull-ups",
                instructions = "Hang from the bar with straight arms, gently draw your shoulder blades down and back to lift your chest a couple of inches, pause briefly, and lower smoothly.",
                artwork = MovementArtwork(R.drawable.movement_scapular_pullups, R.drawable.movement_scapular_pullups_ssj),
                video = MovementVideo.SCAPULAR_PULL_UPS
            ),
            StrengthGuideItem(
                title = "1 easy ramp-up set of Pair A",
                detail = "Light Goblet Squat + easy Incline Push-ups (preview below)"
            )
        ),
        pairs = listOf(
            SupersetPair(
                label = "Pair A",
                first = StrengthExercise(
                    id = "strength_goblet_squat",
                    slotLabel = "A1",
                    name = "Goblet Squat",
                    target = "3 × 8–12",
                    targetTop = 12,
                    unit = UnitType.REPS,
                    description = "Hold one dumbbell vertically against your upper chest with elbows tucked down. Lower for a controlled 2–3 seconds to comfortable, pain-free depth with a tall torso, then drive smoothly through your whole foot. Stop with 1–2 clean reps in reserve.",
                    formCue = "Hold the dumbbell tight to your chest, keep your whole foot planted, and track your knees over your toes.",
                    artwork = MovementArtwork(R.drawable.movement_goblet_squat, R.drawable.movement_goblet_squat_ssj),
                    video = MovementVideo.GOBLET_SQUAT,
                    amounts = (5..15).toList(),
                    settings = dumbbellLoadSettings("lb"),
                    plannedSetting = PlannedSetting("20 lb", PLAN_2026_12_08_MS)
                ),
                second = StrengthExercise(
                    id = "strength_incline_pushups",
                    slotLabel = "A2",
                    name = "Incline Push-ups",
                    target = "3 × 6–12",
                    targetTop = 12,
                    unit = UnitType.REPS,
                    description = "Hands on the parallel bar (keep force vertical and braced on foam). Hold a straight plank from head to heels, lower with control to chest-to-hand level without sinking too deep between the bars, and press back up.",
                    formCue = "Move your chest and hips together. Stop with your chest about level with your hands.",
                    artwork = MovementArtwork(R.drawable.movement_incline_pushups, R.drawable.movement_incline_pushups_ssj),
                    video = MovementVideo.INCLINE_PUSH_UPS,
                    amounts = (4..15).toList(),
                    settings = listOf("93 cm", "86 cm", "79 cm", "72 cm", "Knee (Bitor)", "Full (Bitor)"),
                    plannedSetting = PlannedSetting("93 cm", PLAN_2026_12_02_MS)
                )
            ),
            SupersetPair(
                label = "Pair B",
                first = StrengthExercise(
                    id = "strength_parallel_bar_rows",
                    slotLabel = "B1",
                    name = "Parallel Bar Inverted Rows",
                    target = "3 × 8–12",
                    targetTop = 12,
                    unit = UnitType.REPS,
                    description = "One hand on each parallel bar with a neutral grip, body between bars. Pull your chest straight up without shrugging; progress from knees bent to straight legs on heels.",
                    formCue = "Keep your torso steady and drive your elbows back.",
                    artwork = MovementArtwork(R.drawable.movement_parallel_bar_rows, R.drawable.movement_parallel_bar_rows_ssj),
                    video = MovementVideo.PARALLEL_BAR_ROWS,
                    amounts = (5..15).toList(),
                    settings = listOf("93 cm bent", "86 cm bent", "93 cm straight", "86 cm straight")
                ),
                second = StrengthExercise(
                    id = "strength_heel_dig_bridges",
                    slotLabel = "B2",
                    name = "Heel-Dig Bridges",
                    target = "3 × 8–12",
                    targetTop = 12,
                    unit = UnitType.REPS,
                    description = "Lie on your back with heels planted and toes up. Drive through your heels to lift hips into a straight line without arching your lower back; walk heels farther out, move to single-leg, or rest a padded dumbbell across your hips to progress.",
                    formCue = "Dig your heels in and stop lifting when your hips line up with your shoulders and knees.",
                    artwork = MovementArtwork(R.drawable.movement_heel_dig_bridges, R.drawable.movement_heel_dig_bridges_ssj),
                    video = MovementVideo.HEEL_DIG_BRIDGES,
                    amounts = (5..15).toList(),
                    settings = listOf("Heels close", "Heels mid", "Heels far", "Single-leg", "DB bridge"),
                    plannedSetting = PlannedSetting("Heels mid", PLAN_2026_12_02_MS)
                )
            ),
            SupersetPair(
                label = "Pair C",
                first = StrengthExercise(
                    id = "strength_band_pull_aparts",
                    slotLabel = "C1",
                    name = "Band Pull-Aparts",
                    target = "3 × 12–15",
                    targetTop = 15,
                    unit = UnitType.REPS,
                    description = "Hold a single strand of the red band at chest height with straight arms, shoulders down and ribs tucked. Pull hands wide to your chest and return slowly.",
                    formCue = "Keep your ribs down and let the band return under control.",
                    artwork = MovementArtwork(R.drawable.movement_band_pull_aparts, R.drawable.movement_band_pull_aparts_ssj),
                    video = MovementVideo.BAND_PULL_APARTS,
                    amounts = (8..18).toList(),
                    settings = listOf("Red (wide)", "Red (medium)", "Red (narrow)")
                ),
                second = StrengthExercise(
                    id = "strength_suitcase_carry",
                    slotLabel = "C2",
                    name = "DB Suitcase Carry",
                    target = "3 × 20–30s / side",
                    targetTop = 30,
                    unit = UnitType.SECONDS_PER_SIDE,
                    description = "Hold one dumbbell at your side like a heavy suitcase. Stack your ribs over your pelvis, brace your core, and walk smoothly (or march slowly in place) without leaning sideways. Switch hands and match the time on the other side to complete one set.",
                    formCue = "Stand tall with level shoulders and walk smoothly without leaning away from the weight.",
                    artwork = MovementArtwork(R.drawable.movement_suitcase_carry, R.drawable.movement_suitcase_carry_ssj),
                    video = MovementVideo.SUITCASE_CARRY,
                    amounts = listOf(15, 20, 25, 30, 35, 40, 45),
                    settings = dumbbellLoadSettings("lb"),
                    plannedSetting = PlannedSetting("25 lb", PLAN_2026_12_08_MS)
                )
            )
        ),
        cooldownItems = listOf(
            StrengthGuideItem(
                title = "5–8s relaxed Dead hang",
                instructions = "Grip the bar comfortably and let your body hang heavy while breathing slowly to decompress your shoulders and spine. Step down with grip left.",
                artwork = MovementArtwork(R.drawable.movement_dead_hang, R.drawable.movement_dead_hang_ssj),
                video = MovementVideo.DEAD_HANG
            )
        )
    )

    val strengthB = StrengthTemplate(
        id = STRENGTH_B_ID,
        name = "Strength B",
        subtitle = "Hinge · Press · Chin-ups · Lunge · Core",
        warmupItems = listOf(
            StrengthGuideItem(
                title = "Light hip hinges",
                detail = "8–10 smooth reps",
                instructions = "Stand a few inches in front of a wall, facing away from it. Soften your knees, reach your hips back to tap the wall, and let your torso tip forward. Keep your shins nearly vertical, then stand tall.",
                artwork = MovementArtwork(R.drawable.movement_hip_hinges, R.drawable.movement_hip_hinges_ssj),
                video = MovementVideo.HIP_HINGE
            ),
            StrengthGuideItem(
                title = "5 band shoulder pass-throughs",
                detail = "Red band, wide grip",
                instructions = "Check overhead clearance first. Hold one strand with a wide grip and light tension. With long arms and ribs down, sweep the band overhead and back as far as feels comfortable. Return slowly.",
                artwork = MovementArtwork(
                    R.drawable.movement_band_shoulder_pass_throughs,
                    R.drawable.movement_band_shoulder_pass_throughs_ssj
                ),
                video = MovementVideo.BAND_SHOULDER_PASS_THROUGHS
            ),
            StrengthGuideItem(
                title = "5 easy bodyweight squats",
                instructions = "Lower smoothly to comfortable, pain-free depth with your chest tall and knees tracking over your toes, then stand up easily to wake up your hips and knees.",
                artwork = MovementArtwork(R.drawable.movement_squats, R.drawable.movement_squats_ssj),
                video = MovementVideo.BODYWEIGHT_SQUAT
            ),
            StrengthGuideItem(
                title = "1 easy ramp-up set of Pair A",
                detail = "Light Dumbbell RDL + light Tall-Kneeling DB Overhead Press (preview below)"
            )
        ),
        pairs = listOf(
            SupersetPair(
                label = "Pair A",
                first = StrengthExercise(
                    id = "strength_dumbbell_rdl",
                    slotLabel = "A1",
                    name = "Dumbbell RDL",
                    target = "3 × 8–12",
                    targetTop = 12,
                    unit = UnitType.REPS,
                    description = "Soften your knees once. Reach your hips back as if tapping a wall behind you and let your torso tip forward. Keep your shins nearly vertical and the dumbbells close to your legs. Turn around at hamstring tension with your back steady, then stand tall.",
                    formCue = "Soften your knees once. Reach hips back, keep shins nearly vertical, and stop at hamstring tension.",
                    artwork = MovementArtwork(R.drawable.movement_dumbbell_rdl, R.drawable.movement_dumbbell_rdl_ssj),
                    video = MovementVideo.DUMBBELL_RDL,
                    amounts = (5..15).toList(),
                    settings = dumbbellLoadSettings("lb/hand"),
                    plannedSetting = PlannedSetting("20 lb/hand", PLAN_2026_12_08_MS)
                ),
                second = StrengthExercise(
                    id = "strength_db_overhead_press",
                    slotLabel = "A2",
                    name = "Tall-Kneeling DB Overhead Press",
                    target = "3 × 8–12",
                    targetTop = 12,
                    unit = UnitType.REPS,
                    description = "Kneel on both knees on a foam pad with hips over knees and ribs over hips. Check ceiling clearance with an unloaded reach. Hold the dumbbells at shoulder height, palms facing each other. Lightly squeeze your glutes, press overhead, and lower slowly. Start at 10 lb per hand and add 5 lb per hand once 3 × 12 feels clean.",
                    formCue = "Both knees down, hips over knees. Check ceiling clearance. Press with palms facing each other and ribs down.",
                    artwork = MovementArtwork(R.drawable.movement_db_overhead_press, R.drawable.movement_db_overhead_press_ssj),
                    video = MovementVideo.TALL_KNEELING_DUMBBELL_PRESS,
                    amounts = (5..15).toList(),
                    settings = dumbbellLoadSettings("lb/hand"),
                    plannedSetting = PlannedSetting("10 lb/hand", PLAN_2026_12_22_MS)
                )
            ),
            SupersetPair(
                label = "Pair B",
                first = StrengthExercise(
                    id = "strength_band_chinups",
                    slotLabel = "B1",
                    name = "Band-Assisted Chin-ups",
                    target = "3 × 4–8",
                    targetTop = 8,
                    unit = UnitType.REPS,
                    description = "Loop the orange band over the pull-up bar and add the red band if needed. Use consistent foot placement and palms-facing-you grip across sets. Pull your chin over the bar and lower for 2–3 seconds.",
                    formCue = "Face your palms toward you, keep foot placement consistent, and pull your elbows down without swinging.",
                    artwork = MovementArtwork(
                        R.drawable.movement_band_assisted_chinups,
                        R.drawable.movement_band_assisted_chinups_ssj
                    ),
                    video = MovementVideo.BAND_ASSISTED_CHIN_UPS,
                    amounts = (1..10).toList(),
                    settings = listOf("Orange + Red", "Orange", "Red", "Unassisted")
                ),
                second = StrengthExercise(
                    id = "strength_reverse_lunges",
                    slotLabel = "B2",
                    name = "DB Reverse Lunges",
                    target = "3 × 6–10 / side",
                    targetTop = 10,
                    unit = UnitType.REPS_PER_SIDE,
                    description = "Step backward on two hip-width tracks with an upright torso and tap the foam knee pad lightly. Hold Bodyweight (with light hand support if needed) until balance feels solid, then add dumbbells in a suitcase hold. Count 6–10 reps on each side as one set.",
                    formCue = "Step back on two hip-width tracks, push through your front foot, and stop with 1–2 clean reps left.",
                    artwork = MovementArtwork(R.drawable.movement_db_reverse_lunges, R.drawable.movement_db_reverse_lunges_ssj),
                    video = MovementVideo.DUMBBELL_REVERSE_LUNGES,
                    amounts = (4..12).toList(),
                    settings = listOf("Bodyweight") + dumbbellLoadSettings("lb/hand"),
                    plannedSetting = PlannedSetting("Bodyweight", PLAN_2026_12_08_MS)
                )
            ),
            SupersetPair(
                label = "Pair C",
                first = StrengthExercise(
                    id = "strength_tuck_l_sit",
                    slotLabel = "C1",
                    name = "Tuck L-Sit",
                    target = "3 × 10–20s",
                    targetTop = 20,
                    unit = UnitType.SECONDS,
                    description = "Use the tall parallel bars with straight arms, shoulders down, and knees tucked. Progress to the low parallettes later.",
                    formCue = "Push the bars down, keep your elbows straight, and breathe while holding the tuck.",
                    artwork = MovementArtwork(R.drawable.movement_tuck_l_sit, R.drawable.movement_tuck_l_sit_ssj),
                    video = MovementVideo.TUCK_L_SIT,
                    amounts = listOf(5, 8, 10, 12, 15, 18, 20, 25),
                    settings = listOf("Corength tall", "Bitor low")
                ),
                second = StrengthExercise(
                    id = "strength_ab_wheel_rollouts",
                    slotLabel = "C2",
                    name = "Kneeling Ab Wheel Rollouts",
                    target = "3 × 5–8",
                    targetTop = 8,
                    unit = UnitType.REPS,
                    description = "Kneel on a foam pad with the wheel under your shoulders. Breathe out, bring your ribs down, and lightly squeeze your glutes. Use a nearby wall to limit the roll. Let hips and shoulders travel forward together. Turn around before your ribs flare or your lower back arches, and pull the wheel back slowly. Keep the range pain-free.",
                    formCue = "Start with a short roll. Ribs down, glutes lightly squeezed, hips and shoulders moving together. Turn before your back arches.",
                    artwork = MovementArtwork(R.drawable.movement_ab_wheel_rollouts, R.drawable.movement_ab_wheel_rollouts_ssj),
                    video = MovementVideo.AB_WHEEL_ROLLOUTS,
                    amounts = (3..12).toList(),
                    settings = listOf("Short range", "Medium range", "Full range"),
                    plannedSetting = PlannedSetting("Short range", PLAN_2026_12_22_MS)
                )
            )
        ),
        cooldownItems = listOf(
            StrengthGuideItem(
                title = "5–8s relaxed Dead hang",
                instructions = "Grip the bar comfortably and let your body hang heavy while breathing slowly to decompress your shoulders and spine. Step down with grip left.",
                artwork = MovementArtwork(R.drawable.movement_dead_hang, R.drawable.movement_dead_hang_ssj),
                video = MovementVideo.DEAD_HANG
            ),
            StrengthGuideItem(
                title = "Brief hip-flexor stretch",
                detail = "20–30s per side",
                instructions = "Kneel with your back knee on a foam pad, gently tuck your tailbone, and shift forward slightly until you feel an easy stretch across the front of your back hip.",
                artwork = MovementArtwork(R.drawable.movement_hip_flexor, R.drawable.movement_hip_flexor_ssj),
                video = MovementVideo.HIP_FLEXOR_STRETCH
            )
        )
    )

    val templates: List<StrengthTemplate> = listOf(strengthA, strengthB)

    private val templateById: Map<String, StrengthTemplate> = templates.associateBy { it.id }
    private val exerciseById: Map<String, StrengthExercise> =
        templates.flatMap { it.exercises }.associateBy { it.id }

    /** Preserves accurate unit formatting in history exports for retired bodyweight Strength exercises. */
    private val retiredExerciseUnits: Map<String, UnitType> = mapOf(
        "strength_tempo_squat" to UnitType.REPS,
        "strength_single_leg_rdl" to UnitType.REPS_PER_SIDE,
        "strength_bear_plank_taps" to UnitType.REPS_PER_SIDE,
        "strength_bear_plank_hold" to UnitType.SECONDS
    )

    init {
        check(templateById.size == templates.size) { "Duplicate strength template ID" }
        val allExercises = templates.flatMap { it.exercises }
        check(exerciseById.size == allExercises.size) { "Duplicate strength exercise ID" }
        allExercises.forEach { exercise ->
            check(exercise.amounts.isNotEmpty() && exercise.amounts.all { it > 0 }) {
                "Recording amounts for ${exercise.id} must be positive"
            }
            check(exercise.settings.isNotEmpty()) {
                "Progression settings for ${exercise.id} must not be empty"
            }
            exercise.plannedSetting?.let { planned ->
                check(planned.setting in exercise.settings) {
                    "Planned setting '${planned.setting}' for ${exercise.id} must be in ${exercise.settings}"
                }
            }
        }
    }

    fun templateForId(id: String): StrengthTemplate? = templateById[id]

    fun exerciseForId(id: String): StrengthExercise? = exerciseById[id]

    fun unitForId(id: String): UnitType? = exerciseById[id]?.unit ?: retiredExerciseUnits[id]

    fun isKnownExerciseId(id: String): Boolean = id in exerciseById || id in retiredExerciseUnits
}
