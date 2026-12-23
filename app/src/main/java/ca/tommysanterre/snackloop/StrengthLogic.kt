package ca.tommysanterre.snackloop

import kotlin.math.max

internal const val MAX_PRE_FIRST_SET_MS = 15 * 60_000L
internal const val DEFAULT_FIRST_SET_MS = 60_000L
internal const val MAX_INTER_SET_GAP_MS = 15 * 60_000L
internal const val DEFAULT_SET_INTERVAL_MS = 90_000L
internal const val MAX_COOLDOWN_TAIL_MS = 30 * 60_000L
internal const val DEFAULT_COOLDOWN_MS = 2 * 60_000L

data class StrengthStep(
    val stepIndex: Int,
    val pairLabel: String,
    val exercise: StrengthExercise,
    val setNumber: Int,
    val totalSets: Int,
    val restAfterSeconds: Int
)

data class ExerciseLastPerformance(
    val setting: String,
    val amounts: List<Int>,
    val readyToProgress: Boolean,
    val suggestedNextSetting: String?,
    val finishedAtMs: Long = 0L
)

data class ActiveRestTimer(
    val startedAtMs: Long,
    val durationSeconds: Int,
    val nextSlotLabel: String,
    val nextExerciseName: String,
    val setNumber: Int,
    val totalSets: Int
) {
    val endMs: Long get() = startedAtMs + durationSeconds * 1000L
    fun remainingMs(nowMs: Long): Long = (endMs - nowMs).coerceAtLeast(0L)
    fun isRunning(nowMs: Long): Boolean = remainingMs(nowMs) > 0L
}

data class ActiveStrengthSessionState(
    val session: StrengthSession,
    val template: StrengthTemplate,
    val steps: List<StrengthStep>,
    val logs: List<StrengthSetLog>,
    val nextStepIndex: Int,
    val lastCompletedAt: Long?,
    val lastRestSeconds: Int?
) {
    val isReadyToFinish: Boolean get() = nextStepIndex >= steps.size
    val currentStep: StrengthStep? get() = steps.getOrNull(nextStepIndex)
    val completedSetsCount: Int get() = logs.count { it.amount > 0 }
}

/** Returns the active rest timer metadata between working sets, or null before set 1 or after the final set. */
fun activeRestTimer(state: ActiveStrengthSessionState?): ActiveRestTimer? {
    if (state == null || state.isReadyToFinish) return null
    val step = state.currentStep ?: return null
    val startedAt = state.lastCompletedAt ?: return null
    val duration = state.lastRestSeconds?.takeIf { it > 0 } ?: return null
    return ActiveRestTimer(
        startedAtMs = startedAt,
        durationSeconds = duration,
        nextSlotLabel = step.exercise.slotLabel,
        nextExerciseName = step.exercise.name,
        setNumber = step.setNumber,
        totalSets = step.totalSets
    )
}

/** Expands a strength template's supersets into a linear working-set sequence. */
fun buildStrengthSteps(template: StrengthTemplate): List<StrengthStep> {
    val steps = mutableListOf<StrengthStep>()
    var index = 0
    template.pairs.forEachIndexed { pairIndex, pair ->
        val isLastPair = pairIndex == template.pairs.lastIndex
        for (round in 1..pair.rounds) {
            steps += StrengthStep(
                stepIndex = index++,
                pairLabel = pair.label,
                exercise = pair.first,
                setNumber = round,
                totalSets = pair.rounds,
                restAfterSeconds = pair.restAfterFirstSeconds
            )
            val isFinalSetOfWorkout = isLastPair && round == pair.rounds
            steps += StrengthStep(
                stepIndex = index++,
                pairLabel = pair.label,
                exercise = pair.second,
                setNumber = round,
                totalSets = pair.rounds,
                restAfterSeconds = if (isFinalSetOfWorkout) 0 else pair.restAfterSecondSeconds
            )
        }
    }
    return steps
}

/** Alternates Strength A and Strength B based on the most recently finished session. */
fun recommendedNextTemplate(
    sessions: List<StrengthSession>,
    templates: List<StrengthTemplate> = StrengthCatalog.templates
): StrengthTemplate {
    val lastFinished = sessions
        .filter { it.finishedAt != null }
        .maxWithOrNull(compareBy<StrengthSession> { it.finishedAt }.thenBy { it.id })
        ?: return templates.first()
    val currentIdx = templates.indexOfFirst { it.id == lastFinished.templateId }
    if (currentIdx < 0) return templates.first()
    return templates[(currentIdx + 1) % templates.size]
}

