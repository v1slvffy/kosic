package com.kosic.app.frontend.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import com.kosic.app.backend.model.AppLanguage
import com.kosic.app.backend.model.AppPalette
import com.kosic.app.backend.model.PlaybackSpeedPresets
import com.kosic.app.backend.model.SmoothMixConfig
import com.kosic.app.backend.model.ThemeMode
import com.kosic.app.backend.state.KosicUiState
import com.kosic.app.frontend.theme.KosicMotion

private enum class SettingsSubPage {
    APPEARANCE,
    AUDIO,
    SMOOTH_MIX,
    LANGUAGE,
    LIBRARY_ABOUT,
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    state: KosicUiState,
    onBack: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onPaletteChange: (AppPalette) -> Unit,
    onAdaptivePlayerColorsChange: (Boolean) -> Unit,
    onDefaultSpeedChange: (Float) -> Unit,
    onSkipSilenceChange: (Boolean) -> Unit,
    onUpdateSmoothMix: ((SmoothMixConfig) -> SmoothMixConfig) -> Unit,
    onRefreshLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activePage by remember { mutableStateOf<SettingsSubPage?>(null) }

    BackHandler(enabled = activePage != null) {
        activePage = null
    }

    val context = LocalContext.current
    val appVersion = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty().ifBlank { "1.0.0" }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds(),
        color = MaterialTheme.colorScheme.background,
    ) {
        AnimatedContent(
            targetState = activePage,
            transitionSpec = { KosicMotion.pageTransition(forward = targetState != null) },
            label = "settingsSubPageNav",
        ) { page ->
            when (page) {
                null -> SettingsCategoryMenu(
                    state = state,
                    appVersion = appVersion,
                    onBack = onBack,
                    onOpenSubPage = { activePage = it },
                    onOpenEqualizer = onOpenEqualizer,
                )

                SettingsSubPage.APPEARANCE -> AppearanceSettingsPage(
                    state = state,
                    onBack = { activePage = null },
                    onThemeModeChange = onThemeModeChange,
                    onDynamicColorChange = onDynamicColorChange,
                    onPaletteChange = onPaletteChange,
                    onAdaptivePlayerColorsChange = onAdaptivePlayerColorsChange,
                )

                SettingsSubPage.AUDIO -> AudioPlaybackSettingsPage(
                    state = state,
                    onBack = { activePage = null },
                    onDefaultSpeedChange = onDefaultSpeedChange,
                    onSkipSilenceChange = onSkipSilenceChange,
                )

                SettingsSubPage.SMOOTH_MIX -> SmoothMixSettingsPage(
                    config = state.settings.smoothMix,
                    onBack = { activePage = null },
                    onUpdateSmoothMix = onUpdateSmoothMix,
                )

                SettingsSubPage.LANGUAGE -> LanguageSettingsPage(
                    current = state.settings.language,
                    onBack = { activePage = null },
                    onSelectLanguage = onLanguageChange,
                )

                SettingsSubPage.LIBRARY_ABOUT -> LibraryAboutSettingsPage(
                    state = state,
                    appVersion = appVersion,
                    onBack = { activePage = null },
                    onRefreshLibrary = onRefreshLibrary,
                )
            }
        }
    }
}

@Composable
private fun SettingsCategoryMenu(
    state: KosicUiState,
    appVersion: String,
    onBack: () -> Unit,
    onOpenSubPage: (SettingsSubPage) -> Unit,
    onOpenEqualizer: () -> Unit,
) {
    val settings = state.settings
    val eq = state.equalizer
    val sm = settings.smoothMix

    val smoothMixSummary = if (sm.durationSec > 0) {
        "${stringResource(R.string.duration_seconds_short, sm.durationSec)} · ${stringResource(sm.style.labelRes)}"
    } else {
        stringResource(R.string.settings_cat_smooth_mix_sub_off)
    }

    val eqSummary = if (eq.enabled) {
        stringResource(R.string.eq_active_status, eq.presetName)
    } else {
        stringResource(R.string.settings_cat_equalizer_sub_off)
    }

    val audioSummary = "${PlaybackSpeedPresets.format(settings.defaultSpeed)} · ${
        stringResource(if (settings.skipSilence) R.string.sheet_skip_silence else R.string.settings_cat_audio_sub)
    }"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsPageHeader(
            title = stringResource(R.string.action_settings),
            subtitle = stringResource(R.string.settings_subtitle),
            onBack = onBack,
        )

        SettingsCategoryRow(
            iconRes = R.drawable.ic_album,
            title = stringResource(R.string.settings_cat_appearance),
            subtitle = "${stringResource(settings.themeMode.labelRes)} · ${stringResource(settings.palette.labelRes)}",
            onClick = { onOpenSubPage(SettingsSubPage.APPEARANCE) },
        )

        SettingsCategoryRow(
            iconRes = R.drawable.ic_speed,
            title = stringResource(R.string.settings_cat_audio),
            subtitle = audioSummary,
            onClick = { onOpenSubPage(SettingsSubPage.AUDIO) },
        )

        SettingsCategoryRow(
            iconRes = R.drawable.ic_smooth_mix,
            title = stringResource(R.string.settings_cat_smooth_mix),
            subtitle = smoothMixSummary,
            badgeText = if (sm.durationSec > 0) stringResource(R.string.duration_seconds_short, sm.durationSec) else null,
            highlighted = sm.durationSec > 0,
            onClick = { onOpenSubPage(SettingsSubPage.SMOOTH_MIX) },
        )

        SettingsCategoryRow(
            iconRes = R.drawable.ic_tune,
            title = stringResource(R.string.settings_cat_equalizer),
            subtitle = eqSummary,
            badgeText = stringResource(if (eq.enabled) R.string.state_on else R.string.state_off),
            highlighted = eq.enabled,
            onClick = onOpenEqualizer,
        )

        SettingsCategoryRow(
            iconRes = R.drawable.ic_lyrics,
            title = stringResource(R.string.settings_cat_language),
            subtitle = stringResource(settings.language.labelRes),
            onClick = { onOpenSubPage(SettingsSubPage.LANGUAGE) },
        )

        SettingsCategoryRow(
            iconRes = R.drawable.ic_info,
            title = stringResource(R.string.settings_cat_library_about),
            subtitle = stringResource(R.string.settings_cat_library_about_sub, state.tracks.size, appVersion),
            onClick = { onOpenSubPage(SettingsSubPage.LIBRARY_ABOUT) },
        )

        Spacer(Modifier.height(28.dp))
    }
}
