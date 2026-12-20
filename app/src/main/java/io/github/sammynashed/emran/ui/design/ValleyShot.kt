package io.github.sammynashed.emran.ui.design

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * The valley as a still picture, for places that cannot run the live scene: notifications, the floating dhikr, previews.
 * It is the SAME drawing as the app (same hills, village, trees, lamps, sun and moon), painted once for one moment.
 * Safe off the main thread.
 *
 * [horizon] is where the hills begin (fraction of the height), [unit] their size. Wide pictures size the hills by width.
 */
object ValleyShot {
    class Shot(val full: Bitmap, val front: Bitmap)

    fun render(sky: SkyState, w: Int, h: Int, horizon: Float, unit: Float, density: Float, mirrored: Boolean = false, time: Float = 40f): Shot {
        val scene = ValleyScene(horizon, unit, 0f)
        val plates = ValleyPlates(sky, w, h, unit, mirrored)
        val img = androidx.compose.ui.graphics.ImageBitmap(w, h)
        val painter = ValleyPainter()
        CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(img), Size(w.toFloat(), h.toFloat())) {
            painter.sky(this, sky, scene, mirrored)
            painter.draw(this, sky, scene, mirrored, time, plates, 1f, null)
        }
        val full = img.asAndroidBitmap()
        plates.plates.forEach { it.recycle() }
        return Shot(full, front(full, w, h, horizon, unit))
    }

    /** Only what lies in front of the village ridge (transparent above it): laid over words, it puts them behind the hills. */
    private fun front(full: Bitmap, w: Int, h: Int, horizon: Float, unit: Float): Bitmap {
        val f = Frame(w.toFloat(), h.toFloat(), unit)
        val hz = h * horizon
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        val line = Path().apply {
            moveTo(0f, h.toFloat()); lineTo(0f, hz + f.y(2, 0f) + 2 * f.u)
            var x = 0f
            while (x < w) { x += 2f; lineTo(x, hz + f.y(2, x / w) + 2 * f.u) }
            lineTo(w.toFloat(), h.toFloat()); close()
        }
        cv.save(); cv.clipPath(line); cv.drawBitmap(full, 0f, 0f, null); cv.restore()
        return out
    }

    /** Cuts [src] to a rounded rectangle (or an arch when [arch]), the rest transparent. */
    fun shape(src: Bitmap, radius: Float, arch: Boolean = false): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = src.width.toFloat(); val h = src.height.toFloat()
        val path = Path()
        if (arch) {
            val r = w / 2
            path.moveTo(0f, h); path.lineTo(0f, r); path.arcTo(0f, 0f, w, 2 * r, 180f, 180f, false); path.lineTo(w, h); path.close()
        } else path.addRoundRect(0f, 0f, w, h, radius, radius, Path.Direction.CW)
        cv.drawPath(path, p)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        cv.drawBitmap(src, 0f, 0f, p)
        return out
    }
}
