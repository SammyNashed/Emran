package io.github.sammynashed.emran.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sammynashed.emran.service.FloatingDhikr
import io.github.sammynashed.emran.service.PrayerStatus
import io.github.sammynashed.emran.ui.design.EmranMist
import io.github.sammynashed.emran.ui.design.EmranSun
import io.github.sammynashed.emran.ui.design.LocalSky
import io.github.sammynashed.emran.ui.design.SkyEngine
import io.github.sammynashed.emran.ui.design.SkyState
import io.github.sammynashed.emran.ui.design.ValleyShot
import io.github.sammynashed.emran.ui.design.drawEmranMark
import io.github.sammynashed.emran.ui.theme.InterFontFamily
import io.github.sammynashed.emran.ui.theme.ReadexFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun part(x: Float, a: Float, b: Float) = ((x - a) / (b - a)).coerceIn(0f, 1f)
private fun outCubic(x: Float) = 1f - (1f - x) * (1f - x) * (1f - x)
private fun back(x: Float): Float { val c1 = 1.3f; val c3 = c1 + 1f; val t = x - 1f; return 1f + c3 * t * t * t + c1 * t * t }

private val NIGHT_PANEL = Color(0xFF14111C)
private val NAVY = Color(0xFF14213D)

/** The archway of a mihrab: straight sides, a round top. */
private val ArchShape: Shape = GenericShape { size, _ ->
    val r = size.width / 2
    moveTo(0f, size.height); lineTo(0f, r)
    arcTo(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, 2 * r), 180f, 180f, false)
    lineTo(size.width, size.height); close()
}

/** The valley at this hour, painted at [w] x [h] px (null until it is ready, a moment after the card appears). */
@Composable
private fun rememberValley(sky: SkyState, w: Int, h: Int, horizon: Float, unit: Float, ar: Boolean): Pair<ImageBitmap, ImageBitmap>? {
    val density = LocalDensity.current.density
    val shot by produceState<Pair<ImageBitmap, ImageBitmap>?>(null, sky, w, h) {
        if (w <= 0 || h <= 0) return@produceState
        value = withContext(Dispatchers.Default) {
            runCatching { ValleyShot.render(sky, w, h, horizon, unit, density, mirrored = ar).let { it.full.asImageBitmap() to it.front.asImageBitmap() } }.getOrNull()
        }
    }
    return shot
}

/** The light now: the app's own sky inside the app, worked out from the prayer times in the floating window. */
@Composable
private fun skyNow(): SkyState {
    val local = LocalSky.current
    val context = LocalContext.current
    if (local !== SkyEngine.Default) return local
    val s by produceState(SkyEngine.Default) { value = withContext(Dispatchers.IO) { PrayerStatus.skyAt(context) } }
    return s
}

/**
 * The six valley looks of the floating dhikr (approved 2026-12-21): each is a window onto Emran's valley as it is
 * right now, so the card is rose at Maghrib, blue at night and bright at noon. Same motion contract as the other looks.
 */
