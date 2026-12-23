package com.kosic.app.backend.dsp

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.kosic.app.backend.model.EqualizerConfig
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Unified per-deck audio DSP processor for Media3 ExoPlayer:
 * - Primary path: zero-GC native Rust DSP (`librust_core.so` via [RustAudioBridge])
 *   operating in-place on the Direct ByteBuffer.
 * - Safe fallback: pure-Kotlin biquad DSP when native library is unavailable.
 */
@UnstableApi
class KosicEqualizerProcessor : BaseAudioProcessor() {

    private class DspSnapshot(
        val enabled: Boolean,
        val preampLinear: Double,
        val leftGain: Double,
        val rightGain: Double,
        val limiterEnabled: Boolean,
        val filters: Array<EqualizerDspMath.BiquadCoeffs>,
    )

    private val nativeHandle: Long = if (RustAudioBridge.isAvailable) {
        runCatching { RustAudioBridge.nativeCreateDsp() }.getOrDefault(0L)
    } else {
        0L
    }

    val isUsingNativeRust: Boolean
        get() = nativeHandle != 0L

    private val configRef = AtomicReference(EqualizerConfig())
    private val dspRef = AtomicReference<DspSnapshot?>(null)

    @Volatile
    private var transitionBassCut: Float = 0f

    @Volatile
    private var transitionBassCrossoverHz: Float = 185f

    @Volatile
    private var transitionFilterSweep: Float = 0f

    @Volatile
    var lastRmsDb: Float = -96f
        private set

    private var currentSampleRate = 48_000
    private var currentChannelCount = 2

    private var z1: Array<DoubleArray> = Array(TOTAL_FILTERS) { DoubleArray(8) }
    private var z2: Array<DoubleArray> = Array(TOTAL_FILTERS) { DoubleArray(8) }
    private var hpPrevIn = DoubleArray(8)
    private var hpPrevOut = DoubleArray(8)
    private var lpState = DoubleArray(8)

    fun updateConfig(config: EqualizerConfig) {
        configRef.set(config)
        if (nativeHandle != 0L) {
            val bands = FloatArray(10) { i -> config.bandGainsDb.getOrElse(i) { 0f } }
            RustAudioBridge.nativeUpdateEq(
                handle = nativeHandle,
                enabled = if (config.enabled) 1 else 0,
                preampDb = config.preampDb,
                bandsDb = bands,
                bassDb = config.bassDb,
                trebleDb = config.trebleDb,
                balance = config.balance,
                limiterEnabled = if (config.limiterEnabled) 1 else 0,
            )
        } else {
            dspRef.set(buildSnapshot(config, currentSampleRate))
        }
    }

    fun updateTransition(bassCut: Float, bassCrossoverHz: Float = 185f, filterSweep: Float = 0f) {
        transitionBassCut = bassCut.coerceIn(0f, 1f)
        transitionBassCrossoverHz = bassCrossoverHz.coerceIn(100f, 320f)
        transitionFilterSweep = filterSweep.coerceIn(0f, 1f)
        if (nativeHandle != 0L) {
            RustAudioBridge.nativeUpdateTransition(
                handle = nativeHandle,
                bassCut = transitionBassCut,
                bassCrossoverHz = transitionBassCrossoverHz,
                filterSweep = transitionFilterSweep,
            )
        }
    }

    fun releaseNative() {
        if (nativeHandle != 0L) {
            runCatching { RustAudioBridge.nativeDestroyDsp(nativeHandle) }
        }
    }

    @Throws(UnhandledAudioFormatException::class)
    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val supported = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        if (!supported || inputAudioFormat.channelCount <= 0 || inputAudioFormat.sampleRate <= 0) {
            return AudioFormat.NOT_SET
        }
        currentSampleRate = inputAudioFormat.sampleRate
        currentChannelCount = inputAudioFormat.channelCount.coerceAtMost(8)
        if (nativeHandle != 0L) {
            RustAudioBridge.nativeConfigure(nativeHandle, currentSampleRate, currentChannelCount)
            updateConfig(configRef.get())
            updateTransition(transitionBassCut, transitionBassCrossoverHz, transitionFilterSweep)
        } else {
            z1 = Array(TOTAL_FILTERS) { DoubleArray(currentChannelCount) }
            z2 = Array(TOTAL_FILTERS) { DoubleArray(currentChannelCount) }
            hpPrevIn.fill(0.0)
            hpPrevOut.fill(0.0)
            lpState.fill(0.0)
            dspRef.set(buildSnapshot(configRef.get(), currentSampleRate))
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val out = replaceOutputBuffer(remaining)

        if (nativeHandle != 0L && out.isDirect) {
            out.put(inputBuffer)
            out.flip()
            lastRmsDb = if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
                RustAudioBridge.nativeProcessPcm16(nativeHandle, out, remaining)
            } else {
                RustAudioBridge.nativeProcessPcmFloat(nativeHandle, out, remaining)
            }
            return
        }

        val snapshot = dspRef.get()
        val eqOn = snapshot != null && snapshot.enabled
        val bassCut = transitionBassCut.toDouble()
        val filterSweep = transitionFilterSweep.toDouble()
        val channels = currentChannelCount

        val hpRc = 1.0 / (2.0 * PI * transitionBassCrossoverHz.toDouble())
        val dt = 1.0 / currentSampleRate.toDouble()
        val hpAlpha = hpRc / (hpRc + dt)
        val lpFreq = (18_000.0 * exp(-3.75 * filterSweep)).coerceIn(350.0, currentSampleRate * 0.45)
        val lpAlpha = (1.0 - exp(-2.0 * PI * lpFreq / currentSampleRate.toDouble())).coerceIn(0.01, 1.0)