/** Reconstructs an in-progress strength session purely from persisted session and set rows. */
fun activeStrengthSessionState(
    sessions: List<StrengthSession>,
    setLogs: List<StrengthSetLog>
): ActiveStrengthSessionState? {
    val active = sessions
        .filter { it.finishedAt == null }
        .maxWithOrNull(compareBy<StrengthSession> { it.startedAt }.thenBy { it.id })
        ?: return null
    val template = StrengthCatalog.templateForId(active.templateId) ?: return null
    val steps = buildStrengthSteps(template)
    val sessionLogs = setLogs
        .filter { it.sessionId == active.id }
        .sortedWith(compareBy<StrengthSetLog> { it.stepIndex }.thenBy { it.completedAt }.thenBy { it.id })
    val nextIndex = sessionLogs.size.coerceAtMost(steps.size)
    val lastLog = sessionLogs.lastOrNull()
    val lastRest = lastLog?.let { steps.getOrNull(it.stepIndex)?.restAfterSeconds }?.takeIf { it > 0 }
    return ActiveStrengthSessionState(
        session = active,
        template = template,
        steps = steps,
        logs = sessionLogs,
        nextStepIndex = nextIndex,
        lastCompletedAt = lastLog?.completedAt,
        lastRestSeconds = lastRest
    )
}

/**
 * Computes the last completed performance per exercise for double-progression guidance.
 * An exercise is ready to progress when every prescribed set in its most recent
 * finished session reached [StrengthExercise.targetTop] at the same setting.
 */
fun lastPerformanceByExercise(
    sessions: List<StrengthSession>,
    setLogs: List<StrengthSetLog>,
    templates: List<StrengthTemplate> = StrengthCatalog.templates
): Map<String, ExerciseLastPerformance> {
    val finishedSessionsById = sessions
        .filter { it.finishedAt != null }
        .associateBy { it.id }
    val logsByExercise = setLogs
        .filter { it.sessionId in finishedSessionsById }
        .groupBy { it.exerciseId }

    val exercisesAndRounds = templates.flatMap { it.pairs }.flatMap { pair ->
        listOf(pair.first to pair.rounds, pair.second to pair.rounds)
    }
    val result = mutableMapOf<String, ExerciseLastPerformance>()
    exercisesAndRounds.forEach { (exercise, rounds) ->
        val logs = logsByExercise[exercise.id].orEmpty()
        if (logs.isEmpty()) return@forEach
        val latestSession = logs
            .mapNotNull { finishedSessionsById[it.sessionId] }
            .maxWithOrNull(compareBy<StrengthSession> { it.finishedAt }.thenBy { it.id })
            ?: return@forEach
        val latestLogs = logs
            .filter { it.sessionId == latestSession.id }
            .sortedWith(compareBy<StrengthSetLog> { it.setNumber }.thenBy { it.id })
        val completed = latestLogs.filter { it.amount > 0 }
        if (completed.isEmpty()) return@forEach
        val setting = completed.last().setting.ifBlank { exercise.defaultSetting }
        val readyToProgress = latestLogs.size == rounds && latestLogs.withIndex().all { (index, log) ->
            log.setNumber == index + 1 && log.setting == setting && log.amount >= exercise.targetTop
        }
        result[exercise.id] = ExerciseLastPerformance(
            setting = setting,
            amounts = latestLogs.map { it.amount },
            readyToProgress = readyToProgress,
            suggestedNextSetting = if (readyToProgress) exercise.nextSetting(setting) else null,
            finishedAtMs = latestSession.finishedAt ?: latestSession.startedAt
        )
    }
    return result
}

/**
 * Chooses the default progression setting for the current set:
 * earlier set in this session, else active coached planned setting,
 * else last finished session, else catalog default.
 */
fun defaultSettingForExercise(
    exercise: StrengthExercise,
    currentSessionLogs: List<StrengthSetLog>,
    lastPerformance: Map<String, ExerciseLastPerformance>
): String {
    currentSessionLogs
        .lastOrNull { it.exerciseId == exercise.id && it.setting.isNotBlank() }
        ?.let { return it.setting }
    val lastPerf = lastPerformance[exercise.id]
    exercise.activePlannedSetting(lastPerf)?.let { return it }
    lastPerf?.setting?.takeIf { it in exercise.settings }?.let { return it }
    return exercise.defaultSetting
}

data class LoadStepAction(
    val label: String,
    val targetSetting: String?,
    val contentDescription: String
)

private val LOAD_POUNDS_REGEX = Regex("""^(\d+)\s*lb(?:/hand)?$""")

private fun parseLoadPounds(setting: String): Int? =
    LOAD_POUNDS_REGEX.matchEntire(setting.trim())?.groupValues?.get(1)?.toIntOrNull()

/**
 * Builds the four quick-step actions (−10, −5, +5, +10 lb) for balanced 5 lb dumbbell load ladders,
 * handling an optional leading non-numeric entry such as "Bodyweight" without misleading labels.
 */
