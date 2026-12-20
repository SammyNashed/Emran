package io.github.sammynashed.emran.ui.design

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/**
 * Where the camera looks on a screen. Every screen shows the SAME valley; moving between screens only tilts and
 * zooms the view, so the app feels like one place.
 *
 * [horizon] is how far down the window the hills begin, [unit] how large they are (1 = Home), and [veil] how much
 * the ground's colour rises over the picture, so an inner page's text always has a calm dark surface.
 */
@Immutable
data class ValleyScene(val horizon: Float, val unit: Float, val veil: Float) {
    companion object {
        val Today = ValleyScene(0.53f, 1f, 0f)
        val Dhikr = ValleyScene(0.53f, 1f, 0f)
        val Quran = ValleyScene(0.30f, 0.62f, 0f)
        val Qibla = ValleyScene(0.36f, 0.72f, 0f)
        /** The first moment: looking up, the hills low in the window. */
        val Dawn = ValleyScene(0.74f, 1f, 0f)
        /** Lists, settings, reading: the hills are a low strip behind the header. */
        /** Setup's questions: a short sky for the question, the rest ground for the answers. */
        val Setup = ValleyScene(0.20f, 0.48f, 0f)
        val Inner = ValleyScene(0.105f, 0.40f, 1f)
    }
}

/** A page open INSIDE a tab (a settings page, the list of surahs) asks for the low camera while it is up. */
object ValleyInner {
    var requests by androidx.compose.runtime.mutableIntStateOf(0)
        internal set
}

@Composable
fun InnerPage() {
    androidx.compose.runtime.DisposableEffect(Unit) { ValleyInner.requests++; onDispose { ValleyInner.requests-- } }
}

internal val CameraEase = CubicBezierEasing(0.25f, 0.1f, 0.1f, 1f)

/** The scene on its way to [target], so changing screens moves the camera instead of cutting. Call the result while drawing. */
@Composable
internal fun animatedScene(target: ValleyScene): () -> ValleyScene {
    val h = animateFloatAsState(target.horizon, tween(560, easing = CameraEase), label = "horizon")
    val u = animateFloatAsState(target.unit, tween(560, easing = CameraEase), label = "unit")
    val v = animateFloatAsState(target.veil, tween(420), label = "veil")
    return { ValleyScene(h.value, u.value, v.value) }
}

/** Small seeded random (mulberry32), so the valley is the same valley on every phone and every launch. */
private class Rng(private var s: Int) {
    fun next(): Float {
        s += 0x6D2B79F5
        var t = (s xor (s ushr 15)) * (1 or s)
        t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
        return ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL).toFloat() / 4294967296f
    }
}

private class Noise(seed: Int) {
    private val p = Rng(seed).let { r -> FloatArray(256) { r.next() } }
    fun at(x: Float): Float {
        val i = floor(x).toInt()
        val f = x - i
        val u = f * f * (3 - 2 * f)
        return p[i and 255] * (1 - u) + p[(i + 1) and 255] * u
    }
}

private const val RIDGES = 7
private val AMP = floatArrayOf(26f, 30f, 34f, 40f, 40f, 40f, 34f)
private val OFF = floatArrayOf(-26f, -4f, 22f, 52f, 92f, 142f, 205f)
private val FREQ = floatArrayOf(1.5f, 1.9f, 1.6f, 1.3f, 1.1f, .9f, .75f)
private val N1 = Array(RIDGES) { Noise(31 + it * 17) }
private val N2 = Array(RIDGES) { Noise(90 + it) }

/** Height of ridge [k] under the horizon, in scene units, at [x] (0..1 across the window). */
private fun ridge(k: Int, x: Float): Float =
    OFF[k] - AMP[k] * (N1[k].at(x * FREQ[k] * 2 + k * 3) * 1.5f - .55f) -
        (if (k < 3) 9f - k * 2 else 2.2f) * N2[k].at(x * (if (k < 3) 13 else 8))

