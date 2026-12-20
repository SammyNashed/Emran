package io.github.sammynashed.emran.ui.design

import android.app.Activity
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.drawLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.layer.CompositingStrategy

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import io.github.sammynashed.emran.ui.viewmodel.PrayerViewModel
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Developer switches for checking the design on a real phone without waiting for
 * the sun. Visual only; nothing here touches prayer times or alarms.
 *
 *   adb shell am start -n <pkg>/.MainActivityAliasDefault --ei SKY_DEBUG_MIN 1080
 */
object SkyDebug {
    /** Minute of the day (0 until 1440, fractional so a slow timelapse glides) to show instead of the real time, or null. */
    var minuteOfDay by mutableStateOf<Double?>(null)

    /** [minuteOfDay] as a time of day, or null when the real clock is in use. */
    fun timeOfDay(): LocalTime? = minuteOfDay?.let { LocalTime.ofNanoOfDay((it * 60e9).toLong().coerceIn(0L, 86_399_999_999_999L)) }

    /** How fast clouds and stars move; above 1 only during a SKY_TIMELAPSE, which also lifts the frame-rate caps. */
    var clockSpeed by mutableFloatStateOf(1f)

    /** Preview the Friday states (Masbaha challenge) on any day: adb ... --ez FORCE_FRIDAY true */
    var forceFriday by mutableStateOf(false)

    /** Show the first-run onboarding on top of an installed app, saving nothing: adb ... --ez FORCE_ONBOARDING true */
    var forceOnboarding by mutableStateOf(false)

    /** Show the one-time "keep the adhan reliable" page: adb ... --ez FORCE_GUIDE true */
    var forceGuide by mutableStateOf(false)
    var searchQuery by mutableStateOf("")
    /** Debug: show this entry of the daily-ayah list instead of today's. */
    var ayahIndex by mutableStateOf<Int?>(null)

    /** Debug: the Qibla this many degrees to the right, or null for the real compass: adb ... --ef QIBLA_TURN 38 (999 clears) */
    var qiblaTurn by mutableStateOf<Float?>(null)

    /** Show the UI in "ar" or "en" without touching the saved language, or null. */
    var language by mutableStateOf<String?>(null)
}

/**
 * The sky's clock: seconds, ~30 updates a second, only while the app is on screen.
 *
 * It stands still (no battery cost at all) when the user has turned animations off
 * or battery saver is on. Readers read `.value` inside a draw lambda, so a tick
 * redraws the sky and nothing else; no screen recomposes.
 */
/** Where in the cloud pattern this launch starts, so the sky is not identical every time. Small on purpose. */
private val launchOffset: Double = kotlin.random.Random.nextDouble(0.0, 120.0)

@Composable
fun rememberSkyClock(animate: Boolean = true, slow: Boolean = false): State<Float> {
    val rest by androidx.compose.runtime.rememberUpdatedState(if (slow) 85L else 33L)
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(owner, animate) {
        if (!animate) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val motion = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
            val saver = (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
            if (!motion || saver) return@repeatOnLifecycle
            var last = 0L
            var prev = -1L
            var elapsed = 0.0
            while (true) {
                withFrameNanos { n ->
                    if (prev < 0) prev = n
                    val speed = SkyDebug.clockSpeed
                    elapsed += (n - prev) / 1_000_000_000.0 * speed
                    prev = n
                    // About 24 a second, as in film: enough for wind, birds and clouds, a fifth of a 120 Hz screen's work. A promo timelapse
                    // (speed > 1) draws every frame, because a recording shows every dropped one.
                    if (speed > 1f || n - last >= 20_000_000L) {
                        last = n
                        // Seconds since the sky started (plus a per-launch offset), NOT the phone's uptime:
                        // the cloud shader adds this to its noise coordinates, and a number in the tens of
                        // thousands leaves a low-precision GPU too few digits (flat blocky clouds).
                        time.floatValue = (launchOffset + elapsed).toFloat()
                    }
                }
                // Sleep until the next one is due, rather than waking for every refresh of a 120 Hz screen.
                if (SkyDebug.clockSpeed <= 1f) delay(rest)
            }
        }
    }
    return time
}

/**
 * Puts the living valley behind everything inside it.
 *
 * It reads today's and tomorrow's prayer times from the ViewModel, so a change of city, method or Fine-Tune offset
 * moves the light with it, and re-reads the clock every 20 seconds. [scene] is where the camera looks; changing it
 * glides there.
 */
