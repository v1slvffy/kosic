package com.kosic.app.backend.data

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor

/**
 * Samples a muted dominant ARGB seed color from [bitmap] without external dependencies.
 * Near-black, near-white, or overly desaturated pixels are down-weighted
 * so album art produces calm, legible tonal accents.
 */
object ArtworkColorExtractor {

    fun extractSeedColorArgb(bitmap: Bitmap): Int? {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null

        val stepX = (w / 16).coerceAtLeast(1)
        val stepY = (h / 16).coerceAtLeast(1)

        var rSum = 0.0
        var gSum = 0.0
        var bSum = 0.0
        var weightSum = 0.0
        val hsv = FloatArray(3)

        var y = stepY / 2
        while (y < h) {
            var x = stepX / 2
            while (x < w) {
                val px = bitmap.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                AndroidColor.RGBToHSV(r, g, b, hsv)
                val sat = hsv[1]
                val valBright = hsv[2]
                if (valBright in 0.14f..0.92f) {
                    val weight = (0.25 + sat * 1.6).coerceAtMost(1.85)
                    rSum += r * weight
                    gSum += g * weight
                    bSum += b * weight
                    weightSum += weight
                }
                x += stepX
            }
            y += stepY
        }

        if (weightSum <= 0.0) return null
        val avgR = (rSum / weightSum).toInt().coerceIn(0, 255)
        val avgG = (gSum / weightSum).toInt().coerceIn(0, 255)
        val avgB = (bSum / weightSum).toInt().coerceIn(0, 255)

        AndroidColor.RGBToHSV(avgR, avgG, avgB, hsv)
        hsv[1] = hsv[1].coerceIn(0.18f, 0.48f)
        hsv[2] = hsv[2].coerceIn(0.32f, 0.72f)
        return AndroidColor.HSVToColor(hsv)
    }
}
