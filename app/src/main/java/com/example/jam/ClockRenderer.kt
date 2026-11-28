package com.example.jam

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

/** Menggambar wajah jam analog sebagai Bitmap (tanpa jarum detik). */
object ClockRenderer {
    const val SIZE = 512

    private fun blend(a: Int, b: Int, t: Float): Int {
        val r = (Color.red(a) * (1 - t) + Color.red(b) * t).toInt()
        val g = (Color.green(a) * (1 - t) + Color.green(b) * t).toInt()
        val bl = (Color.blue(a) * (1 - t) + Color.blue(b) * t).toInt()
        return Color.rgb(r, g, bl)
    }

    fun draw(face: Int, hand: Int, pie: Int, text: Int, cal: Calendar): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = SIZE / 2f
        val cy = SIZE / 2f
        val r = SIZE / 2f - 4f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // menit dengan pecahan detik, supaya jarum tetap tepat kalau update sedikit telat
        val minF = cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f
        val hourF = cal.get(Calendar.HOUR) + minF / 60f   // Calendar.HOUR = 0..11

        // wajah
        p.style = Paint.Style.FILL
        p.color = face
        c.drawCircle(cx, cy, r, p)

        // irisan menit yang sudah berlalu, mulai dari angka 12 searah jarum jam
        p.color = pie
        val inset = 16f
        c.drawArc(RectF(cx - r + inset, cy - r + inset, cx + r - inset, cy + r - inset), -90f, minF * 6f, true, p)

        // bingkai
        p.style = Paint.Style.STROKE
        p.strokeWidth = 9f
        p.color = blend(face, Color.WHITE, 0.30f)
        c.drawCircle(cx, cy, r - 4.5f, p)

        // garis menit dan jam
        p.strokeCap = Paint.Cap.BUTT
        for (i in 0 until 60) {
            val a = Math.toRadians(i * 6.0)
            val sa = sin(a).toFloat()
            val ca = cos(a).toFloat()
            val major = i % 5 == 0
            val outer = r - 16f
            val len = if (major) 22f else 9f
            p.strokeWidth = if (major) 5f else 2.5f
            p.color = if (major) text else blend(face, text, 0.5f)
            c.drawLine(cx + outer * sa, cy - outer * ca, cx + (outer - len) * sa, cy - (outer - len) * ca, p)
        }

        // angka 1-12
        p.style = Paint.Style.FILL
        p.textAlign = Paint.Align.CENTER
        p.textSize = 46f
        p.typeface = Typeface.DEFAULT_BOLD
        p.color = text
        val rad = r * 0.74f
        for (n in 1..12) {
            val a = Math.toRadians(n * 30.0)
            val x = cx + rad * sin(a).toFloat()
            val y = cy - rad * cos(a).toFloat() - (p.ascent() + p.descent()) / 2f
            c.drawText(n.toString(), x, y, p)
        }

        // jarum (dengan bayangan tipis supaya terlihat di atas irisan)
        fun drawHand(angleDeg: Float, len: Float, tail: Float, w: Float) {
            val a = Math.toRadians(angleDeg.toDouble())
            val sa = sin(a).toFloat()
            val ca = cos(a).toFloat()
            val x1 = cx + len * sa
            val y1 = cy - len * ca
            val x0 = cx - tail * sa
            val y0 = cy + tail * ca
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = w + 7f
            p.color = Color.argb(110, 0, 0, 0)
            c.drawLine(x0, y0, x1, y1, p)
            p.strokeWidth = w
            p.color = hand
            c.drawLine(x0, y0, x1, y1, p)
        }
        drawHand(hourF * 30f, r * 0.50f, 22f, 15f)
        drawHand(minF * 6f, r * 0.76f, 26f, 11f)

        // poros
        p.style = Paint.Style.FILL
        p.color = hand
        c.drawCircle(cx, cy, 13f, p)
        p.color = face
        c.drawCircle(cx, cy, 5f, p)

        return bmp
    }
}