@Composable
fun SkyHost(
    viewModel: PrayerViewModel,
    modifier: Modifier = Modifier,
    /** False on the mushaf page, which keeps its own paper and bar style. */
    showSky: Boolean = true,
    /** Status/gesture-bar icon style to use when the sky is not showing. */
    fallbackLightBars: Boolean = false,
    scene: ValleyScene = ValleyScene.Today,
    /** Show this minute of the day instead of now (setup walks through a day), or null for the real light. */
    minute: Float? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val pTimes by viewModel.prayerTimes.collectAsState()
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            tick = System.currentTimeMillis()
        }
    }
    val debugMinute = SkyDebug.minuteOfDay
    val shownMinute = minute?.let { (it * 4).toInt() / 4f }
    val target = remember(tick / 20_000, pTimes, debugMinute, shownMinute) {
        val zoneNow = LocalDateTime.now(pTimes.zone)
        val day = LocalDate.now(pTimes.zone)
        val now = (SkyDebug.timeOfDay() ?: shownMinute?.let { LocalTime.ofSecondOfDay((it * 60).toLong()) })?.let { LocalDateTime.of(day, it) } ?: zoneNow
        SkyEngine.compute(now, viewModel.prayerTimesOn(day), viewModel.prayerTimesOn(day.plusDays(1)))
    }
    SkyStage(target, modifier, showSky, fallbackLightBars, scene, content)
}

/** [SkyHost] without the clock and the prayer times: draws the given light. */
@Composable
fun SkyStage(
    target: SkyState,
    modifier: Modifier = Modifier,
    showSky: Boolean = true,
    fallbackLightBars: Boolean = false,
    scene: ValleyScene = ValleyScene.Today,
    content: @Composable BoxScope.() -> Unit,
) {
    // Ink is white or navy and changes in one step: fading it would redraw every word on the screen, every frame.
    // Where the veil is up (inner pages) the header is on dark too, so it is simply white.
    val ink = if (scene.veil > 0.5f) 0f else target.darkInk
    val open = remember(target, ink) { if (ink == target.darkInk) target else target.copy(darkInk = ink) }
    val ground = remember(target) { if (target.darkInk == 0f) target else target.copy(darkInk = 0f) }

    // Status-bar icons must stay readable on a bright sky; the gesture bar always lies on the dark ground.
    val view = LocalView.current
    val activity = LocalContext.current as? Activity
    val paperScreens = PaperBars.requests // read here so a paper screen opening or closing recomposes this
    val paperDarkIcons = PaperBars.darkIcons
    SideEffect {
        val window = activity?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = if (paperScreens > 0) paperDarkIcons else if (showSky) ink > 0.5f else fallbackLightBars
        controller.isAppearanceLightNavigationBars = if (paperScreens > 0) paperDarkIcons else if (showSky) false else fallbackLightBars
    }

    SkySettings.ensureLoaded(LocalContext.current)
    val clock = rememberSkyClock(animate = showSky, slow = scene.veil > 0.5f)
    val mirrored = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val camera = animatedScene(scene)
    val painter = remember { ValleyPainter() }
    val layer = rememberGraphicsLayer()
    // A real change of light (setup moving through its day) glides there. It lives in the drawing alone, so nothing
    // on the screen is laid out again for it; the small steps of an ordinary day are simply taken.
    val light = remember { LightBlend(target) }
    LaunchedEffect(target) {
        if (SkyDebug.clockSpeed > 1f || light.near(target)) light.jump(target)
        else { light.aim(target); light.t.animateTo(1f, androidx.compose.animation.core.tween(900)) }
    }
    val recorded = remember { object { var size = IntSize.Zero; var sky: SkyState? = null; var scene: ValleyScene? = null; var calm = false; var mirrored = false } }

    // The hills are painted off the main thread whenever the light has visibly moved on, then faded in over the last ones.
    var size by remember { mutableStateOf(IntSize.Zero) }
    val plates = remember { mutableStateOf<ValleyPlates?>(null) }
    val before = remember { mutableStateOf<ValleyPlates?>(null) }
    val fade = remember { androidx.compose.animation.core.Animatable(0f) }
    val wanted by androidx.compose.runtime.rememberUpdatedState(ValleyWanted(target, size, scene.unit, mirrored, showSky))
    LaunchedEffect(Unit) {
        androidx.compose.runtime.snapshotFlow { wanted }.collect { w ->
            if (!w.show || w.size.width == 0 || w.size.height == 0) return@collect
            val have = plates.value
            if (have != null && have.fits(w)) return@collect
            val next = withContext(Dispatchers.Default) { runCatching { ValleyPlates(w.sky, w.size.width, w.size.height, w.unit, w.mirrored) }.getOrNull() } ?: return@collect
            before.value = have
            fade.snapTo(0f)
            plates.value = next
            if (SkyDebug.clockSpeed > 1f) fade.snapTo(1f)
            else fade.animateTo(1f, androidx.compose.animation.core.tween(if (have == null) 160 else 380))
            before.value = null
        }
    }

    val paint: DrawScope.() -> Unit = {
        if (this.size.width > 0f && this.size.height > 0f) {
            val s = IntSize(this.size.width.toInt(), this.size.height.toInt())
            val sc = camera()
            val now = light.now()
            // Gradient and sunlight. At rest they are one finished picture, drawn again only when something changes;
            // while the camera or the light is moving they are painted straight on, since keeping a picture that is
            // out of date by the next frame would cost every pixel twice.
            if (light.t.value < 1f || sc != scene) {
                recorded.sky = null
                painter.sky(this, now, sc, mirrored)
            } else {
                if (s != recorded.size || now != recorded.sky || sc != recorded.scene || SkySettings.calm != recorded.calm || mirrored != recorded.mirrored) {
                    recorded.size = s; recorded.sky = now; recorded.scene = sc; recorded.calm = SkySettings.calm; recorded.mirrored = mirrored
                    layer.compositingStrategy = CompositingStrategy.Offscreen
                    layer.record(this, layoutDirection, s) { painter.sky(this, now, sc, mirrored) }
                }
                drawLayer(layer)
            }
            painter.draw(this, now, sc, mirrored, clock.value, plates.value, fade.value, before.value)
        }
    }
    val currentPaint = androidx.compose.runtime.rememberUpdatedState(paint)
    val stablePaint = remember<DrawScope.() -> Unit> { { currentPaint.value(this) } }

    Box(modifier = modifier.fillMaxSize().onSizeChanged { size = it }) {
        // The valley lives in its OWN layer: a tick redraws it and nothing above it.
        Box(Modifier.matchParentSize().graphicsLayer { clip = true }.drawBehind { if (showSky) stablePaint() })
        CompositionLocalProvider(LocalSky provides ground, LocalOpenSky provides open, LocalValleyPaint provides stablePaint) { content() }
    }
}

