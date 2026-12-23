package ca.tommysanterre.snackloop

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val ThumbnailInnerPadding = 3.dp

internal data class PanelSourceBounds(
    val left: Int,
    val width: Int,
    val height: Int
)

internal fun panelSourceBounds(
    imageWidth: Int,
    imageHeight: Int,
    panel: Int,
    split: Int
): PanelSourceBounds {
    // Omit the separator itself so it does not appear at the edge of either card.
    val sourceLeft = if (panel == 0) 0 else (split + 3).coerceAtMost((imageWidth - 1).coerceAtLeast(0))
    val sourceWidth = if (panel == 0) {
        (split - 3).coerceAtLeast(1)
    } else {
        (imageWidth - sourceLeft).coerceAtLeast(1)
    }
    return PanelSourceBounds(left = sourceLeft, width = sourceWidth, height = imageHeight)
}

internal fun fittedPanelSize(
    sourceWidth: Int,
    sourceHeight: Int,
    maxWidth: Int,
    maxHeight: Int
): IntSize {
    val safeMaxWidth = maxWidth.coerceAtLeast(1)
    val safeMaxHeight = maxHeight.coerceAtLeast(1)
    val scale = minOf(safeMaxWidth.toFloat() / sourceWidth, safeMaxHeight.toFloat() / sourceHeight)
    return IntSize(
        width = (sourceWidth * scale).roundToInt().coerceAtLeast(1),
        height = (sourceHeight * scale).roundToInt().coerceAtLeast(1)
    )
}

internal fun progressiveDownscaleSteps(
    sourceWidth: Int,
    sourceHeight: Int,
    targetWidth: Int,
    targetHeight: Int
): List<IntSize> {
    val safeTargetWidth = targetWidth.coerceAtLeast(1)
    val safeTargetHeight = targetHeight.coerceAtLeast(1)
    if (sourceWidth <= safeTargetWidth && sourceHeight <= safeTargetHeight) return emptyList()

    val steps = mutableListOf<IntSize>()
    var currentWidth = sourceWidth
    var currentHeight = sourceHeight
    while (currentWidth > safeTargetWidth * 2 || currentHeight > safeTargetHeight * 2) {
        currentWidth = maxOf(safeTargetWidth, (currentWidth + 1) / 2)
        currentHeight = maxOf(safeTargetHeight, (currentHeight + 1) / 2)
        steps += IntSize(currentWidth, currentHeight)
    }
    if (currentWidth != safeTargetWidth || currentHeight != safeTargetHeight) {
        steps += IntSize(safeTargetWidth, safeTargetHeight)
    }
    return steps
}

@Composable
fun MovementDiagram(exercise: Exercise, superSaiyan: Boolean) {
    MovementDiagram(exercise.name, exercise.artwork, superSaiyan)
}

@Composable
fun MovementDiagram(
    name: String,
    artwork: MovementArtwork?,
    superSaiyan: Boolean,
    cardHeight: Dp = 248.dp
) {
    if (artwork == null) return
    val context = LocalContext.current
    val drawableRes = artwork.drawable(superSaiyan)
    val (startImage, endImage) = remember(drawableRes, artwork) {
        decodePanelPair(context.resources, drawableRes, artwork)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PoseCard("START", name, startImage, panel = 0, cardHeight, superSaiyan, Modifier.weight(1f))
        PoseCard("END", name, endImage, panel = 1, cardHeight, superSaiyan, Modifier.weight(1f))
    }
}

@Composable
fun MovementThumbnail(
    name: String,
    artwork: MovementArtwork?,
    superSaiyan: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    if (artwork == null) return
    val context = LocalContext.current
    val density = LocalDensity.current
    val drawableRes = artwork.drawable(superSaiyan)
    val innerSizePx = remember(size, density) {
        with(density) {
            (size.roundToPx() - 2 * ThumbnailInnerPadding.roundToPx()).coerceAtLeast(1)
        }
    }
    val thumbnail = remember(drawableRes, artwork, innerSizePx) {
        decodeThumbnailPanel(context.resources, drawableRes, artwork, innerSizePx)
    }
    val chamber = ChamberTheme.extended
    val borderColor = if (superSaiyan) chamber.kiGold.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant

    Surface(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Illustration preview for $name" },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Canvas(Modifier.fillMaxSize().padding(ThumbnailInnerPadding)) {
            drawFittedImage(thumbnail)
        }
    }
}

