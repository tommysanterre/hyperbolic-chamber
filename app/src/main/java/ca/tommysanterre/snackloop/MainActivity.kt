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
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

private enum class AppTab(val label: String) {
    SNACKS("Snacks"),
    STRENGTH("Strength"),
    CARDIO("Cardio");

    fun icon(): ImageVector = when (this) {
        SNACKS -> AppIcons.Mobility
        STRENGTH -> AppIcons.Dumbbell
        CARDIO -> AppIcons.HeartPulse
    }
}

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
    val databaseGate by vm.databaseGate.collectAsState()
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
    var showArchiveSettings by rememberSaveable { mutableStateOf(false) }
    val tabStates = rememberSaveableStateHolder()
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

    val copyRecoveryLog: () -> Unit = {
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
                if (clipboard != null) "Workout log copied" else "Clipboard unavailable"
            )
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

    val isDatabaseReady = databaseGate is DatabaseGateState.Ready
    val lifecycleOwner = LocalLifecycleOwner.current
    val appContext = context.applicationContext
    val syncSummary by remember(appContext) {
        ArchiveSync.summaryFlow(appContext)
    }.collectAsState(
        initial = ArchiveSyncSummary(
            visualState = ArchiveSyncVisualState.OFF,
            statusMessage = "Workout sync is off",
            lastSyncedAtMs = null
        )
    )

    LaunchedEffect(isDatabaseReady) {
        if (isDatabaseReady) {
            vm.checkForAppUpdate()
        }
    }

    LaunchedEffect(isDatabaseReady, updateMessage) {
        if (!isDatabaseReady) return@LaunchedEffect
        val message = updateMessage ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarHostState.showSnackbar(message)
        vm.consumeUpdateMessage()
    }

    LaunchedEffect(appContext, lifecycleOwner, isDatabaseReady) {
        if (!isDatabaseReady) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            ArchiveSync.statusChanges(appContext).collect {
                val failureMessage = withContext(Dispatchers.IO) {
                    ArchiveSync.takeFailureMessage(appContext)
                } ?: return@collect
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = failureMessage,
                    actionLabel = "Open",
                    withDismissAction = true,
                    duration = SnackbarDuration.Long
                )
                if (result == SnackbarResult.ActionPerformed) {
                    showArchiveSettings = true
                }
            }
        }
    }

    when (val gate = databaseGate) {
        DatabaseGateState.Loading -> {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize()
            ) {}
            return
        }
        is DatabaseGateState.WipeRequired -> {
            DatabaseResetScreen(
                pending = gate.pending,
                onLogExported = vm::markPendingWipeLogExported,
                onConfirmWipe = vm::confirmDatabaseWipe
            )
            return
        }
        DatabaseGateState.Ready -> Unit
    }

    if (isInPictureInPictureMode) {
        RestTimerPipScreen(restTimer = restTimer)
        return
    }

    val subtitle = when (selectedTab) {
        AppTab.SNACKS -> when (state.snacksCompletedToday) {
            0 -> "Mobility & posture breaks"
            1 -> "1 snack today"
            else -> "${state.snacksCompletedToday} snacks today"
        }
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
    }

    val availableUpdate = (updateState as? AppUpdateUiState.Available)?.update
    val hasBottomFooter = selectedTab == AppTab.SNACKS ||
        (selectedTab == AppTab.STRENGTH && state.activeStrength != null && !state.activeStrength!!.isReadyToFinish)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (hasBottomFooter) 64.dp else 0.dp)
                )
            },
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ChamberTopBar(
                        subtitle = subtitle,
                        superSaiyan = state.superSaiyanUnlocked && selectedTab == AppTab.STRENGTH,
                        syncSummary = syncSummary,
                        onArchiveSettings = { showArchiveSettings = true }
                    )
                    if (availableUpdate != null) {
                        UpdateAvailableBanner(
                            update = availableUpdate,
                            onAction = {
                                if (availableUpdate.canInstallInApp) {
                                    vm.requestAppUpdate(availableUpdate)
                                } else {
                                    vm.dismissUpdatePrompt()
                                    openReleasePage(availableUpdate.releaseUrl)
                                }
                            },
                            onDismiss = vm::dismissUpdatePrompt
                        )
                    }
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    ChamberBottomNavBar(
                        selectedTab = selectedTab,
                        hasActiveStrength = state.activeStrength != null,
                        onSelectTab = { selectedTab = it }
                    )
                }
            }
        ) { padding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (useNavRail) {
                    ChamberNavigationRail(
                        selectedTab = selectedTab,
                        hasActiveStrength = state.activeStrength != null,
                        onSelectTab = { selectedTab = it }
                    )
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)

                    when (selectedTab) {
                        AppTab.SNACKS -> tabStates.SaveableStateProvider(AppTab.SNACKS.name) {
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
                                canUndo = state.completions.isNotEmpty() && !state.storageUnavailable,
                                storageUnavailable = state.storageUnavailable,
                                recentNotes = recentNotes,
                                todayNoteCount = todayNoteCount,
                                onComplete = vm::complete,
                                onUndo = vm::undo,
                                onAddNote = { note ->
                                    saveExerciseNote(exercise.id, exercise.name, note, null, "")
                                },
                                modifier = contentModifier
                            )
                        }
                        AppTab.STRENGTH -> tabStates.SaveableStateProvider(AppTab.STRENGTH.name) {
                            StrengthTabScreen(
                                state = state,
                                onStartSession = vm::startStrengthSession,
                                onBeginWorkingSets = vm::beginStrengthWorkingSets,
                                onRecordSet = vm::recordStrengthSet,
                                onUndoSet = vm::undoStrengthSet,
                                onAbandonSession = vm::abandonStrengthSession,
                                onFinishSession = vm::finishStrengthSession,
                                onAddExerciseNote = saveExerciseNote,
                                modifier = contentModifier
                            )
                        }
                        AppTab.CARDIO -> CardioTabScreen(
                            state = state,
                            onRefreshHealthConnect = vm::refreshHealthConnect,
                            onSyncHealthConnect = vm::syncHealthConnect,
                            onUpdateSessionDetails = vm::updateCardioDetails,
                            onAddManualSession = vm::addManualCardioSession,
                            onDeleteSession = vm::deleteCardioSession,
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }

    state.pendingTransformation?.let { celebration ->
        TransformationSplash(
            celebration = celebration,
            onDismiss = vm::dismissTransformation
        )
    }

    if (showArchiveSettings) ArchiveSyncDialog(onDismiss = { showArchiveSettings = false })

    AppUpdateDialog(
        updateState = updateState,
        canCopyHistory = state.hasAnyHistory && !state.storageUnavailable,
        onCopyHistory = copyRecoveryLog,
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
@OptIn(ExperimentalMaterial3Api::class)
private fun ChamberTopBar(
    subtitle: String,
    superSaiyan: Boolean,
    syncSummary: ArchiveSyncSummary,
    onArchiveSettings: () -> Unit
) {
    val chamber = ChamberTheme.extended
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(TopAppBarDefaults.windowInsets)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = "Hyperbolic Time Chamber",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (superSaiyan) {
                            Icon(
                                imageVector = AppIcons.Spark,
                                contentDescription = "Super Saiyan unlocked",
                                tint = chamber.kiGold,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                WorkoutSyncTopBarButton(
                    summary = syncSummary,
                    onClick = onArchiveSettings
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun WorkoutSyncTopBarButton(
    summary: ArchiveSyncSummary,
    onClick: () -> Unit
) {
    val chamber = ChamberTheme.extended
    val containerColor = when (summary.visualState) {
        ArchiveSyncVisualState.SYNCED -> chamber.readySurface
        ArchiveSyncVisualState.FAILED -> MaterialTheme.colorScheme.errorContainer
        ArchiveSyncVisualState.PENDING -> MaterialTheme.colorScheme.primaryContainer
        ArchiveSyncVisualState.OFF -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = when (summary.visualState) {
        ArchiveSyncVisualState.SYNCED -> chamber.onReadySurface
        ArchiveSyncVisualState.FAILED -> MaterialTheme.colorScheme.onErrorContainer
        ArchiveSyncVisualState.PENDING -> MaterialTheme.colorScheme.onPrimaryContainer
        ArchiveSyncVisualState.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = when (summary.visualState) {
        ArchiveSyncVisualState.SYNCED -> chamber.onReadySurface.copy(alpha = 0.22f)
        ArchiveSyncVisualState.FAILED -> MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
        ArchiveSyncVisualState.PENDING -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        ArchiveSyncVisualState.OFF -> MaterialTheme.colorScheme.outlineVariant
    }
    val icon = when (summary.visualState) {
        ArchiveSyncVisualState.SYNCED -> AppIcons.CloudCheck
        ArchiveSyncVisualState.FAILED -> AppIcons.AlertTriangle
        ArchiveSyncVisualState.PENDING -> AppIcons.Sync
        ArchiveSyncVisualState.OFF -> AppIcons.CloudOff
    }
    val label = when (summary.visualState) {
        ArchiveSyncVisualState.SYNCED -> "Synced"
        ArchiveSyncVisualState.FAILED -> "Sync failed"
        ArchiveSyncVisualState.PENDING -> "Sync pending"
        ArchiveSyncVisualState.OFF -> "Workout sync"
    }
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(role = Role.Button, onClickLabel = "Open sync settings", onClick = onClick)
            .semantics {
                contentDescription = "Workout sync"
                stateDescription = summary.statusMessage
            }
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = containerColor,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, borderColor)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = label,
                    modifier = Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun UpdateAvailableBanner(
    update: AvailableUpdate,
    onAction: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AppIcons.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "New version ${update.version} available",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                TextButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (update.canInstallInApp) "Update" else "View",
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = "Dismiss update notice",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun ChamberBottomNavBar(
    selectedTab: AppTab,
    hasActiveStrength: Boolean,
    onSelectTab: (AppTab) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp
        ) {
            AppTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                val showActiveDot = tab == AppTab.STRENGTH && hasActiveStrength
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    icon = {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = tab.icon(),
                                contentDescription = tab.label,
                                modifier = Modifier.size(22.dp)
                            )
                            if (showActiveDot) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(ChamberTheme.extended.kiGold)
                                )
                            }
                        }
                    },
                    label = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}

@Composable
private fun ChamberNavigationRail(
    selectedTab: AppTab,
    hasActiveStrength: Boolean,
    onSelectTab: (AppTab) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxHeight()
    ) {
        Spacer(Modifier.height(12.dp))
        AppTab.entries.forEach { tab ->
            val selected = selectedTab == tab
            val showActiveDot = tab == AppTab.STRENGTH && hasActiveStrength
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            imageVector = tab.icon(),
                            contentDescription = tab.label,
                            modifier = Modifier.size(22.dp)
                        )
                        if (showActiveDot) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(ChamberTheme.extended.kiGold)
                            )
                        }
                    }
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
private fun AppUpdateDialog(
    updateState: AppUpdateUiState,
    canCopyHistory: Boolean,
    onCopyHistory: () -> Unit,
    onOpenInstallPermissionSettings: (AvailableUpdate) -> Unit,
    onRetry: (AvailableUpdate) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onOpenReleasePage: (String) -> Unit
) {
    val dialogContainer = MaterialTheme.colorScheme.surfaceContainerLow
    when (updateState) {
        AppUpdateUiState.Idle,
        is AppUpdateUiState.Available -> Unit

        is AppUpdateUiState.PermissionNeeded -> {
            val update = updateState.update
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = dialogContainer,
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
                containerColor = dialogContainer,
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
                        Text(
                            statusText,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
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

        is AppUpdateUiState.Staging -> {
            AlertDialog(
                onDismissRequest = {},
                containerColor = dialogContainer,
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
                containerColor = dialogContainer,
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
            var copiedLog by remember(updateState) { mutableStateOf(false) }
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = dialogContainer,
                title = { Text("Update failed") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(updateState.message)
                        if (updateState.offerLogExport && canCopyHistory) {
                            OutlinedButton(
                                onClick = {
                                    onCopyHistory()
                                    copiedLog = true
                                },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = if (copiedLog) AppIcons.Check else AppIcons.Copy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.size(6.dp))
                                Text(if (copiedLog) "Log copied" else "Copy log")
                            }
                        }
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
    canUndo: Boolean,
    storageUnavailable: Boolean,
    recentNotes: List<ExerciseNote>,
    todayNoteCount: Int,
    onComplete: (Int) -> Unit,
    onUndo: () -> Unit,
    onAddNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reduceMotion = remember(context) { isReduceMotionEnabled(context) }
    var submitting by remember(exercise.id) { mutableStateOf(false) }
    var showNoteDialog by rememberSaveable(exercise.id) { mutableStateOf(false) }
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

    Column(modifier = modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = exercise,
            transitionSpec = {
                val duration = if (reduceMotion) 0 else 180
                fadeIn(tween(duration)) togetherWith fadeOut(tween(duration / 2))
            },
            label = "snack_exercise_transition",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { current ->
            val isHold = current.unit == UnitType.SECONDS
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(instructionsScrollState)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = current.name,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusPill(
                        text = "Target  ${current.target}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                if (!isHold) MovementDiagram(current, superSaiyan = false)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = current.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MovementVideoButton(current.video)
                }

                key(current.id) {
                    MovementRecording(
                        exerciseId = current.id,
                        unit = current.unit,
                        manualHint = "Tap an amount to log and advance, or 0 to skip",
                        amounts = current.recordingAmounts(),
                        enabled = current.id == exercise.id && !storageUnavailable && !submitting,
                        actionDescription = current::recordingActionDescription,
                        onRecord = { amount ->
                            if (current.id == exercise.id && !submitting && !storageUnavailable) {
                                submitting = true
                                onComplete(amount)
                            }
                        }
                    )
                }

                if (isHold) MovementDiagram(current, superSaiyan = false)

                if (storageUnavailable) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Your saved history couldn't be opened. Hyperbolic Time Chamber will stay open, but recording is unavailable. Try restarting the app.",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = AppIcons.Undo,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.size(6.dp))
                Text("Undo last")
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
                Icon(
                    imageVector = AppIcons.Note,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.size(6.dp))
                Text(if (todayNoteCount > 0) "Note ($todayNoteCount)" else "Add note")
            }
        }
    }
}
