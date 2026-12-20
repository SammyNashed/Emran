package io.github.sammynashed.emran.ui.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import io.github.sammynashed.emran.data.PrayerTimeCalculator.PrayerTimes
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.random.Random

/**
 * The light over the valley right now.
 *
 * It follows the REAL prayer times of the user's location: pre-dawn at Fajr, sunrise, clear noon, golden Asr, burning
 * dusk at Maghrib, night after Isha. Colours are blended continuously between those moments, never switched.
 * [top], [mid], [low] and [glow] are the sky from its crown to the horizon; [far] and [ground] the most distant and
 * the nearest hills. The painting itself is in Valley.kt.
 */
@Immutable
data class SkyState(
    val top: Color,
    val mid: Color,
    val low: Color,
    val glow: Color,
    val far: Color,
    /** The nearest ground: always dark, the surface every list and control sits on. */
    val ground: Color,
    val cloud: Color,
    /** The next prayer's dot, the Qibla mark, progress. */
    val accent: Color,
    /** 0..1 star visibility. */
    val stars: Float,
    /** 0..1 how lit the village is. */
    val lights: Float,
    /** Where "now" sits on the prayer-day arc: 0 at Fajr, 1 at Isha. */
    val dayFraction: Float,
    val sunX: Float,
    val sunY: Float,
    val sunColor: Color,
    /** Light around the sun (already there before it rises). */
    val sunGlow: Float,
    /** The disc itself. */
    val sunDisc: Float,
    /** 0 on the horizon, 1 at its highest. */
    val sunHigh: Float,
    /** 0..1 moon visibility. */
    val moon: Float,
    /** 0 new, 0.25 first quarter, 0.5 full, 0.75 last quarter. */
    val moonPhase: Float,
    /** 0 = ink is white, 1 = ink is deep navy. Always 0 for words on the ground (see [LocalSky]). */
    val darkInk: Float,
) {
    val ink: Color get() = lerp(Color.White, INK_DARK, darkInk)

    /** Quieter text colour. */
    val inkSoft: Color get() = ink.copy(alpha = if (darkInk > 0.5f) 0.80f else 0.68f)

    val orb: Color get() = accent

    /** A solid raised surface (dialogs, menus): the ground, a step lighter. */
    val sheet: Color get() = lerp(ground, Color.White, 0.09f)

    /** Text on a white button. */
    val onWhite: Color get() = lerp(ground, Color.Black, 0.15f)

    companion object {
        val INK_DARK = Color(0xFF06213A)
    }
}

private class Mood(
    val top: Long, val mid: Long, val low: Long, val glow: Long, val far: Long, val ground: Long, val cloud: Long, val accent: Long,
    val sun: Long, val sunGlow: Float, val stars: Float, val lights: Float,
)

/** Every colour and amount part of the way from [a] to [b]. */
internal fun lerpSky(a: SkyState, b: SkyState, t: Float): SkyState {
    fun f(x: Float, y: Float) = x + (y - x) * t
    return b.copy(
        top = lerp(a.top, b.top, t), mid = lerp(a.mid, b.mid, t), low = lerp(a.low, b.low, t), glow = lerp(a.glow, b.glow, t),
        far = lerp(a.far, b.far, t), ground = lerp(a.ground, b.ground, t), cloud = lerp(a.cloud, b.cloud, t), accent = lerp(a.accent, b.accent, t),
        stars = f(a.stars, b.stars), lights = f(a.lights, b.lights), sunX = f(a.sunX, b.sunX), sunY = f(a.sunY, b.sunY),
        sunColor = lerp(a.sunColor, b.sunColor, t), sunGlow = f(a.sunGlow, b.sunGlow), sunDisc = f(a.sunDisc, b.sunDisc),
        sunHigh = f(a.sunHigh, b.sunHigh), moon = f(a.moon, b.moon),
    )
}