private class Tree(val ridge: Int, val x: Float, val dx: Float, val size: Float, val phase: Float)
private class Bush(val ridge: Int, val x: Float, val size: Float)
private class House(val x: Float, val w: Float, val h: Float, val shade: Float)
private class Lamp(val x: Float, val dy: Float, val r: Float, val a: Float, val phase: Float, val speed: Float)

/** Trees and bushes come from one random stream per ridge, exactly as in the approved drawing. */
private val PLANTS: Pair<List<Tree>, List<Bush>> = run {
    val trees = mutableListOf<Tree>(); val bushes = mutableListOf<Bush>()
    for (k in 2..5) {
        val q = Rng(200 + k)
        val centres = when (k) { 2 -> floatArrayOf(.3f, .62f); 3 -> floatArrayOf(.10f, .42f, .95f); 4 -> floatArrayOf(.16f, .86f); else -> floatArrayOf(.95f) }
        val base = floatArrayOf(0f, 0f, 13f, 21f, 34f, 54f)[k]
        for (c in centres) {
            val n = 3 + floor(q.next() * 4).toInt()
            for (b in 0 until n) {
                val s = base * (.62f + q.next() * .55f)
                trees += Tree(k, c, (b - n / 2f) * s * .24f + q.next() * 3, s, c * 9f + b * .55f)
            }
        }
        repeat(intArrayOf(0, 0, 16, 14, 7, 0)[k]) {
            val x = q.next()
            bushes += Bush(k, x, floatArrayOf(0f, 0f, 2f, 3.2f, 5f, 8f)[k] * (.7f + q.next() * .6f))
        }
    }
    trees to bushes
}
private val TREES = PLANTS.first
private val BUSHES = PLANTS.second

private val HOUSES: List<House> = Rng(5).let { q ->
    List(19) { a -> House(.54f + .30f * (a / 19f) + q.next() * 4 / 412f, 6 + q.next() * 8, 5 + q.next() * 8, q.next() * .35f) }
}
private val LAMPS: List<Lamp> = Rng(12).let { q ->
    List(40) { i -> Lamp(.565f + .26f * q.next(), q.next() * 9 - 5, .5f + q.next() * .6f, .55f + q.next() * .45f, i * 2.399f, .35f + (i % 7) * .22f) }
}
private const val MINARET_X = .665f

/** Pixel measures of the scene for one window size. */
internal class Frame(val w: Float, val h: Float, val unit: Float) {
    private val wide = w > h
    /** One drawing unit in pixels at zoom 1 (the drawing was made on a 412 x 892 sheet). */
    val base: Float = if (wide) w / 892f * .9f else h / 892f
    val u: Float = base * unit
    fun y(k: Int, x: Float): Float = u * ridge(k, x)
}

/**
 * The hills, painted once per light and size into three bitmaps (far hills with the village, the fourth ridge, the
 * nearest ground), so the trees and lamps between them can move while the hills cost three textured quads a frame.
 * Built off the main thread.
 */
internal class ValleyPlates(val sky: SkyState, val w: Int, val h: Int, val unit: Float, val mirrored: Boolean) {
    val frame = Frame(w.toFloat(), h.toFloat(), unit)
    /** Every plate starts this far above the horizon. */
    val above = 78f * frame.u
    val plates: List<Bitmap>

