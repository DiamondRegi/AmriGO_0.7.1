package dev.aums.blink.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lucide outline icons used by the floating tab bar. Converted from the
 * upstream 24dp, 2px round-stroke SVGs (ISC) so the icon tint and pulse
 * modifiers keep working through Compose's `Icon`.
 */
internal object AppIcons {

    /** Lucide `clipboard-list`. */
    val ClipboardList: ImageVector by lazy {
        ImageVector.Builder(
            name = "ClipboardList",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            lucidePath {
                moveTo(9f, 2f)
                horizontalLineTo(15f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 16f, y1 = 3f)
                verticalLineTo(5f)
                horizontalLineTo(8f)
                verticalLineTo(3f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 9f, y1 = 2f)
                close()
            }
            lucidePath {
                moveTo(16f, 4f)
                horizontalLineTo(18f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 20f, y1 = 6f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 18f, y1 = 22f)
                horizontalLineTo(6f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 4f, y1 = 20f)
                verticalLineTo(6f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 6f, y1 = 4f)
                horizontalLineTo(8f)
            }
            lucidePath {
                moveTo(12f, 11f)
                horizontalLineTo(16f)
            }
            lucidePath {
                moveTo(12f, 16f)
                horizontalLineTo(16f)
            }
            lucidePath {
                moveTo(8f, 11f)
                lineTo(8.01f, 11f)
            }
            lucidePath {
                moveTo(8f, 16f)
                lineTo(8.01f, 16f)
            }
        }.build()
    }

    /** Lucide `book-open`. */
    val OpenBook: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpenBook",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            lucidePath {
                moveTo(12f, 5f)
                verticalLineTo(21f)
            }
            lucidePath {
                moveTo(20.001f, 19f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 22f, y1 = 17f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 20.001f, y1 = 3f)
                lineTo(16f, 3.002f)
                arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 12f, y1 = 5f)
                arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 8f, y1 = 3f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 2f, y1 = 5f)
                verticalLineTo(17f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 4f, y1 = 19f)
                horizontalLineTo(8f)
                arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 12f, y1 = 21f)
                arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 16f, y1 = 19f)
                close()
            }
        }.build()
    }

    /** Lucide `layers` — stacked credit layers for SGPA metadata. */
    val Layers: ImageVector by lazy {
        ImageVector.Builder(
            name = "Layers",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            lucidePath {
                moveTo(12f, 2f)
                lineTo(2f, 7f)
                lineTo(12f, 12f)
                lineTo(22f, 7f)
                close()
            }
            lucidePath {
                moveTo(2f, 12f)
                lineTo(12f, 17f)
                lineTo(22f, 12f)
            }
            lucidePath {
                moveTo(2f, 17f)
                lineTo(12f, 22f)
                lineTo(22f, 17f)
            }
        }.build()
    }


    /** Filled `clipboard-list` for the active Marks tab. */
    val ClipboardListFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "ClipboardListFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            lucideFill {
                // Clipboard body + top clip silhouette.
                moveTo(9f, 2f)
                horizontalLineTo(15f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 16f, y1 = 3f)
                verticalLineTo(4f)
                horizontalLineTo(18f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 20f, y1 = 6f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 18f, y1 = 22f)
                horizontalLineTo(6f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 4f, y1 = 20f)
                verticalLineTo(6f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 6f, y1 = 4f)
                horizontalLineTo(8f)
                verticalLineTo(3f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 9f, y1 = 2f)
                close()
                // Cut-out list lines.
                moveTo(12f, 10.4f)
                horizontalLineTo(16f)
                verticalLineTo(11.8f)
                horizontalLineTo(12f)
                close()
                moveTo(12f, 15.4f)
                horizontalLineTo(16f)
                verticalLineTo(16.8f)
                horizontalLineTo(12f)
                close()
                // Cut-out bullets.
                moveTo(8.7f, 10.2f)
                arcTo(0.9f, 0.9f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 8.7f, y1 = 12f)
                arcTo(0.9f, 0.9f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 8.7f, y1 = 10.2f)
                close()
                moveTo(8.7f, 15.2f)
                arcTo(0.9f, 0.9f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 8.7f, y1 = 17f)
                arcTo(0.9f, 0.9f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 8.7f, y1 = 15.2f)
                close()
            }
        }.build()
    }

    /** Filled `book-open` for the active Sites tab. */
    val OpenBookFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "OpenBookFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            lucideFill {
                // Solid open-book silhouette.
                moveTo(20.001f, 19f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 22f, y1 = 17f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 20.001f, y1 = 3f)
                lineTo(16f, 3.002f)
                arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 12f, y1 = 5f)
                arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 8f, y1 = 3f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 2f, y1 = 5f)
                verticalLineTo(17f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, x1 = 4f, y1 = 19f)
                horizontalLineTo(8f)
                arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 12f, y1 = 21f)
                arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 16f, y1 = 19f)
                close()
                // Thin spine cut-out so the two filled pages read clearly.
                moveTo(11.3f, 2f)
                horizontalLineTo(12.7f)
                verticalLineTo(22f)
                horizontalLineTo(11.3f)
                close()
            }
        }.build()
    }

    private fun ImageVector.Builder.lucideFill(pathBuilder: PathBuilder.() -> Unit) {
        path(
            fill = SolidColor(Color.Black),
            stroke = null,
            pathFillType = PathFillType.EvenOdd,
            pathBuilder = pathBuilder,
        )
    }

    private fun ImageVector.Builder.lucidePath(pathBuilder: PathBuilder.() -> Unit) {
        // Stroke-only Lucide paths; `Icon` tints the black stroke to the
        // selected/unselected tab content colour.
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = pathBuilder,
        )
    }
}
