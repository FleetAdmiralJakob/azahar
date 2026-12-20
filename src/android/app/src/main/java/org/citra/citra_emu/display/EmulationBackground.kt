// Copyright 2026 Azahar Emulator Project
// Licensed under GPLv3 or any later version
// Refer to the LICENSE.txt file included.

package org.citra.citra_emu.display

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Toast
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import java.io.IOException
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import org.citra.citra_emu.CitraApplication
import org.citra.citra_emu.NativeLibrary
import org.citra.citra_emu.R
import org.citra.citra_emu.features.settings.model.BooleanSetting
import org.citra.citra_emu.features.settings.model.CitraSettings
import org.citra.citra_emu.features.settings.model.FloatSetting
import org.citra.citra_emu.features.settings.model.IntSetting
import org.citra.citra_emu.features.settings.model.StringSetting
import org.citra.citra_emu.utils.Log

/** Decodes and composites an emulation background without blocking the UI or renderer threads. */
object EmulationBackground {
    private const val MAX_DIMENSION = 4096
    private const val MAX_SOURCE_PIXELS = 64_000_000L
    private const val MAX_PIXELS = 12_000_000L
    private const val GRADIENT_SIZE = 1024

    private val executor = Executors.newSingleThreadExecutor()
    private val generation = AtomicLong()

    private val backdrop = MutableLiveData<((View) -> Drawable)?>()
    val cutoutBackground: LiveData<((View) -> Drawable)?> = backdrop
    private val main = Handler(Looper.getMainLooper())

    private val imageSkin = MutableLiveData<HandheldSkin?>()
    val resolvedSkin: LiveData<HandheldSkin?> = imageSkin

    private fun publish(
        request: Long,
        skin: HandheldSkin? = null,
        create: ((View) -> Drawable)? = null
    ) {
        main.post {
            if (generation.get() == request) {
                imageSkin.value = skin
                backdrop.value = create
            }
        }
    }

    fun clear() {
        val request = generation.incrementAndGet()
        publish(request)
        executor.execute {
            if (generation.get() == request) NativeLibrary.clearEmulationBackground()
        }
    }

    private data class Options(
        val mode: Int,
        val color: Int,
        val endColor: Int,
        val angle: Int,
        val path: String,
        val fit: Int,
        val zoom: Float,
        val offsetX: Float,
        val offsetY: Float,
        val opacity: Int,
        val rotation: Int,
        val mirror: Boolean
    )

    /** Match BackgroundImage::Place in the inset SurfaceView's coordinate system.
     * Continue the same facets past the texture edge instead of starting another image.
     */
    private class GlacierInset(
        private val surface: View,
        private val options: Options,
        private val size: Float
    ) : ColorDrawable(options.color) {
        override fun draw(canvas: Canvas) {
            val w = surface.width.toFloat()
            val h = surface.height.toFloat()
            if (w == 0f || h == 0f) return
            val saved = canvas.save()
            try {
                if (!canvas.clipOutRect(surface.left, surface.top, surface.right, surface.bottom)) return
                super.draw(canvas)
                if (options.opacity == 0) return
                val side = when (options.fit) {
                    0 -> maxOf(w, h)
                    1 -> minOf(w, h)
                    else -> size
                }
                val sx = (if (options.fit == 2) w else side) * options.zoom / size
                val sy = (if (options.fit == 2) h else side) * options.zoom / size
                val cx = surface.left + w * (0.5f + options.offsetX)
                val cy = surface.top + h * (0.5f + options.offsetY)
                // Preserve letterboxing when the chosen fit or zoom leaves an edge uncovered.
                val left = cx - size * sx / 2f
                val top = cy - size * sy / 2f
                val right = cx + size * sx / 2f
                val bottom = cy + size * sy / 2f
                if (!canvas.clipRect(
                        if (left <= surface.left) 0f else left,
                        if (top <= surface.top) 0f else top,
                        if (right >= surface.right) bounds.width().toFloat() else right,
                        if (bottom >= surface.bottom) bounds.height().toFloat() else bottom
                    )
                ) return
                canvas.translate(cx, cy)
                canvas.scale(if (options.mirror) -sx else sx, sy)
                canvas.rotate(options.rotation * 90f)
                canvas.translate(-size / 2f, -size / 2f)
                if (options.opacity < 100) {
                    canvas.saveLayerAlpha(null, (options.opacity * 255 + 50) / 100)
                }
                HandheldSkin.GLACIER.drawGlacier(canvas)
            } finally {
                canvas.restoreToCount(saved)
            }
        }
    }

