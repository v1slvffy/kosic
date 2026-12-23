package com.kosic.app.backend.model

import androidx.annotation.StringRes
import com.kosic.app.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

enum class SmoothMixStyle(
    @StringRes val labelRes: Int,
    @StringRes val subtitleRes: Int,
) {
    SMOOTH(R.string.mix_style_smooth, R.string.mix_style_smooth_sub),
    S_CURVE(R.string.mix_style_scurve, R.string.mix_style_scurve_sub),
    BASS_SWAP(R.string.mix_style_bass_swap, R.string.mix_style_bass_swap_sub),
    FILTER_SWEEP(R.string.mix_style_filter, R.string.mix_style_filter_sub),
}

data class SmoothMixConfig(
    val durationSec: Int = 0,
    val style: SmoothMixStyle = SmoothMixStyle.SMOOTH,
    val curveBias: Float = 0f,
    val bassCrossoverHz: Int = 185,
    val smartSilenceTrim: Boolean = true,
)

object SmoothMixCurves {
    /**
     * Evaluates (outgoingGain, incomingGain) in [0f..1f] for normalized progress [t] in [0f..1f].
     * [curveBias] in [-0.5f..0.5f]: negative holds outgoing longer; positive brings incoming earlier.
     */
    fun evaluateGains(t: Float, style: SmoothMixStyle, curveBias: Float): Pair<Float, Float> {
        val x = t.coerceIn(0f, 1f)
        val bias = curveBias.coerceIn(-0.5f, 0.5f)
        val exp = 2.0.pow((-bias * 1.4).toDouble()).toFloat()
        val warped = x.toDouble().pow(exp.toDouble()).toFloat().coerceIn(0f, 1f)

        return when (style) {
            SmoothMixStyle.SMOOTH, SmoothMixStyle.FILTER_SWEEP -> {
                val outG = cos(warped * (PI / 2.0)).toFloat().coerceIn(0f, 1f)
                val inG = sin(warped * (PI / 2.0)).toFloat().coerceIn(0f, 1f)
                outG to inG
            }

            SmoothMixStyle.S_CURVE -> {
                val s = warped * warped * (3f - 2f * warped)
                val outG = (1f - s).coerceIn(0f, 1f)
                val inG = s.coerceIn(0f, 1f)
                outG to inG
            }

            SmoothMixStyle.BASS_SWAP -> {
                val outG = (1f - warped * 0.88f).coerceIn(0f, 1f)
                val inG = (0.22f + warped * 0.78f).coerceIn(0f, 1f)
                outG to inG
            }
        }
    }
}

object CrossfadePresets {
    val values: List<Int> = listOf(0, 3, 5, 8, 12)
}

object PlaybackSpeedPresets {
    val values: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    fun format(speed: Float): String {
        val rounded = (speed * 100).toInt()
        return when {
            rounded % 100 == 0 -> "${rounded / 100}×"
            rounded % 10 == 0 -> "${rounded / 100}.${(rounded % 100) / 10}×"
            else -> "%.2f×".format(speed)
        }
    }
}
