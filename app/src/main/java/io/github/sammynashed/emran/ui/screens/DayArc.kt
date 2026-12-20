package io.github.sammynashed.emran.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.sammynashed.emran.data.PrayerTimeCalculator
import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.PI
import kotlin.math.sin

/** Where a moment sits on the prayer day, 0 at Fajr and 1 at Isha (clamped). */
internal fun dayPos(t: LocalDateTime, p: PrayerTimeCalculator.PrayerTimes): Float {
    val total = Duration.between(p.fajr, p.isha).seconds.toFloat().coerceAtLeast(1f)
    return (Duration.between(p.fajr, t).seconds / total).coerceIn(0f, 1f)
}

/**
 * The day as one arc, Fajr to Isha, with the real sun (or the moon at night) riding on it: you see where you are in
 * the day at a glance. A dot per prayer; the next one glows. The part of the day already lived is drawn brighter.
 * On first show the orb rises from Fajr to now. Follows the reading direction (Fajr on the right in Arabic).
 */
@Composable
fun DayArc(p: PrayerTimeCalculator.PrayerTimes, now: LocalDateTime, nextAt: LocalDateTime?, modifier: Modifier = Modifier) {
    val sky = io.github.sammynashed.emran.ui.design.LocalSky.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val night = now.isBefore(p.fajr) || now.isAfter(p.maghrib)
    val target = dayPos(now, p)
    val pos = remember { Animatable(0f) }
    LaunchedEffect(target) { pos.animateTo(target, tween(if (pos.value == 0f) 1400 else 600, easing = FastOutSlowInEasing)) }
    val pulse by rememberInfiniteTransition(label = "arc").animateFloat(
        0.55f, 1f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse",
    )
    val marks = listOf(p.fajr, p.sunrise, p.dhuhr, p.asr, p.maghrib, p.isha)
    val ink = sky.ink
    val gold = io.github.sammynashed.emran.ui.design.EmranOrange

    Canvas(modifier.fillMaxWidth().height(92.dp)) {
        val padX = 22.dp.toPx()
        val base = size.height - 10.dp.toPx()
        val lift = size.height - 26.dp.toPx()
        fun at(f: Float): Offset {
            val ff = if (rtl) 1f - f else f
            return Offset(padX + ff * (size.width - 2 * padX), base - lift * sin(PI * f).toFloat())
        }
        fun arc(from: Float, to: Float): Path = Path().apply {
            val n = 64
            for (i in 0..n) { val o = at(from + (to - from) * i / n); if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
        }
        val w = 1.6.dp.toPx()
        // The horizon, faint, and the whole day dashed.
        drawLine(ink.copy(alpha = 0.12f), Offset(0f, base), Offset(size.width, base), strokeWidth = 1.dp.toPx())
        drawPath(arc(0f, 1f), ink.copy(alpha = 0.22f), style = Stroke(w, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx()))))
        // The part already lived: solid, warming toward the orb.
        val p0 = at(0f); val p1 = at(pos.value)
        if (pos.value > 0.002f) drawPath(
            arc(0f, pos.value),
            Brush.linearGradient(listOf(ink.copy(alpha = 0.25f), sky.orb.copy(alpha = 0.95f)), p0, p1),
            style = Stroke(w * 1.4f, cap = StrokeCap.Round),
        )
        // A dot per prayer; the next one breathes.
        marks.forEach { t ->
            val o = at(dayPos(t, p))
            val next = nextAt != null && t == nextAt
            val passed = !t.isAfter(now)
            if (next) drawCircle(gold.copy(alpha = 0.28f * pulse), 9.dp.toPx(), o)
            drawCircle(
                when { next -> gold; passed -> ink.copy(alpha = 0.85f); else -> ink.copy(alpha = 0.35f) },
                if (next) 4.dp.toPx() else 2.6.dp.toPx(), o,
            )
        }
        drawOrb(at(pos.value), sky.orb, night, sky.mid)
    }
}

private fun DrawScope.drawOrb(c: Offset, color: Color, moon: Boolean, behind: Color) {
    val r = 9.dp.toPx()
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.55f), Color.Transparent), c, r * 3.6f), r * 3.6f, c)
    if (!moon) { drawCircle(color, r, c); return }
    // A crescent: the disc minus a shifted disc.
    val disc = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }
    val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(c.x + r * 0.55f, c.y - r * 0.3f), r * 0.95f)) }
    drawPath(Path.combine(PathOperation.Difference, disc, bite), color)
}
