package ca.tommysanterre.snackloop

import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private val HEADER_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mmXXX")
private val CLOCK_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

internal enum class HistoryRange(val label: String, val workoutDays: Long?) {
    RECENT("Last 90 days", 90),
    ALL("All history", null)
}

/** Compact, zero-redundancy training log export optimized for AI coaching review. */
internal fun historyExport(
    completions: List<Completion>,
    generatedAt: ZonedDateTime = ZonedDateTime.now(),
    strengthSessions: List<StrengthSession> = emptyList(),
    strengthSetLogs: List<StrengthSetLog> = emptyList(),
    exerciseNotes: List<ExerciseNote> = emptyList(),
    cardioSessions: List<CardioSession> = emptyList(),
    range: HistoryRange = HistoryRange.ALL
): String = buildString {
    val zone = generatedAt.zone
    val firstDay = range.workoutDays?.let { workoutDate(generatedAt).minusDays(it - 1) }
    fun Long.zoned(): ZonedDateTime = Instant.ofEpochMilli(this).atZone(zone)
    fun Long.workoutDay() = workoutDate(zoned())
    fun Long.clockTime() = zoned().format(CLOCK_TIME_FORMAT)
    fun Long.inRange() = firstDay == null || workoutDay() >= firstDay

    val orderedSnacks = completions.filter { it.completedAt.inRange() }
        .sortedWith(compareBy<Completion> { it.completedAt }.thenBy { it.id })
    val orderedNotes = exerciseNotes.sortedWith(compareBy<ExerciseNote> { it.createdAt }.thenBy { it.id })
    val finishedSessionIds = strengthSessions.mapNotNull { session ->
        session.id.takeIf { session.finishedAt != null }
    }.toSet()
    val finishedStrength = strengthSessions
        .filter { it.finishedAt?.inRange() == true }
        .sortedWith(compareBy<StrengthSession> { it.startedAt }.thenBy { it.id })
    val logsBySession = strengthSetLogs
        .sortedWith(compareBy<StrengthSetLog> { it.stepIndex }.thenBy { it.id })
        .groupBy { it.sessionId }
    val notesBySession = orderedNotes
        .filter { it.sessionId != null && it.sessionId in finishedSessionIds }
        .groupBy { it.sessionId!! }
    val standaloneNotes = orderedNotes
        .filter { it.createdAt.inRange() && it.sessionId !in finishedSessionIds }
    val orderedCardio = cardioSessions
        .filter { it.startedAt.inRange() }
        .sortedWith(compareBy<CardioSession> { it.startedAt }.thenBy { it.id })

    val completedSnackCount = orderedSnacks.count { it.amount > 0 }
    val skippedSnackCount = orderedSnacks.count { it.amount == 0 }
    val snackSummary = if (skippedSnackCount > 0) {
        "snacks:$completedSnackCount(${skippedSnackCount}skip)"
    } else {
        "snacks:$completedSnackCount"
    }

    appendLine(
        "HTC v${RoutineCatalog.VERSION} | ${generatedAt.format(HEADER_TIME_FORMAT)} ($zone) | " +
            "strength:${finishedStrength.size} cardio:${orderedCardio.size} $snackSummary" +
            (firstDay?.let { " | since:$it" } ?: "")
    )

    if (finishedStrength.isNotEmpty()) {
        appendLine()
        appendLine("[strength]")
        finishedStrength.forEach { session ->
            val template = StrengthCatalog.templateForId(session.templateId)
            val sessionDate = (session.finishedAt ?: session.startedAt).workoutDay()
            val sessionLogs = logsBySession[session.id].orEmpty()
            val durationMin = estimateStrengthSessionDurationMinutes(session, sessionLogs)
            appendLine("$sessionDate ${(template?.name ?: session.templateId).clean()} (~${durationMin}m)")

            val byExercise = sessionLogs.groupBy { it.exerciseId }
            val sessionNotesByExercise = notesBySession[session.id].orEmpty().groupBy { it.exerciseId }
            val extraIds = (byExercise.keys + sessionNotesByExercise.keys).distinct()
            val orderedIds = template?.exercises?.map { it.id }
                ?.plus(extraIds.filter { id -> template.exercises.none { it.id == id } })
                ?: extraIds

            orderedIds.forEach { exerciseId ->
                val entries = byExercise[exerciseId].orEmpty()
                val exNotes = sessionNotesByExercise[exerciseId].orEmpty()
                if (entries.isEmpty() && exNotes.isEmpty()) return@forEach

                val meta = StrengthCatalog.exerciseForId(exerciseId)
                val label = exerciseId.removePrefix("strength_").clean()

                if (entries.isNotEmpty()) {
                    val distinctSettings = entries.map { it.setting }.filter { it.isNotBlank() }.distinct()
                    val singleSetting = distinctSettings.singleOrNull().orEmpty()
                    val settingPart = if (singleSetting.isNotBlank()) " @ ${singleSetting.clean()}" else ""
                    val setsText = if (distinctSettings.size > 1) {
                        entries.joinToString(", ") { entry ->
                            val amt = if (entry.amount == 0) "skip" else entry.amount.toString()
                            if (entry.setting.isNotBlank()) "$amt (${entry.setting.clean()})" else amt
                        }
                    } else {
                        entries.joinToString(",") { if (it.amount == 0) "skip" else it.amount.toString() }
                    }
                    val unitSuffix = meta?.unit.compactSetUnitSuffix()
                    val notesPart = formatInlineNotes(exNotes, singleSetting)
                    appendLine("  $label$settingPart: $setsText$unitSuffix$notesPart")
                } else {
                    exNotes.forEach { exNote ->
                        val settingPart = if (exNote.setting.isNotBlank()) " @ ${exNote.setting.clean()}" else ""
                        appendLine("  $label$settingPart | note: ${exNote.note.clean()}")
                    }
                }
            }

            if (session.note.isNotBlank()) {
                appendLine("  note: ${session.note.clean()}")
            }
        }
    }

    if (orderedCardio.isNotEmpty()) {
        appendLine()
        appendLine("[cardio]")
        orderedCardio.forEach { session ->
            val sessionDate = session.startedAt.workoutDay()
            val sourceLabel = if (session.source == CARDIO_SOURCE_HEALTH_CONNECT) "HC" else "manual"
            val parts = buildList {
                add("$sessionDate ${session.activityType.clean()} ${session.durationMinutes}m ($sourceLabel)")
                val metrics = buildList {
                    compactBpm(session.avgBpm, session.maxBpm)?.let(::add)
                    formatDistanceMeters(session.distanceMeters)?.let(::add)
                    session.caloriesKcal?.takeIf { it > 0 }?.let { add("${it}kcal") }
                }
                if (metrics.isNotEmpty()) add(metrics.joinToString(" "))
                val details = listOf(session.inclinePercent, session.speedSetting, session.effort)
                    .map { it.clean() }
                    .filter { it.isNotEmpty() }
                if (details.isNotEmpty()) add(details.joinToString(" "))
                if (session.note.isNotBlank()) add("note: ${session.note.clean()}")
            }
            appendLine(parts.joinToString(" | "))
        }
    }

    if (standaloneNotes.isNotEmpty()) {
        appendLine()
        appendLine("[notes]")
        standaloneNotes.forEach { item ->
            val isKnown = RoutineCatalog.exerciseForId(item.exerciseId) != null ||
                StrengthCatalog.exerciseForId(item.exerciseId) != null
            val label = when {
                isKnown -> item.exerciseId.removePrefix("strength_").clean()
                item.exerciseName.isNotBlank() && item.exerciseName != item.exerciseId ->
                    "${item.exerciseName.clean()} (${item.exerciseId.clean()})"
                else -> item.exerciseId.clean()
            }
            val settingPart = if (item.setting.isNotBlank()) " @ ${item.setting.clean()}" else ""
            appendLine("${item.createdAt.workoutDay()} ${item.createdAt.clockTime()} $label$settingPart: ${item.note.clean()}")
        }
    }

    if (orderedSnacks.isNotEmpty()) {
        appendLine()
        appendLine("[snacks]")
        orderedSnacks
            .groupBy { it.completedAt.workoutDay() }
            .forEach { (day, entries) ->
                val line = entries.joinToString(", ") { item ->
                    val unit = RoutineCatalog.exerciseForId(item.exerciseId)?.unit
                    val amountText = if (item.amount == 0) {
                        "skip"
                    } else {
                        "${item.amount}${unit.compactInlineUnit()}"
                    }
                    "${item.exerciseId.clean()} $amountText@${item.completedAt.clockTime()}"
                }
                appendLine("$day: $line")
            }
    }
}.trimEnd()