object SkyEngine {
    // The five lights of the approved drawing (~/emran-design/concept-2026-12/scene.js), plus sunrise between them.
    private val ISHA = Mood(0xFF050A1C, 0xFF0C1A3A, 0xFF1C3560, 0xFF39577F, 0xFF34517A, 0xFF050A16, 0xFF7896C8, 0xFFBCD2FF, 0xFFFFD9B8, 0f, 1f, 1f)
    private val FAJR = Mood(0xFF10204A, 0xFF3C4F86, 0xFFA9869F, 0xFFF0B49A, 0xFFA88BA6, 0xFF101A33, 0xFFFFCDBE, 0xFFFFC9A8, 0xFFFFD9B8, 1f, .45f, .5f)
    private val SUNRISE = Mood(0xFF5B83B8, 0xFFA6A9C9, 0xFFF0BFA0, 0xFFFFD8A0, 0xFFB79FA6, 0xFF182A30, 0xFFFFE2CF, 0xFFFFD8A0, 0xFFFFE6B4, 1f, 0f, .08f)
    private val DHUHR = Mood(0xFF3F86C6, 0xFF77B0DC, 0xFFB9D8E8, 0xFFEEF0E2, 0xFFA9C6CF, 0xFF17352F, 0xFFFFFFFF, 0xFFFFF0B0, 0xFFFFFBE6, 1f, 0f, 0f)
    private val ASR = Mood(0xFF4A86B8, 0xFF9DBFCB, 0xFFECD9AB, 0xFFF7C883, 0xFFD3B48E, 0xFF26301F, 0xFFFFF0D7, 0xFFFFDC93, 0xFFFFF0C0, 1f, 0f, 0f)
    private val MAGHRIB = Mood(0xFF2A2350, 0xFF7C3F6C, 0xFFE2735C, 0xFFFFBE78, 0xFFD0796A, 0xFF1B1326, 0xFFFFAA82, 0xFFFFB777, 0xFFFFE9B0, 1f, .12f, .55f)

    private fun minutes(t: LocalDateTime): Double = t.toEpochSecond(ZoneOffset.UTC) / 60.0

    private fun smooth(x: Double): Float {
        val t = x.coerceIn(0.0, 1.0)
        return (t * t * (3 - 2 * t)).toFloat()
    }

    private fun between(x: Double, a: Double, b: Double): Float =
        if (b <= a) (if (x >= b) 1f else 0f) else smooth((x - a) / (b - a))

    private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

    /** 0 new moon .. 0.5 full .. 1 new again, from the mean length of a lunar month. */
    fun moonPhase(now: LocalDateTime): Float {
        val days = (now.toEpochSecond(ZoneOffset.UTC) - 947_182_440L) / 86_400.0 // new moon of 2000-01-06 18:14 UTC
        return ((days / 29.530588853).mod(1.0)).toFloat()
    }

    /**
     * The light at [now], given today's and tomorrow's prayer times. Everything is in the location's own wall-clock
     * minutes, which is what [PrayerTimes] already uses, so no zone arithmetic is needed here.
     */
    fun compute(now: LocalDateTime, today: PrayerTimes, tomorrow: PrayerTimes): SkyState {
        val n = minutes(now)
        val fajr = minutes(today.fajr)
        val sunrise = minutes(today.sunrise)
        val dhuhr = minutes(today.dhuhr)
        val maghrib = minutes(today.maghrib)
        val isha = minutes(today.isha)
        val nextFajr = minutes(tomorrow.fajr)

        val keys = listOf(
            fajr - 80 to ISHA, fajr - 15 to FAJR, sunrise to SUNRISE, sunrise + 75 to DHUHR, dhuhr + 20 to DHUHR,
            minutes(today.asr) to ASR, maghrib to MAGHRIB, isha to ISHA, nextFajr - 80 to ISHA,
        ).sortedBy { it.first }
        val i = keys.indexOfLast { it.first <= n }.coerceIn(0, keys.size - 2)
        val (ta, a) = keys[i]
        val (tb, b) = keys[i + 1]
        val t = between(n, ta, tb)
        fun c(f: (Mood) -> Long) = lerp(Color(f(a)), Color(f(b)), t)
        var top = c { it.top }; var mid = c { it.mid }; var low = c { it.low }

        // The sun climbs from the hills to its height at Dhuhr and comes back down to them at Maghrib.
        val half = if (n < dhuhr) (dhuhr - n) / (dhuhr - sunrise).coerceAtLeast(1.0) else (n - dhuhr) / (maghrib - dhuhr).coerceAtLeast(1.0)
        val fall = half.coerceIn(0.0, 1.25).let { Math.pow(it, 1.25) }.toFloat()
        val sunY = .17f + .325f * fall
        val disc = between(n, sunrise - 6, sunrise + 4) * (1f - between(n, maghrib + 12, maghrib + 24))

        // Large words stand on the middle of the sky: white or navy, whichever reads better there, never a grey
        // in-between. SkyHost fades the change.
        val behind = lerp(mid, low, .2f).luminance() + .05f
        val dark = behind / (SkyState.INK_DARK.luminance() + .05f) >= 1.05f / behind
        fun limit(col: Color, max: Float): Color {
            val l = col.luminance()
            return if (l <= max) col else lerp(col, Color.Black, 1f - Math.pow((max / l).toDouble(), 1 / 2.2).toFloat())
        }
        fun lift(col: Color, min: Float): Color {
            if (col.luminance() >= min) return col
            var lo = 0f; var hi = 1f
            repeat(10) { val m = (lo + hi) / 2; if (lerp(col, Color.White, m).luminance() >= min) hi = m else lo = m }
            return lerp(col, Color.White, hi)
        }
        if (dark) { top = lift(top, .205f); mid = lift(mid, .28f) } else { mid = limit(mid, .18f); low = limit(low, .31f) }

        return SkyState(
            top = top, mid = mid, low = low, glow = c { it.glow }, far = c { it.far }, ground = c { it.ground },
            cloud = c { it.cloud }, accent = c { it.accent },
            stars = mix(a.stars, b.stars, t), lights = mix(a.lights, b.lights, t),
            dayFraction = if (isha > fajr) ((n - fajr) / (isha - fajr)).coerceIn(0.0, 1.0).toFloat() else 0f,
            sunX = mix(.76f, .70f, between(n, dhuhr, maghrib)), sunY = sunY, sunColor = c { it.sun },
            sunGlow = mix(a.sunGlow, b.sunGlow, t), sunDisc = disc, sunHigh = (1f - fall).coerceIn(0f, 1f),
            moon = maxOf(between(n, maghrib + 15, maghrib + 45), 1f - between(n, fajr - 60, fajr - 10)) * (1f - between(n, nextFajr - 60, nextFajr - 10)),
            moonPhase = (moonPhase(now) * 200).toInt() / 200f, darkInk = if (dark) 1f else 0f,
        )
    }

