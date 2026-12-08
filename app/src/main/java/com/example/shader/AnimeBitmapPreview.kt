package com.example.shader

import android.graphics.Bitmap
import android.graphics.Color
import com.example.model.AnimeFilterConfig
import com.example.model.AnimeStylePreset
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Fast CPU implementation matching the AnimeShaderProgram visual look on a single sampled
 * video frame so users can drag an instant Before/After split slider even while paused.
 */
object AnimeBitmapPreview {

    fun stylizeSampleFrame(source: Bitmap, config: AnimeFilterConfig): Bitmap {
        val maxDim = 480
        val scale = min(1f, maxDim.toFloat() / max(source.width, source.height).toFloat())
        val w = (source.width * scale).toInt().coerceAtLeast(16)
        val h = (source.height * scale).toInt().coerceAtLeast(16)
        val scaled = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(source, w, h, true)
        } else {
            source
        }

        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        if (scaled !== source) scaled.recycle()

        val rArr = FloatArray(w * h)
        val gArr = FloatArray(w * h)
        val bArr = FloatArray(w * h)
        val lumArr = FloatArray(w * h)

        for (i in pixels.indices) {
            val p = pixels[i]
            val r = Color.red(p) / 255f
            val g = Color.green(p) / 255f
            val b = Color.blue(p) / 255f
            rArr[i] = r
            gArr[i] = g
            bArr[i] = b
            lumArr[i] = 0.299f * r + 0.587f * g + 0.114f * b
        }

        val out = IntArray(w * h)
        val smoothBlend = lerp(0.45f, 0.98f, config.celSmoothness)
        val bands = config.preset.celBands
        val inkStr = config.inkStrength
        val lowT = lerp(0.42f, 0.13f, inkStr)
        val highT = lowT + 0.18f

