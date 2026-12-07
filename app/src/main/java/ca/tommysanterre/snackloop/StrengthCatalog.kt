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

data class StrengthGuideItem(
    val title: String,
    val detail: String? = null,
    val instructions: String? = null,
    val artwork: MovementArtwork? = null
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
 * mirroring docs/training-plan.md.
 */
object StrengthCatalog {
    const val STRENGTH_A_ID = "strength_a"
    const val STRENGTH_B_ID = "strength_b"

    /** Timestamp of the 2026-12-02 Strength A coaching review. */
    private val PLAN_2026_12_02_MS: Long = Instant.parse("2026-12-03T02:45:00Z").toEpochMilli()

    val strengthA = StrengthTemplate(
        id = STRENGTH_A_ID,
        name = "Strength A",
        subtitle = "Squat · Push · Row · Hinge · Posture · Core",
        warmupItems = listOf(
            StrengthGuideItem(
                title = "Arm circles",
                detail = "10 forward + 10 backward",
                instructions = "Stand tall with ribs tucked and shoulders relaxed down. Reach both arms out wide and trace smooth, controlled circles—10 forward, then 10 backward—gradually opening your range without shrugging.",
                artwork = MovementArtwork(R.drawable.movement_arm_circles, R.drawable.movement_arm_circles_ssj)
            ),
            StrengthGuideItem(
                title = "Light hip hinges",
                detail = "8–10 smooth reps",
                instructions = "Stand hip-width with soft knees and hands at your hips. Push your hips smoothly backward while keeping shins nearly vertical and a long, flat back, then squeeze your glutes to stand tall.",
                artwork = MovementArtwork(R.drawable.movement_hip_hinges, R.drawable.movement_hip_hinges_ssj)
            ),
            StrengthGuideItem(
                title = "5 easy bodyweight squats",
                instructions = "Lower smoothly to comfortable, pain-free depth with your chest tall and knees tracking over your toes, then stand up easily to wake up your hips and knees.",
                artwork = MovementArtwork(R.drawable.movement_squats, R.drawable.movement_squats_ssj)
            ),
            StrengthGuideItem(
                title = "10 light band pull-aparts",
                detail = "DYNASQUARE Red, single strand",
                instructions = "Hold a single strand at chest height with straight arms and shoulders down. Pull your hands wide smoothly without arching your lower back, then control the return.",
                artwork = MovementArtwork(R.drawable.movement_band_pull_aparts, R.drawable.movement_band_pull_aparts_ssj)
            ),
            StrengthGuideItem(
                title = "3–5 easy scapular pull-ups",
                instructions = "Hang from the bar with straight arms, gently draw your shoulder blades down and back to lift your chest a couple of inches, pause briefly, and lower smoothly.",
                artwork = MovementArtwork(R.drawable.movement_scapular_pullups, R.drawable.movement_scapular_pullups_ssj)
            ),
            StrengthGuideItem(
                title = "1 easy ramp-up set of Pair A",
                detail = "Tempo Bodyweight Squat + Incline Push-ups (preview below)"
            )
        ),
        pairs = listOf(
            SupersetPair(
                label = "Pair A",
                first = StrengthExercise(
                    id = "strength_tempo_squat",
                    slotLabel = "A1",
                    name = "Tempo Bodyweight Squat",
                    target = "3 × 8–12",
                    targetTop = 12,
                    unit = UnitType.REPS,
                    description = "Lower for a controlled 3 seconds to pain-free depth, then stand smoothly.",
                    formCue = "Keep your whole foot planted and track your knees over your toes.",
                    artwork = MovementArtwork(R.drawable.movement_squats, R.drawable.movement_squats_ssj),
                    amounts = (5..15).toList(),
                    settings = listOf("3s lower", "3s lower + pause")
                ),
                second = StrengthExercise(
                    id = "strength_incline_pushups",
                    slotLabel = "A2",
                    name = "Incline Push-ups",
                    target = "3 × 6–12",
                    targetTop = 12,
                    unit = UnitType.REPS,
                    description = "Hands on Corength bar (keep force vertical and braced on foam). Hold a straight plank from head to heels, lower with control to chest-to-hand level without sinking too deep between the bars, and press back up.",
                    formCue = "Move your chest and hips together. Stop with your chest about level with your hands.",
                    artwork = MovementArtwork(R.drawable.movement_incline_pushups, R.drawable.movement_incline_pushups_ssj),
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
                    description = "One hand on each Corength bar with a neutral grip, body between bars. Pull your chest straight up without shrugging; progress from knees bent to straight legs on heels.",
                    formCue = "Keep your torso steady and drive your elbows back.",
                    artwork = MovementArtwork(R.drawable.movement_parallel_bar_rows, R.drawable.movement_parallel_bar_rows_ssj),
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
                    description = "Lie on your back with heels planted and toes up. Drive through your heels to lift hips into a straight line without arching your lower back; walk heels farther out or move to single-leg to progress.",
                    formCue = "Dig your heels in and stop lifting when your hips line up with your shoulders and knees.",
                    artwork = MovementArtwork(R.drawable.movement_heel_dig_bridges, R.drawable.movement_heel_dig_bridges_ssj),
                    amounts = (5..15).toList(),
                    settings = listOf("Heels close", "Heels mid", "Heels far", "Single-leg"),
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
                    description = "DYNASQUARE Red single strand held at chest height with straight arms, shoulders down and ribs tucked. Pull hands wide to your chest and return slowly.",
                    formCue = "Keep your ribs down and let the band return under control.",
                    artwork = MovementArtwork(R.drawable.movement_band_pull_aparts, R.drawable.movement_band_pull_aparts_ssj),
                    amounts = (8..18).toList(),
                    settings = listOf("Red (wide)", "Red (medium)", "Red (narrow)")
                ),
                second = StrengthExercise(
                    id = "strength_ab_wheel_rollouts",
                    slotLabel = "C2",
                    name = "Kneeling Ab Wheel Rollouts",
                    target = "3 × 5–8",
                    targetTop = 8,
                    unit = UnitType.REPS,
                    description = "Knees on foam pad with ribs tucked and glutes braced. Roll forward with full control and zero lower-back sag; swap to Bear Plank Hold if low back feels stressed.",
                    formCue = "Turn around before your lower back starts to arch.",
                    artwork = MovementArtwork(R.drawable.movement_ab_wheel_rollouts, R.drawable.movement_ab_wheel_rollouts_ssj),
                    amounts = (3..12).toList(),
                    settings = listOf("Short range", "Medium range", "Full range"),
                    plannedSetting = PlannedSetting("Full range", PLAN_2026_12_02_MS)
                )
            )
        ),
        cooldownItems = listOf(
            StrengthGuideItem(
                title = "20–30s relaxed Dead hang",
                instructions = "Grip the bar comfortably and let your body hang heavy while breathing slowly to decompress your shoulders, spine, and grip.",
                artwork = MovementArtwork(R.drawable.movement_dead_hang, R.drawable.movement_dead_hang_ssj)
            )
        )
    )

    val strengthB = StrengthTemplate(
        id = STRENGTH_B_ID,
        name = "Strength B",
        subtitle = "Hinge · Stability · Chin-ups · Lunge · Core",
        warmupItems = listOf(
            StrengthGuideItem(
                title = "Light hip hinges",
                detail = "8–10 smooth reps",
                instructions = "Stand hip-width with soft knees and hands at your hips. Push your hips smoothly backward while keeping shins nearly vertical and a long, flat back, then squeeze your glutes to stand tall.",
                artwork = MovementArtwork(R.drawable.movement_hip_hinges, R.drawable.movement_hip_hinges_ssj)
            ),
            StrengthGuideItem(
                title = "10 light band pull-aparts",
                detail = "DYNASQUARE Red, single strand",
                instructions = "Hold a single strand at chest height with straight arms and shoulders down. Pull your hands wide smoothly without arching your lower back, then control the return.",
                artwork = MovementArtwork(R.drawable.movement_band_pull_aparts, R.drawable.movement_band_pull_aparts_ssj)
            ),
            StrengthGuideItem(
                title = "5 easy bodyweight squats",
                instructions = "Lower smoothly to comfortable, pain-free depth with your chest tall and knees tracking over your toes, then stand up easily to wake up your hips and knees.",
                artwork = MovementArtwork(R.drawable.movement_squats, R.drawable.movement_squats_ssj)
            ),
            StrengthGuideItem(
                title = "1 easy ramp-up set of Pair A",
                detail = "Supported Single-Leg RDL + Bear Plank Shoulder Taps (preview below)"
            )
        ),
        pairs = listOf(
            SupersetPair(
                label = "Pair A",
                first = StrengthExercise(
                    id = "strength_single_leg_rdl",
                    slotLabel = "A1",
                    name = "Supported Single-Leg RDL",
                    target = "3 × 6–10 / side",
                    targetTop = 10,
                    unit = UnitType.REPS_PER_SIDE,
                    description = "One hand lightly on a sturdy support, soft standing knee, hips level, long flat back. Hinge hips backward smoothly, then drive through the standing heel to return.",
                    formCue = "Reach your hips back with a soft standing knee and keep both hip bones facing the floor.",
                    artwork = MovementArtwork(
                        R.drawable.movement_single_leg_rdl,
                        R.drawable.movement_single_leg_rdl_ssj,
                        splitNumerator = 11,
                        splitDenominator = 24
                    ),
                    amounts = (4..12).toList(),
                    settings = listOf("Light support", "Fingertip support", "Free balance")
                ),
                second = StrengthExercise(
                    id = "strength_bear_plank_taps",
                    slotLabel = "A2",
                    name = "Bear Plank Shoulder Taps",
                    target = "3 × 6–10 / side",
                    targetTop = 10,
                    unit = UnitType.REPS_PER_SIDE,
                    description = "Set your hands on the floor or Bitor parallettes and hover your knees 2–3 cm under your hips. Put your hand back down after each tap. Stop if you feel knee pain.",
                    formCue = "Alternate hands and keep your hips still as you tap the opposite shoulder.",
                    artwork = MovementArtwork(
                        R.drawable.movement_bear_plank_shoulder_taps,
                        R.drawable.movement_bear_plank_shoulder_taps_ssj
                    ),
                    amounts = (4..12).toList(),
                    settings = listOf("Floor", "Bitor parallettes")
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
                    description = "Loop GoZone Orange over the pull-up bar and stack Red if needed. Keep band placement consistent across sets. Pull your chin over the bar and lower for 2–3 seconds.",
                    formCue = "Face your palms toward you and pull your elbows down without swinging.",
                    artwork = MovementArtwork(
                        R.drawable.movement_band_assisted_chinups,
                        R.drawable.movement_band_assisted_chinups_ssj
                    ),
                    amounts = (1..10).toList(),
                    settings = listOf("Orange + Red", "Orange", "Red", "Unassisted")
                ),
                second = StrengthExercise(
                    id = "strength_reverse_lunges",
                    slotLabel = "B2",
                    name = "Bodyweight Reverse Lunges",
                    target = "3 × 6–10 / side",
                    targetTop = 10,
                    unit = UnitType.REPS_PER_SIDE,
                    description = "Step backward with an upright torso and use a comfortable depth. Use light hand support if you wobble. Count 6–10 reps on each side as one set.",
                    formCue = "Keep your feet on two hip-width tracks and push through your front foot to stand.",
                    artwork = MovementArtwork(R.drawable.movement_reverse_lunges, R.drawable.movement_reverse_lunges_ssj),
                    amounts = (4..12).toList(),
                    settings = listOf("Bodyweight", "3s lower")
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
                    description = "Tall Corength parallel bars with straight arms, shoulders depressed away from your ears, and knees tucked cleanly. Progress to low Bitor parallettes later.",
                    formCue = "Push the bars down, keep your elbows straight, and breathe while holding the tuck.",
                    artwork = MovementArtwork(R.drawable.movement_tuck_l_sit, R.drawable.movement_tuck_l_sit_ssj),
                    amounts = listOf(5, 8, 10, 12, 15, 18, 20, 25),
                    settings = listOf("Corength tall", "Bitor low")
                ),
                second = StrengthExercise(
                    id = "strength_bear_plank_hold",
                    slotLabel = "C2",
                    name = "Bear Plank Hold",
                    target = "3 × 15–25s",
                    targetTop = 25,
                    unit = UnitType.SECONDS,
                    description = "Use the floor or Bitor parallettes for a neutral wrist position. The low handles slightly elevate your hands. Stop if you feel knee pain.",
                    formCue = "Hover your knees just off the floor, keep your back level, and breathe steadily.",
                    artwork = MovementArtwork(R.drawable.movement_bear_plank, R.drawable.movement_bear_plank_ssj),
                    amounts = listOf(10, 15, 20, 25, 30),
                    settings = listOf("Floor", "Bitor parallettes")
                )
            )
        ),
        cooldownItems = listOf(
            StrengthGuideItem(
                title = "20–30s relaxed Dead hang",
                instructions = "Grip the bar comfortably and let your body hang heavy while breathing slowly to decompress your shoulders, spine, and grip.",
                artwork = MovementArtwork(R.drawable.movement_dead_hang, R.drawable.movement_dead_hang_ssj)
            ),
            StrengthGuideItem(
                title = "Brief hip-flexor stretch",
                detail = "20–30s per side",
                instructions = "Kneel with your back knee on a foam pad, gently tuck your tailbone, and shift forward slightly until you feel an easy stretch across the front of your back hip.",
                artwork = MovementArtwork(R.drawable.movement_hip_flexor, R.drawable.movement_hip_flexor_ssj)
            )
        )
    )

    val templates: List<StrengthTemplate> = listOf(strengthA, strengthB)

    private val templateById: Map<String, StrengthTemplate> = templates.associateBy { it.id }
    private val exerciseById: Map<String, StrengthExercise> =
        templates.flatMap { it.exercises }.associateBy { it.id }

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
}
