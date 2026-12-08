package ca.tommysanterre.snackloop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun ArchiveSyncDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(false) }
    var existing by remember { mutableStateOf<ArchiveConnection?>(null) }
    var address by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var addressError by remember { mutableStateOf<String?>(null) }
    var tokenError by remember { mutableStateOf<String?>(null) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(context) {
        val stored = withContext(Dispatchers.IO) { ArchiveSync.connection(context) }
        existing = stored
        address = stored?.origin.orEmpty()
        loaded = true
    }

    val summary by remember(context) {
        ArchiveSync.summaryFlow(context)
    }.collectAsState(initial = null)

    val controlsEnabled = loaded && !saving
    val hasUnsavedEdits = existing != null &&
        (address.trim() != existing?.origin || token.trim().isNotEmpty())

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("Workout sync") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Sync past and future Strength, Cardio, and Snack workouts to your private archive when it’s reachable.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                summary?.let { currentSummary ->
                    ArchiveSyncStatusBanner(currentSummary)
                }
                OutlinedTextField(
                    value = address,
                    onValueChange = {
                        address = it
                        addressError = null
                        saveError = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = addressError != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    label = { Text("Private HTTPS address") },
                    placeholder = { Text("https://workouts.home.delkai.com") },
                    supportingText = {
                        Text(
                            addressError
                                ?: "HTTPS origin only, e.g. https://workouts.home.delkai.com"
                        )
                    },
                    enabled = controlsEnabled
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = {
                        token = it
                        tokenError = null
                        saveError = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = tokenError != null,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    label = { Text("Upload token") },
                    placeholder = { Text("32–128 characters") },
                    supportingText = {
                        Text(
                            tokenError ?: if (existing != null) {
                                "Leave blank to keep current token (32–128 chars: A–Z, a–z, 0–9, -, _)."
                            } else {
                                "32–128 chars (A–Z, a–z, 0–9, -, _)."
                            }
                        )
                    },
                    enabled = controlsEnabled
                )
                if (saveError != null) {
                    Text(
                        text = saveError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (existing != null) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                saving = true
                                saveError = null
                                scope.launch {
                                    val scheduled = withContext(Dispatchers.IO) { ArchiveSync.syncNow(context) }
                                    if (!scheduled) {
                                        saveError = "Save your archive address and token to sync."
                                    }
                                    saving = false
                                }
                            },
                            enabled = controlsEnabled && !hasUnsavedEdits,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.size(6.dp))
                            Text("Sync now")
                        }
                        TextButton(
                            onClick = {
                                saving = true
                                scope.launch {
                                    withContext(Dispatchers.IO) { ArchiveSync.disable(context) }
                                    onDismiss()
                                }
                            },
                            enabled = controlsEnabled,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Turn off sync", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when (val validation = ArchiveConnection.validate(address, token, existing)) {
                        is ArchiveConnectionValidation.Invalid -> {
                            addressError = validation.addressError
                            tokenError = validation.tokenError
                        }
                        is ArchiveConnectionValidation.Valid -> {
                            addressError = null
                            tokenError = null
                            saveError = null
                            saving = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        ArchiveSync.save(context, validation.connection)
                                    }
                                    onDismiss()
                                } catch (_: IOException) {
                                    saveError = "Couldn’t save the archive settings. Try again."
                                    saving = false
                                }
                            }
                        }
                    }
                },
                enabled = controlsEnabled,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Save and sync") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ArchiveSyncStatusBanner(summary: ArchiveSyncSummary) {
    val chamber = ChamberTheme.extended
    val (container, content, border, icon) = when (summary.visualState) {
        ArchiveSyncVisualState.SYNCED -> Quad(
            chamber.readySurface,
            chamber.onReadySurface,
            chamber.onReadySurface.copy(alpha = 0.22f),
            AppIcons.CloudCheck
        )
        ArchiveSyncVisualState.FAILED -> Quad(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
            AppIcons.AlertTriangle
        )
        ArchiveSyncVisualState.PENDING -> Quad(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
            AppIcons.Sync
        )
        ArchiveSyncVisualState.OFF -> Quad(
            MaterialTheme.colorScheme.surfaceContainer,
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.outlineVariant,
            AppIcons.CloudOff
        )
    }
    Surface(
        color = container,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = summary.statusMessage,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = content
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