fun loadStepActions(settings: List<String>, currentSetting: String): List<LoadStepAction> {
    val currentIndex = settings.indexOf(currentSetting).takeIf { it >= 0 } ?: 0
    val resolvedCurrent = settings.getOrElse(currentIndex) { currentSetting }
    val currentLb = parseLoadPounds(resolvedCurrent)
    val indexedByLb = buildMap {
        settings.forEach { setting ->
            parseLoadPounds(setting)?.let { put(it, setting) }
        }
    }
    val nonNumericLeading = settings.firstOrNull()?.takeIf { parseLoadPounds(it) == null }

    if (currentLb == null) {
        val firstNumeric = settings.firstOrNull { parseLoadPounds(it) != null }
        val firstLb = firstNumeric?.let(::parseLoadPounds)
        val plusFiveFromFirst = firstLb?.let { indexedByLb[it + 5] }
        val firstShortLabel = firstLb?.let { "$it lb" } ?: "+5"
        val secondShortLabel = plusFiveFromFirst?.let { "${firstLb + 5} lb" } ?: "+10"
        return listOf(
            LoadStepAction("−10", null, "Decrease load by 10 pounds"),
            LoadStepAction("−5", null, "Decrease load by 5 pounds"),
            LoadStepAction(
                label = firstShortLabel,
                targetSetting = firstNumeric,
                contentDescription = if (firstNumeric != null) "Switch load to $firstNumeric" else "Increase load"
            ),
            LoadStepAction(
                label = secondShortLabel,
                targetSetting = plusFiveFromFirst,
                contentDescription = if (plusFiveFromFirst != null) "Switch load to $plusFiveFromFirst" else "Increase load"
            )
        )
    }

    val minusTenTarget = indexedByLb[currentLb - 10]
    val minusFiveTarget = indexedByLb[currentLb - 5]
    val plusFiveTarget = indexedByLb[currentLb + 5]
    val plusTenTarget = indexedByLb[currentLb + 10]

    val minusTenAction = when {
        minusTenTarget != null -> LoadStepAction("−10", minusTenTarget, "Decrease load to $minusTenTarget")
        minusFiveTarget != null && nonNumericLeading != null -> LoadStepAction(
            label = "BW",
            targetSetting = nonNumericLeading,
            contentDescription = "Switch to $nonNumericLeading"
        )
        else -> LoadStepAction("−10", null, "Decrease load by 10 pounds")
    }
    val minusFiveAction = when {
        minusFiveTarget != null -> LoadStepAction("−5", minusFiveTarget, "Decrease load to $minusFiveTarget")
        nonNumericLeading != null -> LoadStepAction(
            label = "BW",
            targetSetting = nonNumericLeading,
            contentDescription = "Switch to $nonNumericLeading"
        )
        else -> LoadStepAction("−5", null, "Decrease load by 5 pounds")
    }
    val plusFiveAction = LoadStepAction(
        label = "+5",
        targetSetting = plusFiveTarget,
        contentDescription = if (plusFiveTarget != null) "Increase load to $plusFiveTarget" else "Increase load by 5 pounds"
    )
    val plusTenAction = LoadStepAction(
        label = "+10",
        targetSetting = plusTenTarget,
        contentDescription = if (plusTenTarget != null) "Increase load to $plusTenTarget" else "Increase load by 10 pounds"
    )
    return listOf(minusTenAction, minusFiveAction, plusFiveAction, plusTenAction)
}

/**
 * Estimates active workout duration in minutes for a strength session.
 *
 * Protects against multi-hour or multi-day clock drift when a session was opened early on the
 * warm-up screen, left idle before Set 1, paused for a long interruption mid-workout, or left
 * sitting on the cooldown screen before tapping Finish.
 */
fun estimateStrengthSessionDurationMinutes(
    session: StrengthSession,
    logs: List<StrengthSetLog>,
    endMs: Long = session.finishedAt ?: session.startedAt
): Long {
    val sessionLogs = logs
        .filter { it.sessionId == session.id }
        .sortedWith(compareBy<StrengthSetLog> { it.completedAt }.thenBy { it.stepIndex }.thenBy { it.id })
    if (sessionLogs.isEmpty()) {
        val rawMs = (endMs - session.startedAt).coerceAtLeast(0L)
        return max(1L, (rawMs + 30_000L) / 60_000L)
    }

    val firstAt = sessionLogs.first().completedAt
    val rawLeadMs = (firstAt - session.startedAt).coerceAtLeast(0L)
    val leadMs = if (rawLeadMs > MAX_PRE_FIRST_SET_MS) DEFAULT_FIRST_SET_MS else rawLeadMs

    var interSetMs = 0L
    for (i in 1 until sessionLogs.size) {
        val rawGapMs = (sessionLogs[i].completedAt - sessionLogs[i - 1].completedAt).coerceAtLeast(0L)
        interSetMs += if (rawGapMs > MAX_INTER_SET_GAP_MS) DEFAULT_SET_INTERVAL_MS else rawGapMs
    }

    val lastAt = sessionLogs.last().completedAt
    val rawTailMs = (endMs - lastAt).coerceAtLeast(0L)
    val tailMs = if (rawTailMs > MAX_COOLDOWN_TAIL_MS) DEFAULT_COOLDOWN_MS else rawTailMs

    val totalMs = leadMs + interSetMs + tailMs
    return max(1L, (totalMs + 30_000L) / 60_000L)
}