    init {
        val c = List(RIDGES) { ridgeColor(sky, it) }
        val bottom = 250f * frame.u
        plates = listOf(0..3, 4..4, 5..6).map { group ->
            val bmp = Bitmap.createBitmap(w, (above + bottom).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val cv = Canvas(bmp)
            cv.translate(0f, above)
            for (k in group) paintRidge(cv, k, c[k], bmp.height - above)
            bmp.prepareToDraw()
            bmp
        }
    }

    private val sunX get() = (if (mirrored) 1f - sky.sunX else sky.sunX) * w

    private fun paintRidge(cv: Canvas, k: Int, col: Color, floor: Float) {
        val f = frame
        val u = f.u
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        val plant = lerp(col, sky.ground, .35f)
        if (k < 4) for (t in TREES) if (t.ridge == k) {
            p.color = plant.toArgb()
            val x = t.x * w + t.dx * u
            cv.drawPath(treePath(x, f.y(k, x / w) + 2 * u, t.size * u), p)
        }
        p.color = plant.toArgb()
        for (b in BUSHES) if (b.ridge == k) {
            val x = b.x * w; val s = b.size * u; val y = f.y(k, b.x) - s * .35f
            cv.drawOval(x - s * 1.25f, y - s, x + s * 1.25f, y + s, p)
        }
        if (k == 3) village(cv, col, p)

        // The hill itself: its own colour at the crest, sinking into mist at its foot.
        val mist = lerp(sky.far, sky.glow, .45f)
        val foot = if (k < RIDGES - 1) lerp(col, mist, .5f - .05f * k) else col
        val line = Path()
        val step = (w / 360f).coerceAtLeast(1f)
        var x = 0f
        line.moveTo(0f, f.y(k, 0f))
        while (x < w) { x += step; line.lineTo(x, f.y(k, x / w)) }
        val body = Path(line).apply { lineTo(x, floor); lineTo(0f, floor); close() }
        p.shader = LinearGradient(0f, u * (OFF[k] - AMP[k]), 0f, u * (OFF[k] + 90 + k * 16), col.toArgb(), foot.toArgb(), Shader.TileMode.CLAMP)
        cv.drawPath(body, p)
        // Low light catching the crest, strongest under the sun.
        if (k > 1 && sky.sunGlow > .02f) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.1f * f.base
            p.shader = RadialGradient(
                sunX, 0f, w * .7f,
                sky.sunColor.copy(alpha = ((.55f - .06f * k) * sky.sunGlow).coerceIn(0f, 1f)).toArgb(), sky.sunColor.copy(alpha = 0f).toArgb(), Shader.TileMode.CLAMP,
            )
            cv.drawPath(line, p)
        }
        // The nearest hills dissolve into the ground the words stand on.
        if (k >= 4) {
            val g = Paint(Paint.DITHER_FLAG)
            g.shader = LinearGradient(0f, 110 * u, 0f, 246 * u, sky.ground.copy(alpha = 0f).toArgb(), sky.ground.toArgb(), Shader.TileMode.CLAMP)
            val save = cv.save(); cv.clipPath(body); cv.drawRect(0f, 0f, w.toFloat(), floor, g); cv.restoreToCount(save)
        }
    }

    private fun village(cv: Canvas, col: Color, p: Paint) {
        val f = frame; val u = f.u
        val base = lerp(col, sky.far, .18f)
        for (b in HOUSES) {
            val x = b.x * w; val y = f.y(3, b.x) + 3 * u
            p.color = lerp(base, sky.ground, b.shade).toArgb()
            cv.drawRect(x, y - b.h * u, x + b.w * u, y + 4 * u, p)
            if (sky.sunGlow > .5f) {
                p.color = sky.sunColor.copy(alpha = .22f).toArgb()
                cv.drawRect(x, y - b.h * u, x + b.w * u, y - b.h * u + .9f * f.base, p)
            }
        }
        val x = MINARET_X * w; val y = f.y(3, MINARET_X)
        p.color = lerp(base, sky.ground, .3f).toArgb()
        cv.drawRect(x, y - 25 * u, x + 3.4f * u, y + 2 * u, p)
        cv.drawPath(Path().apply { moveTo(x - .4f * u, y - 25 * u); lineTo(x + 1.7f * u, y - 31 * u); lineTo(x + 3.8f * u, y - 25 * u); close() }, p)
    }
}

