package ca.tommysanterre.snackloop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
internal fun StrengthGuideItemRow(
    item: StrengthGuideItem,
    superSaiyan: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val artwork = item.artwork
    val hasExpandableDetails = artwork != null || !item.instructions.isNullOrBlank() || item.video != null
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val rowModifier = if (hasExpandableDetails) {
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggle)
                .padding(vertical = 4.dp)
        } else {
            Modifier.fillMaxWidth().padding(vertical = 4.dp)
        }
        Row(
            modifier = rowModifier,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (artwork != null) {
                MovementThumbnail(
                    name = item.title,
                    artwork = artwork,
                    superSaiyan = superSaiyan,
                    size = 52.dp
                )
            } else {
                Box(
                    modifier = Modifier.width(52.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BulletDot()
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (artwork != null) FontWeight.Medium else FontWeight.Normal
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (item.detail != null) {
                    Text(
                        text = item.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (hasExpandableDetails) {
                Icon(
                    imageVector = if (expanded) AppIcons.ChevronUp else AppIcons.ChevronDown,
                    contentDescription = if (expanded) "Hide form" else "Show form",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (hasExpandableDetails && expanded) {
            if (artwork != null) {
                MovementDiagram(
                    name = item.title,
                    artwork = artwork,
                    superSaiyan = superSaiyan,
                    cardHeight = 200.dp
                )
            }
            if (!item.instructions.isNullOrBlank()) {
                Text(
                    text = item.instructions,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item.video?.let { MovementVideoButton(it) }
        }
    }
}

@Composable
internal fun StrengthExercisePreviewRow(
    exercise: StrengthExercise,
    subtitle: String,
    highlightSubtitle: Boolean,
    superSaiyan: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    showDescriptionWhenExpanded: Boolean = false,
    onAddNote: (() -> Unit)? = null
) {
    val chamber = ChamberTheme.extended
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggle)
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MovementThumbnail(
                name = exercise.name,
                artwork = exercise.artwork,
                superSaiyan = superSaiyan,
                size = 52.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${exercise.slotLabel} · ${exercise.name}",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = exercise.target,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = if (highlightSubtitle) chamber.kiGold
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = if (expanded) AppIcons.ChevronUp else AppIcons.ChevronDown,
                contentDescription = if (expanded) "Hide form" else "Show form",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        if (expanded) {
            MovementDiagram(
                name = exercise.name,
                artwork = exercise.artwork,
                superSaiyan = superSaiyan,
                cardHeight = 200.dp
            )
            if (showDescriptionWhenExpanded || exercise.artwork == null) {
                Text(
                    text = exercise.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            MovementVideoButton(exercise.video)
            if (onAddNote != null) {
                OutlinedButton(
                    onClick = onAddNote,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 48.dp)
                        .semantics {
                            contentDescription = "Add note for ${exercise.name}"
                        }
                ) {
                    Icon(AppIcons.Note, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Add note")
                }
            }
        }
    }
}

@Composable
internal fun WarmupCardScreen(
    template: StrengthTemplate,
    superSaiyan: Boolean,
    lastPerformance: Map<String, ExerciseLastPerformance>,
    onBegin: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    var expandedWarmupIndex by rememberSaveable(template.id) { mutableStateOf<Int?>(null) }
    var expandedPairAId by rememberSaveable(template.id) { mutableStateOf<String?>(null) }
    val pairA = template.pairs.first()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "${template.name} — Warm-up (4 min)",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Move smoothly to warm up joints and groove Pair A before starting the clock. Tap any movement to view START / END form.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        ChamberSectionCard {
            Text(
                text = "Warm-up checklist",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            template.warmupItems.forEachIndexed { index, item ->
                val isExpanded = expandedWarmupIndex == index
                StrengthGuideItemRow(
                    item = item,
                    superSaiyan = superSaiyan,
                    expanded = isExpanded,
                    onToggle = {
                        expandedWarmupIndex = if (isExpanded) null else index
                    }
                )
            }
        }

        ChamberSectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Up next · ${pairA.label}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${pairA.rounds} rounds alternating ${pairA.first.slotLabel} & ${pairA.second.slotLabel} (${pairA.restAfterFirstSeconds}s / ${pairA.restAfterSecondSeconds}s rest)",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            listOf(pairA.first, pairA.second).forEach { exercise ->
                val setting = defaultSettingForExercise(exercise, emptyList(), lastPerformance)
                val perf = lastPerformance[exercise.id]
                val planned = exercise.activePlannedSetting(perf)
                val subtitle = if (planned == null && perf != null && perf.readyToProgress && perf.suggestedNextSetting != null) {
                    "Setup: ${setting.strengthSettingLabel()} · Ready → ${perf.suggestedNextSetting.strengthSettingLabel()}"
                } else {
                    "Setup: ${setting.strengthSettingLabel()}"
                }
                val isExpanded = expandedPairAId == exercise.id
                StrengthExercisePreviewRow(
                    exercise = exercise,
                    subtitle = subtitle,
                    highlightSubtitle = if (planned != null) planned != perf?.setting else perf?.readyToProgress == true,
                    superSaiyan = superSaiyan,
                    expanded = isExpanded,
                    onToggle = {
                        expandedPairAId = if (isExpanded) null else exercise.id
                    },
                    showDescriptionWhenExpanded = true
                )
            }
        }

        Button(
            onClick = onBegin,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Text(
                text = "Begin ${pairA.label} (${template.totalWorkingSets} sets)",
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
            )
        }
        OutlinedButton(
            onClick = onDiscard,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text("Cancel")
        }
    }
}

@Composable
internal fun CooldownFinishScreen(
    active: ActiveStrengthSessionState,
    superSaiyan: Boolean,
    sessionNotes: List<ExerciseNote>,
    storageUnavailable: Boolean,
    onUndoSet: () -> Unit,
    onFinish: (String) -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier
) {
    var note by rememberSaveable(active.session.id) { mutableStateOf("") }
    var expandedCooldownIndex by rememberSaveable(active.session.id) { mutableStateOf<Int?>(0) }
    val scrollState = rememberScrollState()
    val elapsedMinutes = estimateStrengthSessionDurationMinutes(
        session = active.session,
        logs = active.logs,
        endMs = System.currentTimeMillis()
    )
    val logsByExercise = active.logs.groupBy { it.exerciseId }
    val notesByExercise = sessionNotes.groupBy { it.exerciseId }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "${active.template.name} — Cooldown (2 min)",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${active.completedSetsCount} of ${active.steps.size} working sets logged · ~$elapsedMinutes min elapsed",
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        ChamberSectionCard {
            Text(
                text = "Cooldown",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            active.template.cooldownItems.forEachIndexed { index, item ->
                val isExpanded = expandedCooldownIndex == index
                StrengthGuideItemRow(
                    item = item,
                    superSaiyan = superSaiyan,
                    expanded = isExpanded,
                    onToggle = {
                        expandedCooldownIndex = if (isExpanded) null else index
                    }
                )
            }
        }

        ChamberSectionCard {
            Text(
                text = "Session summary",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                active.template.exercises.forEach { exercise ->
                    val entries = logsByExercise[exercise.id].orEmpty()
                    val setting = entries.lastOrNull { it.setting.isNotBlank() }?.setting ?: exercise.defaultSetting
                    val values = entries.joinToString(", ") { if (it.amount == 0) "skip" else it.amount.toString() }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${exercise.slotLabel} · ${exercise.name}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${setting.strengthSettingLabel()} · $values",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        notesByExercise[exercise.id].orEmpty().forEach { exerciseNote ->
                            Text(
                                text = "Note: ${exerciseNote.note}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 10.dp, top = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Optional note (feel, RIR, joint check)") },
            singleLine = false,
            maxLines = 3,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { onFinish(note.trim()) },
            enabled = !storageUnavailable,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Text("Finish workout", style = MaterialTheme.typography.titleMedium)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(
                onClick = onUndoSet,
                enabled = active.logs.isNotEmpty() && !storageUnavailable,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(AppIcons.Undo, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.size(4.dp))
                Text("Undo last set")
            }
            TextButton(
                onClick = onDiscard,
                enabled = !storageUnavailable,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Discard", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun RestTimerPipScreen(restTimer: ActiveRestTimer?) {
    if (restTimer == null) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Hyperbolic Time Chamber",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        return
    }

    var nowMs by remember(restTimer.startedAtMs) { mutableLongStateOf(System.currentTimeMillis()) }
    val endMs = restTimer.endMs
    val remainingMs = restTimer.remainingMs(nowMs)

    LaunchedEffect(restTimer.startedAtMs, restTimer.durationSeconds) {
        while (System.currentTimeMillis() < endMs) {
            nowMs = System.currentTimeMillis()
            delay(200)
        }
        nowMs = endMs
    }

    val remainingSeconds = ((remainingMs + 999L) / 1000L).toInt()
    val isDone = remainingMs <= 0L
    val fraction = if (restTimer.durationSeconds > 0) {
        (remainingMs.toFloat() / (restTimer.durationSeconds * 1000f)).coerceIn(0f, 1f)
    } else 0f

    val chamber = ChamberTheme.extended
    Surface(
        color = if (isDone) chamber.readySurface else MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isDone) "REST COMPLETE" else "NEXT · ${restTimer.nextSlotLabel} · Set ${restTimer.setNumber}/${restTimer.totalSets}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (isDone) chamber.onReadySurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isDone) "READY" else formatCountdownSeconds(remainingSeconds),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (isDone) chamber.onReadySurface else MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
            if (!isDone) {
                LinearProgressIndicator(
                    progress = { fraction },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier.fillMaxWidth().height(5.dp)
                )
            }
            Text(
                text = if (isDone) "${restTimer.nextSlotLabel} · ${restTimer.nextExerciseName}" else restTimer.nextExerciseName,
                style = MaterialTheme.typography.labelMedium,
                color = if (isDone) chamber.onReadySurface else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
