package com.kosic.app.frontend.screens.equalizer

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import com.kosic.app.backend.model.EqualizerConfig
import com.kosic.app.backend.model.EqualizerDefaults
import com.kosic.app.backend.model.EqualizerPreset
import com.kosic.app.frontend.components.FluidSegmentedBar
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class EqTab(@StringRes val labelRes: Int) {
    BANDS(R.string.eq_tab_bands),
    TONE(R.string.eq_tab_tone),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerScreen(
    config: EqualizerConfig,
    customPresets: List<EqualizerPreset>,
    onBack: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onSetBand: (Int, Float) -> Unit,
    onSetPreamp: (Float) -> Unit,
    onSetBass: (Float) -> Unit,
    onSetTreble: (Float) -> Unit,
    onSetBalance: (Float) -> Unit,
    onSetLimiter: (Boolean) -> Unit,
    onApplyPreset: (EqualizerPreset) -> Unit,
    onResetFlat: () -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeTab by remember { mutableStateOf(EqTab.BANDS) }
    var activeBandIndex by remember { mutableStateOf<Int?>(null) }
    var showPresetSheet by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Uncluttered Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    FilledTonalIconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(stringResource(R.string.eq_title), style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = if (config.enabled) {
                                stringResource(R.string.eq_active_status, config.presetName)
                            } else {
                                stringResource(R.string.eq_bypassed_status)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (config.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(onClick = onResetFlat) {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = stringResource(R.string.eq_reset_flat),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Switch(checked = config.enabled, onCheckedChange = onSetEnabled)
                }
            }

            // Compact Preset Selector Bar (opens clean bottom sheet so main canvas breathes)
            Surface(
                onClick = { showPresetSheet = true },
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.eq_presets),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = config.presetName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalIconButton(onClick = { showSaveDialog = true }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = stringResource(R.string.eq_save_preset),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        FilledTonalButton(onClick = { showPresetSheet = true }) {
                            Text(stringResource(R.string.eq_change_preset))
                        }
                    }
                }
            }

            // Spacious Interactive Smooth Bezier Frequency Graph
            EqualizerResponseGraphCard(
                config = config,
                activeBandIndex = activeBandIndex,
                onActiveBandChange = { activeBandIndex = it },
                onSetBand = onSetBand,
            )

            // Fluid Mode Switcher
            val tabs = EqTab.entries
            FluidSegmentedBar(
                items = tabs,
                selectedIndex = tabs.indexOf(activeTab),
                onSelect = { idx -> activeTab = tabs[idx] },
                height = 48.dp,
                cornerRadius = 24.dp,
            ) { tab, _, tint ->
                Text(
                    text = stringResource(tab.labelRes),
                    style = MaterialTheme.typography.labelLarge,
                    color = tint,
                    maxLines = 1,
                )
            }

            if (activeTab == EqTab.BANDS) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 18.dp, horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.eq_graphic_title), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.eq_double_tap_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            VerticalEqBandSlider(
                                label = stringResource(R.string.eq_preamp_short),
                                valueDb = config.preampDb,
                                minDb = -12f,
                                maxDb = 12f,
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                active = config.enabled,
                                onValueChange = onSetPreamp,
                            )

                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .width(1.dp)
                                    .height(196.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant),
                            )

                            EqualizerDefaults.BAND_LABELS.forEachIndexed { idx, freqLabel ->
                                VerticalEqBandSlider(
                                    label = freqLabel,
                                    valueDb = config.bandGainsDb.getOrElse(idx) { 0f },
                                    minDb = -15f,
                                    maxDb = 15f,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    active = config.enabled,
                                    highlighted = activeBandIndex == idx,
                                    onDragFocusChange = { focused ->
                                        activeBandIndex = if (focused) idx else if (activeBandIndex == idx) null else activeBandIndex
                                    },
                                    onValueChange = { db -> onSetBand(idx, db) },
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        ToneControlRow(
                            title = stringResource(R.string.eq_bass_shelf),
                            subtitle = stringResource(R.string.eq_bass_shelf_sub),
                            valueLabel = formatDb(config.bassDb),
                            value = config.bassDb,
                            valueRange = -12f..12f,
                            onValueChange = { onSetBass((it * 2f).roundToInt() / 2f) },
                            onReset = { onSetBass(0f) },
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        ToneControlRow(
                            title = stringResource(R.string.eq_treble_shelf),
                            subtitle = stringResource(R.string.eq_treble_shelf_sub),
                            valueLabel = formatDb(config.trebleDb),
                            value = config.trebleDb,
                            valueRange = -12f..12f,
                            onValueChange = { onSetTreble((it * 2f).roundToInt() / 2f) },
                            onReset = { onSetTreble(0f) },
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        val balLabel = when {
                            abs(config.balance) < 0.04f -> stringResource(R.string.eq_balance_center)
                            config.balance < 0f -> stringResource(R.string.eq_balance_left, (abs(config.balance) * 100).roundToInt())
                            else -> stringResource(R.string.eq_balance_right, (config.balance * 100).roundToInt())
                        }
                        ToneControlRow(
                            title = stringResource(R.string.eq_stereo_balance),
                            subtitle = stringResource(R.string.eq_stereo_balance_sub),
                            valueLabel = balLabel,
                            value = config.balance,
                            valueRange = -1f..1f,
                            onValueChange = {
                                val snapped = (it * 20f).roundToInt() / 20f
                                onSetBalance(if (abs(snapped) < 0.04f) 0f else snapped)
                            },
                            onReset = { onSetBalance(0f) },
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(stringResource(R.string.eq_limiter_title), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(R.string.eq_limiter_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = config.limiterEnabled, onCheckedChange = onSetLimiter)
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showPresetSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPresetSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.eq_preset_picker_title), style = MaterialTheme.typography.titleLarge)
                    TextButton(
                        onClick = {
                            showPresetSheet = false
                            showSaveDialog = true
                        },
                    ) {
                        Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.eq_save_preset))
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.height(380.dp),
                ) {
                    if (customPresets.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.eq_custom_presets),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                            )
                        }
                        items(customPresets, key = { it.id }) { preset ->
                            PresetPickerRow(
                                preset = preset,
                                selected = config.enabled && config.presetName == preset.name,
                                onSelect = {
                                    onApplyPreset(preset)
                                    showPresetSheet = false
                                },
                                onDelete = { onDeleteCustomPreset(preset.id) },
                            )
                        }
                    }

                    item {
                        Text(
                            text = stringResource(R.string.eq_builtin_presets),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                        )
                    }
                    items(EqualizerDefaults.builtInPresets, key = { it.id }) { preset ->
                        PresetPickerRow(
                            preset = preset,
                            selected = config.enabled && config.presetName == preset.name,
                            onSelect = {
                                onApplyPreset(preset)
                                showPresetSheet = false
                            },
                            onDelete = null,
                        )
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(stringResource(R.string.eq_save_dialog_title), style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text(stringResource(R.string.eq_preset_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = presetName.isNotBlank(),
                    onClick = {
                        onSaveCustomPreset(presetName.trim())
                        showSaveDialog = false
                    },
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun PresetPickerRow(
    preset: EqualizerPreset,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = preset.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = stringResource(R.string.eq_delete_preset),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
