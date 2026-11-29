package com.deenhustle.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Simple line icons drawn in-house (no icon library, no mosque-silhouette clichés). 24dp, 1.8 stroke.
 * They are decorative: every use sits next to a text label or carries its own contentDescription.
 */
object AppIcons {
    private fun icon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    /** Sunrise arc over the horizon — the brand mark. */
    val Today = icon("Today") {
        moveTo(5f, 16f); arcTo(7f, 7f, 0f, false, true, 19f, 16f)
        moveTo(3f, 19f); lineTo(21f, 19f)
        moveTo(12f, 4f); lineTo(12f, 6f)
        moveTo(5.6f, 7.6f); lineTo(7f, 9f)
        moveTo(18.4f, 7.6f); lineTo(17f, 9f)
    }

    /** A week of check marks. */
    val Track = icon("Track") {
        moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
        moveTo(7.5f, 12.5f); lineTo(10.5f, 15.5f); lineTo(16.5f, 9.5f)
    }

    /** Compass with needle. */
    val Qibla = icon("Qibla") {
        moveTo(12f, 3f); arcTo(9f, 9f, 0f, true, true, 11.99f, 3f)
        moveTo(14.8f, 9.2f); lineTo(10.6f, 10.6f); lineTo(9.2f, 14.8f); lineTo(13.4f, 13.4f); close()
    }

    val Alarms = icon("Alarms") {
        moveTo(6f, 16f); lineTo(6f, 11f); arcTo(6f, 6f, 0f, false, true, 18f, 11f); lineTo(18f, 16f); lineTo(19.5f, 17.5f); lineTo(4.5f, 17.5f); close()
        moveTo(10f, 20.5f); lineTo(14f, 20.5f)
    }

    val More = icon("More") {
        moveTo(5f, 12f); lineTo(5.01f, 12f)
        moveTo(12f, 12f); lineTo(12.01f, 12f)
        moveTo(19f, 12f); lineTo(19.01f, 12f)
    }

    val Sound = icon("Sound") {
        moveTo(4f, 9.5f); lineTo(7.5f, 9.5f); lineTo(12f, 5.5f); lineTo(12f, 18.5f); lineTo(7.5f, 14.5f); lineTo(4f, 14.5f); close()
        moveTo(15.5f, 9f); arcTo(4f, 4f, 0f, false, true, 15.5f, 15f)
        moveTo(18f, 6.5f); arcTo(7.5f, 7.5f, 0f, false, true, 18f, 17.5f)
    }

    val Vibrate = icon("Vibrate") {
        moveTo(8.5f, 4f); lineTo(15.5f, 4f); lineTo(15.5f, 20f); lineTo(8.5f, 20f); close()
        moveTo(5f, 8f); lineTo(5f, 16f)
        moveTo(19f, 8f); lineTo(19f, 16f)
    }

    val Silent = icon("Silent") {
        moveTo(4f, 9.5f); lineTo(7.5f, 9.5f); lineTo(12f, 5.5f); lineTo(12f, 18.5f); lineTo(7.5f, 14.5f); lineTo(4f, 14.5f); close()
        moveTo(15f, 9.5f); lineTo(20f, 14.5f)
        moveTo(20f, 9.5f); lineTo(15f, 14.5f)
    }
}
