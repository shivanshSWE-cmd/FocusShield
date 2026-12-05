package com.shivansh.focusshield.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object FocusShieldIcons {

    val Shield: ImageVector by lazy {
        vec("Shield") {
            moveTo(12f, 2f); lineTo(4f, 5f); verticalLineTo(11.09f)
            curveTo(4f, 16.14f, 7.41f, 20.85f, 12f, 22f)
            curveTo(16.59f, 20.85f, 20f, 16.14f, 20f, 11.09f)
            verticalLineTo(5f); close()
        }
    }

    val Tasks: ImageVector by lazy {
        vec("Tasks") {
            moveTo(4f, 6f); horizontalLineTo(20f); verticalLineTo(8f); horizontalLineTo(4f); close()
            moveTo(4f, 11f); horizontalLineTo(15f); verticalLineTo(13f); horizontalLineTo(4f); close()
            moveTo(4f, 16f); horizontalLineTo(12f); verticalLineTo(18f); horizontalLineTo(4f); close()
            moveTo(17f, 17.5f); lineTo(15.5f, 16f); lineTo(14.5f, 17f); lineTo(17f, 19.5f); lineTo(21.5f, 15f); lineTo(20.5f, 14f); close()
        }
    }

    val Flashcards: ImageVector by lazy {
        vec("Flashcards") {
            moveTo(4f, 6f); horizontalLineTo(18f); verticalLineTo(18f); horizontalLineTo(4f); close()
            moveTo(20f, 3f); horizontalLineTo(8f); verticalLineTo(5f); horizontalLineTo(19f); verticalLineTo(15f); horizontalLineTo(21f); verticalLineTo(4f); close()
        }
    }

    val Apps: ImageVector by lazy {
        vec("Apps") {
            moveTo(4f, 4f); horizontalLineTo(10f); verticalLineTo(10f); horizontalLineTo(4f); close()
            moveTo(14f, 4f); horizontalLineTo(20f); verticalLineTo(10f); horizontalLineTo(14f); close()
            moveTo(4f, 14f); horizontalLineTo(10f); verticalLineTo(20f); horizontalLineTo(4f); close()
            moveTo(14f, 14f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(14f); close()
        }
    }

    val Analytics: ImageVector by lazy {
        vec("Analytics") {
            moveTo(5f, 12f); horizontalLineTo(8f); verticalLineTo(20f); horizontalLineTo(5f); close()
            moveTo(10.5f, 7f); horizontalLineTo(13.5f); verticalLineTo(20f); horizontalLineTo(10.5f); close()
            moveTo(16f, 4f); horizontalLineTo(19f); verticalLineTo(20f); horizontalLineTo(16f); close()
        }
    }

    val Alarm: ImageVector by lazy {
        vec("Alarm") {
            moveTo(12f, 4f)
            curveTo(7.58f, 4f, 4f, 7.58f, 4f, 12f)
            curveTo(4f, 16.42f, 7.58f, 20f, 12f, 20f)
            curveTo(16.42f, 20f, 20f, 16.42f, 20f, 12f)
            curveTo(20f, 7.58f, 16.42f, 4f, 12f, 4f); close()
            moveTo(12.5f, 8f); horizontalLineTo(11f); verticalLineTo(13f); lineTo(15.2f, 15.5f); lineTo(16f, 14.2f); lineTo(12.5f, 12.2f); close()
        }
    }

    val Book: ImageVector by lazy {
        vec("Book") {
            moveTo(18f, 2f); horizontalLineTo(6f)
            curveTo(4.9f, 2f, 4f, 2.9f, 4f, 4f)
            verticalLineTo(20f)
            curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
            horizontalLineTo(18f)
            curveTo(19.1f, 22f, 20f, 21.1f, 20f, 20f)
            verticalLineTo(4f)
            curveTo(20f, 2.9f, 19.1f, 2f, 18f, 2f); close()
        }
    }

    val AndroidApp: ImageVector by lazy {
        vec("AndroidApp") {
            moveTo(17.6f, 9.48f); lineTo(19.44f, 6.3f); lineTo(18.57f, 5.8f); lineTo(16.71f, 9.02f)
            curveTo(15.29f, 8.37f, 13.7f, 8f, 12f, 8f)
            curveTo(10.3f, 8f, 8.71f, 8.37f, 7.29f, 9.02f)
            lineTo(5.43f, 5.8f); lineTo(4.56f, 6.3f); lineTo(6.4f, 9.48f)
            curveTo(3.3f, 11.16f, 1.18f, 14.32f, 1f, 18f)
            horizontalLineTo(23f)
            curveTo(22.82f, 14.32f, 20.7f, 11.16f, 17.6f, 9.48f); close()
        }
    }

    private inline fun vec(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White), pathBuilder = block)
        }.build()
}
