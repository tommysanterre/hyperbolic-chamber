package ca.tommysanterre.snackloop

import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A portable text report: strength sessions, cardio sessions, exercise notes, recent snack amounts, and complete saved logs. */
internal fun historyExport(
    completions: List<Completion>,
    generatedAt: ZonedDateTime = ZonedDateTime.now(),
    strengthSessions: List<StrengthSession> = emptyList(),
    strengthSetLogs: List<StrengthSetLog> = emptyList(),
    exerciseNotes: List<ExerciseNote> = emptyList(),
    cardioSessions: List<CardioSession> = emptyList()
): String = buildString {
    val zone = generatedAt.zone
    val today = workoutDate(generatedAt)
    val start = today.minusDays(27)
    val ordered = completions.sortedWith(compareBy<Completion> { it.completedAt }.thenBy { it.id })
    val orderedNotes = exerciseNotes.sortedWith(compareBy<ExerciseNote> { it.createdAt }.thenBy { it.id })
    fun Long.workoutDay() = workoutDate(Instant.ofEpochMilli(this).atZone(zone))
    fun Completion.day() = completedAt.workoutDay()
    fun ExerciseNote.day() = createdAt.workoutDay()
    fun ExerciseNote.resolvedName() =
        RoutineCatalog.exerciseForId(exerciseId)?.name
            ?: StrengthCatalog.exerciseForId(exerciseId)?.name
            ?: exerciseName.ifBlank { exerciseId }
    val recent = ordered.filter { it.day() in start..today }
    val rotation = rotationState(ordered, today, zone)
    val finishedStrength = strengthSessions
        .filter { it.finishedAt != null }
        .sortedWith(compareBy<StrengthSession> { it.startedAt }.thenBy { it.id })
    val sessionsById = strengthSessions.associateBy { it.id }
    val logsBySession = strengthSetLogs
        .sortedWith(compareBy<StrengthSetLog> { it.stepIndex }.thenBy { it.id })
        .groupBy { it.sessionId }
    val notesBySession = orderedNotes
        .filter { it.sessionId != null }
        .groupBy { it.sessionId!! }
    val orderedCardio = cardioSessions
        .sortedWith(compareBy<CardioSession> { it.startedAt }.thenBy { it.id })

    fun ExerciseNote.contextLabel(): String {
        val base = when {
            sessionId != null -> {
                val session = sessionsById[sessionId]
                session?.let { StrengthCatalog.templateForId(it.templateId)?.name ?: it.templateId } ?: "Strength"
            }
            StrengthCatalog.exerciseForId(exerciseId) != null -> "Strength"
            else -> "Snacks"
        }
        return if (setting.isNotBlank()) "$base ($setting)" else base
    }

    val exercises = RoutineCatalog.exercises

    appendLine("# Hyperbolic Time Chamber — workout history")
    appendLine()
    appendLine("Exported: ${generatedAt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)}")
    appendLine("Time zone: $zone. Workout days run from 4 AM to 4 AM in this zone.")
    appendLine("Current routine: ${RoutineCatalog.VERSION}. Saved records: ${ordered.size}.")
    appendLine("Completed loops (all time): ${rotation.completedRotations}. Completed strength sessions (all time): ${finishedStrength.size}. Completed cardio sessions (all time): ${orderedCardio.size}.")
    if (orderedNotes.isNotEmpty()) {
        appendLine("Saved exercise notes: ${orderedNotes.size}.")
    }
    appendLine()
    appendLine("## Context to add when asking about difficulty")
    appendLine()
    appendLine("Share how hard each movement felt, how many more clean reps or seconds you could manage, and any assistance, setup changes or discomfort. These details are not recorded by the app.")
    appendLine("Amounts are self-reported. A skip does not explain why a movement was skipped. Reaching the highest recording button does not by itself mean a movement is ready to progress.")
    appendLine("Per-side amounts are recorded per side, not combined. Undone entries are no longer in the saved log.")
    appendLine()
    if (finishedStrength.isNotEmpty()) {
        appendLine("## Strength sessions (oldest first)")
        appendLine()
        finishedStrength.forEach { session ->
            val template = StrengthCatalog.templateForId(session.templateId)
            val sessionDate = (session.finishedAt ?: session.startedAt).workoutDay()
            val sessionLogs = logsBySession[session.id].orEmpty()
            val durationMin = estimateStrengthSessionDurationMinutes(session, sessionLogs)
            appendLine("### $sessionDate — ${(template?.name ?: session.templateId).cell()} (~$durationMin min)")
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
                if (entries.isNotEmpty()) {
                    val setting = entries.lastOrNull { it.setting.isNotBlank() }?.setting.orEmpty()
                    val setsText = entries.joinToString(", ") { if (it.amount == 0) "skip" else it.amount.toString() }
                    val unitLabel = meta?.unit?.historyLabel(2) ?: "units"
                    val settingPart = if (setting.isNotBlank()) " @ ${setting.cell()}" else ""
                    val completed = entries.filter { it.amount > 0 }
                    val readyNote = if (meta != null && completed.size >= 3 && completed.all { it.amount >= meta.targetTop && it.setting == setting }) {
                        val next = meta.nextSetting(setting)
                        if (next != null) " *(hit top of range — consider progressing to $next)*" else " *(hit top of range)*"
                    } else ""
                    appendLine("- ${(meta?.name ?: exerciseId).cell()}$settingPart: $setsText $unitLabel$readyNote")
                    exNotes.forEach { exNote ->
                        val noteSetting = if (exNote.setting.isNotBlank() && exNote.setting != setting) {
                            " (${exNote.setting.cell()})"
                        } else ""
                        appendLine("  - Note$noteSetting: ${exNote.note.cell()}")
                    }
                } else {
                    exNotes.forEach { exNote ->
                        val settingPart = if (exNote.setting.isNotBlank()) " @ ${exNote.setting.cell()}" else ""
                        appendLine("- ${(meta?.name ?: exNote.resolvedName()).cell()}$settingPart — Note: ${exNote.note.cell()}")
                    }
                }
            }
            if (session.note.isNotBlank()) {
                appendLine("- Notes: ${session.note.cell()}")
            }
            appendLine()
        }
    }
    if (orderedCardio.isNotEmpty()) {
        appendLine("## Cardio sessions (oldest first)")
        appendLine()
        orderedCardio.forEach { session ->
            val sessionDate = session.startedAt.workoutDay()
            val sourceLabel = if (session.source == CARDIO_SOURCE_HEALTH_CONNECT) "Health Connect" else "Manual"
            appendLine("### $sessionDate — ${session.activityType.cell()} (${session.durationMinutes} min · $sourceLabel)")
            val metrics = buildList {
                formatBpmSummary(session.avgBpm, session.maxBpm)?.let(::add)
                formatDistanceMeters(session.distanceMeters)?.let(::add)
                session.caloriesKcal?.takeIf { it > 0 }?.let { add("$it kcal") }
            }
            if (metrics.isNotEmpty()) {
                appendLine("- Metrics: ${metrics.joinToString(" · ")}")
            }
            formatTreadmillDetails(session)?.let { details ->
                appendLine("- Treadmill / Effort: ${details.cell()}")
            }
            if (session.note.isNotBlank()) {
                appendLine("- Notes: ${session.note.cell()}")
            }
            appendLine()
        }
    }
    if (orderedNotes.isNotEmpty()) {
        appendLine("## Exercise notes (oldest first)")
        appendLine()
        appendLine("| Note | Timestamp | Workout day | Movement | Movement ID | Context | Note text |")
        appendLine("| --- | --- | --- | --- | --- | --- | --- |")
        orderedNotes.forEach { item ->
            val time = Instant.ofEpochMilli(item.createdAt).atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
            appendLine("| ${item.id} | $time | ${item.day()} | ${item.resolvedName().cell()} | ${item.exerciseId.cell()} | ${item.contextLabel().cell()} | ${item.note.cell()} |")
        }
        appendLine()
    }
    appendLine("## Current routine")
    appendLine()
    appendLine("| Movement | Target | Available recording amounts |")
    appendLine("| --- | --- | --- |")
    exercises.forEach { exercise ->
        appendLine("| ${exercise.name.cell()} | ${exercise.target.cell()} | ${exercise.amounts.joinToString(", ")} ${exercise.unit.historyLabel(2)}; 0 = skip |")
    }
    appendLine()
    appendLine("### Current movement instructions")
    appendLine()
    exercises.forEach { appendLine("- ${it.name}: ${it.description}") }
    appendLine()
    appendLine("## Recent summary: $start through $today (28 workout days)")
    appendLine()
    appendLine("Completed movements: ${recent.count { it.amount > 0 }}. Skips: ${recent.count { it.amount == 0 }}. Days with a completed movement: ${recent.filter { it.amount > 0 }.map { it.day() }.distinct().size}.")
    appendLine("Averages and ranges exclude skips. Latest entries run oldest to newest.")
    appendLine()
    appendLine("| Movement | Unit | Completed | Skipped | Average | Range | Latest 5 entries |")
    appendLine("| --- | --- | --- | --- | --- | --- | --- |")
    val groups = recent.groupBy { it.exerciseId }
    val ids = exercises.map { it.id } + groups.keys.filter { id -> exercises.none { it.id == id } }
    ids.forEach { id ->
        val entries = groups[id].orEmpty()
        val metadata = RoutineCatalog.exerciseForId(id)
        val amounts = entries.filter { it.amount > 0 }.map { it.amount }
        val average = if (amounts.isEmpty()) "—" else String.format(Locale.ROOT, "%.1f", amounts.average())
        val range = if (amounts.isEmpty()) "—" else "${amounts.min()}–${amounts.max()}"
        val latest = entries.takeLast(5).joinToString("; ") {
            "${it.day()}: ${if (it.amount == 0) "skip" else it.amount.toString()}"
        }.ifEmpty { "—" }
        appendLine("| ${(metadata?.name ?: id).cell()} | ${metadata?.unit?.historyLabel(2) ?: "units"} | ${amounts.size} | ${entries.count { it.amount == 0 }} | $average | $range | $latest |")
    }
    appendLine()
    appendLine("## Complete saved log (oldest first)")
    appendLine()
    appendLine("Timestamps include UTC offsets; workout dates use the export time zone.")
    appendLine()
    appendLine("| Record | Timestamp | Workout day | Movement | Movement ID | Amount | Unit | Result |")
    appendLine("| --- | --- | --- | --- | --- | --- | --- | --- |")
    ordered.forEach { item ->
        val metadata = RoutineCatalog.exerciseForId(item.exerciseId)
        val time = Instant.ofEpochMilli(item.completedAt).atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        appendLine("| ${item.id} | $time | ${item.day()} | ${(metadata?.name ?: item.exerciseId).cell()} | ${item.exerciseId.cell()} | ${item.amount} | ${metadata?.unit?.historyLabel(item.amount) ?: "units"} | ${if (item.amount == 0) "Skipped" else "Completed"} |")
    }
    if (ordered.isEmpty()) appendLine("No saved movements yet.")
}

private fun String.cell() = replace("|", "\\|").replace("\r", " ").replace("\n", " ")