    @JvmStatic
    fun apply(settings: CitraSettings) {
        // Take a consistent snapshot before handing settings to the worker thread.
        val options = Options(
            settings.get(IntSetting.BACKGROUND_MODE).coerceIn(0, HandheldSkin.IRIS.mode),
            colorFromSettings(
                settings,
                FloatSetting.BACKGROUND_RED,
                FloatSetting.BACKGROUND_GREEN,
                FloatSetting.BACKGROUND_BLUE
            ),
            colorFromSettings(
                settings,
                FloatSetting.BACKGROUND_END_RED,
                FloatSetting.BACKGROUND_END_GREEN,
                FloatSetting.BACKGROUND_END_BLUE
            ),
            settings.get(IntSetting.BACKGROUND_ANGLE),
            settings.get(StringSetting.BACKGROUND_PATH),
            settings.get(IntSetting.BACKGROUND_FIT).coerceIn(0, 4),
            settings.get(IntSetting.BACKGROUND_ZOOM).coerceIn(5, 500) / 100f,
            settings.get(IntSetting.BACKGROUND_X).coerceIn(-500, 500) / 100f,
            settings.get(IntSetting.BACKGROUND_Y).coerceIn(-500, 500) / 100f,
            settings.get(IntSetting.BACKGROUND_OPACITY).coerceIn(0, 100),
            settings.get(IntSetting.BACKGROUND_ROTATION).coerceIn(0, 3),
            settings.get(BooleanSetting.BACKGROUND_MIRROR)
        )
        val request = generation.incrementAndGet()
        executor.execute {
            if (generation.get() != request) return@execute
            if (options.mode == 0 || (options.mode == 2 && options.path.isEmpty())) {
                NativeLibrary.clearEmulationBackground()
                publish(request) { ColorDrawable(options.color) }
                return@execute
            }
            try {
                val imported = options.mode == 2 && Iris.matches(options.path)
                val iris = imported || options.mode == HandheldSkin.IRIS.mode
                val stretch = iris || options.mode == 1
                val bitmap = if (iris) {
                    HandheldSkin.IRIS.wallpaper()
                } else if (options.mode == 1) {
                    createGradient(options)
                } else {
                    val decoded = HandheldSkin.forMode(options.mode)?.wallpaper()
                        ?: decode(options.path)
                    val transformed = transform(decoded, options)
                    if (transformed !== decoded) {
                        decoded.recycle()
                    }
                    transformed
                }
                try {
                    val pixels = composite(bitmap, options, request, iris)
                    if (generation.get() == request) {
                        NativeLibrary.setEmulationBackground(
                            pixels,
                            bitmap.width,
                            bitmap.height,
                            if (stretch) 2 else options.fit,
                            if (stretch) 1f else options.zoom,
                            if (stretch) 0f else options.offsetX,
                            if (stretch) 0f else options.offsetY
                        )
                    }
                } finally {
                    bitmap.recycle()
                }
            } catch (e: Exception) {
                fail(request, e)
            } catch (e: OutOfMemoryError) {
                fail(request, e)
            }
        }
    }

