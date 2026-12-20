// Copyright 2026 Azahar Emulator Project
// Licensed under GPLv3 or any later version
// Refer to the LICENSE.txt file included.

package org.citra.citra_emu.display

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.random.Random

/** Palette for the case and the existing touch controls. Input geometry stays unchanged. */
enum class HandheldSkin(
    val mode: Int,
    private val shell: Int,
    private val shadow: Int,
    private val accent: Int,
    private val button: Int
) {
    GRAPHITE(3, 0xff36383c.toInt(), 0xff0a0c11.toInt(), 0xffffce82.toInt(), 0xff29282c.toInt()),
    VIOLET(4, 0xff983dfe.toInt(), 0xff31096a.toInt(), 0xffedd7ff.toInt(), 0xff361b59.toInt()),
    GLACIER(5, 0xffdbfff9.toInt(), 0xff70bad1.toInt(), 0xff143856.toInt(), 0xffe6fbff.toInt()),
    IRIS(6, Iris.EDGE, Iris.EDGE, 0xfff9efff.toInt(), 0xff201338.toInt());

    companion object {
        fun forMode(mode: Int) = entries.firstOrNull { it.mode == mode }
    }

    /** Generate once when applying a skin. The center strip stays detailed in portrait mode. */
    fun wallpaper(): Bitmap = when (this) {
        IRIS -> Iris.shell()
        GRAPHITE -> texturedShell(::drawBrushedMetal)
        VIOLET -> texturedShell(::drawCircuit)
        GLACIER -> texturedShell(::drawFacets)
    }

    private fun texturedShell(decorate: (Canvas, Paint) -> Unit): Bitmap {
        val surface = Bitmap.createBitmap(1536, 1536, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(surface)
        paintShell(canvas, decorate)
        return surface
    }

    // The procedural artwork also extends outside the texture for the camera inset.
    fun drawGlacier(canvas: Canvas) = paintShell(canvas, ::drawFacets)

    private fun paintShell(canvas: Canvas, decorate: (Canvas, Paint) -> Unit) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = RadialGradient(420f, 160f, 1700f, shell, shadow, Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        paint.shader = null
        paint.strokeCap = Paint.Cap.ROUND
        decorate(canvas, paint)

        // Perforated speaker grilles, with an inset edge on each aperture.
        paint.style = Paint.Style.FILL
        for (x in listOf(570f, 846f)) {
            repeat(7) { col ->
                repeat(3) { row ->
                    val cx = x + 20f * col
                    val cy = 1440f + 18f * row
                    paint.color = 0x40ffffff
                    canvas.drawCircle(cx, cy + 2, 5f, paint)
                    paint.color = 0x99050918.toInt()
                    canvas.drawCircle(cx, cy, 5f, paint)
                }
            }
        }
        paint.color = accent
        paint.alpha = 180
        canvas.drawRoundRect(743f, 1454f, 793f, 1462f, 4f, 4f, paint)
    }

    private fun drawBrushedMetal(canvas: Canvas, paint: Paint) {
        val random = Random(31)
        paint.strokeWidth = 1f
        repeat(4096) {
            val x = random.nextInt(-500, 1536).toFloat()
            val y = random.nextInt(1536).toFloat()
            paint.color = if (random.nextBoolean()) 0x08ffffff else 0x22000000
            canvas.drawLine(x, y, x + random.nextInt(80, 650), y, paint)
        }
        repeat(2) {
            canvas.save()
            canvas.rotate(180f * it, 768f, 768f)
            paint.color = accent
            paint.alpha = 135
            paint.strokeWidth = 2f
            canvas.drawLine(0f, 48f, 1536f, 48f, paint)
            paint.alpha = 76
            canvas.drawLine(0f, 58f, 1536f, 58f, paint)
            repeat(9) { i ->
                val x = 706f + i * 14f
                canvas.drawLine(x, 21f, x + 8f, 33f, paint)
            }
            canvas.restore()
        }
    }

    private fun drawFacets(canvas: Canvas, paint: Paint) {
        val random = Random(29)
        repeat(22) {
            val x = random.nextInt(-512, 2048).toFloat()
            val y = random.nextInt(-512, 2048).toFloat()
            val facet = Path().apply {
                moveTo(x, y)
                lineTo(x + 650f, y - 920f)
                lineTo(x + 380f, y - 104f)
                close()
            }
            paint.color = if (it % 3 == 0) 0x122073a8 else 0x38ffffff
            paint.style = Paint.Style.FILL
            canvas.drawPath(facet, paint)
            paint.color = 0x65ffffff
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            canvas.drawPath(facet, paint)
        }
    }

    private fun drawCircuit(canvas: Canvas, paint: Paint) {
        // Two banks of etched traces with staggered terminals.
        val random = Random(82)
        repeat(2) {
            canvas.save()
            canvas.rotate(180f * it, 768f, 768f)
            repeat(6) { bank ->
                val y = 52f + bank * 256f
                val x = 225f + random.nextInt(380)
                repeat(6) { i ->
                    val start = y + i * 12f
                    val bend = x + i * 6f
                    val end = bend + 166f + random.nextInt(8) * 22f
                    paint.color = accent
                    paint.alpha = 34
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 2.5f
                    canvas.drawPath(
                        Path().apply {
                            moveTo(-4f, start)
                            lineTo(bend, start)
                            lineTo(bend + 90f, start + 90f)
                            lineTo(end, start + 90f)
                        },
                        paint
                    )
                    canvas.drawCircle(end + 6f, start + 90f, 6f, paint)
                }
            }
            canvas.restore()
        }
    }

    /** Map the control's grayscale artwork to the palette, retaining pressed states and alpha. */
    fun style(source: Bitmap, faceButton: Boolean = false): Bitmap {
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        result.density = source.density
        val canvas = Canvas(result)
        val matrix = FloatArray(20)
        for (channel in 0..2) {
            val shift = 16 - 8 * channel
            val ink = (accent shr shift) and 255
            val face = (button shr shift) and 255
            val slope = (face - ink) / 200f
            matrix[channel * 6] = slope
            matrix[channel * 5 + 4] = ink - 32f * slope
        }
        matrix[18] = 1f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.colorFilter = ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(source, 0f, 0f, paint)
        paint.colorFilter = null
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        paint.shader = LinearGradient(
            0f,
            0f,
            0f,
            result.height.toFloat(),
            intArrayOf(0x66ffffff, 0x0affffff, Color.TRANSPARENT, 0x48000000),
            floatArrayOf(0f, 0.13f, 0.53f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPaint(paint)
        if (faceButton) {
            val radius = result.width / 2f
            paint.style = Paint.Style.STROKE
            paint.shader = null
            paint.strokeWidth = radius * 0.13f
            paint.color = 0x99000000.toInt()
            canvas.drawCircle(radius, radius, radius * 0.94f, paint)
            paint.strokeWidth = radius * 0.04f
            paint.shader = LinearGradient(
                0f, 0f, radius, 2 * radius,
                0xb0ffffff.toInt(), 0x99000000.toInt(), Shader.TileMode.CLAMP
            )
            canvas.drawCircle(radius, radius, radius * 0.85f, paint)
        }
        return result
    }
}
