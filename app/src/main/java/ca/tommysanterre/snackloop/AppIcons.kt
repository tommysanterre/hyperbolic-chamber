package ca.tommysanterre.snackloop

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Cohesive 24 dp stroke-based icon set (1.85 dp rounded strokes) for Hyperbolic Time Chamber.
 * Replaces Unicode glyphs and emojis with uniform vector iconography across tabs and controls.
 */
object AppIcons {
    private val StrokePaint = SolidColor(Color.Black)

    private inline fun strokeIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private inline fun ImageVector.Builder.strokePath(
        strokeWidth: Float = 1.85f,
        block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
    ) {
        path(
            fill = null,
            stroke = StrokePaint,
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }

    val Mobility: ImageVector by lazy {
        strokeIcon("Mobility") {
            strokePath {
                moveTo(12f, 3.5f)
                arcTo(2f, 2f, 0f, true, true, 11.99f, 3.5f)
                close()
            }
            strokePath {
                moveTo(4.5f, 8.8f)
                quadTo(12f, 11.2f, 19.5f, 8.8f)
            }
            strokePath {
                moveTo(12f, 10.2f)
                verticalLineTo(15.2f)
            }
            strokePath {
                moveTo(12f, 15.2f)
                lineTo(8.2f, 20.5f)
                moveTo(12f, 15.2f)
                lineTo(15.8f, 20.5f)
            }
        }
    }

    val Dumbbell: ImageVector by lazy {
        strokeIcon("Dumbbell") {
            strokePath {
                moveTo(6.5f, 12f)
                horizontalLineTo(17.5f)
            }
            strokePath {
                moveTo(6.5f, 7.5f)
                verticalLineTo(16.5f)
                moveTo(17.5f, 7.5f)
                verticalLineTo(16.5f)
            }
            strokePath {
                moveTo(3.5f, 9.5f)
                verticalLineTo(14.5f)
                moveTo(20.5f, 9.5f)
                verticalLineTo(14.5f)
            }
            strokePath {
                moveTo(2f, 12f)
                horizontalLineTo(3.5f)
                moveTo(20.5f, 12f)
                horizontalLineTo(22f)
            }
        }
    }

    val HeartPulse: ImageVector by lazy {
        strokeIcon("HeartPulse") {
            strokePath {
                moveTo(3f, 12f)
                horizontalLineTo(6.8f)
                lineTo(9.4f, 6.2f)
                lineTo(13.6f, 17.8f)
                lineTo(16.4f, 12f)
                horizontalLineTo(21f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        strokeIcon("Copy") {
            strokePath {
                moveTo(9f, 9f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 11f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(11f)
                arcTo(2f, 2f, 0f, false, true, 9f, 19f)
                verticalLineTo(11f)
                arcTo(2f, 2f, 0f, false, true, 11f, 9f)
                close()
            }
            strokePath {
                moveTo(5f, 15f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, false, true, 2f, 13f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 4f, 3f)
                horizontalLineTo(12f)
                arcTo(2f, 2f, 0f, false, true, 14f, 5f)
                verticalLineTo(6f)
            }
        }
    }

    val Undo: ImageVector by lazy {
        strokeIcon("Undo") {
            strokePath {
                moveTo(9f, 7f)
                lineTo(4f, 11.5f)
                lineTo(9f, 16f)
            }
            strokePath {
                moveTo(4.5f, 11.5f)
                horizontalLineTo(14.5f)
                arcTo(5f, 5f, 0f, false, true, 19.5f, 16.5f)
                verticalLineTo(17.5f)
            }
        }
    }

    val Note: ImageVector by lazy {
        strokeIcon("Note") {
            strokePath {
                moveTo(5f, 4f)
                horizontalLineTo(15f)
                lineTo(19f, 8f)
                verticalLineTo(19f)
                arcTo(1.5f, 1.5f, 0f, false, true, 17.5f, 20.5f)
                horizontalLineTo(5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 3.5f, 19f)
                verticalLineTo(5.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 5f, 4f)
                close()
            }
            strokePath {
                moveTo(8f, 12f)
                horizontalLineTo(15f)
                moveTo(8f, 16f)
                horizontalLineTo(12.5f)
            }
        }
    }

    val Spark: ImageVector by lazy {
        strokeIcon("Spark") {
            strokePath {
                moveTo(12f, 3f)
                lineTo(14.3f, 9.7f)
                lineTo(21f, 12f)
                lineTo(14.3f, 14.3f)
                lineTo(12f, 21f)
                lineTo(9.7f, 14.3f)
                lineTo(3f, 12f)
                lineTo(9.7f, 9.7f)
                close()
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        strokeIcon("ChevronDown") {
            strokePath {
                moveTo(6f, 9.5f)
                lineTo(12f, 15.5f)
                lineTo(18f, 9.5f)
            }
        }
    }

    val ChevronUp: ImageVector by lazy {
        strokeIcon("ChevronUp") {
            strokePath {
                moveTo(6f, 14.5f)
                lineTo(12f, 8.5f)
                lineTo(18f, 14.5f)
            }
        }
    }

    val Play: ImageVector by lazy {
        strokeIcon("Play") {
            strokePath {
                moveTo(7f, 4.5f)
                lineTo(19f, 12f)
                lineTo(7f, 19.5f)
                close()
            }
        }
    }

    val Watch: ImageVector by lazy {
        strokeIcon("Watch") {
            strokePath {
                moveTo(8f, 6.5f)
                horizontalLineTo(16f)
                arcTo(2f, 2f, 0f, false, true, 18f, 8.5f)
                verticalLineTo(15.5f)
                arcTo(2f, 2f, 0f, false, true, 16f, 17.5f)
                horizontalLineTo(8f)
                arcTo(2f, 2f, 0f, false, true, 6f, 15.5f)
                verticalLineTo(8.5f)
                arcTo(2f, 2f, 0f, false, true, 8f, 6.5f)
                close()
            }
            strokePath {
                moveTo(9.5f, 6.5f)
                lineTo(10.2f, 3f)
                horizontalLineTo(13.8f)
                lineTo(14.5f, 6.5f)
            }
            strokePath {
                moveTo(9.5f, 17.5f)
                lineTo(10.2f, 21f)
                horizontalLineTo(13.8f)
                lineTo(14.5f, 17.5f)
            }
            strokePath {
                moveTo(12f, 9.5f)
                verticalLineTo(12f)
                lineTo(13.8f, 13.2f)
            }
        }
    }

    val Timer: ImageVector by lazy {
        strokeIcon("Timer") {
            strokePath {
                moveTo(9.5f, 3f)
                horizontalLineTo(14.5f)
                moveTo(12f, 3f)
                verticalLineTo(6f)
            }
            strokePath {
                moveTo(12f, 6f)
                arcTo(7.5f, 7.5f, 0f, true, true, 11.99f, 6f)
                close()
            }
            strokePath {
                moveTo(12f, 13.5f)
                lineTo(15.2f, 10.3f)
            }
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check") {
            strokePath {
                moveTo(5f, 12.5f)
                lineTo(9.5f, 17f)
                lineTo(19f, 7.5f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        strokeIcon("Plus") {
            strokePath {
                moveTo(12f, 5f)
                verticalLineTo(19f)
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }
    }

    val AlertTriangle: ImageVector by lazy {
        strokeIcon("AlertTriangle") {
            strokePath {
                moveTo(10.3f, 4.3f)
                lineTo(2.7f, 17.5f)
                arcTo(2f, 2f, 0f, false, false, 4.4f, 20.5f)
                horizontalLineTo(19.6f)
                arcTo(2f, 2f, 0f, false, false, 21.3f, 17.5f)
                lineTo(13.7f, 4.3f)
                arcTo(2f, 2f, 0f, false, false, 10.3f, 4.3f)
                close()
            }
            strokePath {
                moveTo(12f, 9.5f)
                verticalLineTo(13.5f)
            }
            strokePath {
                moveTo(12f, 16.8f)
                horizontalLineTo(12.01f)
            }
        }
    }

    val Download: ImageVector by lazy {
        strokeIcon("Download") {
            strokePath {
                moveTo(12f, 4f)
                verticalLineTo(14.5f)
            }
            strokePath {
                moveTo(7.5f, 10.5f)
                lineTo(12f, 15f)
                lineTo(16.5f, 10.5f)
            }
            strokePath {
                moveTo(4f, 17f)
                verticalLineTo(18.5f)
                arcTo(1.5f, 1.5f, 0f, false, false, 5.5f, 20f)
                horizontalLineTo(18.5f)
                arcTo(1.5f, 1.5f, 0f, false, false, 20f, 18.5f)
                verticalLineTo(17f)
            }
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            strokePath {
                moveTo(6f, 6f)
                lineTo(18f, 18f)
                moveTo(18f, 6f)
                lineTo(6f, 18f)
            }
        }
    }

    val Sync: ImageVector by lazy {
        strokeIcon("Sync") {
            strokePath {
                moveTo(20f, 11f)
                arcTo(8f, 8f, 0f, false, false, 6.2f, 6.2f)
                lineTo(4f, 8.5f)
            }
            strokePath {
                moveTo(4f, 4.5f)
                verticalLineTo(8.5f)
                horizontalLineTo(8f)
            }
            strokePath {
                moveTo(4f, 13f)
                arcTo(8f, 8f, 0f, false, false, 17.8f, 17.8f)
                lineTo(20f, 15.5f)
            }
            strokePath {
                moveTo(20f, 19.5f)
                verticalLineTo(15.5f)
                horizontalLineTo(16f)
            }
        }
    }

    val CloudCheck: ImageVector by lazy {
        strokeIcon("CloudCheck") {
            strokePath {
                moveTo(7.5f, 18.5f)
                horizontalLineTo(17.2f)
                arcTo(3.8f, 3.8f, 0f, false, false, 17.7f, 11f)
                arcTo(5.5f, 5.5f, 0f, false, false, 7.1f, 9.6f)
                arcTo(4.2f, 4.2f, 0f, false, false, 7.5f, 18.5f)
                close()
            }
            strokePath {
                moveTo(9.8f, 13.8f)
                lineTo(11.4f, 15.4f)
                lineTo(14.8f, 12f)
            }
        }
    }

    val CloudOff: ImageVector by lazy {
        strokeIcon("CloudOff") {
            strokePath {
                moveTo(9.4f, 7.4f)
                arcTo(5.5f, 5.5f, 0f, false, true, 17.7f, 11f)
                arcTo(3.8f, 3.8f, 0f, false, true, 19.8f, 17.2f)
            }
            strokePath {
                moveTo(15.5f, 18.5f)
                horizontalLineTo(7.5f)
                arcTo(4.2f, 4.2f, 0f, false, true, 6.2f, 10.3f)
            }
            strokePath {
                moveTo(3.5f, 3.5f)
                lineTo(20.5f, 20.5f)
            }
        }
    }
}
