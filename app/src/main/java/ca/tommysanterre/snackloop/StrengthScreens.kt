package ca.tommysanterre.snackloop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun StrengthTabScreen(
    state: UiState,
    onStartSession: (String) -> Unit,
    onBeginWorkingSets: () -> Unit,
    onRecordSet: (Int, String) -> Unit,
    onUndoSet: () -> Unit,
    onAbandonSession: () -> Unit,
    onFinishSession: (String) -> Unit,
    onAddExerciseNote: (exerciseId: String, exerciseName: String, note: String, sessionId: Long?, setting: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val active = state.activeStrength
    if (active == null) {
        StrengthLauncherScreen(
            recommendedTemplate = state.recommendedTemplate,
            superSaiyan = state.superSaiyanUnlocked,
            lastPerformance = state.lastPerformance,
            completedSessions = state.completedStrengthSessions,
            exerciseNotes = state.exerciseNotes,
            storageUnavailable = state.storageUnavailable,
            onStartSession = onStartSession,
            onAddExerciseNote = onAddExerciseNote,
            modifier = modifier
        )
    } else {
        ActiveStrengthScreen(
            active = active,
            superSaiyan = state.superSaiyanUnlocked,
            lastPerformance = state.lastPerformance,
            exerciseNotes = state.exerciseNotes,
            storageUnavailable = state.storageUnavailable,
            onBeginWorkingSets = onBeginWorkingSets,
            onRecordSet = onRecordSet,
            onUndoSet = onUndoSet,
            onAbandonSession = onAbandonSession,
            onFinishSession = onFinishSession,
            onAddExerciseNote = onAddExerciseNote,
            modifier = modifier
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun StrengthLauncherScreen(
    recommendedTemplate: StrengthTemplate,
    superSaiyan: Boolean,
    lastPerformance: Map<String, ExerciseLastPerformance>,
    completedSessions: Int,
    exerciseNotes: List<ExerciseNote>,
    storageUnavailable: Boolean,
    onStartSession: (String) -> Unit,
    onAddExerciseNote: (exerciseId: String, exerciseName: String, note: String, sessionId: Long?, setting: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTemplateId by rememberSaveable(recommendedTemplate.id) {
        mutableStateOf(recommendedTemplate.id)
    }
    var expandedExerciseId by rememberSaveable(selectedTemplateId) { mutableStateOf<String?>(null) }
    var noteExerciseId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = StrengthCatalog.templateForId(selectedTemplateId) ?: recommendedTemplate
    val scrollState = rememberScrollState()

    noteExerciseId?.let { targetId ->
        StrengthCatalog.exerciseForId(targetId)?.let { targetExercise ->
            val targetSetting = defaultSettingForExercise(targetExercise, emptyList(), lastPerformance)
            val recentNotes = remember(exerciseNotes, targetExercise.id) {
                exerciseNotes.filter { it.exerciseId == targetExercise.id }
            }
            ExerciseNoteDialog(
                exerciseName = targetExercise.name,
                settingLabel = targetSetting,
                recentNotes = recentNotes,
                onDismiss = { noteExerciseId = null },
                onSave = { note ->
                    noteExerciseId = null
                    onAddExerciseNote(targetExercise.id, targetExercise.name, note, null, targetSetting)
                }
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "30-Minute Full-Body Strength",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (completedSessions == 0) {
                    "Alternate Strength A and Strength B (2×/week). Stop with 1–2 clean reps in reserve."
                } else {
                    "$completedSessions completed · Next recommended: ${recommendedTemplate.name}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            StrengthCatalog.templates.forEachIndexed { index, template ->
                val isSelected = template.id == selected.id
                val isRecommended = template.id == recommendedTemplate.id
                SegmentedButton(
                    selected = isSelected,
                    onClick = { selectedTemplateId = template.id },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = StrengthCatalog.templates.size
                    ),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        activeBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (isRecommended) "${template.name} · Next" else template.name,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Button(
            onClick = { onStartSession(selected.id) },
            enabled = !storageUnavailable,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text(
                text = "Start ${selected.name} (${selected.totalWorkingSets} sets)",
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
            )
        }

        ChamberSectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${selected.name} · ${selected.subtitle}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Tap any movement to preview START / END form.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            selected.pairs.forEachIndexed { pairIndex, pair ->
                if (pairIndex > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${pair.label} · ${pair.rounds} rounds (${pair.restAfterFirstSeconds}s / ${pair.restAfterSecondSeconds}s rest)",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(pair.first, pair.second).forEach { exercise ->
                        val perf = lastPerformance[exercise.id]
                        val planned = exercise.activePlannedSetting(perf)
                        val isExpanded = expandedExerciseId == exercise.id
                        val subtitle = if (perf != null) {
                            val repsSummary = perf.amounts.joinToString(", ") {
                                if (it == 0) "skip" else it.toString()
                            }
                            val hint = when {
                                planned != null && planned != perf.setting -> " · Next → ${planned.strengthSettingLabel()}"
                                planned != null -> " · Hold at ${planned.strengthSettingLabel()}"
                                perf.readyToProgress && perf.suggestedNextSetting != null ->
                                    " · Ready → ${perf.suggestedNextSetting.strengthSettingLabel()}"
                                else -> ""
                            }
                            "Last (${perf.setting.strengthSettingLabel()}): $repsSummary$hint"
                        } else {
                            "Setup: ${(planned ?: exercise.defaultSetting).strengthSettingLabel()}"
                        }
                        val highlightSubtitle = when {
                            planned != null -> planned != perf?.setting
                            else -> perf?.readyToProgress == true
                        }
                        StrengthExercisePreviewRow(
                            exercise = exercise,
                            subtitle = subtitle,
                            highlightSubtitle = highlightSubtitle,
                            superSaiyan = superSaiyan,
                            expanded = isExpanded,
                            onToggle = {
                                expandedExerciseId = if (isExpanded) null else exercise.id
                            },
                            onAddNote = if (!storageUnavailable) {
                                { noteExerciseId = exercise.id }
                            } else null
                        )
                    }
                }
            }
        }

        if (storageUnavailable) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Your saved history couldn't be opened. Strength tracking is unavailable until storage recovers.",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
private fun ActiveStrengthScreen(
    active: ActiveStrengthSessionState,
    superSaiyan: Boolean,
    lastPerformance: Map<String, ExerciseLastPerformance>,
    exerciseNotes: List<ExerciseNote>,
    storageUnavailable: Boolean,
    onBeginWorkingSets: () -> Unit,
    onRecordSet: (Int, String) -> Unit,
    onUndoSet: () -> Unit,
    onAbandonSession: () -> Unit,
    onFinishSession: (String) -> Unit,
    onAddExerciseNote: (exerciseId: String, exerciseName: String, note: String, sessionId: Long?, setting: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var warmupDismissedForId by rememberSaveable { mutableLongStateOf(-1L) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    val showWarmup = active.logs.isEmpty() && warmupDismissedForId != active.session.id

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Discard ${active.template.name}?") },
            text = { Text("This removes the in-progress session and its logged sets.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onAbandonSession()
                    }
                ) { Text("Discard", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Keep going") }
            }
        )
    }

    when {
        showWarmup -> WarmupCardScreen(
            template = active.template,
            superSaiyan = superSaiyan,
            lastPerformance = lastPerformance,
            onBegin = {
                onBeginWorkingSets()
                warmupDismissedForId = active.session.id
            },
            onDiscard = { showDiscardDialog = true },
            modifier = modifier
        )

        active.isReadyToFinish -> {
            val sessionNotes = remember(exerciseNotes, active.session.id) {
                exerciseNotes
                    .filter { it.sessionId == active.session.id }
                    .sortedWith(compareBy<ExerciseNote> { it.createdAt }.thenBy { it.id })
            }
            CooldownFinishScreen(
                active = active,
                superSaiyan = superSaiyan,
                sessionNotes = sessionNotes,
                storageUnavailable = storageUnavailable,
                onUndoSet = onUndoSet,
                onFinish = onFinishSession,
                onDiscard = { showDiscardDialog = true },
                modifier = modifier
            )
        }

        else -> {
            val step = active.currentStep ?: return
            val exercise = step.exercise
            val context = LocalContext.current
            val reduceMotion = remember(context) { isReduceMotionEnabled(context) }
            val scrollState = rememberScrollState()
            var submitting by remember(active.session.id, step.stepIndex) { mutableStateOf(false) }
            var showNoteDialog by rememberSaveable(active.session.id, step.stepIndex) { mutableStateOf(false) }
            var showFormGuide by rememberSaveable(active.session.id, step.stepIndex) { mutableStateOf(false) }
            val initialSetting = remember(active.session.id, step.stepIndex, exercise.id) {
                defaultSettingForExercise(exercise, active.logs, lastPerformance)
            }
            var selectedSetting by rememberSaveable(active.session.id, step.stepIndex, initialSetting) {
                mutableStateOf(initialSetting)
            }
            val recentNotes = remember(exerciseNotes, exercise.id) {
                exerciseNotes.filter { it.exerciseId == exercise.id }
            }
            val sessionNoteCount = remember(recentNotes, active.session.id) {
                recentNotes.count { it.sessionId == active.session.id }
            }
            LaunchedEffect(active.session.id, step.stepIndex) { scrollState.scrollTo(0) }

            if (showNoteDialog) {
                ExerciseNoteDialog(
                    exerciseName = exercise.name,
                    settingLabel = selectedSetting,
                    recentNotes = recentNotes,
                    onDismiss = { showNoteDialog = false },
                    onSave = { note ->
                        showNoteDialog = false
                        onAddExerciseNote(
                            exercise.id,
                            exercise.name,
                            note,
                            active.session.id,
                            selectedSetting
                        )
                    }
                )
            }

            val perf = lastPerformance[exercise.id]
            val chamber = ChamberTheme.extended

            Column(modifier = modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SupersetTrackHeader(
                        template = active.template,
                        currentStepIndex = step.stepIndex,
                        step = step
                    )
                    if (active.lastCompletedAt != null && active.lastRestSeconds != null) {
                        VisualRestTimerBanner(
                            restStartedAtMs = active.lastCompletedAt,
                            restDurationSeconds = active.lastRestSeconds
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SlotBadge(exercise.slotLabel)
                            Text(
                                text = exercise.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = "Target  ${exercise.target}",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (perf != null) {
                                val lastLine = perf.amounts.joinToString(", ") {
                                    if (it == 0) "skip" else it.toString()
                                }
                                Text(
                                    text = "Last (${perf.setting.strengthSettingLabel()}): $lastLine",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        val plannedSetting = exercise.activePlannedSetting(perf)
                        val suggestedNext = perf?.suggestedNextSetting
                        if (plannedSetting == null && perf != null && perf.readyToProgress && suggestedNext != null && selectedSetting != suggestedNext) {
                            Surface(
                                color = chamber.kiGoldContainer,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, chamber.kiGold.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable(role = Role.Button) { selectedSetting = suggestedNext }
                                    .semantics {
                                        contentDescription = "Apply suggested progression ${suggestedNext.strengthSettingLabel()}"
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Spark,
                                        contentDescription = null,
                                        tint = chamber.onKiGoldContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Hit top of range last session — tap for ${suggestedNext.strengthSettingLabel()}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        color = chamber.onKiGoldContainer
                                    )
                                }
                            }
                        }
                        Text(
                            text = exercise.formCue,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable(role = Role.Button) { showFormGuide = !showFormGuide }
                            .semantics {
                                stateDescription = if (showFormGuide) "Expanded" else "Collapsed"
                                contentDescription = if (showFormGuide) {
                                    "Hide form guide for ${exercise.name}"
                                } else {
                                    "Show form guide for ${exercise.name}"
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MovementThumbnail(
                                name = exercise.name,
                                artwork = exercise.artwork,
                                superSaiyan = superSaiyan,
                                size = 36.dp
                            )
                            Text(
                                text = if (showFormGuide) "Hide form & description" else "Form & description",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (showFormGuide) AppIcons.ChevronUp else AppIcons.ChevronDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showFormGuide,
                        enter = if (reduceMotion) EnterTransition.None
                        else expandVertically(tween(180)) + fadeIn(tween(180)),
                        exit = if (reduceMotion) ExitTransition.None
                        else shrinkVertically(tween(140)) + fadeOut(tween(120))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            MovementDiagram(
                                name = exercise.name,
                                artwork = exercise.artwork,
                                superSaiyan = superSaiyan,
                                cardHeight = 208.dp
                            )
                            Text(
                                text = exercise.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            MovementVideoButton(exercise.video)
                        }
                    }

                    if (exercise.settings.size > 6) {
                        LoadStepperSelector(
                            selectedSetting = selectedSetting,
                            settings = exercise.settings,
                            enabled = !storageUnavailable && !submitting,
                            onSelect = { selectedSetting = it }
                        )
                    } else if (exercise.settings.size > 1) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Setup / Progression",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                exercise.settings.forEach { setting ->
                                    FilterChip(
                                        selected = selectedSetting == setting,
                                        onClick = { selectedSetting = setting },
                                        label = { Text(setting.strengthSettingLabel()) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    )
                                }
                            }
                        }
                    }

                    key(active.session.id, step.stepIndex) {
                        MovementRecording(
                            exerciseId = exercise.id,
                            unit = exercise.unit,
                            manualHint = "Tap a number to record Set ${step.setNumber}/${step.totalSets}, or 0 to skip",
                            amounts = exercise.recordingAmounts(),
                            enabled = !storageUnavailable && !submitting,
                            actionDescription = exercise::recordingActionDescription,
                            onRecord = { amount ->
                                if (!submitting && !storageUnavailable) {
                                    submitting = true
                                    onRecordSet(amount, selectedSetting)
                                }
                            }
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onUndoSet,
                        enabled = active.logs.isNotEmpty() && !storageUnavailable,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(AppIcons.Undo, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Undo")
                    }
                    OutlinedButton(
                        onClick = { showNoteDialog = true },
                        enabled = !storageUnavailable,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics {
                                contentDescription = "Add note for ${exercise.name}"
                            }
                    ) {
                        Icon(AppIcons.Note, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (sessionNoteCount > 0) "Note ($sessionNoteCount)" else "Add note")
                    }
                    TextButton(
                        onClick = { showDiscardDialog = true },
                        enabled = !storageUnavailable,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Discard", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadStepperSelector(
    selectedSetting: String,
    settings: List<String>,
    enabled: Boolean,
    onSelect: (String) -> Unit
) {
    val actions = remember(settings, selectedSetting) { loadStepActions(settings, selectedSetting) }
    val rangeSummary = remember(settings) { "${settings.first()} – ${settings.last()}" }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Load",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = rangeSummary,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = selectedSetting,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                actions.forEachIndexed { idx, action ->
                    val isSmallStep = idx == 1 || idx == 2
                    val target = action.targetSetting
                    if (isSmallStep) {
                        FilledTonalButton(
                            onClick = { target?.let(onSelect) },
                            enabled = enabled && target != null,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = action.contentDescription }
                        ) {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                maxLines = 1
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { target?.let(onSelect) },
                            enabled = enabled && target != null,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(
                                1.dp,
                                if (enabled && target != null) MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = action.contentDescription }
                        ) {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotBadge(label: String) {
    Box(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}
