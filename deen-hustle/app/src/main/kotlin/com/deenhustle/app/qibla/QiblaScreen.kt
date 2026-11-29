package com.deenhustle.app.qibla

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deenhustle.app.R
import com.deenhustle.app.core.qibla.Angles
import com.deenhustle.app.core.qibla.Cardinal
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun QiblaScreen(viewModel: QiblaViewModel) {
    // Lifecycle-aware: the sensors stop as soon as the screen is not visible.
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    LaunchedEffect(viewModel) {
        viewModel.alignedTick.collect {
            view.performHapticFeedback(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY,
            )
        }
    }
    QiblaContent(state)
}

/** Stateless Qibla (FR-11), UI-tested without sensors. */
@Composable
fun QiblaContent(state: QiblaState?, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.tab_qibla), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.fillMaxWidth().semantics { heading() })
        if (state == null) return@Column

        val bearing = state.qiblaBearing.roundToInt()
        val direction = cardinalName(state.cardinal)
        Text(stringResource(R.string.qibla_bearing, bearing, direction), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)

        if (state.source != HeadingSource.NONE) {
            Compass(state)
            AccuracyLine(state)
            if (state.needsCalibration) CalibrationGuide()
            Text(stringResource(R.string.qibla_hold_flat), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        } else {
            Text(stringResource(R.string.qibla_no_sensor), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        }
        if (state.sensorsUnreliable || state.needsCalibration) FallbackCard(state, bearing, direction)
        Text(stringResource(R.string.qibla_distance, "%,d".format(state.distanceKm.roundToInt())), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Compass(state: QiblaState) {
    val offset = state.offset
    val aligned = state.aligned
    val primary = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val faint = MaterialTheme.colorScheme.outline
    val instruction = when {
        offset == null -> stringResource(R.string.qibla_waiting)
        aligned -> stringResource(R.string.qibla_aligned)
        offset > 0 -> stringResource(R.string.qibla_turn_right, abs(offset).roundToInt())
        else -> stringResource(R.string.qibla_turn_left, abs(offset).roundToInt())
    }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth().aspectRatio(1f)) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            val r = size.minDimension / 2f * 0.92f
            val c = center
            // Dial: rotates so its N tick points at true north.
            rotate(-(state.heading ?: 0.0).toFloat(), c) {
                drawCircle(faint, r, c, style = Stroke(2.dp.toPx()))
                for (i in 0 until 72) {
                    val a = Math.toRadians(i * 5.0)
                    val len = if (i % 18 == 0) 16.dp.toPx() else if (i % 2 == 0) 8.dp.toPx() else 4.dp.toPx()
                    val from = Offset(c.x + (r - len) * sin(a).toFloat(), c.y - (r - len) * cos(a).toFloat())
                    val to = Offset(c.x + r * sin(a).toFloat(), c.y - r * cos(a).toFloat())
                    drawLine(if (i == 0) ink else faint, from, to, strokeWidth = if (i % 18 == 0) 3.dp.toPx() else 1.5.dp.toPx(), cap = StrokeCap.Round)
                }
                // Qibla marker on the dial.
                val q = Math.toRadians(state.qiblaBearing)
                val tip = Offset(c.x + (r - 24.dp.toPx()) * sin(q).toFloat(), c.y - (r - 24.dp.toPx()) * cos(q).toFloat())
                drawLine(primary, c, tip, strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(primary, 10.dp.toPx(), tip)
            }
            // Fixed pointer: where the top of the phone faces.
            drawLine(if (aligned) primary else ink, Offset(c.x, c.y - r - 6.dp.toPx()), Offset(c.x, c.y - r + 28.dp.toPx()), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(if (aligned) primary else ink, 6.dp.toPx(), c)
        }
    }
    // Aligned is colour AND text; the instruction is the accessible description of the compass.
    Text(
        instruction,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = if (aligned) FontWeight.SemiBold else FontWeight.Normal,
        color = if (aligned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics {
            contentDescription = instruction
            liveRegion = LiveRegionMode.Polite
        },
    )
}

@Composable
private fun AccuracyLine(state: QiblaState) {
    val label = stringResource(
        when (state.accuracy) {
            CompassAccuracy.HIGH -> R.string.accuracy_high
            CompassAccuracy.MEDIUM -> R.string.accuracy_medium
            CompassAccuracy.LOW -> R.string.accuracy_low
            CompassAccuracy.UNRELIABLE -> R.string.accuracy_unreliable
        },
    )
    val band = stringResource(
        when (state.accuracy) {
            CompassAccuracy.HIGH -> R.string.accuracy_band_high
            CompassAccuracy.MEDIUM -> R.string.accuracy_band_medium
            else -> R.string.accuracy_band_low
        },
    )
    Text(
        stringResource(R.string.accuracy_line, label, band),
        style = MaterialTheme.typography.bodyLarge,
        color = if (state.needsCalibration) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** Animated figure-8 with a moving dot: the standard magnetometer calibration motion. */
@Composable
private fun CalibrationGuide() {
    val progress by rememberInfiniteTransition(label = "figure8").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2_400, easing = LinearEasing), RepeatMode.Restart),
        label = "dot",
    )
    val tint = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outline
    val text = stringResource(R.string.calibrate_body)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.calibrate_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Canvas(Modifier.size(width = 200.dp, height = 100.dp).clearAndSetSemantics { contentDescription = text }) {
                val path = Path()
                val w = size.width
                val h = size.height
                // Lemniscate of Gerono, scaled into the box.
                for (i in 0..120) {
                    val t = i / 120.0 * 2 * Math.PI
                    val x = (w / 2 + (w / 2 - 8) * sin(t)).toFloat()
                    val y = (h / 2 + (h / 2 - 8) * sin(2 * t)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, track, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                val measure = PathMeasure().apply { setPath(path, false) }
                val p = measure.getPosition(measure.length * progress)
                drawCircle(tint, 9.dp.toPx(), p)
            }
            Text(text, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

/** Degrees + sun hint for when the compass can't be trusted (FR-11 fallback). */
@Composable
private fun FallbackCard(state: QiblaState, bearing: Int, direction: String) {
    Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.fallback_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.fallback_degrees, bearing, direction), style = MaterialTheme.typography.bodyLarge)
            if (state.sun.isUp) {
                val rel = state.qiblaFromSun.roundToInt()
                val sunDir = cardinalName(Angles.cardinal16(state.sun.azimuth))
                Text(stringResource(R.string.fallback_sun_at, state.sun.azimuth.roundToInt(), sunDir), style = MaterialTheme.typography.bodyLarge)
                Text(
                    when {
                        abs(rel) <= 3 -> stringResource(R.string.fallback_sun_ahead)
                        rel > 0 -> stringResource(R.string.fallback_sun_right, rel)
                        else -> stringResource(R.string.fallback_sun_left, -rel)
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            } else {
                Text(stringResource(R.string.fallback_sun_down), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun cardinalName(c: Cardinal): String = stringResource(
    when (c) {
        Cardinal.N -> R.string.dir_n; Cardinal.NNE -> R.string.dir_nne; Cardinal.NE -> R.string.dir_ne; Cardinal.ENE -> R.string.dir_ene
        Cardinal.E -> R.string.dir_e; Cardinal.ESE -> R.string.dir_ese; Cardinal.SE -> R.string.dir_se; Cardinal.SSE -> R.string.dir_sse
        Cardinal.S -> R.string.dir_s; Cardinal.SSW -> R.string.dir_ssw; Cardinal.SW -> R.string.dir_sw; Cardinal.WSW -> R.string.dir_wsw
        Cardinal.W -> R.string.dir_w; Cardinal.WNW -> R.string.dir_wnw; Cardinal.NW -> R.string.dir_nw; Cardinal.NNW -> R.string.dir_nnw
    },
)
