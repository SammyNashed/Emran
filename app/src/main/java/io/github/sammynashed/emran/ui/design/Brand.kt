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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Emran's own colours, all from the valley: its pines, its haze, its light. */
val EmranPine = Color(0xFF123B34)
val EmranMist = Color(0xFF8FC0BA)
val EmranSun = Color(0xFFF6DC9C)

/** The dark the app opens from: the middle of the icon's tile. */
val EmranGround = Color(0xFF0E2E29)

/**
 * The icon's pillars in its 108-unit grid: left edge and top. All are 6 wide and end at 73.
 * This shape is Emran's identity since v1: recolour it if ever needed, never redraw it.
 */
val EMRAN_PILLARS = listOf(31f to 51f, 41f to 43f, 51f to 35f, 61f to 43f, 71f to 51f)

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
            Brush.verticalGradient(listOf(EmranMist, EmranSun), full, bottom), alpha = alpha,
        )
    }
}

/**
 * Emran's launcher icon, drawn: the pine tile and its five pillars.
 * [rise] (one value per pillar, 1 = full height) lets the player move them with the recitation.
 */
fun DrawScope.drawEmranMark(center: Offset, tilePx: Float, rise: (Int) -> Float = { 1f }) {
    val tl = Offset(center.x - tilePx / 2f, center.y - tilePx / 2f)
    drawRoundRect(
        Brush.verticalGradient(listOf(EmranPine, Color(0xFF081D1B)), tl.y, tl.y + tilePx),
        tl, Size(tilePx, tilePx), CornerRadius(tilePx * 0.25f),
    )
    drawPillars(center, tilePx / 72f, rise = rise)
}

/** The icon as a still mark, for About and similar places. */
@Composable
fun EmranMark(size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawEmranMark(center, this.size.minDimension) }
}