private fun UnitType?.compactSetUnitSuffix(): String = when (this) {
    UnitType.SECONDS -> " s"
    UnitType.REPS_PER_SIDE -> " /side"
    UnitType.SECONDS_PER_SIDE -> " s/side"
    UnitType.REPS, null -> ""
}

private fun UnitType?.compactInlineUnit(): String = when (this) {
    UnitType.SECONDS -> "s"
    UnitType.REPS_PER_SIDE -> "/side"
    UnitType.SECONDS_PER_SIDE -> "s/side"
    UnitType.REPS, null -> ""
}

private fun compactBpm(avgBpm: Int?, maxBpm: Int?): String? = when {
    avgBpm != null && maxBpm != null && maxBpm > avgBpm -> "$avgBpm/${maxBpm}bpm"
    avgBpm != null -> "${avgBpm}bpm"
    maxBpm != null -> "max${maxBpm}bpm"
    else -> null
}

private fun formatInlineNotes(notes: List<ExerciseNote>, exerciseSetting: String): String {
    if (notes.isEmpty()) return ""
    val formatted = notes.joinToString("; ") { note ->
        if (note.setting.isNotBlank() && note.setting != exerciseSetting) {
            "(${note.setting.clean()}) ${note.note.clean()}"
        } else {
            note.note.clean()
        }
    }
    return " | note: $formatted"
}

private fun String.clean(): String = replace(Regex("[\\r\\n]+"), " ").trim()