@Composable
private fun PoseCard(
    label: String,
    movement: String,
    image: ImageBitmap,
    panel: Int,
    cardHeight: Dp,
    superSaiyan: Boolean,
    modifier: Modifier = Modifier
) {
    val chamber = ChamberTheme.extended
    val borderColor = if (superSaiyan) chamber.kiGold.copy(alpha = 0.50f) else MaterialTheme.colorScheme.outlineVariant
    val badgeBg = if (panel == 0) MaterialTheme.colorScheme.surfaceContainerHigh
    else MaterialTheme.colorScheme.primaryContainer
    val badgeInk = if (panel == 0) MaterialTheme.colorScheme.onSurfaceVariant
    else MaterialTheme.colorScheme.onPrimaryContainer

    Surface(
        modifier = modifier
            .height(cardHeight)
            .semantics { contentDescription = "$label position for $movement" },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .background(badgeBg, RoundedCornerShape(999.dp))
                    .padding(horizontal = 9.dp, vertical = 2.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp
                    ),
                    color = badgeInk
                )
            }
            Canvas(Modifier.fillMaxWidth().weight(1f)) { drawFittedImage(image) }
        }
    }
}

private fun decodePanelPair(
    resources: Resources,
    @DrawableRes drawableRes: Int,
    artwork: MovementArtwork
): Pair<ImageBitmap, ImageBitmap> {
    val source = BitmapFactory.decodeResource(resources, drawableRes)
    val split = artwork.splitX(source.width)
    val startBitmap = cropPanelBitmap(source, panelSourceBounds(source.width, source.height, panel = 0, split = split))
    val endBitmap = cropPanelBitmap(source, panelSourceBounds(source.width, source.height, panel = 1, split = split))
    if (startBitmap !== source && endBitmap !== source) {
        source.recycle()
    }
    startBitmap.setHasMipMap(true)
    endBitmap.setHasMipMap(true)
    startBitmap.prepareToDraw()
    endBitmap.prepareToDraw()
    return startBitmap.asImageBitmap() to endBitmap.asImageBitmap()
}

private fun decodeThumbnailPanel(
    resources: Resources,
    @DrawableRes drawableRes: Int,
    artwork: MovementArtwork,
    maxSizePx: Int
): ImageBitmap {
    val source = BitmapFactory.decodeResource(resources, drawableRes)
    val split = artwork.splitX(source.width)
    val bounds = panelSourceBounds(source.width, source.height, panel = 1, split = split)
    val cropped = cropPanelBitmap(source, bounds)
    if (cropped !== source) {
        source.recycle()
    }
    val targetSize = fittedPanelSize(cropped.width, cropped.height, maxSizePx, maxSizePx)
    val scaled = progressiveDownscaleBitmap(cropped, targetSize)
    scaled.setHasMipMap(true)
    scaled.prepareToDraw()
    return scaled.asImageBitmap()
}

private fun cropPanelBitmap(source: Bitmap, bounds: PanelSourceBounds): Bitmap =
    Bitmap.createBitmap(source, bounds.left, 0, bounds.width, bounds.height)

private fun progressiveDownscaleBitmap(source: Bitmap, targetSize: IntSize): Bitmap {
    val steps = progressiveDownscaleSteps(
        sourceWidth = source.width,
        sourceHeight = source.height,
        targetWidth = targetSize.width,
        targetHeight = targetSize.height
    )
    var current = source
    for (step in steps) {
        val next = Bitmap.createScaledBitmap(current, step.width, step.height, true)
        if (next !== current) {
            current.recycle()
            current = next
        }
    }
    return current
}

private fun DrawScope.drawFittedImage(image: ImageBitmap) {
    val scale = minOf(size.width / image.width, size.height / image.height)
    val width = (image.width * scale).roundToInt().coerceAtLeast(1)
    val height = (image.height * scale).roundToInt().coerceAtLeast(1)
    drawImage(
        image = image,
        dstOffset = IntOffset(((size.width - width) / 2).roundToInt(), ((size.height - height) / 2).roundToInt()),
        dstSize = IntSize(width, height),
        filterQuality = FilterQuality.High
    )
}