        for (y in 0 until h) {
            val yM = max(0, y - 1)
            val yP = min(h - 1, y + 1)
            for (x in 0 until w) {
                val xM = max(0, x - 1)
                val xP = min(w - 1, x + 1)
                val idx = y * w + x

                // Lightweight 4-quadrant variance selection (Kuwahara approximation)
                var bestR = rArr[idx]
                var bestG = gArr[idx]
                var bestB = bArr[idx]
                var minVar = Float.MAX_VALUE

                for (qy in -1..1 step 2) {
                    for (qx in -1..1 step 2) {
                        var mr = 0f; var mg = 0f; var mb = 0f
                        var sr = 0f; var sg = 0f; var sb = 0f
                        for (dy in 0..1) {
                            val sy = (y + qy * dy).coerceIn(0, h - 1)
                            for (dx in 0..1) {
                                val sx = (x + qx * dx).coerceIn(0, w - 1)
                                val sIdx = sy * w + sx
                                val cr = rArr[sIdx]; val cg = gArr[sIdx]; val cb = bArr[sIdx]
                                mr += cr; mg += cg; mb += cb
                                sr += cr * cr; sg += cg * cg; sb += cb * cb
                            }
                        }
                        mr *= 0.25f; mg *= 0.25f; mb *= 0.25f
                        val variance = abs(sr * 0.25f - mr * mr) +
                            abs(sg * 0.25f - mg * mg) +
                            abs(sb * 0.25f - mb * mb)
                        if (variance < minVar) {
                            minVar = variance
                            bestR = mr; bestG = mg; bestB = mb
                        }
                    }
                }

                var cr = lerp(rArr[idx], bestR, smoothBlend)
                var cg = lerp(gArr[idx], bestG, smoothBlend)
                var cb = lerp(bArr[idx], bestB, smoothBlend)

                val l = 0.299f * cr + 0.587f * cg + 0.114f * cb
                val maxC = max(cr, max(cg, cb))
                val minC = min(cr, min(cg, cb))
                val sat = maxC - minC
                val vibGain = 1f + config.colorVibrance * 0.95f * (1f - sat * 0.55f)
                cr = lerp(l, cr, vibGain).coerceIn(0f, 1f)
                cg = lerp(l, cg, vibGain).coerceIn(0f, 1f)
                cb = lerp(l, cb, vibGain).coerceIn(0f, 1f)

                val vLum = max(0.299f * cr + 0.587f * cg + 0.114f * cb, 0.001f)
                val targetLum = softCelQuantize(vLum, bands)
                val celScale = targetLum / vLum
                cr = lerp(cr, (cr * celScale).coerceIn(0f, 1f), 0.62f)
                cg = lerp(cg, (cg * celScale).coerceIn(0f, 1f), 0.62f)
                cb = lerp(cb, (cb * celScale).coerceIn(0f, 1f), 0.62f)

                var inkR = 0.06f; var inkG = 0.04f; var inkB = 0.09f
                when (config.preset) {
                    AnimeStylePreset.SHONEN_CEL -> {
                        cr = cr.pow(0.95f) * 1.02f
                        cg = cg.pow(0.95f) * 1.005f
                        cb = cb.pow(0.95f) * 1.01f
                    }
                    AnimeStylePreset.PASTEL_DREAM -> {
                        cr = lerp(cr, 0.98f, 0.14f) * 1.04f
                        cg = lerp(cg, 0.94f, 0.14f) * 1.01f
                        cb = lerp(cb, 0.88f, 0.14f) * 0.93f
                        inkR = 0.21f; inkG = 0.13f; inkB = 0.14f
                    }
                    AnimeStylePreset.NEO_TOKYO -> {
                        val sMask = 1f - smoothstep(0.15f, 0.55f, targetLum)
                        val hMask = smoothstep(0.58f, 0.95f, targetLum)
                        cr = lerp(cr, cr * 0.76f, sMask * 0.55f)
                        cg = lerp(cg, cg * 0.72f, sMask * 0.55f)
                        cb = lerp(cb, cb * 1.25f, sMask * 0.55f)
                        cr = lerp(cr, cr + 0.12f, hMask * 0.45f)
                        cg = lerp(cg, cg + 0.03f, hMask * 0.45f)
                        cb = lerp(cb, cb + 0.14f, hMask * 0.45f)
                        inkR = 0.05f; inkG = 0.03f; inkB = 0.14f
                    }
                    AnimeStylePreset.MANGA_INK -> {
                        val mono = 0.299f * cr + 0.587f * cg + 0.114f * cb
                        val q = softCelQuantize(mono, 4f)
                        val rotX = (x * 0.45f) * 0.7071f - (y * 0.45f) * 0.7071f
                        val rotY = (x * 0.45f) * 0.7071f + (y * 0.45f) * 0.7071f
                        val ht = sin(rotX * 3.14159f) * sin(rotY * 3.14159f)
                        val tone = smoothstep(0.18f, 0.86f, q + ht * 0.13f)
                        cr = lerp(0.10f, 0.96f, tone)
                        cg = lerp(0.09f, 0.94f, tone)
                        cb = lerp(0.12f, 0.89f, tone)
                        inkR = 0.04f; inkG = 0.03f; inkB = 0.05f
                    }
                }

                // Sobel edge ink
                val tl = lumArr[yM * w + xM]; val tc = lumArr[yM * w + x]; val tr = lumArr[yM * w + xP]
                val ml = lumArr[y * w + xM]; val mr = lumArr[y * w + xP]
                val bl = lumArr[yP * w + xM]; val bc = lumArr[yP * w + x]; val br = lumArr[yP * w + xP]
                val gx = -tl - 2f * ml - bl + tr + 2f * mr + br
                val gy = -tl - 2f * tc - tr + bl + 2f * bc + br
                val grad = sqrt(gx * gx + gy * gy)
                val inkMask = smoothstep(lowT, highT, grad) * smoothstep(0f, 0.12f, inkStr) * 0.92f

                val finalR = (lerp(cr, inkR, inkMask).coerceIn(0f, 1f) * 255f).toInt()
                val finalG = (lerp(cg, inkG, inkMask).coerceIn(0f, 1f) * 255f).toInt()
                val finalB = (lerp(cb, inkB, inkMask).coerceIn(0f, 1f) * 255f).toInt()
                out[idx] = Color.argb(255, finalR, finalG, finalB)
            }
        }

        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun softCelQuantize(value: Float, bands: Float): Float {
        val scaled = value.coerceIn(0f, 0.999f) * bands
        val idx = kotlin.math.floor(scaled)
        val frac = scaled - idx
        val sFrac = smoothstep(0.32f, 0.68f, frac)
        return ((idx + sFrac * 0.35f + 0.25f) / bands).coerceIn(0.04f, 1f)
    }
}
