package com.example.shader

import android.graphics.Bitmap
import android.graphics.Color
import com.example.model.AnimeFilterConfig
import com.example.model.AnimeStylePreset
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 2-pass CPU shader matching the upgraded GPU pipeline on a sampled frame so the Before/After
 * Split Compare preview accurately shows bold anime cel-shading and ink outlines.
 */
object AnimeBitmapPreview {

    fun stylizeSampleFrame(source: Bitmap, config: AnimeFilterConfig): Bitmap {
        val maxDim = 420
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

        val size = w * h
        val r0 = FloatArray(size)
        val g0 = FloatArray(size)
        val b0 = FloatArray(size)

        for (i in 0 until size) {
            val p = pixels[i]
            r0[i] = Color.red(p) / 255f
            g0[i] = Color.green(p) / 255f
            b0[i] = Color.blue(p) / 255f
        }

        // Pass 1: 3x3-per-quadrant Generalized Kuwahara Painterly Abstraction
        val r1 = FloatArray(size)
        val g1 = FloatArray(size)
        val b1 = FloatArray(size)
        val lum1 = FloatArray(size)
        val step1 = if (config.celSmoothness > 0.6f) 2 else 1
        val intensity = config.animeIntensity

        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                var wSum = 0f; var accR = 0f; var accG = 0f; var accB = 0f
                for (qy in -1..1 step 2) {
                    for (qx in -1..1 step 2) {
                        var mr = 0f; var mg = 0f; var mb = 0f
                        var sr = 0f; var sg = 0f; var sb = 0f
                        for (dy in 0..2) {
                            val sy = (y + qy * dy * step1).coerceIn(0, h - 1)
                            for (dx in 0..2) {
                                val sx = (x + qx * dx * step1).coerceIn(0, w - 1)
                                val sIdx = sy * w + sx
                                val cr = r0[sIdx]; val cg = g0[sIdx]; val cb = b0[sIdx]
                                mr += cr; mg += cg; mb += cb
                                sr += cr * cr; sg += cg * cg; sb += cb * cb
                            }
                        }
                        mr /= 9f; mg /= 9f; mb /= 9f
                        val variance = abs(sr / 9f - mr * mr) +
                            abs(sg / 9f - mg * mg) +
                            abs(sb / 9f - mb * mb)
                        val weight = 1f / (0.0004f + variance * variance * 18f)
                        wSum += weight
                        accR += mr * weight
                        accG += mg * weight
                        accB += mb * weight
                    }
                }
                val mixK = lerp(0.40f, 1.0f, intensity)
                val pr = lerp(r0[idx], accR / wSum, mixK)
                val pg = lerp(g0[idx], accG / wSum, mixK)
                val pb = lerp(b0[idx], accB / wSum, mixK)
                r1[idx] = pr
                g1[idx] = pg
                b1[idx] = pb
                lum1[idx] = 0.299f * pr + 0.587f * pg + 0.114f * pb
            }
        }

        // Pass 2: Cel tightening + HSV Anime Palette + Crisp Cel Quantization + Multi-scale Ink
        val out = IntArray(size)
        val hsv = FloatArray(3)
        val bands = config.preset.celBands
        val inkStr = config.inkStrength
        val lowT = lerp(0.32f, 0.085f, inkStr)
        val highT = lowT + 0.11f

        for (y in 0 until h) {
            val yM1 = max(0, y - 1); val yP1 = min(h - 1, y + 1)
            val yM2 = max(0, y - 2); val yP2 = min(h - 1, y + 2)
            for (x in 0 until w) {
                val xM1 = max(0, x - 1); val xP1 = min(w - 1, x + 1)
                val xM2 = max(0, x - 2); val xP2 = min(w - 1, x + 2)
                val idx = y * w + x

                // Second-stage 2x2 Kuwahara tightening
                var bestR = r1[idx]; var bestG = g1[idx]; var bestB = b1[idx]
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
                                val cr = r1[sIdx]; val cg = g1[sIdx]; val cb = b1[sIdx]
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

                val mixF = lerp(0.45f, 1.0f, intensity)
                val fr = lerp(r1[idx], bestR, mixF)
                val fg = lerp(g1[idx], bestG, mixF)
                val fb = lerp(b1[idx], bestB, mixF)

                Color.RGBToHSV(
                    (fr.coerceIn(0f, 1f) * 255f).toInt(),
                    (fg.coerceIn(0f, 1f) * 255f).toInt(),
                    (fb.coerceIn(0f, 1f) * 255f).toInt(),
                    hsv,
                )
                val satBoost = lerp(1.0f, 1.65f, config.colorVibrance) * lerp(0.85f, 1.15f, intensity)
                hsv[1] = (hsv[1].pow(0.76f) * satBoost).coerceIn(0f, 0.96f)
                val rawV = hsv[2]
                val celV = crispCelStep(rawV, bands)
                hsv[2] = lerp(rawV, celV, lerp(0.45f, 0.93f, intensity))

                val rgbInt = Color.HSVToColor(hsv)
                var cr = Color.red(rgbInt) / 255f
                var cg = Color.green(rgbInt) / 255f
                var cb = Color.blue(rgbInt) / 255f

                val shadowMask = 1f - smoothstep(0.18f, 0.50f, celV)
                val hiMask = smoothstep(0.72f, 0.96f, celV)
                var inkR = 0.04f; var inkG = 0.03f; var inkB = 0.07f

                when (config.preset) {
                    AnimeStylePreset.SHONEN_CEL -> {
                        val sMix = shadowMask * 0.60f * intensity
                        cr = lerp(cr, cr * 0.78f, sMix)
                        cg = lerp(cg, cg * 0.75f, sMix)
                        cb = lerp(cb, (cb * 1.18f).coerceAtMost(1f), sMix)
                        cr = lerp(cr, (cr + 0.08f).coerceAtMost(1f), hiMask * 0.55f)
                        cg = lerp(cg, (cg + 0.06f).coerceAtMost(1f), hiMask * 0.55f)
                        cb = lerp(cb, (cb + 0.03f).coerceAtMost(1f), hiMask * 0.55f)
                    }
                    AnimeStylePreset.PASTEL_DREAM -> {
                        cr = lerp(cr, 0.98f, 0.16f * intensity)
                        cg = lerp(cg, 0.93f, 0.16f * intensity)
                        cb = lerp(cb, 0.84f, 0.16f * intensity)
                        cr = lerp(cr, cr * 0.86f, shadowMask * 0.42f)
                        cg = lerp(cg, cg * 0.82f, shadowMask * 0.42f)
                        cb = lerp(cb, (cb * 1.08f).coerceAtMost(1f), shadowMask * 0.42f)
                        inkR = 0.19f; inkG = 0.11f; inkB = 0.12f
                    }
                    AnimeStylePreset.NEO_TOKYO -> {
                        cr = lerp(cr, cr * 0.65f, shadowMask * 0.72f)
                        cg = lerp(cg, cg * 0.60f, shadowMask * 0.72f)
                        cb = lerp(cb, (cb * 1.32f).coerceAtMost(1f), shadowMask * 0.72f)
                        cr = lerp(cr, (cr + 0.16f).coerceAtMost(1f), hiMask * 0.55f)
                        cg = lerp(cg, (cg + 0.04f).coerceAtMost(1f), hiMask * 0.55f)
                        cb = lerp(cb, (cb + 0.18f).coerceAtMost(1f), hiMask * 0.55f)
                        inkR = 0.03f; inkG = 0.02f; inkB = 0.11f
                    }
                    AnimeStylePreset.MANGA_INK -> {
                        val mono = 0.299f * cr + 0.587f * cg + 0.114f * cb
                        val q = crispCelStep(mono, 3f)
                        val rotX = (x * 0.65f) * 0.7071f - (y * 0.65f) * 0.7071f
                        val rotY = (x * 0.65f) * 0.7071f + (y * 0.65f) * 0.7071f
                        val ht = sin(rotX * 3.14159f) * sin(rotY * 3.14159f)
                        val tone = smoothstep(0.24f, 0.78f, q + ht * 0.18f)
                        cr = lerp(0.07f, 0.96f, tone)
                        cg = lerp(0.06f, 0.94f, tone)
                        cb = lerp(0.09f, 0.89f, tone)
                        inkR = 0.02f; inkG = 0.02f; inkB = 0.03f
                    }
                }

                val gFine = sobelAt(lum1, w, xM1, x, xP1, yM1, y, yP1)
                val gBold = sobelAt(lum1, w, xM2, x, xP2, yM2, y, yP2)
                val avgL = 0.25f * (lum1[y * w + xM2] + lum1[y * w + xP2] + lum1[yM2 * w + x] + lum1[yP2 * w + x])
                val valley = max(0f, avgL - lum1[idx]) * 2.6f
                val edgeSignal = max(max(gFine, gBold * 0.88f), valley)
                val inkMask = smoothstep(lowT, highT, edgeSignal) * smoothstep(0f, 0.10f, inkStr)

                if (config.preset == AnimeStylePreset.NEO_TOKYO) {
                    val rimMask = smoothstep(lowT * 0.68f, lowT, edgeSignal) * (1f - inkMask)
                    cr = lerp(cr, 0f, rimMask * 0.48f * inkStr)
                    cg = lerp(cg, 0.92f, rimMask * 0.48f * inkStr)
                    cb = lerp(cb, 1f, rimMask * 0.48f * inkStr)
                }

                val finalR = (lerp(cr, inkR, inkMask * 0.96f).coerceIn(0f, 1f) * 255f).toInt()
                val finalG = (lerp(cg, inkG, inkMask * 0.96f).coerceIn(0f, 1f) * 255f).toInt()
                val finalB = (lerp(cb, inkB, inkMask * 0.96f).coerceIn(0f, 1f) * 255f).toInt()
                out[idx] = Color.argb(255, finalR, finalG, finalB)
            }
        }

        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun sobelAt(lum: FloatArray, w: Int, xM: Int, x: Int, xP: Int, yM: Int, y: Int, yP: Int): Float {
        val tl = lum[yM * w + xM]; val tc = lum[yM * w + x]; val tr = lum[yM * w + xP]
        val ml = lum[y * w + xM]; val mr = lum[y * w + xP]
        val bl = lum[yP * w + xM]; val bc = lum[yP * w + x]; val br = lum[yP * w + xP]
        val gx = -tl - 2f * ml - bl + tr + 2f * mr + br
        val gy = -tl - 2f * tc - tr + bl + 2f * bc + br
        return sqrt(gx * gx + gy * gy)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun crispCelStep(value: Float, bands: Float): Float {
        val scaled = value.coerceIn(0f, 0.999f) * bands
        val idx = floor(scaled)
        val frac = scaled - idx
        val cut = smoothstep(0.42f, 0.58f, frac)
        val stepped = (idx + cut) / bands
        return (stepped * 0.88f + 0.10f).coerceIn(0.06f, 1f)
    }
}
