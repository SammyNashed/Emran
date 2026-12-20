package io.github.sammynashed.emran.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Emran's own colours, all from the valley: its pines, its haze, its light. */
val EmranPine = Color(0xFF191322)
val EmranMist = Color(0xFFA9ABFF)
val EmranSun = Color(0xFFFFB46A)

/** Names for the icon's colours in the rest of the design. */
object Brand { val lampOrange = EmranSun; val indigoLight = EmranMist }

/** The dark the app opens from: the icon's night sky. */
val EmranGround = Color(0xFF0A0A12)

/**
 * The icon's pillars in its 108-unit grid: left edge and top. All are 6 wide and end at 73.
 * This shape is Emran's identity since v1: recolour it if ever needed, never redraw it.
 */
val EMRAN_PILLARS = listOf(31f to 51f, 41f to 43f, 51f to 35f, 61f to 43f, 71f to 51f)

/** The pillars' own colours since v1: indigo at the top, orange at the foot. */
val PillarTop = Color(0xFF8286FF)
val PillarFoot = Color(0xFFFF7F24)

/** One broken sliver of a pillar's reflection, in the icon's grid, [y] measured down from the waterline. */
class Ripple(val pillar: Int, val x: Float, val y: Float, val w: Float, val h: Float, val deep: Float, val phase: Float)

/** The pillars' light on still water: slivers that narrow, drift and fade with depth. */
val RIPPLES: List<Ripple> = EMRAN_PILLARS.flatMapIndexed { n, (left, top) ->
    buildList {
        val reach = (73f - top) * 0.7f
        var y = 0.35f
        var k = 0
        while (y < reach) {
            val p = y / reach
            val h = minOf(0.8f + 0.75f * p, reach - y)
            val w = 6.1f - 1.5f * p + 0.9f * p * kotlin.math.sin(k * 1.7f + n)
            add(Ripple(n, left + 3f + (0.15f + 0.75f * p) * kotlin.math.sin(k * 1.9f + n * 1.3f), y, w, h, p, k * 1.9f + n * 1.3f))
            y += h + 0.1f + 0.75f * p
            k++
        }
    }
}

/**
 * The reflection below the waterline, for pillars centred like [drawPillars]. [spread] 0..1 lets it run down from the
 * pillars' feet, [stir] (radians) and [sway] move the water, [rise] shortens it with its pillar.
 */
fun DrawScope.drawReflection(center: Offset, k: Float, alpha: Float = 1f, spread: Float = 1f, stir: Float = 0f, sway: Float = 0f, rise: (Int) -> Float = { 1f }) {
    val water = center.y + (73f - 54f) * k
    for (r in RIPPLES) {
        val shown = ((spread * 1.25f * rise(r.pillar).coerceIn(0f, 1f) - r.deep) / 0.25f).coerceIn(0f, 1f)
        val a = alpha * shown * Math.pow((1f - r.deep).toDouble(), 1.2).toFloat() * 0.9f
        if (a <= 0.01f) continue
        val cx = center.x + (r.x - 54f + sway * (0.3f + r.deep) * kotlin.math.sin(stir + r.phase)) * k
        drawRoundRect(
            lerp(PillarFoot, PillarTop, r.deep), Offset(cx - r.w * k / 2f, water + r.y * k), Size(r.w * k, r.h * k),
            CornerRadius(r.h * k / 2f), alpha = a,
        )
    }
}

/** The five pillars alone, [k] pixels to the grid's unit, the grid's middle (54, 54) on [center]. */
fun DrawScope.drawPillars(center: Offset, k: Float, alpha: Float = 1f, rise: (Int) -> Float = { 1f }) {
    EMRAN_PILLARS.forEachIndexed { i, (left, top) ->
        val p = rise(i)
        if (p <= 0.001f) return@forEachIndexed
        val bottom = center.y + (73f - 54f) * k
        val full = bottom - (73f - top) * k
        val h = (73f - top) * k * p
        // Volume holds: taller than full gets thinner, shorter (a rebound) gets wider.
        val w = 6f * k * (1f - 0.9f * (p - 1f)).coerceIn(0.86f, 1.14f)
        val cx = center.x + (left + 3f - 54f) * k
        val r = CornerRadius(w / 2f)
        drawPath(
            Path().apply { addRoundRect(RoundRect(Rect(cx - w / 2f, bottom - h, cx + w / 2f, bottom), topLeft = r, topRight = r)) },
            Brush.verticalGradient(listOf(PillarTop, PillarFoot), full, bottom), alpha = alpha,
        )
    }
}

/**
 * Emran's launcher icon, drawn: the five pillars over still water at night.
 * [rise] (one value per pillar, 1 = full height) lets the player move them with the recitation.
 */
fun DrawScope.drawEmranMark(center: Offset, tilePx: Float, rise: (Int) -> Float = { 1f }) {
    val tl = Offset(center.x - tilePx / 2f, center.y - tilePx / 2f)
    val k = tilePx / 72f // the icon's visible 72-unit square (18..90) fills the tile
    val mid = Offset(center.x, center.y - 4.5f * k) // lifted, so the mark and its reflection sit centred together
    val water = mid.y + 19f * k
    val round = Path().apply { addRoundRect(RoundRect(Rect(tl, Size(tilePx, tilePx)), CornerRadius(tilePx * 0.25f))) }
    clipPath(round) {
        drawRect(Brush.verticalGradient(listOf(EmranGround, Color(0xFF191322)), tl.y, water), tl, Size(tilePx, water - tl.y))
        drawRect(Brush.verticalGradient(listOf(Color(0xFF140E16), Color(0xFF050406)), water, tl.y + tilePx), Offset(tl.x, water), Size(tilePx, tl.y + tilePx - water))
        drawRect(Brush.radialGradient(listOf(PillarFoot.copy(alpha = 0.30f), Color.Transparent), Offset(center.x, water + 2f * k), 32f * k), Offset(tl.x, water), Size(tilePx, tl.y + tilePx - water))
        drawReflection(mid, k, rise = rise)
    }
    drawPillars(mid, k, rise = rise)
}

/** The icon as a still mark, for About and similar places. */
@Composable
fun EmranMark(size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawEmranMark(center, this.size.minDimension) }
}
