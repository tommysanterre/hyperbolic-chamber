package ca.tommysanterre.snackloop

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    if (unit == UnitType.SECONDS || unit == UnitType.SECONDS_PER_SIDE) {
        HoldRecording(
            exerciseId = exerciseId,
            perSide = unit == UnitType.SECONDS_PER_SIDE,
            enabled = enabled,
            actionDescription = actionDescription,
            onRecord = onRecord,
            manualContent = manualContent
        )
    } else {
        manualContent()
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
private fun HoldRecording(
    exerciseId: String,
    perSide: Boolean,
    enabled: Boolean,
    actionDescription: (Int) -> String,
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
    val isRunning = start != null && stopped == null

    var elapsed by remember(start) { mutableIntStateOf(start?.let(::elapsedSeconds) ?: 0) }
    LaunchedEffect(start, stopped) {
        if (start != null && stopped == null) {
            while (true) {
                elapsed = elapsedSeconds(start)
                delay(1000L - (SystemClock.elapsedRealtime() - start).mod(1000L))
            }
        }
    }
    val displayedSeconds = stopped ?: elapsed

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("Manual", "Timer").forEachIndexed { index, baseLabel ->
                val isTimer = index == 1
                val showTimerBadge = isTimer && !useTimer && (isRunning || stopped != null)
                val label = if (showTimerBadge) {
                    "Timer · ${formatCountdownSeconds(displayedSeconds)}"
                } else {
                    baseLabel
                }
                SegmentedButton(
                    selected = useTimer == isTimer,
                    onClick = {
                        useTimer = isTimer
                        preferences.edit { putBoolean(exerciseId, isTimer) }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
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
                        text = label,
                        modifier = if (showTimerBadge) {
                            Modifier.clearAndSetSemantics {
                                val time = formatElapsedSpeech(displayedSeconds)
                                contentDescription = if (isRunning) "Timer running, $time elapsed"
                                else "Timer stopped at $time"
                            }
                        } else Modifier,
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        maxLines = 2
                    )
                }
            }
        }

        if (useTimer) {
            if (perSide) {
                Text(
                    text = "Time one side, switch hands for the same time, then tap Log hold.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val timerDescription = when {
                stopped != null -> "Hold stopped at ${formatElapsedSpeech(displayedSeconds)}"
                isRunning -> "Hold timer running, ${formatElapsedSpeech(displayedSeconds)} elapsed"
                else -> "Hold timer ready, ${formatElapsedSpeech(displayedSeconds)}"
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatCountdownSeconds(displayedSeconds),
                    style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = timerDescription }
                )
                when {
                    stopped != null -> {
                        Button(
                            onClick = { onRecord(stopped) },
                            enabled = enabled,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = actionDescription(stopped) }
                        ) { Text("Log hold") }
                        OutlinedButton(
                            onClick = {
                                startedAt = null
                                stoppedSeconds = null
                            },
                            enabled = enabled,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Reset") }
                    }

                    start != null -> {
                        Button(
                            onClick = { stoppedSeconds = elapsedSeconds(start).coerceAtLeast(1) },
                            enabled = enabled,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Stop timer") }
                        OutlinedButton(
                            onClick = {
                                startedAt = null
                                stoppedSeconds = null
                            },
                            enabled = enabled,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Reset") }
                    }

                    else -> {
                        Button(
                            onClick = { startedAt = SystemClock.elapsedRealtime() },
                            enabled = enabled,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Start timer") }
                        TextButton(
                            onClick = { onRecord(0) },
                            enabled = enabled,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = actionDescription(0) }
                        ) {
                            Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            manualContent()
        }
    }
}

internal fun formatElapsedSpeech(totalSeconds: Int): String {
    val clamped = totalSeconds.coerceAtLeast(0)
    val mins = clamped / 60
    val secs = clamped % 60
    val minPart = when (mins) {
        0 -> null
        1 -> "1 minute"
        else -> "$mins minutes"
    }
    val secPart = when (secs) {
        0 -> if (mins == 0) "0 seconds" else null
        1 -> "1 second"
        else -> "$secs seconds"
    }
    return listOfNotNull(minPart, secPart).joinToString(" ")
}

private fun elapsedSeconds(startedAt: Long): Int =
    ((SystemClock.elapsedRealtime() - startedAt) / 1000L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
