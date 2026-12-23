package com.kosic.app.backend.player

import android.os.Bundle
import com.kosic.app.backend.model.EqualizerConfig
import com.kosic.app.backend.model.SmoothMixConfig
import com.kosic.app.backend.model.SmoothMixStyle

/**
 * Custom MediaSession command constants and Bundle codecs shared by
 * [PlaybackService] and [PlayerConnection].
 */
object PlaybackCommands {
    const val CMD_SET_SKIP_SILENCE = "com.kosic.app.SET_SKIP_SILENCE"
    const val CMD_SET_EQ = "com.kosic.app.SET_EQ"
    const val CMD_SET_CROSSFADE = "com.kosic.app.SET_CROSSFADE"

    const val ARG_ENABLED = "enabled"
    const val ARG_PREAMP = "preamp"
    const val ARG_BANDS = "bands"
    const val ARG_BASS = "bass"
    const val ARG_TREBLE = "treble"
    const val ARG_BALANCE = "balance"
    const val ARG_LIMITER = "limiter"

    const val ARG_MIX_DURATION_SEC = "mixDurationSec"
    const val ARG_MIX_STYLE = "mixStyle"
    const val ARG_MIX_BIAS = "mixBias"
    const val ARG_MIX_CROSSOVER_HZ = "mixCrossoverHz"
    const val ARG_MIX_SILENCE_TRIM = "mixSilenceTrim"

    fun encodeEqualizer(config: EqualizerConfig): Bundle = Bundle().apply {
        putBoolean(ARG_ENABLED, config.enabled)
        putFloat(ARG_PREAMP, config.preampDb)
        putFloatArray(ARG_BANDS, config.bandGainsDb.toFloatArray())
        putFloat(ARG_BASS, config.bassDb)
        putFloat(ARG_TREBLE, config.trebleDb)
        putFloat(ARG_BALANCE, config.balance)
        putBoolean(ARG_LIMITER, config.limiterEnabled)
    }

    fun decodeEqualizer(args: Bundle): EqualizerConfig {
        val bandsArray = args.getFloatArray(ARG_BANDS)
        val bandsList = if (bandsArray != null && bandsArray.size == 10) {
            bandsArray.toList()
        } else {
            List(10) { 0f }
        }
        return EqualizerConfig(
            enabled = args.getBoolean(ARG_ENABLED, false),
            preampDb = args.getFloat(ARG_PREAMP, 0f),
            bandGainsDb = bandsList,
            bassDb = args.getFloat(ARG_BASS, 0f),
            trebleDb = args.getFloat(ARG_TREBLE, 0f),
            balance = args.getFloat(ARG_BALANCE, 0f),
            limiterEnabled = args.getBoolean(ARG_LIMITER, true),
        )
    }

    fun encodeSmoothMix(config: SmoothMixConfig): Bundle = Bundle().apply {
        putInt(ARG_MIX_DURATION_SEC, config.durationSec.coerceIn(0, 15))
        putString(ARG_MIX_STYLE, config.style.name)
        putFloat(ARG_MIX_BIAS, config.curveBias.coerceIn(-0.5f, 0.5f))
        putInt(ARG_MIX_CROSSOVER_HZ, config.bassCrossoverHz.coerceIn(120, 280))
        putBoolean(ARG_MIX_SILENCE_TRIM, config.smartSilenceTrim)
    }

    fun decodeSmoothMix(args: Bundle): SmoothMixConfig {
        val styleName = args.getString(ARG_MIX_STYLE)
        val style = SmoothMixStyle.entries.firstOrNull { it.name == styleName }
            ?: SmoothMixStyle.SMOOTH
        return SmoothMixConfig(
            durationSec = args.getInt(ARG_MIX_DURATION_SEC, 0).coerceIn(0, 15),
            style = style,
            curveBias = args.getFloat(ARG_MIX_BIAS, 0f).coerceIn(-0.5f, 0.5f),
            bassCrossoverHz = args.getInt(ARG_MIX_CROSSOVER_HZ, 185).coerceIn(120, 280),
            smartSilenceTrim = args.getBoolean(ARG_MIX_SILENCE_TRIM, true),
        )
    }
}
