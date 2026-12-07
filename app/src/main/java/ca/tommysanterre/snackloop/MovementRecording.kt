package ca.tommysanterre.snackloop

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import kotlinx.coroutines.delay

@Composable
internal fun MovementRecording(
    exerciseId: String,
    unit: UnitType,
    manualHint: String,
    amounts: List<Int>,
    enabled: Boolean,
    actionDescription: (Int) -> String,
    onRecord: (Int) -> Unit
) {
    val manualContent: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(unit.inputLabel(), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = manualHint,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AmountKeyGrid(amounts, enabled, actionDescription, onRecord)
        }
    }
    if (unit == UnitType.SECONDS) {
        HoldRecording(exerciseId, enabled, onRecord, manualContent)
    } else {
        manualContent()
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
private fun HoldRecording(
    exerciseId: String,
    enabled: Boolean,
    onRecord: (Int) -> Unit,
    manualContent: @Composable () -> Unit
) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("hold_recording_modes", Context.MODE_PRIVATE)
    }
    var useTimer by remember(exerciseId, preferences) {
        mutableStateOf(preferences.getBoolean(exerciseId, false))
    }
    var startedAt by rememberSaveable { mutableStateOf<Long?>(null) }
    var stoppedSeconds by rememberSaveable { mutableStateOf<Int?>(null) }
    val start = startedAt
    val stopped = stoppedSeconds

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryTabRow(selectedTabIndex = if (useTimer) 1 else 0) {
            listOf("Seconds", "Timer").forEachIndexed { index, label ->
                val isTimer = index == 1
                Tab(
                    selected = useTimer == isTimer,
                    onClick = {
                        useTimer = isTimer
                        preferences.edit { putBoolean(exerciseId, isTimer) }
                    },
                    text = { Text(label) }
                )
            }
        }

        if (useTimer) {
            var elapsed by remember(start) { mutableIntStateOf(start?.let(::elapsedSeconds) ?: 0) }
            if (start != null && stopped == null) {
                LaunchedEffect(start) {
                    while (true) {
                        elapsed = elapsedSeconds(start)
                        delay(1000L - (SystemClock.elapsedRealtime() - start).mod(1000L))
                    }
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatCountdownSeconds(stopped ?: elapsed),
                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurface
                )
                when {
                    stopped != null -> {
                        Button(
                            onClick = { onRecord(stopped) },
                            enabled = enabled,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Log hold") }
                        OutlinedButton(
                            onClick = {
                                startedAt = null
                                stoppedSeconds = null
                            },
                            enabled = enabled,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Reset") }
                    }

                    start != null -> Button(
                        onClick = { stoppedSeconds = elapsedSeconds(start).coerceAtLeast(1) },
                        enabled = enabled,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Stop timer") }

                    else -> {
                        Button(
                            onClick = { startedAt = SystemClock.elapsedRealtime() },
                            enabled = enabled,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Start timer") }
                        OutlinedButton(
                            onClick = { onRecord(0) },
                            enabled = enabled,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Skip") }
                    }
                }
            }
        } else {
            manualContent()
        }
    }
}

private fun elapsedSeconds(startedAt: Long): Int =
    ((SystemClock.elapsedRealtime() - startedAt) / 1000L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
