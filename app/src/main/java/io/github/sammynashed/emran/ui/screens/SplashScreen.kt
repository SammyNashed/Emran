package io.github.sammynashed.emran.ui.screens

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.sammynashed.emran.ui.design.EmranGround
import io.github.sammynashed.emran.ui.design.drawPillars

/**
 * Opening the app: Android shows the five pillars the instant the icon is tapped (ic_splash_pillars), this takes over
 * at the same size in the same place, a breath runs through them from first to last, and the dark lifts off Home,
 * which is already there behind it.
 *
 * Nothing is held back for show: it starts as soon as Home's first frames are through and takes under four tenths of a second.
 */
@Composable
fun SplashScreen(onSplashFinished: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val t = remember { Animatable(0f) } // milliseconds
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
        if (!still) t.animateTo(LENGTH, tween(LENGTH.toInt(), easing = LinearEasing))
        onSplashFinished()
    }

    Canvas(modifier.fillMaxSize()) {
        val now = t.value
        val lift = ease((now - 80f) / 300f)
        drawRect(EmranGround, alpha = 1f - lift)
        drawPillars(center, 288.dp.toPx() / 108f, alpha = 1f - ease((now - 80f) / 220f)) { i ->
            // Each rises a little in its turn and settles: the five prayers, one after another.
            val p = ((now - i * 28f) / 220f).coerceIn(0f, 1f)
            1f + 0.12f * kotlin.math.sin(p * Math.PI.toFloat())
        }
    }
}

private const val LENGTH = 380f

private fun ease(x: Float): Float { val v = x.coerceIn(0f, 1f); return v * v * (3f - 2f * v) }
