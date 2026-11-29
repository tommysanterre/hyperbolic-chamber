package ca.tommysanterre.snackloop

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun MovementDiagram(exercise: Exercise, superSaiyan: Boolean) {
    MovementDiagram(exercise.name, exercise.artwork, superSaiyan)
}

@Composable
fun MovementDiagram(
    name: String,
    artwork: MovementArtwork,
    superSaiyan: Boolean,
    cardHeight: Dp = 256.dp
) {
    val context = LocalContext.current
    val drawableRes = artwork.drawable(superSaiyan)
    val image = remember(drawableRes) {
        BitmapFactory.decodeResource(context.resources, drawableRes).asImageBitmap()
    }
    val split = artwork.splitX(image.width)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PoseCard("START", name, image, 0, split, cardHeight, Modifier.weight(1f))
        PoseCard("END", name, image, 1, split, cardHeight, Modifier.weight(1f))
    }
}

@Composable
fun MovementThumbnail(
    name: String,
    artwork: MovementArtwork,
    superSaiyan: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val context = LocalContext.current
    val drawableRes = artwork.drawable(superSaiyan)
    val image = remember(drawableRes) {
        BitmapFactory.decodeResource(context.resources, drawableRes).asImageBitmap()
    }
    val split = artwork.splitX(image.width)
    Surface(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Illustration preview for $name" },
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Canvas(Modifier.fillMaxSize().padding(3.dp)) { drawPanel(image, panel = 1, split = split) }
    }
}

@Composable
private fun PoseCard(
    label: String,
    movement: String,
    image: ImageBitmap,
    panel: Int,
    split: Int,
    cardHeight: Dp,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier.height(cardHeight).semantics { contentDescription = "$label position for $movement" }
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Canvas(Modifier.fillMaxWidth().weight(1f)) { drawPanel(image, panel, split) }
        }
    }
}

private fun DrawScope.drawPanel(image: ImageBitmap, panel: Int, split: Int) {
    // Omit the separator itself so it does not appear at the edge of either card.
    val sourceLeft = if (panel == 0) 0 else split + 3
    val sourceWidth = if (panel == 0) split - 3 else image.width - sourceLeft
    val scale = minOf(size.width / sourceWidth, size.height / image.height)
    val width = (sourceWidth * scale).roundToInt().coerceAtLeast(1)
    val height = (image.height * scale).roundToInt().coerceAtLeast(1)
    drawImage(
        image = image,
        srcOffset = IntOffset(sourceLeft, 0),
        srcSize = IntSize(sourceWidth, image.height),
        dstOffset = IntOffset(((size.width - width) / 2).roundToInt(), ((size.height - height) / 2).roundToInt()),
        dstSize = IntSize(width, height),
        filterQuality = FilterQuality.High
    )
}