/** The light on its way from one state to another; read only while drawing. */
private class LightBlend(first: SkyState) {
    private var from by mutableStateOf(first)
    private var to by mutableStateOf(first)
    val t = androidx.compose.animation.core.Animatable(1f)

    fun now(): SkyState = t.value.let { if (it >= 1f) to else lerpSky(from, to, it) }
    suspend fun aim(target: SkyState) { from = now(); to = target; t.snapTo(0f) }
    suspend fun jump(target: SkyState) { to = target; t.snapTo(1f) }
    fun near(b: SkyState): Boolean {
        fun d(x: Color, y: Color) = kotlin.math.abs(x.red - y.red) + kotlin.math.abs(x.green - y.green) + kotlin.math.abs(x.blue - y.blue)
        return now().let { a -> d(a.top, b.top) + d(a.low, b.low) + d(a.ground, b.ground) < 0.06f }
    }
}

private data class ValleyWanted(val sky: SkyState, val size: IntSize, val unit: Float, val mirrored: Boolean, val show: Boolean)

/** Whether these hills can stay for [w]: same window and zoom, and a light too close to theirs to tell apart. */
private fun ValleyPlates.fits(w: ValleyWanted): Boolean {
    if (this.w != w.size.width || this.h != w.size.height || unit != w.unit || mirrored != w.mirrored) return false
    fun near(a: Color, b: Color) = kotlin.math.abs(a.red - b.red) + kotlin.math.abs(a.green - b.green) + kotlin.math.abs(a.blue - b.blue) < 0.018f
    return near(sky.far, w.sky.far) && near(sky.ground, w.sky.ground) && near(sky.glow, w.sky.glow) && kotlin.math.abs(sky.sunGlow - w.sky.sunGlow) < 0.04f
}

/**
 * Screens painted on light paper (the group khatmah garden) ask for dark status-bar icons while they are open,
 * whatever the sky is doing. A count, so two paper screens on the back stack don't undo each other.
 */
object PaperBars {
    var requests by androidx.compose.runtime.mutableIntStateOf(0)
    /** Dark icons on a light page (the default); false when the garden is in its night look. */
    var darkIcons by androidx.compose.runtime.mutableStateOf(true)
}
