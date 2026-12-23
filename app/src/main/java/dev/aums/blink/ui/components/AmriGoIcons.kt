package dev.aums.blink.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Folder glyph for the Settings download-location control (not in core icons). */
val FolderIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Folder",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(10f, 4f)
            horizontalLineTo(4f)
            curveTo(2.9f, 4f, 2f, 4.9f, 2f, 6f)
            verticalLineTo(18f)
            curveTo(2f, 19.1f, 2.9f, 20f, 4f, 20f)
            horizontalLineTo(20f)
            curveTo(21.1f, 20f, 22f, 19.1f, 22f, 18f)
            verticalLineTo(8f)
            curveTo(22f, 6.9f, 21.1f, 6f, 20f, 6f)
            horizontalLineTo(12f)
            close()
        }
    }.build()
}

/** Small mood glyph for the attendance badge. */
val MoodGoodIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MoodGood",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 2f)
            curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
            reflectiveCurveTo(6.48f, 22f, 12f, 22f)
            reflectiveCurveTo(22f, 17.52f, 22f, 12f)
            reflectiveCurveTo(17.52f, 2f, 12f, 2f)
            close()
            moveTo(12f, 20f)
            curveTo(7.59f, 20f, 4f, 16.41f, 4f, 12f)
            reflectiveCurveTo(7.59f, 4f, 12f, 4f)
            reflectiveCurveTo(20f, 7.59f, 20f, 12f)
            reflectiveCurveTo(16.41f, 20f, 12f, 20f)
            close()
            moveTo(15.5f, 11f)
            curveTo(16.33f, 11f, 17f, 10.33f, 17f, 9.5f)
            reflectiveCurveTo(16.33f, 8f, 15.5f, 8f)
            reflectiveCurveTo(14f, 8.67f, 14f, 9.5f)
            reflectiveCurveTo(14.67f, 11f, 15.5f, 11f)
            close()
            moveTo(8.5f, 11f)
            curveTo(9.33f, 11f, 10f, 10.33f, 10f, 9.5f)
            reflectiveCurveTo(9.33f, 8f, 8.5f, 8f)
            reflectiveCurveTo(7f, 8.67f, 7f, 9.5f)
            reflectiveCurveTo(7.67f, 11f, 8.5f, 11f)
            close()
            moveTo(12f, 17.5f)
            curveTo(14.33f, 17.5f, 16.31f, 15.95f, 17f, 13.8f)
            horizontalLineTo(7f)
            curveTo(7.69f, 15.95f, 9.67f, 17.5f, 12f, 17.5f)
            close()
        }
    }.build()
}

/** Info glyph used in the draft-saved / Final Submit review card. */
val InfoIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Info",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 2f)
            curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
            reflectiveCurveTo(6.48f, 22f, 12f, 22f)
            reflectiveCurveTo(22f, 17.52f, 22f, 12f)
            reflectiveCurveTo(17.52f, 2f, 12f, 2f)
            close()
            moveTo(12f, 20f)
            curveTo(7.59f, 20f, 4f, 16.41f, 4f, 12f)
            reflectiveCurveTo(7.59f, 4f, 12f, 4f)
            reflectiveCurveTo(20f, 7.59f, 20f, 12f)
            reflectiveCurveTo(16.41f, 20f, 12f, 20f)
            close()
            moveTo(11f, 11f)
            horizontalLineTo(13f)
            verticalLineTo(17f)
            horizontalLineTo(11f)
            verticalLineTo(11f)
            close()
            moveTo(11f, 7f)
            horizontalLineTo(13f)
            verticalLineTo(9f)
            horizontalLineTo(11f)
            verticalLineTo(7f)
            close()
        }
    }.build()
}
