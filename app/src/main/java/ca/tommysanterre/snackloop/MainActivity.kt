package ca.tommysanterre.snackloop

import android.app.PictureInPictureParams
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

private enum class AppTab { SNACKS, STRENGTH, CARDIO }

class MainActivity : ComponentActivity() {
    private var inPipMode by mutableStateOf(false)
    private var restTimerRunning by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        inPipMode = isInPictureInPictureMode
        updateKeepScreenOn()
        updatePipParams()
        addOnPictureInPictureModeChangedListener { info ->
            inPipMode = info.isInPictureInPictureMode
            updateKeepScreenOn()
        }
        enableEdgeToEdge()
        setContent {
            HyperbolicTheme {
                HyperbolicApp(
                    isInPictureInPictureMode = inPipMode,
                    onRestTimerRunningChanged = { running ->
                        if (restTimerRunning != running) {
                            restTimerRunning = running
                            updateKeepScreenOn()
                            updatePipParams()
                        }
                    }
                )
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && restTimerRunning && !isInPictureInPictureMode) {
            enterRestTimerPipIfSupported()
        }
    }

    private fun updateKeepScreenOn() {
        if (!inPipMode || restTimerRunning) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun supportsPip(): Boolean =
        packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    private fun buildRestTimerPipParams(autoEnter: Boolean): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(4, 3))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder
                .setAutoEnterEnabled(autoEnter)
                .setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun updatePipParams() {
        if (!supportsPip()) return
        runCatching {
            setPictureInPictureParams(buildRestTimerPipParams(autoEnter = restTimerRunning))
        }
    }

    private fun enterRestTimerPipIfSupported() {
        if (!supportsPip()) return
        runCatching {
            enterPictureInPictureMode(buildRestTimerPipParams(autoEnter = false))
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun HyperbolicApp(
    vm: MainViewModel = viewModel(),
    isInPictureInPictureMode: Boolean = false,
    onRestTimerRunningChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by vm.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.SNACKS) }
    val exercise = RoutineCatalog.exerciseAt(state.currentIndex)
    val restTimer = remember(state.activeStrength) { activeRestTimer(state.activeStrength) }
    var isRestTimerRunning by remember(restTimer?.startedAtMs, restTimer?.durationSeconds) {
        mutableStateOf(restTimer?.isRunning(System.currentTimeMillis()) == true)
    }

    LaunchedEffect(restTimer?.startedAtMs, restTimer?.durationSeconds) {
        if (restTimer == null) {
            isRestTimerRunning = false
            return@LaunchedEffect
        }
        while (true) {
            val remaining = restTimer.remainingMs(System.currentTimeMillis())
            if (remaining <= 0L) break
            isRestTimerRunning = true
            delay(remaining.coerceAtMost(1_000L))
        }
        isRestTimerRunning = false
    }

    LaunchedEffect(isRestTimerRunning) {
        onRestTimerRunningChanged(isRestTimerRunning)
    }

    val saveExerciseNote: (String, String, String, Long?, String) -> Unit = { exerciseId, exerciseName, note, sessionId, setting ->
        val trimmed = note.trim()
        if (trimmed.isNotEmpty()) {
            vm.addExerciseNote(
                exerciseId = exerciseId,
                exerciseName = exerciseName,
                note = trimmed,
                sessionId = sessionId,
                setting = setting
            )
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Note saved for $exerciseName")
            }
        }
    }

