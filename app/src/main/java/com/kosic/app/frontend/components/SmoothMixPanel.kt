package com.kosic.app.frontend.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import com.kosic.app.backend.model.CrossfadePresets
import com.kosic.app.backend.model.SmoothMixConfig
import com.kosic.app.backend.model.SmoothMixStyle
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Detailed Smooth Mix (Intro-Outro Crossfade) control panel with live curve graph,
 * 4 Rust DSP transition styles, fine duration, curve bias, Bass Swap crossover,
 * and Smart Quiet-Tail Trim.
 */
@Composable
fun DetailedSmoothMixPanel(
    config: SmoothMixConfig,
    onUpdate: ((SmoothMixConfig) -> SmoothMixConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val presets = CrossfadePresets.values
        val presetIdx = presets.indexOf(config.durationSec)
        FluidSegmentedBar(
            items = presets,
            selectedIndex = presetIdx,
            onSelect = { idx -> onUpdate { it.copy(durationSec = presets[idx]) } },
            height = 44.dp,
            cornerRadius = 22.dp,
        ) { sec, _, tint ->
            Text(
                text = if (sec <= 0) {
                    stringResource(R.string.state_off_title)
                } else {
                    stringResource(R.string.duration_seconds_short, sec)
                },
                style = MaterialTheme.typography.labelMedium,
                color = tint,
                maxLines = 1,
            )
        }

        if (config.durationSec > 0) {
            SmoothMixCurveGraph(config = config)

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.mix_blend_duration), style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = stringResource(R.string.duration_seconds_short, config.durationSec),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = config.durationSec.toFloat().coerceIn(1f, 15f),
                    onValueChange = { v ->
                        onUpdate { it.copy(durationSec = v.roundToInt().coerceIn(1, 15)) }
                    },
                    valueRange = 1f..15f,
                    steps = 13,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.mix_transition_style), style = MaterialTheme.typography.titleSmall)
                val styles = SmoothMixStyle.entries
                FluidSegmentedBar(
                    items = styles,
                    selectedIndex = styles.indexOf(config.style),
                    onSelect = { idx -> onUpdate { it.copy(style = styles[idx]) } },
                    height = 42.dp,
                    cornerRadius = 21.dp,
                ) { style, _, tint ->
                    Text(
                        text = stringResource(style.labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                        maxLines = 1,
                    )
                }
                Text(
                    text = stringResource(config.style.subtitleRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val biasLabel = when {
                    abs(config.curveBias) < 0.06f -> stringResource(R.string.mix_bias_balanced)
                    config.curveBias < 0f -> stringResource(R.string.mix_bias_hold_outro)
                    else -> stringResource(R.string.mix_bias_early_intro)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.mix_curve_bias), style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = biasLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = config.curveBias.coerceIn(-0.5f, 0.5f),
                    onValueChange = { raw ->
                        val snapped = (raw * 10f).roundToInt() / 10f
                        onUpdate { it.copy(curveBias = if (abs(snapped) < 0.06f) 0f else snapped) }
                    },
                    valueRange = -0.5f..0.5f,
                )
            }

            if (config.style == SmoothMixStyle.BASS_SWAP) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.mix_bass_crossover), style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = stringResource(R.string.mix_hz_value, config.bassCrossoverHz),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = config.bassCrossoverHz.toFloat().coerceIn(120f, 280f),
                        onValueChange = { raw ->
                            val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(120, 280)
                            onUpdate { it.copy(bassCrossoverHz = snapped) }
                        },
                        valueRange = 120f..280f,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onUpdate { it.copy(smartSilenceTrim = !it.smartSilenceTrim) } }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(stringResource(R.string.mix_smart_trim_title), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.mix_smart_trim_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = config.smartSilenceTrim,
                    onCheckedChange = { enabled -> onUpdate { it.copy(smartSilenceTrim = enabled) } },
                )
            }
        }
    }
}
