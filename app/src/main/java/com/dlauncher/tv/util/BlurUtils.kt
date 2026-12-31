package com.dlauncher.tv.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

/**
 * High-quality ARGB_8888 wallpaper decoder matching real screen dimensions so 1080p/4K
 * photos stay razor-sharp without wasting RAM on Android 10 TV boxes.
 * Optional blur path is kept strictly opt-in (default OFF).
 */
object BlurUtils {
    fun loadAmbientWallpaper(
        path: String,
        blur: Boolean = false,
        targetWidth: Int = 1920,
        targetHeight: Int = 1080
    ): Bitmap? {
        val file = File(path)
        if (!file.exists() || file.length() == 0L) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            val reqW = if (blur) 480 else targetWidth.coerceAtLeast(1280)
            val reqH = if (blur) 270 else targetHeight.coerceAtLeast(720)

            // Choose largest power-of-2 sample that keeps decoded size >= screen resolution
            var sample = 1
            while ((srcW / (sample * 2)) >= reqW && (srcH / (sample * 2)) >= reqH) {
                sample *= 2
            }

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inDither = false
                inScaled = false
            }
            val raw = BitmapFactory.decodeFile(path, opts) ?: return null
            if (!blur) {
                // Only scale down if source is vastly larger than screen (e.g., 6K/8K photo on 1080p TV)
                val maxAllowedW = (reqW * 1.25f).toInt()
                val maxAllowedH = (reqH * 1.25f).toInt()
                return if (raw.width > maxAllowedW || raw.height > maxAllowedH) {
                    val ratio = maxOf(
                        reqW.toFloat() / raw.width.toFloat(),
                        reqH.toFloat() / raw.height.toFloat()
                    ).coerceAtMost(1f)
                    val outW = (raw.width * ratio).toInt().coerceAtLeast(1)
                    val outH = (raw.height * ratio).toInt().coerceAtLeast(1)
                    val scaled = Bitmap.createScaledBitmap(raw, outW, outH, true)
                    if (scaled != raw) raw.recycle()
                    scaled
                } else {
                    raw
                }
            }
            fastBoxBlur(raw, radius = 8)
        } catch (_: OutOfMemoryError) {
            // Safe OOM fallback at half resolution still in ARGB_8888
            runCatching {
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = 2
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeFile(path, opts)
            }.getOrNull()
        } catch (_: Exception) {
            null
        }
    }

    fun decodeThumbnail(path: String, targetW: Int = 360, targetH: Int = 202): Bitmap? {
        val file = File(path)
        if (!file.exists() || file.length() == 0L) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while ((bounds.outWidth / (sample * 2)) >= targetW && (bounds.outHeight / (sample * 2)) >= targetH) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(path, opts)
        } catch (_: Exception) {
            null
        }
    }

    private fun fastBoxBlur(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 8 || h < 8 || radius < 1) return src
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)

        repeat(2) {
            for (y in 0 until h) {
                val rowOff = y * w
                var rSum = 0; var gSum = 0; var bSum = 0
                var count = 0
                for (x in 0..minOf(radius, w - 1)) {
                    val p = pixels[rowOff + x]
                    rSum += (p ushr 16) and 0xFF
                    gSum += (p ushr 8) and 0xFF
                    bSum += p and 0xFF
                    count++
                }
                for (x in 0 until w) {
                    tmp[rowOff + x] = (0xFF shl 24) or ((rSum / count) shl 16) or ((gSum / count) shl 8) or (bSum / count)
                    val addX = x + radius + 1
                    val subX = x - radius
                    if (addX < w) {
                        val p = pixels[rowOff + addX]
                        rSum += (p ushr 16) and 0xFF
                        gSum += (p ushr 8) and 0xFF
                        bSum += p and 0xFF
                        count++
                    }
                    if (subX >= 0) {
                        val p = pixels[rowOff + subX]
                        rSum -= (p ushr 16) and 0xFF
                        gSum -= (p ushr 8) and 0xFF
                        bSum -= p and 0xFF
                        count--
                    }
                }
            }
            for (x in 0 until w) {
                var rSum = 0; var gSum = 0; var bSum = 0
                var count = 0
                for (y in 0..minOf(radius, h - 1)) {
                    val p = tmp[y * w + x]
                    rSum += (p ushr 16) and 0xFF
                    gSum += (p ushr 8) and 0xFF
                    bSum += p and 0xFF
                    count++
                }
                for (y in 0 until h) {
                    pixels[y * w + x] = (0xFF shl 24) or ((rSum / count) shl 16) or ((gSum / count) shl 8) or (bSum / count)
                    val addY = y + radius + 1
                    val subY = y - radius
                    if (addY < h) {
                        val p = tmp[addY * w + x]
                        rSum += (p ushr 16) and 0xFF
                        gSum += (p ushr 8) and 0xFF
                        bSum += p and 0xFF
                        count++
                    }
                    if (subY >= 0) {
                        val p = tmp[subY * w + x]
                        rSum -= (p ushr 16) and 0xFF
                        gSum -= (p ushr 8) and 0xFF
                        bSum -= p and 0xFF
                        count--
                    }
                }
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }
}