    private fun fail(request: Long, error: Throwable) {
        Log.error("[EmulationBackground] Cannot apply background: ${error.message}")
        if (generation.get() == request) {
            NativeLibrary.clearEmulationBackground()
            publish(request)
            main.post {
                if (generation.get() == request) {
                    Toast.makeText(
                        CitraApplication.appContext,
                        R.string.background_load_error,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun colorFromSettings(
        settings: CitraSettings,
        red: FloatSetting,
        green: FloatSetting,
        blue: FloatSetting
    ): Int = Color.rgb(
        settings.get(red).roundToInt().coerceIn(0, 255),
        settings.get(green).roundToInt().coerceIn(0, 255),
        settings.get(blue).roundToInt().coerceIn(0, 255)
    )

    private fun decode(path: String): Bitmap {
        val resolver = CitraApplication.appContext.contentResolver
        val source = ImageDecoder.createSource(resolver, Uri.parse(path))
        // ImageDecoder applies the photo's EXIF orientation before our manual transforms.
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val pixels = w.toLong() * h
            if (w <= 0 || h <= 0 || pixels > MAX_SOURCE_PIXELS) {
                throw IOException("The selected image has invalid or excessive dimensions")
            }
            // Limit the decoded texture even for high-resolution phone photos.
            val scale = minOf(
                MAX_DIMENSION.toDouble() / maxOf(w, h),
                kotlin.math.sqrt(MAX_PIXELS.toDouble() / pixels)
            )
            if (scale < 1.0) {
                decoder.setTargetSize(maxOf(1, (w * scale).toInt()), maxOf(1, (h * scale).toInt()))
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
        }
    }

    private fun transform(source: Bitmap, options: Options): Bitmap {
        if (options.rotation == 0 && !options.mirror) {
            return source
        }
        val matrix = Matrix().apply {
            postRotate(options.rotation * 90f)
            if (options.mirror) {
                postScale(-1f, 1f)
            }
        }
        return Bitmap.createBitmap(
            source,
            0,
            0,
            source.width,
            source.height,
            matrix,
            true
        )
    }

    private fun createGradient(options: Options): Bitmap {
        val bitmap = Bitmap.createBitmap(
            GRADIENT_SIZE,
            GRADIENT_SIZE,
            Bitmap.Config.ARGB_8888
        )
        val radians = Math.toRadians(options.angle.toDouble())
        val dx = cos(radians).toFloat()
        val dy = sin(radians).toFloat()
        val center = GRADIENT_SIZE / 2f
        val span = center * (abs(dx) + abs(dy))
        val shader = LinearGradient(
            center - dx * span,
            center - dy * span,
            center + dx * span,
            center + dy * span,
            options.color,
            options.endColor,
            Shader.TileMode.CLAMP
        )
        Canvas(bitmap).drawRect(
            0f,
            0f,
            GRADIENT_SIZE.toFloat(),
            GRADIENT_SIZE.toFloat(),
            Paint().apply { this.shader = shader }
        )
        return bitmap
    }

    private fun composite(bitmap: Bitmap, options: Options, request: Long, iris: Boolean): ByteBuffer {
        // Composite in Skia, including any transparency in the source image.
        val surface = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(surface)
            canvas.drawColor(options.color)
            val paint = Paint().apply {
                alpha = if (options.mode == 1) 255 else (options.opacity * 255 + 50) / 100
            }
            canvas.drawBitmap(bitmap, 0f, 0f, paint)
            // Read logical ARGB rather than assuming a native bitmap byte order. Rotate to
            // RRGGBBAA and write through a big-endian view in small batches.
            val output = ByteBuffer.allocateDirect(surface.width * surface.height * 4)
            val rgba = output.asIntBuffer()
            val rows = IntArray(surface.width * 32)
            for (y in 0 until surface.height step 32) {
                val count = minOf(32, surface.height - y)
                surface.getPixels(rows, 0, surface.width, 0, y, surface.width, count)
                val size = surface.width * count
                for (i in 0 until size) {
                    rows[i] = rows[i].rotateLeft(8)
                }
                rgba.put(rows, 0, size)
            }
            if (iris) {
                val edge = surface.getPixel(0, 0)
                publish(request, HandheldSkin.IRIS) { Iris.Bezel(it, edge) }
                return output
            }
            if (options.mode == HandheldSkin.GLACIER.mode && options.fit != 4) {
                val size = surface.width.toFloat()
                publish(request) { GlacierInset(it, options, size) }
                return output
            }
            // Keep a small independent copy for the area outside the native SurfaceView.
            val scale = minOf(1f, 768f / maxOf(surface.width, surface.height))
            val preview = Bitmap.createBitmap(
                (surface.width * scale).roundToInt().coerceAtLeast(1),
                (surface.height * scale).roundToInt().coerceAtLeast(1),
                Bitmap.Config.ARGB_8888
            )
            Canvas(preview).apply {
                scale(preview.width.toFloat() / surface.width, preview.height.toFloat() / surface.height)
                drawBitmap(surface, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
            }
            publish(request) { BitmapDrawable(it.resources, preview) }
            return output
        } finally {
            surface.recycle()
        }
    }
}
