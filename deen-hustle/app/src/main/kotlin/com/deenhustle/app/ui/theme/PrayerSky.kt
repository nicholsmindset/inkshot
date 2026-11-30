package com.deenhustle.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.deenhustle.app.core.Prayer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The prayer-time sky (design §1 light system), drawn in code: no image assets, crisp at any size,
 * and it crossfades because every sky shares one horizon. Decorative only: callers clear semantics.
 *
 * Draw order: sky gradient → khatam lattice (4%) → horizon → sun/moon/stars → scrim ([SkyPalette.heroScrim]
 * unless overridden). Everything sits under the scrim so text keeps ≥ 4.5:1 wherever it lands.
 */
@Composable
fun PrayerSky(prayer: Prayer, modifier: Modifier = Modifier, scrimAlpha: Float? = null) {
    val sky = PrayerSkies.all.getValue(prayer)
    val hero = sky.heroColors()
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(sky.stops, startY = 0f, endY = size.height * SkyPalette.HORIZON))
        drawRect(sky.stops.last(), topLeft = Offset(0f, size.height * SkyPalette.HORIZON), size = Size(size.width, size.height * (1 - SkyPalette.HORIZON)))
        khatamLattice((if (sky.heroOnLight) DhColors.Emerald900 else Color.White).copy(alpha = 0.04f))

        val horizonY = size.height * SkyPalette.HORIZON
        val glow = when {
            prayer == Prayer.FAJR -> PrayerSkies.SubuhGlow
            sky.heroOnLight -> DhColors.Emerald900.copy(alpha = 0.25f)
            else -> DhColors.Ivory50.copy(alpha = 0.35f)
        }
        drawLine(glow, Offset(0f, horizonY), Offset(size.width, horizonY), strokeWidth = 1.dp.toPx())

        val centre = Offset(size.width * sky.bodyX, size.height * sky.bodyY)
        val r = 14.dp.toPx()
        when (sky.body) {
            SkyBody.SUN -> {
                drawCircle(DhColors.Gold400.copy(alpha = 0.18f), r * 2.2f, centre)
                drawCircle(DhColors.Gold400, r, centre)
            }
            SkyBody.HALF_SUN -> clipRect(bottom = horizonY) {
                drawCircle(DhColors.Gold400.copy(alpha = 0.18f), r * 2.2f, centre)
                drawCircle(DhColors.Gold400, r, centre)
            }
            SkyBody.SUN_BELOW -> clipRect(bottom = horizonY) {
                // Pre-dawn: only a thin glow above the horizon.
                drawCircle(DhColors.Gold400.copy(alpha = 0.22f), r * 2.4f, centre.copy(y = horizonY + r * 1.4f))
            }
            SkyBody.CRESCENT -> crescent(centre, r)
        }
        // Stars on the right: the top-left stays calm for text (design §7.1).
        repeat(sky.stars) { i ->
            val p = Offset(size.width * (0.58f + 0.08f * i), size.height * (0.14f + 0.08f * (i % 2)))
            star(p, (2.5f - 0.5f * (i % 2)).dp.toPx())
        }
        // Scrim last: text may land on the sun at 200% font, so every body is under it (ThemeContrastTest).
        drawRect(hero.scrim.copy(alpha = scrimAlpha ?: sky.heroScrim))
    }
}

/** Thin crescent outline (Isyak only, per the cultural guardrails). */
private fun DrawScope.crescent(c: Offset, r: Float) {
    val path = Path().apply {
        // Outer arc minus an offset inner arc, as one outline.
        val steps = 48
        for (i in 0..steps) {
            val a = PI / 2 + PI * i / steps
            val p = Offset(c.x + r * cos(a).toFloat(), c.y - r * sin(a).toFloat())
            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
        for (i in steps downTo 0) {
            val a = PI / 2 + PI * i / steps
            lineTo(c.x + r * 0.45f + r * 0.85f * cos(a).toFloat(), c.y - r * 0.95f * sin(a).toFloat())
        }
        close()
    }
    drawPath(path, DhColors.Gold400, style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round))
}

/** A tiny 4-point star. */
private fun DrawScope.star(c: Offset, r: Float) {
    val path = Path().apply {
        moveTo(c.x, c.y - r); quadraticTo(c.x, c.y, c.x + r, c.y); quadraticTo(c.x, c.y, c.x, c.y + r)
        quadraticTo(c.x, c.y, c.x - r, c.y); quadraticTo(c.x, c.y, c.x, c.y - r); close()
    }
    drawPath(path, DhColors.Ivory50.copy(alpha = 0.8f))
}

/** Khatam (two squares at 45°) lattice texture. */
private fun DrawScope.khatamLattice(color: Color) {
    val step = 32.dp.toPx()
    val half = 7.dp.toPx()
    val stroke = Stroke(width = 1.dp.toPx())
    var y = step / 2
    while (y < size.height + step) {
        var x = step / 2
        while (x < size.width + step) {
            val c = Offset(x, y)
            drawRect(color, topLeft = Offset(c.x - half, c.y - half), size = Size(half * 2, half * 2), style = stroke)
            rotate(45f, c) { drawRect(color, topLeft = Offset(c.x - half, c.y - half), size = Size(half * 2, half * 2), style = stroke) }
            x += step
        }
        y += step
    }
}
