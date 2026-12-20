// Copyright 2026 Azahar Emulator Project
// Licensed under GPLv3 or any later version

package org.citra.citra_emu.display

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.view.View
import java.security.MessageDigest
import org.citra.citra_emu.CitraApplication
import org.citra.citra_emu.R

/** Iris hardware details. All button artwork is attached to real overlay drawables. */
object Iris {
    const val EDGE = 0xff19122e.toInt()
    private val clamp = Shader.TileMode.CLAMP

    // Recognize only the original distributed PNG, even if renamed. Run on the decode worker.
    fun matches(path: String): Boolean = runCatching {
        val resolver = CitraApplication.appContext.contentResolver
        resolver.openAssetFileDescriptor(Uri.parse(path), "r")?.use { file ->
            if (file.length != 3_425_153L) return false
            val digest = MessageDigest.getInstance("SHA-256")
            file.createInputStream().use { input ->
                val buffer = ByteArray(32768)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) } ==
                "4fa960f3115f15000f3b64a52be0d1e72f4333ea241cd11c68420e19252f18a8"
        } ?: false
    }.getOrDefault(false)

    /** Draw only in the actual top inset. Leave the camera and its surrounding pixels clear. */
    class Bezel(private val host: View, color: Int) : ColorDrawable(color) {
        private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = .21f
        }

        override fun draw(canvas: Canvas) {
            super.draw(canvas)
            val cutout = host.rootWindowInsets?.displayCutout ?: return
            val h = cutout.safeInsetTop.toFloat()
            val w = bounds.width().toFloat()
            if (h < 1f || w < h * 3f) return
            val unit = minOf(w / 1080f, h / 132f)
            val y = h * .55f
            val holes = cutout.boundingRects
            if (holes.none { it.top < h && it.left < w * .32f }) {
                ink.color = 0xffc7acf9.toInt()
                ink.textSize = 34f * unit
                canvas.drawText("IRIS", w * .067f, y - (ink.ascent() + ink.descent()) / 2f, ink)
            }
            if (holes.none { it.top < h && it.right > w * .68f }) {
                ink.color = 0xff8262bd.toInt()
                repeat(6) { i ->
                    canvas.drawCircle(w * .93f - (72f + i * 18f) * unit, y, 4f * unit, ink)
                }
                ink.color = 0xff8df2dd.toInt()
                val x = w * .93f
                canvas.drawRoundRect(x - 40 * unit, y - 5 * unit, x, y + 5 * unit, 6 * unit, 6 * unit, ink)
            }
        }
    }

    fun shell(): Bitmap {
        val image = Bitmap.createBitmap(1080, 2250, Bitmap.Config.ARGB_8888)
        val c = Canvas(image)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(EDGE)
        p.shader = LinearGradient(
            0f, 0f, 0f, 2250f,
            intArrayOf(EDGE, 0xff100d20.toInt(), 0xff251841.toInt(), 0xff7442cf.toInt(), 0xff432394.toInt()),
            floatArrayOf(0f, .32f, .57f, .72f, 1f), clamp
        )
        c.drawPaint(p)
        p.shader = RadialGradient(120f, 1740f, 960f, 0x85e0afff.toInt(), 0, clamp)
        c.drawPaint(p)
        p.shader = null
        p.style = Paint.Style.STROKE
        for (i in 0..27) {
            val path = Path().apply {
                moveTo(-30f, 1630f + i * 18f)
                cubicTo(490f, 1300f + i * 27f, 570f, 2490f - i * 22f, 1120f, 1830f - i * 16f)
            }
            p.strokeWidth = 1.6f
            p.color = 0x21f4dfff
            c.drawPath(path, p)
        }
        p.strokeWidth = 3f
        p.shader = LinearGradient(0f, 0f, 0f, 2250f, 0, 0x63ffeaff, clamp)
        c.drawRoundRect(12f, 12f, 1068f, 2238f, 44f, 44f, p)
        return image
    }

    fun control(source: Bitmap, id: Int): Bitmap? {
        val label = when (id) {
            R.drawable.button_a, R.drawable.button_a_pressed -> "A"
            R.drawable.button_b, R.drawable.button_b_pressed -> "B"
            R.drawable.button_x, R.drawable.button_x_pressed -> "X"
            R.drawable.button_y, R.drawable.button_y_pressed -> "Y"
            R.drawable.button_l, R.drawable.button_l_pressed -> "L"
            R.drawable.button_r, R.drawable.button_r_pressed -> "R"
            R.drawable.button_zl, R.drawable.button_zl_pressed -> "ZL"
            R.drawable.button_zr, R.drawable.button_zr_pressed -> "ZR"
            R.drawable.button_start, R.drawable.button_start_pressed -> "START"
            R.drawable.button_select, R.drawable.button_select_pressed -> "SELECT"
            R.drawable.stick_main, R.drawable.stick_main_pressed -> ""
            R.drawable.stick_main_range -> "range"
            else -> return null
        }
        val pressed = when (id) {
            R.drawable.button_a_pressed, R.drawable.button_b_pressed,
            R.drawable.button_x_pressed, R.drawable.button_y_pressed,
            R.drawable.button_l_pressed, R.drawable.button_r_pressed,
            R.drawable.button_zl_pressed, R.drawable.button_zr_pressed,
            R.drawable.button_start_pressed, R.drawable.button_select_pressed,
            R.drawable.stick_main_pressed -> true
            else -> false
        }
        val image = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        image.density = source.density
        val canvas = Canvas(image)
        canvas.scale(source.width / 100f, source.height / 100f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (label.isEmpty()) {
            canvas.scale(.74f, .74f, 50f, 50f)
        }
        val shoulder = label.endsWith("L") || label.endsWith("R")
        val small = label.length > 2 && label != "range"
        val inset = if (shoulder) 24f else if (small) 16f else 1f
        val radius = if (shoulder) 13f else 50f
        fun rim(d: Float) {
            canvas.drawRoundRect(d, inset + d, 100f - d, 100f - inset - d, radius, radius, p)
        }
        p.color = 0xff100822.toInt()
        rim(0f)
        p.shader = LinearGradient(20f, 0f, 80f, 100f, 0xffe6d6ff.toInt(), 0xff321963.toInt(), clamp)
        rim(3f)
        p.shader = RadialGradient(
            40f, 23f, 69f,
            if (pressed) 0xffb978ff.toInt() else if (label == "range") EDGE else 0xff594285.toInt(),
            0xff100b22.toInt(), clamp
        )
        rim(5f)
        p.shader = null
        p.color = when (label) {
            "A" -> 0xffafffbd.toInt()
            "B" -> 0xffffdd88.toInt()
            "X" -> 0xffffa9d8.toInt()
            "Y" -> 0xff92edff.toInt()
            "range" -> return image
            else -> 0xfffaf4ff.toInt()
        }
        if (label.isEmpty()) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = .7f
            p.color = 0x32ede4ff
            repeat(5) { canvas.drawCircle(50f, 50f, 26f + 3f * it, p) }
        }
        p.typeface = Typeface.DEFAULT_BOLD
        p.textSize = if (small) 19f else if (shoulder) 30f else 51f
        p.textAlign = Paint.Align.CENTER
        canvas.drawText(label, 50f, 50f - (p.ascent() + p.descent()) / 2f, p)
        return image
    }
}
