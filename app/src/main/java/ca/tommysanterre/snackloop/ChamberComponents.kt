package ca.tommysanterre.snackloop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Tonal limestone/slate section card with hairline border rather than stacked Material drop shadows.
 */
@Composable
fun ChamberSectionCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

/**
 * Compact status/metadata pill with optional leading stroke icon.
 */
@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = contentColor
            )
        }
    }
}

/**
 * Signature Move #1 (Snacks): 8-Chamber Rotation Loop Meter.
 * Shows live progress through today's 8-movement rotation loop alongside the daily loop count.
 */
@Composable
fun ChamberLoopMeter(
    completedInLoop: Int,
    totalInLoop: Int,
    rotationsToday: Int,
    superSaiyan: Boolean,
    modifier: Modifier = Modifier
) {
    val chamber = ChamberTheme.extended
    val filledColor = if (superSaiyan) chamber.kiGold else MaterialTheme.colorScheme.primary
    val activeOutline = if (superSaiyan) chamber.kiGold else MaterialTheme.colorScheme.primary
    val emptyTrack = MaterialTheme.colorScheme.surfaceContainerHighest
    val safeTotal = totalInLoop.coerceAtLeast(1)
    val clampedDone = completedInLoop.coerceIn(0, safeTotal)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "$clampedDone of $safeTotal movements in current loop, $rotationsToday loops completed today"
            },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (slot in 0 until safeTotal) {
                val isDone = slot < clampedDone
                val isCurrent = slot == clampedDone && clampedDone < safeTotal
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            when {
                                isDone -> filledColor
                                isCurrent -> filledColor.copy(alpha = 0.24f)
                                else -> emptyTrack
                            }
                        )
                        .then(
                            if (isCurrent) {
                                Modifier.border(
                                    width = 1.dp,
                                    color = activeOutline,
                                    shape = RoundedCornerShape(3.dp)
                                )
                            } else Modifier
                        )
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Loop progress  $clampedDone / $safeTotal",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (superSaiyan) AppIcons.Spark else AppIcons.Loop,
                    contentDescription = null,
                    tint = if (superSaiyan) chamber.kiGold else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (rotationsToday == 1) "1 loop today" else "$rotationsToday loops today",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = if (superSaiyan) chamber.kiGold else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Signature Move #2 (Active Strength): 3-Pair Superset Track.
 * Visualizes all 18 working sets grouped cleanly by Pairs A, B, and C.
 */
@Composable
fun SupersetTrackHeader(
    template: StrengthTemplate,
    currentStepIndex: Int,
    step: StrengthStep,
    modifier: Modifier = Modifier
) {
    val totalSets = template.totalWorkingSets.coerceAtLeast(1)
    var runningOffset = 0

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${template.name} · ${step.pairLabel} · Set ${step.setNumber}/${step.totalSets}",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "${currentStepIndex + 1} / $totalSets",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            template.pairs.forEach { pair ->
                val pairSetCount = pair.rounds * 2
                val pairStart = runningOffset
                runningOffset += pairSetCount
                val isPairActive = currentStepIndex in pairStart until (pairStart + pairSetCount)
                val pairTag = pair.label.removePrefix("Pair ").ifBlank { pair.label }

                Column(
                    modifier = Modifier.weight(pairSetCount.toFloat()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        for (i in 0 until pairSetCount) {
                            val globalIdx = pairStart + i
                            val isDone = globalIdx < currentStepIndex
                            val isCurrent = globalIdx == currentStepIndex
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        when {
                                            isDone -> MaterialTheme.colorScheme.primary
                                            isCurrent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                        }
                                    )
                                    .then(
                                        if (isCurrent) {
                                            Modifier.border(
                                                width = 1.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = RoundedCornerShape(3.dp)
                                            )
                                        } else Modifier
                                    )
                            )
                        }
                    }
                    Text(
                        text = "PAIR $pairTag",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isPairActive) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                }
            }
        }
    }
}

/**
 * Ergonomic 4-column one-tap numeric logging keypad.
 * Distinguishes the `0` (skip) key as a restrained outlined button so accidental skips never
 * blend into working amounts, and renders all digits in tabular Space Grotesk.
 */
@Composable
fun AmountKeyGrid(
    amounts: List<Int>,
    enabled: Boolean,
    actionDescription: (Int) -> String,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        amounts.chunked(4).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { amount ->
                    val isSkip = amount == 0
                    if (isSkip) {
                        OutlinedButton(
                            onClick = { onSelect(amount) },
                            enabled = enabled,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 54.dp)
                                .semantics { contentDescription = actionDescription(amount) }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "0",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "skip",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        FilledTonalButton(
                            onClick = { onSelect(amount) },
                            enabled = enabled,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 54.dp)
                                .semantics { contentDescription = actionDescription(amount) }
                        ) {
                            Text(
                                text = amount.toString(),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * Visual-only precision rest countdown banner used during active strength supersets.
 */
@Composable
fun VisualRestTimerBanner(
    restStartedAtMs: Long,
    restDurationSeconds: Int,
    modifier: Modifier = Modifier
) {
    var nowMs by remember(restStartedAtMs) { mutableLongStateOf(System.currentTimeMillis()) }
    val endMs = restStartedAtMs + restDurationSeconds * 1000L
    val remainingMs = (endMs - nowMs).coerceAtLeast(0L)

    LaunchedEffect(restStartedAtMs, restDurationSeconds) {
        while (System.currentTimeMillis() < endMs) {
            nowMs = System.currentTimeMillis()
            delay(200)
        }
        nowMs = endMs
    }

    val remainingSeconds = ((remainingMs + 999L) / 1000L).toInt()
    val isDone = remainingMs <= 0L
    val fraction = if (restDurationSeconds > 0) {
        (remainingMs.toFloat() / (restDurationSeconds * 1000f)).coerceIn(0f, 1f)
    } else 0f

    val chamber = ChamberTheme.extended
    val containerColor = if (isDone) chamber.readySurface else MaterialTheme.colorScheme.surfaceContainer
    val titleColor = if (isDone) chamber.onReadySurface else MaterialTheme.colorScheme.onSurfaceVariant
    val timeColor = if (isDone) chamber.onReadySurface else MaterialTheme.colorScheme.primary

    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(
            width = 1.dp,
            color = if (isDone) chamber.onReadySurface.copy(alpha = 0.22f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isDone) AppIcons.Check else AppIcons.Timer,
                        contentDescription = null,
                        tint = timeColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isDone) "Rest complete — ready" else "Rest timer",
                        style = MaterialTheme.typography.labelLarge,
                        color = titleColor
                    )
                }
                Text(
                    text = if (isDone) "0:00" else formatCountdownSeconds(remainingSeconds),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = timeColor
                )
            }
            if (!isDone) {
                LinearProgressIndicator(
                    progress = { fraction },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                )
            }
        }
    }
}

/**
 * Clean geometric bullet dot replacing raw Unicode "•" prefixes.
 */
@Composable
fun BulletDot(
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(color)
    )
}

fun formatCountdownSeconds(totalSeconds: Int): String {
    val clamped = totalSeconds.coerceAtLeast(0)
    val mins = clamped / 60
    val secs = clamped % 60
    return "$mins:${secs.toString().padStart(2, '0')}"
}
