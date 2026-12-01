package ca.tommysanterre.snackloop

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CardioDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", Locale.getDefault())

@Composable
fun CardioTabScreen(
    state: UiState,
    onRefreshHealthConnect: (autoSync: Boolean) -> Unit,
    onSyncHealthConnect: () -> Unit,
    onUpdateSessionDetails: (Long, String, String, String, String) -> Unit,
    onAddManualSession: (String, Int, Int?, String, String, String, String) -> Unit,
    onDeleteSession: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var showGuide by rememberSaveable(state.cardioSessions.isEmpty()) {
        mutableStateOf(state.cardioSessions.isEmpty())
    }
    var showManualDialog by rememberSaveable { mutableStateOf(false) }
    var editingSession by remember { mutableStateOf<CardioSession?>(null) }
    var deletingSession by remember { mutableStateOf<CardioSession?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        val hasCore = granted.containsAll(HealthConnectCardioSync.corePermissions)
        onRefreshHealthConnect(hasCore)
    }

    LaunchedEffect(Unit) {
        onRefreshHealthConnect(true)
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
                text = "30-Minute Treadmill Cardio",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (state.cardioSessions.isEmpty()) {
                    "1×/week Zone 2 incline walk on ProForm 765i, tracked automatically from your watch."
                } else {
                    val count = state.cardioSessions.size
                    val label = if (count == 1) "1 session logged" else "$count sessions logged"
                    val latestBpm = state.cardioSessions.firstOrNull()?.avgBpm
                    if (latestBpm != null) "$label · Last avg $latestBpm bpm" else label
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        HealthConnectCard(
            hc = state.healthConnect,
            storageUnavailable = state.storageUnavailable,
            onConnect = {
                permissionLauncher.launch(HealthConnectCardioSync.requestedPermissions)
            },
            onSync = onSyncHealthConnect,
            onInstallProvider = {
                try {
                    context.startActivity(HealthConnectCardioSync.providerInstallIntent())
                } catch (_: ActivityNotFoundException) {
                    // Play Store unavailable; user can fall back to manual logging.
                }
            }
        )

        ChamberSectionCard(contentPadding = PaddingValues(0.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { showGuide = !showGuide }
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ProForm 765i Zone 2 Protocol",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = if (showGuide) AppIcons.ChevronUp else AppIcons.ChevronDown,
                        contentDescription = if (showGuide) "Hide protocol" else "Show protocol",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (showGuide) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Weeks 1–4 · Steady Zone 2",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProtocolStepLine("5 min warm-up: flat (0–1%), easy walk")
                        ProtocolStepLine("20 min main: brisk incline walk in your watch's Zone 2 (short-sentence talk test, no handrails)")
                        ProtocolStepLine("5 min cooldown: flat easy walk + brief hip-flexor & calf stretch")
                    }
                    Text(
                        text = "Week 5+ · Optional Intervals",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Alternate weekly with 4 × (3 min brisk climb + 2 min easy flat walk) inside the 20-min main block. If BPM drifts above Zone 2 late in a steady walk, drop incline 1%.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Saved Sessions",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedButton(
                onClick = { showManualDialog = true },
                enabled = !state.storageUnavailable,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(AppIcons.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Log manually")
            }
        }

        if (state.storageUnavailable) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Your saved history couldn't be opened. Recording and syncing are unavailable right now.",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else if (state.cardioSessions.isEmpty()) {
            ChamberSectionCard {
                Text(
                    text = "No cardio sessions yet",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Finish a Treadmill or Walking workout on your Galaxy Watch5 and open this tab to import duration and BPM automatically, or tap Log manually.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                state.cardioSessions.forEach { session ->
                    CardioSessionCard(
                        session = session,
                        onEditDetails = { editingSession = session },
                        onDelete = { deletingSession = session }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    editingSession?.let { session ->
        EditCardioDetailsDialog(
            session = session,
            onDismiss = { editingSession = null },
            onSave = { speed, incline, effort, note ->
                onUpdateSessionDetails(session.id, speed, incline, effort, note)
                editingSession = null
            }
        )
    }

    if (showManualDialog) {
        val lastSession = state.cardioSessions.firstOrNull()
        ManualCardioDialog(
            initialSpeed = lastSession?.speedSetting.orEmpty(),
            initialIncline = lastSession?.inclinePercent.orEmpty(),
            onDismiss = { showManualDialog = false },
            onSave = { activityType, durationMin, avgBpm, speed, incline, effort, note ->
                onAddManualSession(activityType, durationMin, avgBpm, speed, incline, effort, note)
                showManualDialog = false
            }
        )
    }

    deletingSession?.let { session ->
        AlertDialog(
            onDismissRequest = { deletingSession = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Delete cardio session?") },
            text = {
                Text(
                    if (session.source == CARDIO_SOURCE_HEALTH_CONNECT) {
                        "This removes the session from Hyperbolic Time Chamber (your watch and Samsung Health data remain untouched). Syncing again within 30 days may re-import it."
                    } else {
                        "This permanently removes this manual cardio session from your saved history."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSession(session.id)
                        deletingSession = null
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingSession = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProtocolStepLine(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        BulletDot(modifier = Modifier.padding(top = 7.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HealthConnectCard(
    hc: HealthConnectUiState,
    storageUnavailable: Boolean,
    onConnect: () -> Unit,
    onSync: () -> Unit,
    onInstallProvider: () -> Unit
) {
    ChamberSectionCard {
        when {
            hc.availability == HealthConnectAvailability.AVAILABLE && hc.hasPermissions -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AppIcons.Watch,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Health Connect linked",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = hc.lastSyncMessage ?: "Auto-syncs Watch workouts (last 30 days)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = onSync,
                        enabled = !hc.isSyncing && !storageUnavailable,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (hc.isSyncing) "Syncing…" else "Sync now")
                    }
                }
                if (hc.isSyncing) {
                    LinearProgressIndicator(
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier.fillMaxWidth().height(4.dp)
                    )
                }
            }

            hc.availability == HealthConnectAvailability.AVAILABLE -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Watch,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Sync Galaxy Watch5 automatically",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Pulls Treadmill & Walking duration, avg/max BPM, distance, and calories from Health Connect.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "One-time setup: in Samsung Health, enable Settings → Health Connect, then connect below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onConnect,
                    enabled = !storageUnavailable,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Connect Health Connect")
                }
            }

            hc.availability == HealthConnectAvailability.UPDATE_REQUIRED -> {
                Text(
                    text = "Health Connect update required",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Install or update Health Connect to import Galaxy Watch workouts automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = onInstallProvider,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Update Health Connect")
                }
            }

            else -> {
                Text(
                    text = "Health Connect unavailable",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "This device does not support Health Connect. You can still record treadmill sessions with Log manually below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CardioSessionCard(
    session: CardioSession,
    onEditDetails: () -> Unit,
    onDelete: () -> Unit
) {
    val dateLabel = remember(session.startedAt) {
        Instant.ofEpochMilli(session.startedAt)
            .atZone(ZoneId.systemDefault())
            .format(CardioDateFormatter)
    }
    val bpmText = formatBpmSummary(session.avgBpm, session.maxBpm)
    val distanceText = formatDistanceMeters(session.distanceMeters)
    val caloriesText = session.caloriesKcal?.takeIf { it > 0 }?.let { "$it kcal" }
    val secondaryStats = listOfNotNull(distanceText, caloriesText).joinToString(" · ")
    val treadmillDetails = formatTreadmillDetails(session)
    val hasDetails = treadmillDetails != null || session.note.isNotBlank()
    val isWatch = session.source == CARDIO_SOURCE_HEALTH_CONNECT

    ChamberSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.activityType,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(
                text = if (isWatch) "Watch" else "Manual",
                containerColor = if (isWatch) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (isWatch) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSecondaryContainer,
                icon = if (isWatch) AppIcons.Watch else null
            )
        }

        val primaryLine = buildList {
            add("${session.durationMinutes} min")
            if (bpmText != null) add(bpmText)
        }.joinToString(" · ")
        Text(
            text = primaryLine,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface
        )

        if (secondaryStats.isNotBlank()) {
            Text(
                text = secondaryStats,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (treadmillDetails != null) {
            Text(
                text = treadmillDetails,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (session.note.isNotBlank()) {
            Text(
                text = session.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onEditDetails,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (hasDetails) "Edit treadmill details" else "Add treadmill details")
            }
            TextButton(
                onClick = onDelete,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
private fun EditCardioDetailsDialog(
    session: CardioSession,
    onDismiss: () -> Unit,
    onSave: (speed: String, incline: String, effort: String, note: String) -> Unit
) {
    var speed by remember(session.id) { mutableStateOf(session.speedSetting) }
    var incline by remember(session.id) { mutableStateOf(session.inclinePercent) }
    var effort by remember(session.id) { mutableStateOf(session.effort) }
    var note by remember(session.id) { mutableStateOf(session.note) }
    var useKmh by remember(session.id) { mutableStateOf(session.speedSetting.contains("km/h")) }
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("Treadmill details") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Incline", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CardioCatalog.inclinePresets.forEach { preset ->
                        FilterChip(
                            selected = incline == preset,
                            onClick = { incline = if (incline == preset) "" else preset },
                            label = { Text(preset) },
                            colors = chipColors
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Speed", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { useKmh = !useKmh }) {
                        Text(if (useKmh) "Switch to mph" else "Switch to km/h")
                    }
                }
                val speedOptions = if (useKmh) CardioCatalog.speedPresetsKmh else CardioCatalog.speedPresetsMph
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    speedOptions.forEach { preset ->
                        FilterChip(
                            selected = speed == preset,
                            onClick = { speed = if (speed == preset) "" else preset },
                            label = { Text(preset) },
                            colors = chipColors
                        )
                    }
                }

                Text("Effort / Talk Test", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CardioCatalog.effortPresets.forEach { preset ->
                        FilterChip(
                            selected = effort == preset,
                            onClick = { effort = if (effort == preset) "" else preset },
                            label = { Text(preset) },
                            colors = chipColors
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    placeholder = { Text("e.g. Steady talk test, dropped 1% at min 22") },
                    singleLine = false,
                    maxLines = 3,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(speed, incline, effort, note.trim()) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
private fun ManualCardioDialog(
    initialSpeed: String,
    initialIncline: String,
    onDismiss: () -> Unit,
    onSave: (
        activityType: String,
        durationMinutes: Int,
        avgBpm: Int?,
        speed: String,
        incline: String,
        effort: String,
        note: String
    ) -> Unit
) {
    var activityType by remember { mutableStateOf("Treadmill") }
    var durationMinutes by remember { mutableIntStateOf(30) }
    var bpmText by remember { mutableStateOf("") }
    var speed by remember { mutableStateOf(initialSpeed) }
    var incline by remember { mutableStateOf(initialIncline) }
    var effort by remember { mutableStateOf("Zone 2") }
    var note by remember { mutableStateOf("") }
    var useKmh by remember { mutableStateOf(initialSpeed.contains("km/h")) }
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("Log cardio manually") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Activity", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CardioCatalog.activityTypes.forEach { option ->
                        FilterChip(
                            selected = activityType == option,
                            onClick = { activityType = option },
                            label = { Text(option) },
                            colors = chipColors
                        )
                    }
                }

                Text("Duration (min)", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CardioCatalog.durationPresets.forEach { mins ->
                        FilterChip(
                            selected = durationMinutes == mins,
                            onClick = { durationMinutes = mins },
                            label = { Text("$mins") },
                            colors = chipColors
                        )
                    }
                }

                OutlinedTextField(
                    value = bpmText,
                    onValueChange = { input -> bpmText = input.filter { it.isDigit() }.take(3) },
                    label = { Text("Avg BPM (optional)") },
                    placeholder = { Text("e.g. 132") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Incline (optional)", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CardioCatalog.inclinePresets.forEach { preset ->
                        FilterChip(
                            selected = incline == preset,
                            onClick = { incline = if (incline == preset) "" else preset },
                            label = { Text(preset) },
                            colors = chipColors
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Speed (optional)", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { useKmh = !useKmh }) {
                        Text(if (useKmh) "Switch to mph" else "Switch to km/h")
                    }
                }
                val speedOptions = if (useKmh) CardioCatalog.speedPresetsKmh else CardioCatalog.speedPresetsMph
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    speedOptions.forEach { preset ->
                        FilterChip(
                            selected = speed == preset,
                            onClick = { speed = if (speed == preset) "" else preset },
                            label = { Text(preset) },
                            colors = chipColors
                        )
                    }
                }

                Text("Effort", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CardioCatalog.effortPresets.forEach { preset ->
                        FilterChip(
                            selected = effort == preset,
                            onClick = { effort = if (effort == preset) "" else preset },
                            label = { Text(preset) },
                            colors = chipColors
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = false,
                    maxLines = 3,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedBpm = bpmText.toIntOrNull()?.takeIf { it in 30..250 }
                    onSave(activityType, durationMinutes, parsedBpm, speed, incline, effort, note.trim())
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
