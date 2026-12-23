package com.kosic.app.backend.model

import androidx.annotation.StringRes
import com.kosic.app.R

enum class ThemeMode(@StringRes val labelRes: Int) {
    SYSTEM(R.string.theme_system),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark),
}

enum class AppLanguage(
    val tag: String,
    @StringRes val labelRes: Int,
    @StringRes val nativeNameRes: Int,
) {
    SYSTEM("", R.string.lang_system, R.string.lang_system_sub),
    ENGLISH("en", R.string.lang_english, R.string.lang_english_native),
    INDONESIAN("id", R.string.lang_indonesian, R.string.lang_indonesian_native),
}

enum class AppPalette(
    @StringRes val labelRes: Int,
    val previewLightArgb: Long,
    val previewDarkArgb: Long,
) {
    OCEAN(R.string.palette_ocean, 0xFF1F5B8E, 0xFF9AC5F4),
    TERRACOTTA(R.string.palette_terracotta, 0xFF8F4A38, 0xFFF3B8A6),
    SAGE(R.string.palette_sage, 0xFF3E6851, 0xFFA7D3B8),
}

data class AppSettings(
    val language: AppLanguage = AppLanguage.SYSTEM,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val palette: AppPalette = AppPalette.OCEAN,
    val adaptivePlayerColors: Boolean = true,
    val defaultSpeed: Float = 1.0f,
    val defaultPitch: Float = 1.0f,
    val skipSilence: Boolean = false,
    val smoothMix: SmoothMixConfig = SmoothMixConfig(),
) {
    val crossfadeSeconds: Int get() = smoothMix.durationSec
    val crossfadeBassSwap: Boolean get() = smoothMix.style == SmoothMixStyle.BASS_SWAP
}