private fun ridgeColor(sky: SkyState, k: Int): Color = lerp(sky.far, sky.ground, (k / (RIDGES - 1f)).pow(.82f))

/** A cypress [h] pixels tall standing at ([x], [y]). */
private fun treePath(x: Float, y: Float, h: Float): Path = Path().apply {
    val w = h * .2f
    moveTo(x, y - h)
    cubicTo(x + w * .5f, y - h * .72f, x + w * .62f, y - h * .2f, x + w * .22f, y)
    lineTo(x - w * .22f, y)
    cubicTo(x - w * .62f, y - h * .2f, x - w * .5f, y - h * .72f, x, y - h)
    close()
}

private class Cloud(val x: Float, val y: Float, val w: Float, val h: Float, val a: Float, val speed: Float)
private val CLOUDS: List<Cloud> = Rng(41).let { r ->
    List(12) { Cloud(r.next(), .40f + r.next() * .52f, 90 + r.next() * 170, 7f + r.next() * 12, .26f + r.next() * .26f, 12f + r.next() * 18f) }
}

private class Star(val x: Float, val y: Float, val r: Float, val a: Float, val phase: Float, val speed: Float)
private val STARS: List<Star> = Rng(7).let { r ->
    List(150) { i -> Star(r.next(), r.next().pow(1.25f) * .85f, .38f + r.next().pow(5) * 1.1f, .25f + r.next() * .65f, i * 1.7f, .7f + (i % 6) * .4f) }
}

