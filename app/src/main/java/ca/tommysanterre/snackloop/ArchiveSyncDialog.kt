package ca.tommysanterre.snackloop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
internal fun ArchiveSyncDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(false) }
    var existing by remember { mutableStateOf<ArchiveConnection?>(null) }
    var address by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(context) {
        val stored = withContext(Dispatchers.IO) { ArchiveSync.connection(context) }
        existing = stored
        address = stored?.origin.orEmpty()
        loaded = true
    }

    val lastStatus by remember(context, existing) {
        ArchiveSync.statusChanges(context).map { existing?.let { ArchiveSync.status(context) } }
    }.collectAsState(initial = null)

    val controlsEnabled = loaded && !saving

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("Workout sync") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Sync past and future Strength, Cardio, and Snack workouts to your private archive when it’s reachable.")
                lastStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                OutlinedTextField(
                    value = address,
                    onValueChange = {
                        address = it.trim()
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    label = { Text("Private HTTPS address") },
                    enabled = controlsEnabled
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = {
                        token = it.trim()
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    label = { Text("Upload token") },
                    supportingText = { if (existing != null) Text("Leave blank to keep the token for this address.") },
                    enabled = controlsEnabled
                )
                if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                if (existing != null) {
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
                    ) { Text("Turn off sync") }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val configured = ArchiveConnection.parse(address, token.ifEmpty { existing?.token.orEmpty() })
                    if (configured == null || (token.isEmpty() && configured.origin != existing?.origin)) {
                        error = "Enter a valid HTTPS address and its upload token."
                    } else {
                        saving = true
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { ArchiveSync.save(context, configured) }
                                onDismiss()
                            } catch (_: IOException) {
                                error = "Couldn’t save the archive settings. Try again."
                                saving = false
                            }
                        }
                    }
                },
                enabled = controlsEnabled,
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
