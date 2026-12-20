package io.github.sammynashed.emran.ui.screens

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.sammynashed.emran.ui.design.EmranGround
import io.github.sammynashed.emran.ui.design.PillarFoot
import io.github.sammynashed.emran.ui.design.drawPillars
import io.github.sammynashed.emran.ui.design.drawReflection

/**
 * Opening the app: Android shows the five pillars the instant the icon is tapped (ic_splash_pillars), this takes over
 * at the same size in the same place. They light up, their light ripples once in a small pool of water at their feet, and the
 * night opens onto Home, which is already there behind it.
 *
 * Nothing waits for it: Home loads underneath, and the whole scene takes seven tenths of a second.
 */
@Composable
fun SplashScreen(onSplashFinished: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val t = remember { androidx.compose.runtime.mutableFloatStateOf(0f) } // milliseconds
    val still = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }

    LaunchedEffect(Unit) {
        // Let the first heavy frames pass (two in a row on time, at most 0.15 s), so nothing stutters.
        var last = 0L
        var steady = 0
        val t0 = System.nanoTime()
        while (steady < 2 && System.nanoTime() - t0 < 150_000_000L) withFrameNanos { n ->
            steady = if (last != 0L && n - last < 24_000_000L) steady + 1 else 0
            last = n
        }
        // Its own clock: a slow frame while Home loads makes the light wait a moment, never jump.
        val limit = System.nanoTime() + 1_100_000_000L
        while (!still && t.floatValue < LENGTH && System.nanoTime() < limit) withFrameNanos { n ->
            t.floatValue += ((n - last) / 1_000_000f).coerceIn(0f, 20f)
            last = n
        }
        onSplashFinished()
    }

    val glow = androidx.compose.ui.graphics.ImageBitmap.imageResource(io.github.sammynashed.emran.R.drawable.splash_glow)
    Canvas(modifier.fillMaxSize()) {
        val now = t.floatValue
        val k = 288.dp.toPx() / 108f
        val water = center.y + 19f * k
        val lit = ease(now / 260f)
        val leave = 1f - ease((now - 420f) / 280f)
        drawRect(EmranGround, alpha = leave)
        // The water is only a small pool of light under the pillars, gone before it reaches anything else on the screen.
        val pool = 31f * k
        withTransform({
            clipRect(top = water)
            scale(1f, 0.62f, Offset(center.x, water))
        }) {
            drawCircle(
                Brush.radialGradient(listOf(PillarFoot.copy(alpha = 0.28f), PillarFoot.copy(alpha = 0.15f), PillarFoot.copy(alpha = 0.05f), Color.Transparent), Offset(center.x, water), pool),
                pool, Offset(center.x, water), alpha = lit * leave,
            )
        }
        drawReflection(center, k, alpha = leave, spread = ease(now / 420f), stir = now / 110f, sway = 0.9f)
        val side = (108f * k).toInt()
        drawImage(
            glow, dstOffset = androidx.compose.ui.unit.IntOffset((center.x - side / 2f).toInt(), (center.y - side / 2f).toInt()),
            dstSize = androidx.compose.ui.unit.IntSize(side, side), alpha = lit * leave,
        )
        drawPillars(center, k, alpha = leave)
    }
}

private const val LENGTH = 700f

private fun ease(x: Float): Float { val v = x.coerceIn(0f, 1f); return v * v * (3f - 2f * v) }
