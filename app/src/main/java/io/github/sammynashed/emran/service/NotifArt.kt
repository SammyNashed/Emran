package io.github.sammynashed.emran.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import io.github.sammynashed.emran.R
import io.github.sammynashed.emran.data.PrayerNames
import io.github.sammynashed.emran.data.TimeFormat
import io.github.sammynashed.emran.ui.design.SkyState
import io.github.sammynashed.emran.ui.design.ValleyShot
import java.time.Instant

/**
 * The prayer-times notification's looks (approved 2026-12-21, "round 2"): every one is the app's own valley, painted for
 * THIS hour, so the notification is pink at Maghrib, blue at night and bright at noon, like the app. Only [Look.SKIES]
 * shows several hours at once (each prayer's own sky), so it does not follow the clock.
 *
 * The art is a bitmap; the countdown is a real Chronometer laid over it by the layout ([Slot] says where), so it ticks
 * without redrawing anything. [Art.front] is the near hills alone, laid OVER the countdown for [Look.HILLS].
 */
object NotifArt {
    enum class Look(val id: String, val en: String, val ar: String) {
        WINDOW("window", "Window on the valley", "نافذة على الوادي"),
        HILLS("hills", "Behind the hills", "خلف التلال"),
        PANORAMA("panorama", "The whole day", "اليوم كله"),
        SKIES("skies", "Five skies", "خمس سماوات"),
        SUNPATH("sunpath", "The sun's path", "مسار الشمس"),
        NAME("name", "The name on the sky", "الاسم على السماء"),
        STRIP("strip", "Thin strip", "شريط رفيع"),
        RISING("rising", "The light rising", "الضوء الصاعد");

        /** Shows the whole day rather than only the next prayer. */
        val wholeDay get() = this == PANORAMA || this == SKIES || this == SUNPATH
    }

    /** Where the layout puts the ticking countdown. NONE: it ticks in the notification's header instead. */
    enum class Slot { BOTTOM_LEFT, BOTTOM_RIGHT, TOP_CENTER, SIDE_LEFT, SIDE_RIGHT, ACCENT_LEFT, ACCENT_RIGHT, NONE }

    class Art(val bg: Bitmap, val front: Bitmap?, val slot: Slot)

    /** Width and height of the expanded picture, and of the folded strip, in px. */
    /** Matched to the panel's width on this phone, so nothing is cropped or stretched. */
    var W = 900
        private set
    const val H = 290
    const val SH = 124
    private const val ORANGE = 0xFFFF7F24.toInt()
    private const val INDIGO = 0xFF8286FF.toInt()

    class Day(val times: List<Long>, val next: Int, val zone: java.time.ZoneId)

    private var inter: Typeface? = null
    private var readex: Typeface? = null
    private var bodoni: Typeface? = null
    private fun fonts(c: Context) {
        if (inter == null) inter = runCatching { ResourcesCompat.getFont(c, R.font.inter) }.getOrNull() ?: Typeface.SANS_SERIF
        if (readex == null) readex = runCatching { ResourcesCompat.getFont(c, R.font.readex_pro) }.getOrNull() ?: Typeface.SANS_SERIF
        if (bodoni == null) bodoni = runCatching { ResourcesCompat.getFont(c, R.font.bodoni_moda) }.getOrNull() ?: Typeface.SERIF
    }

