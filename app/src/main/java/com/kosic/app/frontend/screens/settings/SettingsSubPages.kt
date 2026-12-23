package com.kosic.app.frontend.screens.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import com.kosic.app.backend.model.AppLanguage
import com.kosic.app.backend.model.AppPalette
import com.kosic.app.backend.model.PlaybackSpeedPresets
import com.kosic.app.backend.model.SmoothMixConfig
import com.kosic.app.backend.model.ThemeMode
import com.kosic.app.backend.state.KosicUiState
import com.kosic.app.frontend.components.DetailedSmoothMixPanel
import com.kosic.app.frontend.components.FluidSegmentedBar
import com.kosic.app.frontend.theme.kosicColorScheme
import kotlin.math.abs

private const val KOSIC_REPO_URL = "https://github.com/v1slvffy/kosic"

@Composable
internal fun AppearanceSettingsPage(
    state: KosicUiState,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onPaletteChange: (AppPalette) -> Unit,
    onAdaptivePlayerColorsChange: (Boolean) -> Unit,
) {
    val settings = state.settings
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SettingsPageHeader(
            title = stringResource(R.string.settings_cat_appearance),
            subtitle = stringResource(R.string.settings_cat_appearance_sub),
            onBack = onBack,
        )

        SettingsSectionBlock(title = stringResource(R.string.settings_theme_mode)) {
            val modes = ThemeMode.entries
            FluidSegmentedBar(
                items = modes,
                selectedIndex = modes.indexOf(settings.themeMode),
                onSelect = { idx -> onThemeModeChange(modes[idx]) },
                height = 48.dp,
                cornerRadius = 24.dp,
            ) { mode, _, tint ->
                Text(
                    text = stringResource(mode.labelRes),
                    style = MaterialTheme.typography.labelLarge,
                    color = tint,
                    maxLines = 1,
                )
            }
        }

        SettingsSectionBlock {
            SettingsSwitchRow(
                iconRes = R.drawable.ic_album,
                title = stringResource(R.string.settings_dynamic_color),
                subtitle = stringResource(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        R.string.settings_dynamic_color_sub
                    } else {
                        R.string.settings_dynamic_color_req
                    }
                ),
                checked = settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                onCheckedChange = onDynamicColorChange,
            )

            if (!settings.dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.settings_signature_palette), style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppPalette.entries.forEach { pal ->
                            val selected = settings.palette == pal
                            val previewScheme = kosicColorScheme(pal, isDark)
                            val palLabel = stringResource(pal.labelRes)
                            Surface(
                                onClick = { onPaletteChange(pal) },
                                shape = RoundedCornerShape(20.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .then(
                                        if (selected) {
                                            Modifier.border(
                                                width = 1.5.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = RoundedCornerShape(20.dp),
                                            )
                                        } else Modifier
                                    ),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(previewScheme.primary))
                                        Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(previewScheme.primaryContainer))
                                        Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(previewScheme.tertiary))
                                    }
                                    Text(
                                        text = palLabel.substringBefore(' '),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SettingsSwitchRow(
                iconRes = R.drawable.ic_music_note,
                title = stringResource(R.string.settings_adaptive_player),
                subtitle = stringResource(R.string.settings_adaptive_player_sub),
                checked = settings.adaptivePlayerColors,
                enabled = true,
                onCheckedChange = onAdaptivePlayerColorsChange,
            )
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
internal fun AudioPlaybackSettingsPage(
    state: KosicUiState,
    onBack: () -> Unit,
    onDefaultSpeedChange: (Float) -> Unit,
    onSkipSilenceChange: (Boolean) -> Unit,
) {
    val settings = state.settings
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SettingsPageHeader(
            title = stringResource(R.string.settings_cat_audio),
            subtitle = stringResource(R.string.settings_cat_audio_sub),
            onBack = onBack,
        )

        SettingsSectionBlock {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsIconBadge(R.drawable.ic_speed)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_default_speed), style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = stringResource(
                                R.string.settings_default_speed_sub,
                                PlaybackSpeedPresets.format(settings.defaultSpeed),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                val presets = PlaybackSpeedPresets.values
                val speedIdx = presets.indexOfFirst { abs(settings.defaultSpeed - it) < 0.03f }
                FluidSegmentedBar(
                    items = presets,
                    selectedIndex = speedIdx,
                    onSelect = { idx -> onDefaultSpeedChange(presets[idx]) },
                    height = 46.dp,
                    cornerRadius = 23.dp,
                ) { preset, _, tint ->
                    Text(
                        text = PlaybackSpeedPresets.format(preset),
                        style = MaterialTheme.typography.labelMedium,
                        color = tint,
                        maxLines = 1,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SettingsSwitchRow(
                iconRes = R.drawable.ic_music_note,
                title = stringResource(R.string.sheet_skip_silence),
                subtitle = stringResource(R.string.settings_skip_silence_sub),
                checked = settings.skipSilence,
                enabled = true,
                onCheckedChange = onSkipSilenceChange,
            )
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
internal fun SmoothMixSettingsPage(
    config: SmoothMixConfig,
    onBack: () -> Unit,
    onUpdateSmoothMix: ((SmoothMixConfig) -> SmoothMixConfig) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SettingsPageHeader(
            title = stringResource(R.string.settings_cat_smooth_mix),
            subtitle = stringResource(R.string.mix_subtitle_off),
            onBack = onBack,
        )

        SettingsSectionBlock {
            DetailedSmoothMixPanel(
                config = config,
                onUpdate = onUpdateSmoothMix,
            )
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
internal fun LanguageSettingsPage(
    current: AppLanguage,
    onBack: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsPageHeader(
            title = stringResource(R.string.settings_cat_language),
            onBack = onBack,
        )

        Text(
            text = stringResource(R.string.settings_language_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        SettingsSectionBlock {
            AppLanguage.entries.forEachIndexed { idx, lang ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val selected = lang == current
                Surface(
                    onClick = { if (!selected) onSelectLanguage(lang) },
                    shape = RoundedCornerShape(14.dp),
                    color = androidx.compose.ui.graphics.Color.Transparent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { if (!selected) onSelectLanguage(lang) },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(lang.labelRes),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = stringResource(lang.nativeNameRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
internal fun LibraryAboutSettingsPage(
    state: KosicUiState,
    appVersion: String,
    onBack: () -> Unit,
    onRefreshLibrary: () -> Unit,
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SettingsPageHeader(
            title = stringResource(R.string.settings_cat_library_about),
            onBack = onBack,
        )

        SettingsSectionBlock(title = stringResource(R.string.settings_section_library)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatTile(stringResource(R.string.tab_songs), state.tracks.size.toString(), Modifier.weight(1f))
                StatTile(stringResource(R.string.tab_albums), state.albums.size.toString(), Modifier.weight(1f))
                StatTile(stringResource(R.string.tab_artists), state.artists.size.toString(), Modifier.weight(1f))
                StatTile(stringResource(R.string.settings_stat_lists), state.playlists.size.toString(), Modifier.weight(1f))
            }
            FilledTonalButton(
                onClick = onRefreshLibrary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(painterResource(R.drawable.ic_refresh), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_rescan_audio))
            }
        }

        // Clean, concise Open-Source About Card (app icon, version, repo & star CTA)
        SettingsSectionBlock {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_kosic_logo),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(18.dp),
                        ),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = stringResource(R.string.about_version, appVersion),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.about_open_source),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SettingsIconBadge(R.drawable.ic_star)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.about_repo_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.about_star_cta),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                FilledTonalButton(
                    onClick = {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(KOSIC_REPO_URL))
                            context.startActivity(intent)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(painterResource(R.drawable.ic_star), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.about_open_github))
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}