        var sumSq = 0.0
        var totalSamples = 0

        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            val frames = remaining / (channels * 2)
            totalSamples = frames * channels
            for (f in 0 until frames) {
                for (ch in 0 until channels) {
                    val sampleIn = inputBuffer.short.toDouble() / 32768.0
                    sumSq += sampleIn * sampleIn
                    var s = sampleIn
                    if (eqOn && snapshot != null) {
                        s = applyKotlinEq(s, ch, channels, snapshot)
                    }
                    if (bassCut >= 0.015) {
                        val hp = hpAlpha * (hpPrevOut[ch] + s - hpPrevIn[ch])
                        hpPrevIn[ch] = s
                        hpPrevOut[ch] = hp
                        s = s * (1.0 - bassCut) + hp * bassCut
                    }
                    if (filterSweep >= 0.015) {
                        val lp = lpState[ch] + lpAlpha * (s - lpState[ch])
                        lpState[ch] = lp
                        s = lp
                    }
                    s = applyOutputStage(s, snapshot?.limiterEnabled ?: true)
                    out.putShort((s * 32767.0).toInt().coerceIn(-32768, 32767).toShort())
                }
            }
            while (inputBuffer.hasRemaining()) out.put(inputBuffer.get())
        } else {
            val frames = remaining / (channels * 4)
            totalSamples = frames * channels
            for (f in 0 until frames) {
                for (ch in 0 until channels) {
                    val sampleIn = inputBuffer.float.toDouble()
                    sumSq += sampleIn * sampleIn
                    var s = sampleIn
                    if (eqOn && snapshot != null) {
                        s = applyKotlinEq(s, ch, channels, snapshot)
                    }
                    if (bassCut >= 0.015) {
                        val hp = hpAlpha * (hpPrevOut[ch] + s - hpPrevIn[ch])
                        hpPrevIn[ch] = s
                        hpPrevOut[ch] = hp
                        s = s * (1.0 - bassCut) + hp * bassCut
                    }
                    if (filterSweep >= 0.015) {
                        val lp = lpState[ch] + lpAlpha * (s - lpState[ch])
                        lpState[ch] = lp
                        s = lp
                    }
                    s = applyOutputStage(s, snapshot?.limiterEnabled ?: true)
                    out.putFloat(s.toFloat())
                }
            }
            while (inputBuffer.hasRemaining()) out.put(inputBuffer.get())
        }

        val rms = if (totalSamples > 0) sqrt(sumSq / totalSamples.toDouble()) else 0.0
        lastRmsDb = if (rms > 1e-6) (20.0 * log10(rms)).coerceIn(-96.0, 0.0).toFloat() else -96f
        out.flip()
    }

    override fun onFlush() {
        if (nativeHandle != 0L) RustAudioBridge.nativeFlush(nativeHandle)
        clearKotlinStates()
        lastRmsDb = -96f
    }

    override fun onReset() {
        if (nativeHandle != 0L) RustAudioBridge.nativeFlush(nativeHandle)
        clearKotlinStates()
        lastRmsDb = -96f
    }

    private fun clearKotlinStates() {
        for (i in z1.indices) {
            z1[i].fill(0.0)
            z2[i].fill(0.0)
        }
        hpPrevIn.fill(0.0)
        hpPrevOut.fill(0.0)
        lpState.fill(0.0)
    }

    private fun applyKotlinEq(sample: Double, ch: Int, channels: Int, snapshot: DspSnapshot): Double {
        var s = sample * snapshot.preampLinear
        val filters = snapshot.filters
        for (i in filters.indices) {
            val c = filters[i]
            val y = c.b0 * s + z1[i][ch]
            z1[i][ch] = c.b1 * s - c.a1 * y + z2[i][ch]
            z2[i][ch] = c.b2 * s - c.a2 * y
            s = y
        }
        if (channels == 2) {
            s *= if (ch == 0) snapshot.leftGain else snapshot.rightGain
        }
        return s
    }

    private fun applyOutputStage(sample: Double, limiterEnabled: Boolean): Double {
        if (!sample.isFinite()) return 0.0
        if (!limiterEnabled) return sample.coerceIn(-1.0, 1.0)
        val absVal = abs(sample)
        return if (absVal <= 0.85) {
            sample
        } else {
            val sign = if (sample >= 0.0) 1.0 else -1.0
            sign * (0.85 + 0.15 * tanh((absVal - 0.85) / 0.15))
        }
    }

    private fun buildSnapshot(config: EqualizerConfig, sampleRate: Int): DspSnapshot {
        val preampLin = 10.0.pow(config.preampDb.coerceIn(-12f, 12f) / 20.0)
        val bal = config.balance.coerceIn(-1f, 1f).toDouble()
        val leftGain = if (bal > 0.0) (1.0 - bal) else 1.0
        val rightGain = if (bal < 0.0) (1.0 + bal) else 1.0
        return DspSnapshot(
            enabled = config.enabled,
            preampLinear = preampLin,
            leftGain = leftGain,
            rightGain = rightGain,
            limiterEnabled = config.limiterEnabled,
            filters = EqualizerDspMath.buildFilters(config, sampleRate),
        )
    }

    private companion object {
        const val TOTAL_FILTERS = 12
    }
}
