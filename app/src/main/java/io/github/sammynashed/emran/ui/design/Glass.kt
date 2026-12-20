package io.github.sammynashed.emran.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp

/**
 * A quiet flat surface: one even tone a step lighter than the ground, no blur, no rim, no shadow. Only for things you
 * press or type in (a search field, a chip, a control). Lists and text sit straight on the ground and use hairlines.
 * [tint] above 1 is the pressed or chosen state.
 *
 * (The name is from the liquid-glass design this replaced in December 2026.)
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = Radius.row,
    tint: Float = 1f,
    @Suppress("UNUSED_PARAMETER") lens: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val ink = LocalSky.current.ink
    Box(
        modifier.clip(RoundedCornerShape(cornerRadius)).background(ink.copy(alpha = (0.07f + (tint - 1f).coerceAtLeast(0f) * 0.08f).coerceAtMost(0.18f))),
        content = content,
    )
}

/** The same flat surface as a modifier. */
fun Modifier.glassSurface(cornerRadius: Dp = Radius.row): Modifier = composed {
    clip(RoundedCornerShape(cornerRadius)).background(LocalSky.current.ink.copy(alpha = 0.07f))
}
