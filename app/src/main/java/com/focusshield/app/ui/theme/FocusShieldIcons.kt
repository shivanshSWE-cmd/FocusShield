package com.focusshield.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight 24dp Material vector icons avoiding the 40MB material-icons-extended artifact.
 */
object FocusShieldIcons {

    val Shield: ImageVector by lazy {
        materialVector("Shield") {
            moveTo(12f, 2f)
            lineTo(4f, 5f)
            verticalLineTo(11.09f)
            curveTo(4f, 16.14f, 7.41f, 20.85f, 12f, 22f)
            curveTo(16.59f, 20.85f, 20f, 16.14f, 20f, 11.09f)
            verticalLineTo(5f)
            close()
        }
    }

    val HealthShield: ImageVector by lazy {
        materialVector("HealthShield") {
            moveTo(10.5f, 13f)
            horizontalLineTo(8f)
            verticalLineTo(10f)
            horizontalLineTo(10.5f)
            verticalLineTo(7.5f)
            horizontalLineTo(13.5f)
            verticalLineTo(10f)
            horizontalLineTo(16f)
            verticalLineTo(13f)
            horizontalLineTo(13.5f)
            verticalLineTo(15.5f)
            horizontalLineTo(10.5f)
            close()
            moveTo(12f, 2f)
            lineTo(4f, 5f)
            verticalLineTo(11.09f)
            curveTo(4f, 16.14f, 7.41f, 20.85f, 12f, 22f)
            curveTo(16.59f, 20.85f, 20f, 16.14f, 20f, 11.09f)
            verticalLineTo(5f)
            close()
        }
    }

    val Apps: ImageVector by lazy {
        materialVector("Apps") {
            // 2x2 grid of rounded app squares
            moveTo(4f, 4f); horizontalLineTo(10f); verticalLineTo(10f); horizontalLineTo(4f); close()
            moveTo(14f, 4f); horizontalLineTo(20f); verticalLineTo(10f); horizontalLineTo(14f); close()
            moveTo(4f, 14f); horizontalLineTo(10f); verticalLineTo(20f); horizontalLineTo(4f); close()
            moveTo(14f, 14f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(14f); close()
        }
    }

    val Book: ImageVector by lazy {
        materialVector("Book") {
            moveTo(18f, 2f)
            horizontalLineTo(6f)
            curveTo(4.9f, 2f, 4f, 2.9f, 4f, 4f)
            verticalLineTo(20f)
            curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
            horizontalLineTo(18f)
            curveTo(19.1f, 22f, 20f, 21.1f, 20f, 20f)
            verticalLineTo(4f)
            curveTo(20f, 2.9f, 19.1f, 2f, 18f, 2f)
            close()
            moveTo(6f, 4f)
            horizontalLineTo(11f)
            verticalLineTo(12f)
            lineTo(8.5f, 10.5f)
            lineTo(6f, 12f)
            close()
        }
    }

    val Alarm: ImageVector by lazy {
        materialVector("Alarm") {
            moveTo(12f, 4f)
            curveTo(7.58f, 4f, 4f, 7.58f, 4f, 12f)
            curveTo(4f, 16.42f, 7.58f, 20f, 12f, 20f)
            curveTo(16.42f, 20f, 20f, 16.42f, 20f, 12f)
            curveTo(20f, 7.58f, 16.42f, 4f, 12f, 4f)
            close()
            moveTo(12f, 18f)
            curveTo(8.69f, 18f, 6f, 15.31f, 6f, 12f)
            curveTo(6f, 8.69f, 8.69f, 6f, 12f, 6f)
            curveTo(15.31f, 6f, 18f, 8.69f, 18f, 12f)
            curveTo(18f, 15.31f, 15.31f, 18f, 12f, 18f)
            close()
            moveTo(12.5f, 8f)
            horizontalLineTo(11f)
            verticalLineTo(13f)
            lineTo(15.2f, 15.5f)
            lineTo(16f, 14.2f)
            lineTo(12.5f, 12.2f)
            close()
        }
    }

    val Repeat: ImageVector by lazy {
        materialVector("Repeat") {
            moveTo(7f, 7f)
            horizontalLineTo(17f)
            verticalLineTo(10f)
            lineTo(21f, 6f)
            lineTo(17f, 2f)
            verticalLineTo(5f)
            horizontalLineTo(5f)
            verticalLineTo(11f)
            horizontalLineTo(7f)
            close()
            moveTo(17f, 17f)
            horizontalLineTo(7f)
            verticalLineTo(14f)
            lineTo(3f, 18f)
            lineTo(7f, 22f)
            verticalLineTo(19f)
            horizontalLineTo(19f)
            verticalLineTo(13f)
            horizontalLineTo(17f)
            close()
        }
    }

    val AndroidApp: ImageVector by lazy {
        materialVector("AndroidApp") {
            moveTo(17.6f, 9.48f)
            lineTo(19.44f, 6.3f)
            lineTo(18.57f, 5.8f)
            lineTo(16.71f, 9.02f)
            curveTo(15.29f, 8.37f, 13.7f, 8f, 12f, 8f)
            curveTo(10.3f, 8f, 8.71f, 8.37f, 7.29f, 9.02f)
            lineTo(5.43f, 5.8f)
            lineTo(4.56f, 6.3f)
            lineTo(6.4f, 9.48f)
            curveTo(3.3f, 11.16f, 1.18f, 14.32f, 1f, 18f)
            horizontalLineTo(23f)
            curveTo(22.82f, 14.32f, 20.7f, 11.16f, 17.6f, 9.48f)
            close()
            moveTo(7f, 15.25f)
            curveTo(6.31f, 15.25f, 5.75f, 14.69f, 5.75f, 14f)
            curveTo(5.75f, 13.31f, 6.31f, 12.75f, 7f, 12.75f)
            curveTo(7.69f, 12.75f, 8.25f, 13.31f, 8.25f, 14f)
            curveTo(8.25f, 14.69f, 7.69f, 15.25f, 7f, 15.25f)
            close()
            moveTo(17f, 15.25f)
            curveTo(16.31f, 15.25f, 15.75f, 14.69f, 15.75f, 14f)
            curveTo(15.75f, 13.31f, 16.31f, 12.75f, 17f, 12.75f)
            curveTo(17.69f, 12.75f, 18.25f, 13.31f, 18.25f, 14f)
            curveTo(18.25f, 14.69f, 17.69f, 15.25f, 17f, 15.25f)
            close()
        }
    }

    private inline fun materialVector(
        name: String,
        block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.White), pathBuilder = block)
    }.build()
}