    LaunchedEffect(context, snackbarHostState) {
        val update = checkForUpdate(context) ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "New version ${update.version} available",
            actionLabel = "View release",
            withDismissAction = true,
            duration = SnackbarDuration.Indefinite
        )
        if (result == SnackbarResult.ActionPerformed) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.releaseUrl)))
            } catch (_: ActivityNotFoundException) {
                snackbarHostState.showSnackbar("No browser found to open the release")
            }
        }
    }

    if (isInPictureInPictureMode) {
        RestTimerPipScreen(restTimer = restTimer)
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(TopAppBarDefaults.windowInsets)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = 68.dp)
                            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                "Hyperbolic Time Chamber",
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp)
                            )
                            Text(
                                when (selectedTab) {
                                    AppTab.SNACKS -> "\u21BB ${state.rotationsToday} today"
                                    AppTab.STRENGTH -> state.activeStrength?.let {
                                        "${it.template.name} in progress"
                                    } ?: if (state.completedStrengthSessions == 1) {
                                        "1 strength session"
                                    } else {
                                        "${state.completedStrengthSessions} strength sessions"
                                    }
                                    AppTab.CARDIO -> if (state.healthConnect.isSyncing) {
                                        "Syncing from Health Connect…"
                                    } else if (state.cardioSessions.size == 1) {
                                        "1 cardio session"
                                    } else {
                                        "${state.cardioSessions.size} cardio sessions"
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = {
                                val report = historyExport(
                                    completions = state.completions,
                                    strengthSessions = state.strengthSessions,
                                    strengthSetLogs = state.strengthSetLogs,
                                    exerciseNotes = state.exerciseNotes,
                                    cardioSessions = state.cardioSessions
                                )
                                val clipboard = context.getSystemService(ClipboardManager::class.java)
                                clipboard?.setPrimaryClip(ClipData.newPlainText("Workout history", report))
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(
                                        if (clipboard != null) "History copied" else "Clipboard unavailable"
                                    )
                                }
                            },
                            enabled = state.hasAnyHistory && !state.storageUnavailable
                        ) { Text("Copy history") }
                    }
                    PrimaryTabRow(selectedTabIndex = selectedTab.ordinal) {
                        Tab(
                            selected = selectedTab == AppTab.SNACKS,
                            onClick = { selectedTab = AppTab.SNACKS },
                            text = { Text("Snacks") }
                        )
                        Tab(
                            selected = selectedTab == AppTab.STRENGTH,
                            onClick = { selectedTab = AppTab.STRENGTH },
                            text = {
                                Text(
                                    if (state.activeStrength != null) "Strength \u2022" else "Strength"
                                )
                            }
                        )
                        Tab(
                            selected = selectedTab == AppTab.CARDIO,
                            onClick = { selectedTab = AppTab.CARDIO },
                            text = { Text("Cardio") }
                        )
                    }
                }
            }
        }
    ) { padding ->
        when (selectedTab) {
            AppTab.SNACKS -> {
                val zone = ZoneId.systemDefault()
                val recentNotes = remember(state.exerciseNotes, exercise.id) {
                    state.exerciseNotes.filter { it.exerciseId == exercise.id }
                }
                val todayNoteCount = remember(recentNotes, state.workoutDay) {
                    recentNotes.count {
                        workoutDate(Instant.ofEpochMilli(it.createdAt).atZone(zone)) == state.workoutDay
                    }
                }
                ExerciseScreen(
                    exercise = exercise,
                    superSaiyan = state.superSaiyanUnlocked,
                    canUndo = state.completions.isNotEmpty() && !state.storageUnavailable,
                    storageUnavailable = state.storageUnavailable,
                    recentNotes = recentNotes,
                    todayNoteCount = todayNoteCount,
                    onComplete = vm::complete,
                    onUndo = vm::undo,
                    onAddNote = { note ->
                        saveExerciseNote(exercise.id, exercise.name, note, null, "")
                    },
                    modifier = Modifier.padding(padding)
                )
            }
            AppTab.STRENGTH -> StrengthTabScreen(
                state = state,
                onStartSession = vm::startStrengthSession,
                onBeginWorkingSets = vm::beginStrengthWorkingSets,
                onRecordSet = vm::recordStrengthSet,
                onUndoSet = vm::undoStrengthSet,
                onAbandonSession = vm::abandonStrengthSession,
                onFinishSession = vm::finishStrengthSession,
                onAddExerciseNote = saveExerciseNote,
                modifier = Modifier.padding(padding)
            )
            AppTab.CARDIO -> CardioTabScreen(
                state = state,
                onRefreshHealthConnect = vm::refreshHealthConnect,
                onSyncHealthConnect = vm::syncHealthConnect,
                onUpdateSessionDetails = vm::updateCardioDetails,
                onAddManualSession = vm::addManualCardioSession,
                onDeleteSession = vm::deleteCardioSession,
                modifier = Modifier.padding(padding)
            )
        }
    }

    state.pendingTransformation?.let { celebration ->
        TransformationSplash(
            celebration = celebration,
            onDismiss = vm::dismissTransformation
        )
    }
}

@Composable
private fun ExerciseScreen(
    exercise: Exercise,
    superSaiyan: Boolean,
    canUndo: Boolean,
    storageUnavailable: Boolean,
    recentNotes: List<ExerciseNote>,
    todayNoteCount: Int,
    onComplete: (Int) -> Unit,
    onUndo: () -> Unit,
    onAddNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var submitting by remember(exercise.id) { mutableStateOf(false) }
    var showNoteDialog by rememberSaveable(exercise.id) { mutableStateOf(false) }
    val amounts = exercise.recordingAmounts()
    val instructionsScrollState = rememberScrollState()
    LaunchedEffect(exercise.id) { instructionsScrollState.scrollTo(0) }

    if (showNoteDialog) {
        ExerciseNoteDialog(
            exerciseName = exercise.name,
            recentNotes = recentNotes,
            onDismiss = { showNoteDialog = false },
            onSave = { note ->
                showNoteDialog = false
                onAddNote(note)
            }
        )
    }

    Column(modifier.fillMaxSize().padding(24.dp)) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(instructionsScrollState),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Text(exercise.name, style = MaterialTheme.typography.displaySmall)
                Text("Target  ${exercise.target}", style = MaterialTheme.typography.titleMedium)
                MovementDiagram(exercise, superSaiyan)
                Text(exercise.description, style = MaterialTheme.typography.bodyLarge)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(exercise.unit.inputLabel(), style = MaterialTheme.typography.titleMedium)
                Text("Tap a number to record and move on, or 0 to skip", style = MaterialTheme.typography.bodyMedium)
            }
            amounts.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { amount ->
                        FilledTonalButton(
                            onClick = {
                                if (!submitting && !storageUnavailable) {
                                    submitting = true
                                    onComplete(amount)
                                }
                            },
                            enabled = !storageUnavailable && !submitting,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp).semantics {
                                contentDescription = exercise.recordingActionDescription(amount)
                            }
                        ) {
                            Text(amount.toString(), style = MaterialTheme.typography.titleLarge)
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (storageUnavailable) {
                Text(
                    "Your saved history couldn't be opened. Hyperbolic Time Chamber will stay open, but recording is unavailable. Try restarting the app.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onUndo, enabled = canUndo) { Text("Undo last") }
            OutlinedButton(
                onClick = { showNoteDialog = true },
                enabled = !storageUnavailable,
                modifier = Modifier.semantics {
                    contentDescription = "Add note for ${exercise.name}"
                }
            ) {
                Text(if (todayNoteCount > 0) "Add note ($todayNoteCount)" else "Add note")
            }
        }
    }
}
