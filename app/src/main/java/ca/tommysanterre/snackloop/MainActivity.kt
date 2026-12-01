package ca.tommysanterre.snackloop

import android.app.PictureInPictureParams
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.core.net.toUri
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

private enum class AppTab { SNACKS, STRENGTH, CARDIO }

class MainActivity : ComponentActivity() {
    private lateinit var mainViewModel: MainViewModel
    private var inPipMode by mutableStateOf(false)
    private var restTimerRunning by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mainViewModel = ViewModelProvider(this)[MainViewModel::class.java]
        if (savedInstanceState == null) {
            handleInstallResultIntent(intent)
        }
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
                    vm = mainViewModel,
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleInstallResultIntent(intent)
    }

    private fun handleInstallResultIntent(intent: Intent?) {
        val result = parsePackageInstallResult(intent) ?: return
        intent?.action = null
        if (result is PackageInstallResult.PendingUserAction) {
            val confirmIntent = result.confirmIntent
            if (confirmIntent != null) {
                try {
                    startActivity(confirmIntent)
                    mainViewModel.onPackageInstallResult(result)
                } catch (_: ActivityNotFoundException) {
                    mainViewModel.onPackageInstallResult(
                        PackageInstallResult.Failure(
                            sessionId = result.sessionId,
                            status = -1,
                            message = "Android couldn't open the update installer."
                        )
                    )
                }
            } else {
                mainViewModel.onPackageInstallResult(
                    PackageInstallResult.Failure(
                        sessionId = result.sessionId,
                        status = -1,
                        message = "Android couldn't open the update installer."
                    )
                )
            }
        } else {
            mainViewModel.onPackageInstallResult(result)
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
    val updateState by vm.updateState.collectAsState()
    val updateMessage by vm.updateMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        vm.onInstallPermissionResult()
    }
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

    val openReleasePage: (String) -> Unit = { releaseUrl ->
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, releaseUrl.toUri()))
        } catch (_: ActivityNotFoundException) {
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("No browser found to open the release")
            }
        }
    }

    LaunchedEffect(Unit) {
        vm.checkForAppUpdate()
    }

    LaunchedEffect(updateMessage) {
        val message = updateMessage ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarHostState.showSnackbar(message)
        vm.consumeUpdateMessage()
    }

    LaunchedEffect(updateState) {
        val available = updateState as? AppUpdateUiState.Available ?: return@LaunchedEffect
        val update = available.update
        val result = snackbarHostState.showSnackbar(
            message = "New version ${update.version} available",
            actionLabel = if (update.canInstallInApp) "Update" else "View release",
            withDismissAction = true,
            duration = SnackbarDuration.Indefinite
        )
        if (result == SnackbarResult.ActionPerformed) {
            if (update.canInstallInApp) {
                vm.requestAppUpdate(update)
            } else {
                vm.dismissUpdatePrompt()
                openReleasePage(update.releaseUrl)
            }
        } else {
            vm.dismissUpdatePrompt()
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

    AppUpdateDialog(
        updateState = updateState,
        onOpenInstallPermissionSettings = { update ->
            vm.onInstallPermissionSettingsOpened(update)
            try {
                unknownSourcesLauncher.launch(unknownSourcesSettingsIntent(context))
            } catch (_: ActivityNotFoundException) {
                vm.dismissUpdatePrompt()
                openReleasePage(update.releaseUrl)
            }
        },
        onRetry = vm::requestAppUpdate,
        onCancel = vm::cancelAppUpdate,
        onDismiss = vm::dismissUpdatePrompt,
        onOpenReleasePage = { releaseUrl ->
            vm.dismissUpdatePrompt()
            openReleasePage(releaseUrl)
        }
    )
}

@Composable
private fun AppUpdateDialog(
    updateState: AppUpdateUiState,
    onOpenInstallPermissionSettings: (AvailableUpdate) -> Unit,
    onRetry: (AvailableUpdate) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onOpenReleasePage: (String) -> Unit
) {
    when (updateState) {
        AppUpdateUiState.Idle,
        is AppUpdateUiState.Available -> Unit

        is AppUpdateUiState.PermissionNeeded -> {
            val update = updateState.update
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Allow app updates") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (updateState.retryAfterSettings) {
                                "Install permission is still turned off. Enable \"Allow from this source\" in Settings to install ${update.version} directly."
                            } else {
                                "Android needs one-time permission for Hyperbolic Time Chamber to install updates directly. Enable \"Allow from this source\", then return here to install ${update.version}."
                            }
                        )
                        TextButton(
                            onClick = { onOpenReleasePage(update.releaseUrl) },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Or open GitHub release page")
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { onOpenInstallPermissionSettings(update) }) {
                        Text("Open settings")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                }
            )
        }

        is AppUpdateUiState.Downloading -> {
            val total = updateState.totalBytes?.takeIf { it > 0L }
            val progress = total?.let { (updateState.downloadedBytes.toFloat() / it.toFloat()).coerceIn(0f, 1f) }
            val statusText = if (total != null && progress != null) {
                val percent = (progress * 100).toInt()
                "Downloading… ${formatBytes(updateState.downloadedBytes)} / ${formatBytes(total)} ($percent%)"
            } else if (updateState.downloadedBytes > 0L) {
                "Downloading… ${formatBytes(updateState.downloadedBytes)}"
            } else {
                "Connecting…"
            }
            AlertDialog(
                onDismissRequest = {},
                title = { Text("Updating to ${updateState.update.version}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        Text(statusText, style = MaterialTheme.typography.bodyMedium)
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = onCancel) {
                        Text("Cancel")
                    }
                }
            )
        }

        is AppUpdateUiState.Staging -> {
            AlertDialog(
                onDismissRequest = {},
                title = { Text("Updating to ${updateState.update.version}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text("Preparing update…", style = MaterialTheme.typography.bodyMedium)
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = onCancel) {
                        Text("Cancel")
                    }
                }
            )
        }

        is AppUpdateUiState.AwaitingConfirmation -> {
            AlertDialog(
                onDismissRequest = {},
                title = { Text("Updating to ${updateState.update.version}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            "Confirm the update in Android's prompt to finish installing.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = onCancel) {
                        Text("Cancel")
                    }
                }
            )
        }

        is AppUpdateUiState.Failed -> {
            val update = updateState.update
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Update failed") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(updateState.message)
                        TextButton(
                            onClick = { onOpenReleasePage(update.releaseUrl) },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Open release page")
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { onRetry(update) }) {
                        Text("Try again")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            )
        }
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