    /** A believable default before the first real computation (late night). */
    val Default = SkyState(
        Color(ISHA.top), Color(ISHA.mid), Color(ISHA.low), Color(ISHA.glow), Color(ISHA.far), Color(ISHA.ground), Color(ISHA.cloud), Color(ISHA.accent),
        1f, 1f, 1f, .7f, .6f, Color(ISHA.sun), 0f, 0f, 0f, 1f, .4f, 0f,
    )
}

/**
 * The light, with ink for words on the GROUND (always white, because the ground is always dark). This is what nearly
 * every screen reads. Words that stand high in the open sky read [LocalOpenSky] instead.
 */
val LocalSky = staticCompositionLocalOf { SkyEngine.Default }

/** The light, with ink for words in the open sky: the prayer's name on Today, the count on Dhikr. Navy on a bright sky. */
val LocalOpenSky = staticCompositionLocalOf { SkyEngine.Default }

/** Paints the whole living valley; the splash uses it to stand in front of Home with no seam. */
val LocalValleyPaint = staticCompositionLocalOf<DrawScope.() -> Unit> { {} }

/**
 * Places where stars fade out, so a star never sits next to a word and reads as a stray full stop.
 * Text that matters registers its bounds (see [quietStars]); the sky reads them every frame.
 */
object StarQuiet {
    internal val zones = java.util.concurrent.ConcurrentHashMap<Any, androidx.compose.ui.geometry.Rect>()

    /** 0 on top of a registered zone, rising to 1 a short way away from it. */
    internal fun visibility(x: Float, y: Float, margin: Float, fade: Float): Float {
        var v = 1f
        for (r in zones.values) {
            val dx = maxOf(r.left - margin - x, 0f, x - (r.right + margin))
            val dy = maxOf(r.top - margin - y, 0f, y - (r.bottom + margin))
            val d = kotlin.math.sqrt(dx * dx + dy * dy)
            if (d < fade) v = minOf(v, d / fade)
        }
        return v
    }
}

/** Fade the night sky's stars out behind (and just around) this element. */
fun Modifier.quietStars(): Modifier = composed {
    val key = remember { Any() }
    androidx.compose.runtime.DisposableEffect(key) { onDispose { StarQuiet.zones.remove(key) } }
    onGloballyPositioned { StarQuiet.zones[key] = it.boundsInRoot() }
}

/**
 * "Calm sky": the plain gradient with no clouds, for anyone who wants the quietest screen. Read inside draw lambdas, so flipping it redraws the sky at once.
 */
object SkySettings {
    private val calmState = androidx.compose.runtime.mutableStateOf(false)
    var calm: Boolean
        get() = calmState.value
        private set(v) { calmState.value = v }
    private var loaded = false

    private fun prefs(context: android.content.Context) =
        context.applicationContext.getSharedPreferences("emran_ui", android.content.Context.MODE_PRIVATE)

    fun ensureLoaded(context: android.content.Context) {
        if (loaded) return
        loaded = true
        calm = prefs(context).getBoolean("calm_sky", false)
    }

    fun set(context: android.content.Context, value: Boolean) {
        loaded = true
        calm = value
        prefs(context).edit().putBoolean("calm_sky", value).apply()
    }
}