@Composable
fun ValleyDhikrCard(
    dhikr: FloatingDhikr.Dhikr,
    lang: String,
    motion: CardMotion,
    widthPx: Int,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    look: DhikrLook = DhikrLook(),
) {
    val ar = lang == "ar"
    val density = LocalDensity.current
    val style = look.style
    val k = look.scale
    val a = motion.appear.floatValue
    val held = motion.held.floatValue
    val toX = motion.toX.floatValue
    val cardIn = if (motion.leaving.value) outCubic(part(a, 0f, 1f)) else back(part(a, 0f, 0.6f))
    val textIn = outCubic(part(a, 0.35f, 0.85f))
    val sky = skyNow()
    val widthDp = with(density) { widthPx.toDp() }
    val clickable = Modifier.clickable(remember { MutableInteractionSource() }, indication = null, onClick = onTap)
    val src = if (ar) dhikr.sourceAr else dhikr.sourceEn ?: dhikr.sourceAr
    val en = if (!ar && dhikr.en != dhikr.ar) dhikr.en else null
    // Words on open sky: white, or navy on a bright day sky (the app's own rule for words high in the sky).
    val skyInk = if (sky.darkInk > .5f) NAVY else Color.White
    val skyShadow = if (sky.darkInk > .5f) Shadow(Color.White.copy(alpha = .35f), Offset(0f, 1f), 10f) else Shadow(Color.Black.copy(alpha = .45f), Offset(0f, 2f), 14f)
    val groundShadow = Shadow(Color.Black.copy(alpha = .5f), Offset(0f, 2f), 12f)
    val bar = Brush.horizontalGradient(listOf(look.accent ?: EmranMist, look.accent?.copy(alpha = .6f) ?: EmranSun))

    fun Modifier.enter(shape: Shape) = this
        .graphicsLayer {
            val s = (0.94f + 0.06f * cardIn) * (1f + 0.03f * held) * (1f - 0.5f * toX)
            scaleX = s; scaleY = s
            alpha = part(a, 0f, 0.35f) * (1f - 0.35f * toX)
            translationY = (1f - cardIn) * -22.dp.toPx()
        }
        .shadow((14 + 10 * held).dp, shape, ambientColor = Color.Black.copy(alpha = .5f), spotColor = Color.Black)
        .clip(shape)
        .then(clickable)

    @Composable
    fun TimeBar(m: Modifier = Modifier) {
        Box(m.fillMaxWidth().height(2.5.dp).clip(CircleShape).background(Color.White.copy(alpha = .14f))) {
            Box(Modifier.fillMaxWidth(motion.remaining.floatValue.coerceIn(0.001f, 1f)).height(2.5.dp).clip(CircleShape).background(bar))
        }
    }

    @Composable
    fun Words(color: Color, shadow: Shadow?, arSize: Float = 21f, center: Boolean = true, maxLines: Int = 3, enColor: Color = color.copy(alpha = .78f)) {
        Column(Modifier.fillMaxWidth().graphicsLayer { alpha = textIn; translationY = (1f - textIn) * 8.dp.toPx() }) {
            Text(
                dhikr.ar, color = color, fontSize = (arSize * k).sp, lineHeight = (arSize * 1.7f * k).sp, fontFamily = HafsFontFamily,
                maxLines = maxLines, overflow = TextOverflow.Ellipsis, textAlign = if (center) TextAlign.Center else TextAlign.Start,
                style = TextStyle(textDirection = TextDirection.Rtl, shadow = shadow), modifier = Modifier.fillMaxWidth(),
            )
            if (en != null) Text(
                en, color = enColor, fontSize = (12.5 * k).sp, lineHeight = (17 * k).sp, fontFamily = InterFontFamily,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = if (center) TextAlign.Center else TextAlign.Start,
                style = TextStyle(shadow = shadow), modifier = Modifier.fillMaxWidth(),
            )
            if (!src.isNullOrBlank()) Text(
                src, color = enColor.copy(alpha = enColor.alpha * .75f), fontSize = (10.5 * k).sp, lineHeight = (15 * k).sp, fontFamily = ReadexFontFamily,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = if (center) TextAlign.Center else TextAlign.Start,
                style = TextStyle(shadow = shadow), modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
            )
        }
    }

    @Composable
    fun Valley(w: Dp, h: Dp, horizon: Float, unit: Float, m: Modifier = Modifier, front: Boolean = false, content: @Composable () -> Unit = {}) {
        val px = with(density) { w.roundToPx() to h.roundToPx() }
        val v = rememberValley(sky, px.first, px.second, horizon, unit, ar)
        Box(m.width(w).height(h).background(sky.ground)) {
            if (v != null) Image(v.first, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            content()
            if (front && v != null) Image(v.second, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Box(modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.TopCenter) {
            when (style) {
                FloatingDhikr.Style.ARCH_WINDOW -> {
                    val shape = RoundedCornerShape(26.dp)
                    Column(Modifier.width(widthDp).enter(shape).background(lerp(NIGHT_PANEL, sky.ground, .35f)).padding(top = 14.dp, bottom = 12.dp, start = 16.dp, end = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        val aw = widthDp * .56f
                        Valley(aw, aw * .62f, .66f, 1.35f, Modifier.clip(ArchShape))
                        Spacer(Modifier.height(10.dp))
                        Words(Color.White, null)
                        Spacer(Modifier.height(10.dp))
                        TimeBar()
                    }
                }
                FloatingDhikr.Style.SKY -> {
                    val shape = RoundedCornerShape(26.dp)
                    Valley(widthDp, 168.dp, .58f, .62f, Modifier.enter(shape)) {
                        Column(Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 10.dp)) {
                            Words(skyInk, skyShadow, enColor = skyInk.copy(alpha = .85f))
                            Spacer(Modifier.weight(1f))
                            TimeBar()
                        }
                    }
                }
                FloatingDhikr.Style.HILLS -> {
                    val shape = RoundedCornerShape(26.dp)
                    val long = dhikr.ar.length > 34
                    Valley(widthDp, 172.dp, if (long) .64f else .55f, .70f, Modifier.enter(shape), front = true) {
                        Text(
                            dhikr.ar, color = skyInk, fontSize = ((if (long) 22f else 36f) * k).sp, lineHeight = ((if (long) 36f else 56f) * k).sp,
                            fontFamily = HafsFontFamily, maxLines = if (long) 3 else 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                            style = TextStyle(textDirection = TextDirection.Rtl, shadow = skyShadow),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = if (long) 10.dp else 22.dp).graphicsLayer { alpha = textIn; translationY = (1f - textIn) * 14.dp.toPx() },
                        )
                    }
                    // The meaning and the time stay on the ground, in front of everything.
                    Column(Modifier.width(widthDp).height(172.dp).padding(start = 18.dp, end = 18.dp, bottom = 10.dp).graphicsLayer {
                        val s = (0.94f + 0.06f * cardIn) * (1f + 0.03f * held) * (1f - 0.5f * toX); scaleX = s; scaleY = s
                        alpha = part(a, 0f, 0.35f) * (1f - 0.35f * toX); translationY = (1f - cardIn) * -22.dp.toPx()
                    }) {
                        Spacer(Modifier.weight(1f))
                        if (en != null) Text(en, color = Color.White.copy(alpha = .85f), fontSize = (12.5 * k).sp, lineHeight = (17 * k).sp, fontFamily = InterFontFamily,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, style = TextStyle(shadow = groundShadow),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).graphicsLayer { alpha = textIn })
                        TimeBar()
                    }
                }
                FloatingDhikr.Style.ARCH -> {
                    val aw = minOf(widthDp * .84f, 300.dp)
                    val ah = aw * 1.08f
                    Valley(aw, ah, .55f, 1.15f, Modifier.enter(ArchShape)) {
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to sky.ground.copy(alpha = .92f))))
                        Column(Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, bottom = 12.dp)) {
                            Spacer(Modifier.weight(1f))
                            Words(Color.White, groundShadow)
                            Spacer(Modifier.height(10.dp))
                            TimeBar(Modifier.padding(horizontal = 24.dp))
                        }
                    }
                }
                FloatingDhikr.Style.RIBBON -> {
                    val shape = RoundedCornerShape(20.dp)
                    Valley(widthDp, 58.dp, .30f, .55f, Modifier.enter(shape)) {
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .18f)))
                        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Canvas(Modifier.size(34.dp)) { drawEmranMark(center, size.minDimension) { i -> back(part(a, 0.15f + i * 0.07f, 0.5f + i * 0.07f)) } }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                dhikr.ar, color = Color.White, fontSize = (19 * k).sp, fontFamily = HafsFontFamily, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = TextStyle(textDirection = TextDirection.Rtl, shadow = groundShadow),
                                modifier = Modifier.weight(1f).graphicsLayer { alpha = textIn },
                            )
                        }
                        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(motion.remaining.floatValue.coerceIn(0.001f, 1f)).height(2.5.dp).background(bar))
                    }
                }
                else -> { // SUN
                    val shape = RoundedCornerShape(26.dp)
                    Column(Modifier.width(widthDp).enter(shape).background(lerp(NIGHT_PANEL, sky.ground, .35f))) {
                        BoxWithConstraints {
                            val day = sky.sunGlow > .05f
                            val disc = if (day) lerp(sky.sunColor, Color.White, .3f) else Color(0xFFE8EEFF)
                            Valley(widthDp, 108.dp, .80f, .62f, Modifier, front = true) {
                                // The sun crosses as the time runs out and sinks into the hills at the end.
                                Canvas(Modifier.fillMaxSize()) {
                                    val t = 1f - motion.remaining.floatValue
                                    val x = size.width * (if (ar) .82f - .64f * t else .18f + .64f * t)
                                    val y = size.height * (.42f + .55f * t * t)
                                    val r = 17.dp.toPx()
                                    drawCircle(Brush.radialGradient(listOf(disc.copy(alpha = .45f), disc.copy(alpha = 0f)), Offset(x, y), r * 4f), r * 4f, Offset(x, y))
                                    drawCircle(disc, r, Offset(x, y))
                                }
                            }
                        }
                        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)) {
                            Words(Color.White, null)
                            Spacer(Modifier.height(10.dp))
                            TimeBar()
                        }
                    }
                }
            }
        }
    }
}
