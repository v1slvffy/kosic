package com.kosic.app.backend.dsp

import com.kosic.app.backend.model.EqualizerConfig
import com.kosic.app.backend.model.EqualizerDefaults
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin RBJ biquad filter math shared by [KosicEqualizerProcessor]
 * (fallback path) and the live Equalizer frequency-response graph.
 */
object EqualizerDspMath {

    private const val PEAKING_Q = 1.41
    private const val BASS_SHELF_HZ = 100.0
    private const val TREBLE_SHELF_HZ = 8000.0

    class BiquadCoeffs(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a1: Double,
        val a2: Double,
    )

    fun buildFilters(config: EqualizerConfig, sampleRate: Int): Array<BiquadCoeffs> {
        val sr = sampleRate.coerceAtLeast(8_000).toDouble()
        val list = ArrayList<BiquadCoeffs>(12)
        val bands = config.bandGainsDb
        for (i in EqualizerDefaults.BAND_FREQUENCIES_HZ.indices) {
            val gain = (bands.getOrNull(i) ?: 0f).coerceIn(-15f, 15f).toDouble()
            val freq = EqualizerDefaults.BAND_FREQUENCIES_HZ[i].toDouble()
            if (abs(gain) > 0.05 && freq < sr * 0.45) {
                list += peakingCoeffs(freq, sr, PEAKING_Q, gain)
            }
        }
        val bass = config.bassDb.coerceIn(-12f, 12f).toDouble()
        if (abs(bass) > 0.05 && BASS_SHELF_HZ < sr * 0.45) {
            list += lowShelfCoeffs(BASS_SHELF_HZ, sr, bass)
        }
        val treble = config.trebleDb.coerceIn(-12f, 12f).toDouble()
        if (abs(treble) > 0.05 && TREBLE_SHELF_HZ < sr * 0.45) {
            list += highShelfCoeffs(TREBLE_SHELF_HZ, sr, treble)
        }
        return list.toTypedArray()
    }

    /**
     * Fast overload that reuses precomputed [filters] across all graph sample points
     * (eliminates 100+ redundant biquad builds on frame 0 when opening Equalizer).
     */
    fun evaluateResponseDb(
        filters: Array<BiquadCoeffs>,
        preampDb: Float,
        freqHz: Double,
        sampleRate: Int = 48_000,
        includePreamp: Boolean = true,
    ): Float {
        val w = 2.0 * PI * freqHz / sampleRate.toDouble()
        val cos1 = cos(w)
        val sin1 = sin(w)
        val cos2 = cos(2.0 * w)
        val sin2 = sin(2.0 * w)

        var totalDb = if (includePreamp) preampDb.toDouble() else 0.0
        for (c in filters) {
            val numRe = c.b0 + c.b1 * cos1 + c.b2 * cos2
            val numIm = -(c.b1 * sin1 + c.b2 * sin2)
            val denRe = 1.0 + c.a1 * cos1 + c.a2 * cos2
            val denIm = -(c.a1 * sin1 + c.a2 * sin2)
            val magSq = (numRe * numRe + numIm * numIm) /
                (denRe * denRe + denIm * denIm).coerceAtLeast(1e-12)
            totalDb += 10.0 * log10(magSq.coerceAtLeast(1e-12))
        }
        return totalDb.toFloat().coerceIn(-20f, 20f)
    }

    fun evaluateResponseDb(
        config: EqualizerConfig,
        freqHz: Double,
        sampleRate: Int = 48_000,
        includePreamp: Boolean = true,
    ): Float = evaluateResponseDb(
        filters = buildFilters(config, sampleRate),
        preampDb = config.preampDb,
        freqHz = freqHz,
        sampleRate = sampleRate,
        includePreamp = includePreamp,
    )

    private fun peakingCoeffs(freqHz: Double, sampleRate: Double, q: Double, gainDb: Double): BiquadCoeffs {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freqHz / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)

        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosW0
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha / a

        return BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    private fun lowShelfCoeffs(freqHz: Double, sampleRate: Double, gainDb: Double): BiquadCoeffs {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freqHz / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / 0.85 - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
        val b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
        val a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
        val a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha

        return BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    private fun highShelfCoeffs(freqHz: Double, sampleRate: Double, gainDb: Double): BiquadCoeffs {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freqHz / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / 0.85 - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
        val b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
        val a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
        val a2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha

        return BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }
}