/** Draws everything in the valley that moves, and the finished hills between it. One per window. */
internal class ValleyPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dst = android.graphics.RectF()
    private val birdPath = android.graphics.Path()
    private val tree = treePath(0f, 0f, 100f)
    private val moonPath = Path()
    private val tints = android.util.SparseArray<android.graphics.PorterDuffColorFilter>()

    /** A soft round blot, stretched into streak clouds and lamp halos (cheaper than a gradient each). */
    private val blot: Bitmap by lazy {
        val n = 64
        Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).also { b ->
            Canvas(b).drawRect(0f, 0f, n.toFloat(), n.toFloat(), Paint().apply {
                shader = RadialGradient(n / 2f, n / 2f, n / 2f, android.graphics.Color.WHITE, 0x00FFFFFF, Shader.TileMode.CLAMP)
            })
        }
    }

    private fun tint(color: Color): android.graphics.PorterDuffColorFilter {
        val argb = color.copy(alpha = 1f).toArgb()
        if (tints.size() > 48) tints.clear() // the light is moving and every frame brings new colours
        return tints.get(argb) ?: android.graphics.PorterDuffColorFilter(argb, android.graphics.PorterDuff.Mode.SRC_IN).also { tints.put(argb, it) }
    }

    /** One cypress, drawn once; the wind only tilts the picture (a tilted path is cut out anew every frame). */
    private val treeArt: Bitmap by lazy {
        Bitmap.createBitmap(120, 240, Bitmap.Config.ARGB_8888).also { b ->
            val c = Canvas(b)
            c.scale(2f, 2f); c.translate(30f, 110f)
            c.drawPath(tree, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
        }
    }
    private val treeBox = android.graphics.RectF(-30f, -110f, 30f, 10f)

    private var moonArt: Bitmap? = null
    private var moonKey = 0L

    private fun blot(cv: Canvas, x: Float, y: Float, rx: Float, ry: Float, color: Color, alpha: Float) {
        if (alpha <= .004f) return
        bmpPaint.colorFilter = tint(color)
        bmpPaint.alpha = (alpha.coerceIn(0f, 1f) * 255).toInt()
        dst.set(x - rx, y - ry, x + rx, y + ry)
        cv.drawBitmap(blot, null, dst, bmpPaint)
        bmpPaint.colorFilter = null
    }

    /** The still part of the sky: its gradient and the light around the sun and moon. Recorded once per light. */
    fun sky(scope: DrawScope, sky: SkyState, scene: ValleyScene, mirrored: Boolean) = with(scope) {
        val w = size.width; val h = size.height
        val hz = h * scene.horizon
        drawRect(Brush.verticalGradient(0f to sky.top, .42f to sky.mid, .8f to sky.low, 1f to sky.glow, startY = 0f, endY = (hz * 1.06f).coerceAtLeast(1f)))
        fun x(v: Float) = (if (mirrored) 1f - v else v) * w
        fun y(v: Float) = v * h * (scene.horizon / .53f)
        val reach = minOf(w, h)
        if (sky.sunGlow > .01f) {
            val c = Offset(x(sky.sunX), y(sky.sunY)); val col = sky.sunColor
            for ((r, a) in listOf(1.1f to .34f, .5f to .38f, .2f to .5f)) drawRect(
                Brush.radialGradient(0f to col.copy(alpha = a * sky.sunGlow), .4f to col.copy(alpha = a * .32f * sky.sunGlow), 1f to col.copy(alpha = 0f), center = c, radius = reach * r),
                topLeft = Offset(c.x - reach * r, c.y - reach * r), size = Size(2 * reach * r, 2 * reach * r), // only where it reaches
            )
            if (sky.sunDisc > .01f) {
                val u = Frame(w, h, scene.unit).u
                drawCircle(col.copy(alpha = sky.sunDisc), (24f - 7f * sky.sunHigh) * u, c)
            }
        }
        if (sky.moon > .01f && !SkySettings.calm) {
            val u = Frame(w, h, scene.unit).u
            val lit = sky.moonPhase.let { (1 - kotlin.math.cos(it * 2 * PI.toFloat())) / 2 }
            val c = Offset(x(MOON_X), y(MOON_Y))
            drawCircle(Brush.radialGradient(listOf(Color(0xFFC8DAFF).copy(alpha = .30f * sky.moon * (.25f + .75f * lit)), Color(0x00C8DAFF)), c, 23f * 6 * u), 23f * 6 * u, c)
        }
    }

    fun draw(
        scope: DrawScope, sky: SkyState, scene: ValleyScene, mirrored: Boolean, time: Float,
        plates: ValleyPlates?, plateAlpha: Float, old: ValleyPlates?,
    ) = with(scope) {
        val w = size.width; val h = size.height
        val hz = h * scene.horizon
        val f = Frame(w, h, scene.unit)
        val d = density
        val calm = SkySettings.calm
        val t = if (calm) 0f else time
        if (!calm) {
            stars(this, sky, hz, t)
            shootingStar(this, sky, hz, t)
            drawIntoCanvas { clouds(it.nativeCanvas, sky, hz, w, h, t) }
        }
        if (sky.moon > .01f) drawIntoCanvas { moon(it.nativeCanvas, sky, (if (mirrored) 1f - MOON_X else MOON_X) * w, MOON_Y * h * (scene.horizon / .53f), 23f * f.u) }

        if (!calm) drawIntoCanvas { birds(it.nativeCanvas, sky, hz, f, t) }

        // Everything under the hills is ground, whatever is still being painted.
        drawRect(sky.ground, Offset(0f, hz + 205f * f.u), Size(w, (h - hz).coerceAtLeast(0f)))
        drawIntoCanvas { c ->
            val cv = c.nativeCanvas
            if (old != null && plateAlpha < 1f) hills(cv, old, sky, f, hz, 1f, t, d)
            if (plates != null && plateAlpha > 0f) hills(cv, plates, sky, f, hz, plateAlpha, t, d)
        }
        if (scene.veil > .01f) {
            val v = scene.veil
            val g = sky.ground
            drawRect(Brush.verticalGradient(
                0f to g.copy(alpha = .34f * v), .30f to g.copy(alpha = .50f * v), .62f to g.copy(alpha = .86f * v), 1f to g.copy(alpha = v),
                startY = 0f, endY = (hz + 110f * f.u).coerceAtLeast(1f),
            ))
        }
    }

    private fun stars(scope: DrawScope, sky: SkyState, hz: Float, t: Float) = with(scope) {
        if (sky.stars <= .01f) return@with
        val margin = 6f * density; val fade = 26f * density
        val count = (STARS.size * sky.stars.coerceIn(0f, 1f)).toInt()
        for (i in 0 until count) {
            val s = STARS[i]
            val x = s.x * size.width; val y = s.y * hz
            val quiet = StarQuiet.visibility(x, y, margin, fade)
            if (quiet <= .01f) continue
            val twinkle = .62f + .38f * sin(t * s.speed * 1.5f + s.phase)
            drawCircle(Color.White.copy(alpha = (s.a * twinkle * quiet * (1 - s.y)).coerceIn(0f, 1f)), s.r * density, Offset(x, y))
        }
    }

    private fun clouds(cv: Canvas, sky: SkyState, hz: Float, w: Float, h: Float, t: Float) {
        val u = if (w > h) w / 892f else h / 892f
        for (c in CLOUDS) {
            val half = c.w * u
            val span = w + 2 * half
            val x = ((c.x * span + t.toDouble() * c.speed * u) % span).toFloat() - half
            // A body and a shoulder, so it reads as a cloud and the eye can follow it. Thinner behind words at night.
            val a = c.a * (1f - .45f * sky.stars)
            val y = hz * c.y; val rise = c.h * u
            blot(cv, x, y, half, rise, sky.cloud, a)
            blot(cv, x - half * .22f, y - rise * .7f, half * .42f, rise * 1.25f, sky.cloud, a * .9f)
        }
    }

    /** Now and then at night, one falls. */
    private fun shootingStar(scope: DrawScope, sky: SkyState, hz: Float, t: Float) = with(scope) {
        if (sky.stars < .6f) return@with
        val every = 13f
        val p = (t % every) / .9f
        if (p >= 1f) return@with
        val n = (t / every).toInt()
        val r = Rng(700 + n)
        val x0 = (.15f + r.next() * .6f) * size.width; val y0 = (.06f + r.next() * .38f) * hz
        val dir = if (n % 2 == 0) 1f else -1f
        val reach = size.minDimension * .42f
        val head = Offset(x0 + dir * reach * p, y0 + reach * .36f * p)
        val long = reach * .34f * sin(p * PI.toFloat())
        val tail = Offset(head.x - dir * long, head.y - long * .36f)
        val a = sin(p * PI.toFloat()) * sky.stars
        drawLine(Brush.linearGradient(listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = .9f * a)), tail, head), tail, head, 1.6f * density, androidx.compose.ui.graphics.StrokeCap.Round)
    }

    /** By day a small flock crosses the valley, low over the hills, beating and gliding. */
    private fun birds(cv: Canvas, sky: SkyState, hz: Float, f: Frame, t: Float) {
        val day = (1f - sky.stars * 2.2f).coerceIn(0f, 1f)
        if (day <= .01f) return
        val every = 34f; val cross = 24f
        val p = (t % every) / cross
        if (p >= 1f) return
        val n = (t / every).toInt()
        val dir = if (n % 2 == 0) 1f else -1f
        val u = f.base
        val lead = if (dir > 0) -60f * u + p * (f.w + 170f * u) else f.w + 60f * u - p * (f.w + 170f * u)
        val line = hz * (.66f + .10f * sin(n * 1.7f))
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = 1.5f * u
        paint.color = lerp(sky.ground, sky.far, .25f).copy(alpha = .78f * day).toArgb()
        for (i in 0 until 7) {
            val row = (i + 1) / 2; val side = if (i % 2 == 0) 1f else -1f
            val x = lead - dir * row * 15f * u + 3f * u * sin(t * .5f + i * 1.9f)
            val y = line + side * row * 7.5f * u + 4f * u * sin(t * .62f + i * 1.3f) - 22f * u * sin(p * PI.toFloat())
            val span = (6.6f - row * .5f) * u
            val glide = (sin(t * .8f + i * .7f) * .5f + .5f)
            val beat = sin(t * 9.5f + i * 1.1f) * (.35f + .65f * glide)
            val tip = -span * (.28f + .42f * beat)
            birdPath.reset()
            birdPath.moveTo(x - span, y + tip)
            birdPath.quadTo(x - span * .45f, y - span * .30f + tip * .35f, x, y)
            birdPath.quadTo(x + span * .45f, y - span * .30f + tip * .35f, x + span, y + tip)
            cv.drawPath(birdPath, paint)
        }
        paint.style = Paint.Style.FILL
    }

    /** Thin mist sliding along the folds between the hills, each layer at its own pace. */
    private fun mist(cv: Canvas, sky: SkyState, f: Frame, hz: Float, alpha: Float, t: Float, layer: Int) {
        val col = lerp(sky.far, sky.glow, .55f)
        for (i in 0 until 3) {
            val half = (120f + 45f * i) * f.u
            val span = f.w + 2 * half
            val speed = (if (layer == 0) 11f else 17f) + i * 4f
            val x = (((i * .27f + layer * .13f) * span + t.toDouble() * speed * f.u) % span).toFloat() - half
            val y = hz + (if (layer == 0) 58f + 13f * i else 118f + 16f * i) * f.u
            blot(cv, x, y, half, (9f + 3f * i) * f.u, col, (if (layer == 0) .26f else .17f) * alpha)
        }
    }

    /** The moon in its real phase, drawn from two arcs. [SkyState.moonPhase]: 0 new, .5 full. */
    private fun moon(cv: Canvas, sky: SkyState, x: Float, y: Float, r: Float) {
        // Painted once for its size and phase (the camera's move between tabs scales the last one).
        val half = r * 1.1f
        val key = (sky.moonPhase * 200).toLong()
        var art = moonArt
        if (art == null || moonKey != key || art.width < half * 2 - 1) {
            val n = (half * 2).toInt().coerceAtLeast(2)
            art = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            paintMoon(Canvas(art), sky.moonPhase, n / 2f, n / 2f, n / 2.2f)
            moonArt = art; moonKey = key
        }
        bmpPaint.alpha = (sky.moon.coerceIn(0f, 1f) * 255).toInt()
        dst.set(x - half, y - half, x + half, y + half)
        cv.drawBitmap(art!!, null, dst, bmpPaint)
    }

    private fun paintMoon(cv: Canvas, ph: Float, x: Float, y: Float, r: Float) {
        val a = 1f
        val save = cv.save()
        cv.translate(x, y)
        cv.rotate(if (ph < .5f) -28f else 28f)
        paint.style = Paint.Style.FILL
        paint.shader = null
        paint.color = Color(0xFF8FA6D2).copy(alpha = .46f * a).toArgb()
        cv.drawCircle(0f, 0f, r, paint)
        val k = kotlin.math.cos(ph * 2 * PI.toFloat()) // 1 new, 0 half, -1 full
        val wide = (kotlin.math.abs(k) * r).coerceAtLeast(.5f)
        if (ph >= .5f) cv.scale(-1f, 1f)
        moonPath.reset()
        moonPath.addArc(-r, -r, r, r, -90f, 180f)
        dst.set(-wide, -r, wide, r)
        moonPath.arcTo(dst, 90f, if (k < 0) 180f else -180f)
        moonPath.close()
        paint.shader = LinearGradient(-r, 0f, r, 0f, 0xFFC9D6F0.toInt(), 0xFFFBFAF2.toInt(), Shader.TileMode.CLAMP)
        paint.alpha = (a * 255).toInt()
        cv.drawPath(moonPath, paint)
        paint.shader = null
        cv.clipPath(moonPath)
        paint.color = Color(0xFF788CB4).copy(alpha = .16f * a).toArgb()
        for (i in MARIA.indices step 3) cv.drawCircle(MARIA[i] * r, MARIA[i + 1] * r, MARIA[i + 2] * r, paint)
        cv.restoreToCount(save)
    }

    private fun hills(cv: Canvas, p: ValleyPlates, sky: SkyState, f: Frame, hz: Float, alpha: Float, t: Float, d: Float) {
        val k = f.u / p.frame.u
        fun plate(i: Int) {
            bmpPaint.alpha = (alpha * 255).toInt()
            val b = p.plates[i]
            dst.set(0f, hz - p.above * k, f.w, hz - p.above * k + b.height * k)
            cv.drawBitmap(b, null, dst, bmpPaint)
        }
        plate(0)
        if (t != 0f) mist(cv, sky, f, hz, alpha, t, 0)
        lamps(cv, sky, f, hz, alpha, t)
        trees(cv, 4, p.sky, f, hz, alpha, t)
        plate(1)
        if (t != 0f) mist(cv, sky, f, hz, alpha, t, 1)
        trees(cv, 5, p.sky, f, hz, alpha, t)
        plate(2)
    }

    /** The village after dark: each lamp breathes on its own, and now and then one gutters. */
    private fun lamps(cv: Canvas, sky: SkyState, f: Frame, hz: Float, alpha: Float, t: Float) {
        if (sky.lights <= .01f) return
        for (l in LAMPS) {
            val breathe = .80f + .20f * sin(t * l.speed * 2.2f + l.phase)
            val gutter = if (sin(t * l.speed * .53f + l.phase * 3f) > .93f) .45f else 1f
            val on = sky.lights * breathe * gutter * alpha
            val x = l.x * f.w; val y = hz + f.y(3, l.x) + l.dy * f.u
            val r = l.r * f.base * (.5f + .5f * f.unit)
            blot(cv, x, y, r * 8f, r * 8f, LAMP_HALO, on * .30f)
            paint.shader = null
            paint.color = LAMP.copy(alpha = (on * l.a).coerceIn(0f, 1f)).toArgb()
            cv.drawCircle(x, y, r, paint)
        }
    }

    /** The near cypresses lean with a slow wind that crosses the valley; the tips move, the feet stay put. */
    private fun trees(cv: Canvas, k: Int, sky: SkyState, f: Frame, hz: Float, alpha: Float, t: Float) {
        bmpPaint.colorFilter = tint(lerp(ridgeColor(sky, k), sky.ground, .35f))
        bmpPaint.alpha = (alpha.coerceIn(0f, 1f) * 255).toInt()
        for (tr in TREES) {
            if (tr.ridge != k) continue
            val x = tr.x * f.w + tr.dx * f.u
            val gust = .55f + .45f * sin(t * .42f - tr.x * 4f)
            val lean = gust * (.045f + .075f * sin(t * 1.35f - tr.phase * .6f - tr.x * 5f) + .022f * sin(t * 3.1f - tr.phase * 1.7f))
            val save = cv.save()
            cv.translate(x, hz + f.y(k, x / f.w) + 2 * f.u)
            cv.skew(-lean, 0f)
            val s = tr.size * f.u / 100f
            cv.scale(s, s)
            cv.drawBitmap(treeArt, null, treeBox, bmpPaint)
            cv.restoreToCount(save)
        }
        bmpPaint.colorFilter = null
    }

    private companion object {
        const val MOON_X = .74f
        const val MOON_Y = .27f
        val MARIA = floatArrayOf(.25f, -.35f, .3f, .5f, .2f, .22f, -.1f, .3f, .26f, .1f, -.65f, .14f)
        val LAMP = Color(0xFFFFDEA0)
        val LAMP_HALO = Color(0xFFFFC878)
    }
}
