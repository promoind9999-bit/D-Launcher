package com.dlauncher.tv.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

/**
 * Lightweight downsampled wallpaper loader with optional fast box-blur fallback
 * that runs crisply on Android 10 TV boxes (1GB-4GB RAM) without RenderScript overhead.
 */
object BlurUtils {
    fun loadAmbientWallpaper(path: String, blur: Boolean = true, maxSide: Int = 960): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val targetMax = if (blur) 360 else maxSide
            var sample = 1
            while (bounds.outWidth / sample > targetMax || bounds.outHeight / sample > targetMax) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeFile(path, opts) ?: return null
            if (!blur) return raw
            fastBoxBlur(raw, radius = 8)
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

        // Two-pass separable box blur for smooth silky ambient backdrop
        repeat(2) {
            // Horizontal pass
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
            // Vertical pass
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
