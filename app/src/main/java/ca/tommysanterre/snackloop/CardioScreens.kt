package ca.tommysanterre.snackloop

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("30-Minute Treadmill Cardio", style = MaterialTheme.typography.headlineSmall)
            Text(
                if (state.cardioSessions.isEmpty()) {
                    "1×/week Zone 2 incline walk on ProForm 765i, tracked automatically from your watch."
                } else {
                    val count = state.cardioSessions.size
                    val label = if (count == 1) "1 session logged" else "$count sessions logged"
                    val latestBpm = state.cardioSessions.firstOrNull()?.avgBpm
                    if (latestBpm != null) "$label · Last avg $latestBpm bpm" else label
                },
                style = MaterialTheme.typography.bodyMedium,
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

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showGuide = !showGuide }
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "ProForm 765i Zone 2 Protocol",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (showGuide) "Hide" else "Show",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (showGuide) {
                    HorizontalDivider()
                    Text(
                        "Weeks 1–4 (Steady Zone 2):",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "• 5 min warm-up: flat (0–1%), easy walk\n" +
                            "• 20 min main: brisk incline walk in your watch's Zone 2 (short-sentence talk test, no handrails)\n" +
                            "• 5 min cooldown: flat easy walk + brief hip-flexor & calf stretch",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Week 5+ (Optional Intervals):",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Alternate weekly with 4 × (3 min brisk climb + 2 min easy flat walk) inside the 20-min main block. If BPM drifts above Zone 2 late in a steady walk, drop incline 1%.",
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
                "Saved Sessions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            OutlinedButton(
                onClick = { showManualDialog = true },
                enabled = !state.storageUnavailable
            ) {
                Text("Log manually")
            }
        }

        if (state.storageUnavailable) {
            Text(
                "Your saved history couldn't be opened. Recording and syncing are unavailable right now.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        } else if (state.cardioSessions.isEmpty()) {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "No cardio sessions yet",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Finish a Treadmill or Walking workout on your Galaxy Watch5 and open this tab to import duration and BPM automatically, or tap Log manually.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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

        Spacer(Modifier.height(16.dp))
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
private fun HealthConnectCard(
    hc: HealthConnectUiState,
    storageUnavailable: Boolean,
    onConnect: () -> Unit,
    onSync: () -> Unit,
    onInstallProvider: () -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when {
                hc.availability == HealthConnectAvailability.AVAILABLE && hc.hasPermissions -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                "Health Connect linked",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                hc.lastSyncMessage ?: "Auto-syncs Watch workouts (last 30 days)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = onSync,
                            enabled = !hc.isSyncing && !storageUnavailable
                        ) {
                            Text(if (hc.isSyncing) "Syncing…" else "Sync now")
                        }
                    }
                    if (hc.isSyncing) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                hc.availability == HealthConnectAvailability.AVAILABLE -> {
                    Text(
                        "Sync Galaxy Watch5 automatically",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Pulls Treadmill & Walking duration, avg/max BPM, distance, and calories from Health Connect.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "One-time setup: in Samsung Health, enable Settings → Health Connect, then connect below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onConnect,
                        enabled = !storageUnavailable,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Connect Health Connect")
                    }
                }

                hc.availability == HealthConnectAvailability.UPDATE_REQUIRED -> {
                    Text(
                        "Health Connect update required",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Install or update Health Connect to import Galaxy Watch workouts automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = onInstallProvider,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Update Health Connect")
                    }
                }

                else -> {
                    Text(
                        "Health Connect unavailable",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "This device does not support Health Connect. You can still record treadmill sessions with Log manually below.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        session.activityType,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        dateLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (session.source == CARDIO_SOURCE_HEALTH_CONNECT) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ) {
                    Text(
                        text = if (session.source == CARDIO_SOURCE_HEALTH_CONNECT) "Watch" else "Manual",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (session.source == CARDIO_SOURCE_HEALTH_CONNECT) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            val primaryLine = buildList {
                add("${session.durationMinutes} min")
                if (bpmText != null) add(bpmText)
            }.joinToString(" · ")
            Text(
                primaryLine,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium
            )

            if (secondaryStats.isNotBlank()) {
                Text(
                    secondaryStats,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (treadmillDetails != null) {
                Text(
                    treadmillDetails,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (session.note.isNotBlank()) {
                Text(
                    session.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onEditDetails) {
                    Text(if (hasDetails) "Edit treadmill details" else "Add treadmill details")
                }
                TextButton(onClick = onDelete) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Optional Treadmill Details") },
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
                            label = { Text(preset) }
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
                            label = { Text(preset) }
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
                            label = { Text(preset) }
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Cardio Manually") },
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
                            label = { Text(option) }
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
                            label = { Text("$mins") }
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
                            label = { Text(preset) }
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
                            label = { Text(preset) }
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
                            label = { Text(preset) }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = false,
                    maxLines = 3,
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