    private fun text(c: Context, ar: Boolean, size: Float, color: Int, weight: Int = 400, shadow: Boolean = true) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        fonts(c)
        typeface = Typeface.create(if (ar) readex else inter, weight, false)
        textSize = size; this.color = color
        if (shadow) setShadowLayer(size * .22f, 0f, size * .05f, 0x66000000)
    }

    private fun name(i: Int, ar: Boolean) = PrayerNames.name(PrayerStatus.NAMES[i], ar)
    private fun clock(c: Context, d: Day, i: Int, ar: Boolean) =
        TimeFormat.full(Instant.ofEpochMilli(d.times[i]).atZone(d.zone).toLocalDateTime(), ar, TimeFormat.is24(c))
    private fun short(c: Context, d: Day, i: Int, ar: Boolean) = clock(c, d, i, ar).replace(Regex("\\s+(AM|PM|ص|م)$"), "")

    private fun rounded(b: Bitmap, r: Float = 40f) = ValleyShot.shape(b, r).also { if (it !== b) b.recycle() }

    /** A soft dark rise from the bottom, so white words on the ground always read. */
    private fun shade(cv: Canvas, sky: SkyState, w: Int, h: Int, from: Float, alpha: Float) {
        val g = sky.ground.toArgb()
        cv.drawRect(0f, h * from, w.toFloat(), h.toFloat(), Paint().apply {
            shader = LinearGradient(0f, h * from, 0f, h.toFloat(), g and 0x00FFFFFF, (g and 0x00FFFFFF) or ((alpha * 255).toInt() shl 24), Shader.TileMode.CLAMP)
        })
    }

    /**
     * The art for [look] at [now]. [sky] is the light now ([PrayerStatus.skyAt]); [skyAt] gives the light at another time
     * (only [Look.SKIES] asks). [dark] is the system shade, for words drawn straight on the panel.
     */
    fun draw(c: Context, look: Look, d: Day, sky: SkyState, ar: Boolean, dark: Boolean, skyAt: (Long) -> SkyState): Art {
        val dens = c.resources.displayMetrics.density
        W = ((c.resources.displayMetrics.widthPixels / dens - 64f) / 110f * H).toInt().coerceIn(640, 1400)
        return when (look) {
            Look.WINDOW -> {
                val s = ValleyShot.render(sky, W, H, .50f, .62f, dens, mirrored = ar)
                val cv = Canvas(s.full)
                shade(cv, sky, W, H, .35f, .55f)
                val p = text(c, ar, 34f, 0xEEFFFFFF.toInt(), 500)
                val label = "${name(d.next, ar)} · ${clock(c, d, d.next, ar)}"
                if (ar) { p.textAlign = Paint.Align.RIGHT; cv.drawText(label, W - 44f, H - 172f, p) } else cv.drawText(label, 44f, H - 172f, p)
                s.front.recycle()
                Art(rounded(s.full), null, if (ar) Slot.BOTTOM_RIGHT else Slot.BOTTOM_LEFT)
            }
            Look.HILLS -> {
                val s = ValleyShot.render(sky, W, H, .61f, .70f, dens, mirrored = ar)
                Art(rounded(s.full), rounded(s.front), Slot.TOP_CENTER)
            }
            Look.PANORAMA -> {
                val s = ValleyShot.render(sky, W, H, .36f, .60f, dens, mirrored = ar)
                s.front.recycle()
                val cv = Canvas(s.full)
                shade(cv, sky, W, H, .30f, .80f)
                val col = (W - 50f) / 6f
                for (k in 0 until 6) {
                    val i = if (ar) 5 - k else k
                    val x = 25f + col * k + col / 2
                    val next = i == d.next
                    val n = text(c, ar, 25f, if (next) ORANGE else 0xCCFFFFFF.toInt(), if (next) 600 else 400).apply { textAlign = Paint.Align.CENTER }
                    val t = text(c, ar, 40f, if (next) ORANGE else 0xF2FFFFFF.toInt(), if (next) 500 else 300).apply { textAlign = Paint.Align.CENTER }
                    cv.drawText(name(i, ar), x, H - 82f, n)
                    cv.drawText(short(c, d, i, ar), x, H - 36f, t)
                    if (next) {
                        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(x, H - 14f, 22f, ORANGE, ORANGE and 0x00FFFFFF, Shader.TileMode.CLAMP) }
                        cv.drawCircle(x, H - 14f, 22f, dot)
                        cv.drawCircle(x, H - 14f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ORANGE })
                    }
                }
                Art(rounded(s.full), null, Slot.NONE)
            }
            Look.SKIES -> skies(c, d, ar, dark, dens, skyAt)
            Look.SUNPATH -> sunPath(c, d, sky, ar, dens)
            Look.NAME -> {
                val s = ValleyShot.render(sky, W, H, .62f, .62f, dens, mirrored = !ar)
                s.front.recycle()
                val cv = Canvas(s.full)
                shade(cv, sky, W, H, .5f, .5f)
                fonts(c)
                val big = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = if (ar) Typeface.create(readex, 600, false) else bodoni
                    textSize = if (ar) 84f else 78f; color = 0xF5FFFFFF.toInt()
                    setShadowLayer(26f, 0f, 3f, 0x55000000)
                }
                val small = text(c, ar, 27f, 0xDDFFFFFF.toInt(), 400)
                val nm = name(d.next, ar)
                val time = clock(c, d, d.next, ar)
                if (ar) {
                    big.textAlign = Paint.Align.RIGHT; small.textAlign = Paint.Align.RIGHT
                    cv.drawText(nm, W - 44f, 92f, big)
                    cv.drawText(time, W - 44f, 132f, small)
                } else {
                    cv.drawText(nm, 40f, 84f, big)
                    cv.drawText(time, 44f, 126f, small)
                }
                Art(rounded(s.full), null, if (ar) Slot.BOTTOM_RIGHT else Slot.BOTTOM_LEFT)
            }
            Look.STRIP -> strip(c, d, sky, ar)
            Look.RISING -> rising(c, d, sky, ar, dens)
        }
    }

    /** The folded notification: a thin ribbon of the valley with the name; the countdown sits at its end. */
    fun strip(c: Context, d: Day, sky: SkyState, ar: Boolean): Art {
        val dens = c.resources.displayMetrics.density
        val s = ValleyShot.render(sky, W, SH, .30f, .58f, dens, mirrored = !ar)
        s.front.recycle()
        val cv = Canvas(s.full)
        shade(cv, sky, W, SH, 0f, .35f)
        val p = text(c, ar, 36f, 0xF5FFFFFF.toInt(), 500)
        val q = text(c, ar, 30f, 0xCCFFFFFF.toInt(), 400)
        val nm = name(d.next, ar); val t = clock(c, d, d.next, ar)
        val y = SH / 2f + 13f
        if (ar) {
            p.textAlign = Paint.Align.RIGHT; q.textAlign = Paint.Align.RIGHT
            cv.drawText(nm, W - 36f, y, p)
            cv.drawText(t, W - 36f - p.measureText(nm) - 16f, y, q)
        } else {
            cv.drawText(nm, 36f, y, p)
            cv.drawText(t, 36f + p.measureText(nm) + 16f, y, q)
        }
        return Art(rounded(s.full, 34f), null, if (ar) Slot.SIDE_LEFT else Slot.SIDE_RIGHT)
    }

    private fun skies(c: Context, d: Day, ar: Boolean, dark: Boolean, dens: Float, skyAt: (Long) -> SkyState): Art {
        val out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        // Each prayer's sky a little after its time; the five pillars keep their heights.
        val prayers = intArrayOf(0, 2, 3, 4, 5)
        val after = longArrayOf(12, 40, 40, 6, 50)
        val heights = floatArrayOf(.62f, .81f, 1f, .81f, .62f)
        val pw = 80; val gap = 14f
        val top = 14f; val maxH = H - 70f
        val total = 5 * pw + 4 * gap
        val x0 = if (ar) W - 30f - total else 30f
        val soft = if (dark) 0xB3FFFFFF.toInt() else 0x991B1726.toInt()
        for (k in 0 until 5) {
            val slot = if (ar) 4 - k else k
            val i = prayers[k]
            val h = (maxH * heights[k]).toInt()
            val sky = skyAt(d.times[i] + after[k] * 60_000)
            val shot = ValleyShot.render(sky, pw, h, .58f, 2.1f, dens)
            shot.front.recycle()
            val arch = ValleyShot.shape(shot.full, 0f, arch = true)
            shot.full.recycle()
            val x = x0 + slot * (pw + gap)
            val y = top + maxH - h
            cv.drawBitmap(arch, x, y, null)
            arch.recycle()
            val next = i == d.next
            if (next) {
                val r = pw / 2f
                val path = Path().apply {
                    moveTo(x, y + h); lineTo(x, y + r); arcTo(x, y, x + pw, y + 2 * r, 180f, 180f, false); lineTo(x + pw, y + h); close()
                }
                cv.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f; color = ORANGE })
            }
            val lp = text(c, ar, 25f, if (next) (if (dark) ORANGE else 0xFFC4520A.toInt()) else soft, if (next) 600 else 400, shadow = false)
            lp.textAlign = Paint.Align.CENTER
            cv.drawText(name(i, ar), x + pw / 2f, H - 18f, lp)
        }
        // The next prayer and its time beside the pillars; the countdown ticks under them (Slot.END).
        val tp = text(c, ar, 34f, soft, 400, shadow = false)
        val label = "${name(d.next, ar)} · ${clock(c, d, d.next, ar)}"
        if (ar) cv.drawText(label, 34f, H * .22f, tp) else { tp.textAlign = Paint.Align.RIGHT; cv.drawText(label, W - 34f, H * .22f, tp) }
        return Art(out, null, if (ar) Slot.SIDE_LEFT else Slot.SIDE_RIGHT)
    }

    private fun sunPath(c: Context, d: Day, sky: SkyState, ar: Boolean, dens: Float): Art {
        val s = ValleyShot.render(sky.copy(sunGlow = sky.sunGlow * .5f, sunDisc = 0f), W, H, .62f, .60f, dens, mirrored = ar)
        s.front.recycle()
        val cv = Canvas(s.full)
        shade(cv, sky, W, H, .55f, .45f)
        val t0 = d.times[0].toDouble(); val t1 = d.times[5].toDouble()
        fun fx(t: Double): Float { val f = ((t - t0) / (t1 - t0)).toFloat(); val x = 60f + f * (W - 120f); return if (ar) W - x else x }
        val base = H * .70f; val peak = H * .16f
        fun fy(x: Float): Float { val u = ((x - 60f) / (W - 120f)) * 2 - 1; return base - (base - peak) * (1 - u * u) }
        val arc = Path()
        var x = 60f
        arc.moveTo(x, fy(x))
        while (x < W - 60f) { x += 6f; arc.lineTo(x, fy(x)) }
        cv.drawPath(arc, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2.4f; color = 0x99FFFFFF.toInt(); pathEffect = DashPathEffect(floatArrayOf(3f, 9f), 0f); strokeCap = Paint.Cap.ROUND
        })
        // Where the sun is now (the moon's pale disc outside the day).
        val now = System.currentTimeMillis().toDouble()
        val day = now in t0..t1
        val sx = fx(now.coerceIn(t0, t1)); val sy = fy(sx)
        val col = sky.sunColor.toArgb()
        if (day) cv.drawCircle(sx, sy, 60f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(sx, sy, 60f, col and 0x88FFFFFF.toInt(), col and 0x00FFFFFF, Shader.TileMode.CLAMP) })
        if (day) cv.drawCircle(sx, sy, 15f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
        for (i in 0 until 6) {
            val px = fx(d.times[i].toDouble()); val py = fy(px)
            val next = i == d.next
            cv.drawCircle(px, py, if (next) 8f else 5.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (next) ORANGE else 0xE6FFFFFF.toInt() })
            val lp = text(c, ar, 24f, if (next) ORANGE else 0xE6FFFFFF.toInt(), if (next) 600 else 400).apply { textAlign = Paint.Align.CENTER }
            // Alternate above and below the path, so Maghrib and Isha never sit on each other.
            val below = i % 2 == 1
            val lx = px.coerceIn(50f, W - 50f)
            cv.drawText(name(i, ar), lx, if (below) py + 36f else py - 18f, lp)
        }
        // The next prayer with its time, in the open corner of the sky the path does not reach.
        val label = "${name(d.next, ar)} · ${clock(c, d, d.next, ar)}"
        val tp = text(c, ar, 30f, 0xF2FFFFFF.toInt(), 500)
        if (ar) { tp.textAlign = Paint.Align.RIGHT; cv.drawText(label, W - 36f, 48f, tp) } else cv.drawText(label, 36f, 48f, tp)
        return Art(rounded(s.full), null, Slot.NONE)
    }

    private fun rising(c: Context, d: Day, sky: SkyState, ar: Boolean, dens: Float): Art {
        val band = (H * .50f).toInt()
        // Only sky and the far crest in the band: the panel below hides the rest.
        val s = ValleyShot.render(sky.copy(sunDisc = 0f), W, H, .62f, .55f, dens, mirrored = ar)
        s.front.recycle()
        val out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        cv.drawBitmap(s.full, 0f, (band - H * .62f) + 8f, null)
        s.full.recycle()
        val day = sky.sunGlow > .05f
        val col = if (day) lerp(sky.sunColor, androidx.compose.ui.graphics.Color.White, .25f).toArgb() else 0xFFE8EEFF.toInt()
        val cx = if (ar) W * .38f else W * .62f
        cv.drawCircle(cx, band.toFloat(), 150f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(cx, band.toFloat(), 150f, col and 0x77FFFFFF, col and 0x00FFFFFF, Shader.TileMode.CLAMP) })
        cv.drawCircle(cx, band + 6f, 50f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
        val panel = sky.ground.let { lerp(it, androidx.compose.ui.graphics.Color.Black, .25f) }.toArgb()
        cv.drawRect(0f, band.toFloat(), W.toFloat(), H.toFloat(), Paint().apply { color = panel })
        cv.drawRect(0f, band.toFloat(), W.toFloat(), band + 2f, Paint().apply { color = col and 0x55FFFFFF })
        val n = text(c, ar, 40f, 0xFFFFFFFF.toInt(), 500, shadow = false)
        val t = text(c, ar, 28f, 0xB3FFFFFF.toInt(), 400, shadow = false)
        val nm = name(d.next, ar)
        val tm = clock(c, d, d.next, ar) + (PrayerStatus.locationOf(c)?.let { " · $it" } ?: "")
        if (ar) {
            n.textAlign = Paint.Align.RIGHT; t.textAlign = Paint.Align.RIGHT
            cv.drawText(nm, W - 40f, band + 66f, n); cv.drawText(tm, W - 40f, band + 110f, t)
        } else {
            cv.drawText(nm, 40f, band + 66f, n); cv.drawText(tm, 40f, band + 110f, t)
        }
        return Art(rounded(out), null, if (ar) Slot.ACCENT_LEFT else Slot.ACCENT_RIGHT)
    }
}
