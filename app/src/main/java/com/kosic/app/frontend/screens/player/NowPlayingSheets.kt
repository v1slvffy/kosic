package com.kosic.app.frontend.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import com.kosic.app.backend.model.PlaybackSpeedPresets
import com.kosic.app.backend.model.SmoothMixConfig
import com.kosic.app.backend.player.PlayerConnection
import com.kosic.app.frontend.components.AlbumArt
import com.kosic.app.frontend.components.DetailedSmoothMixPanel
import com.kosic.app.frontend.components.FluidSegmentedBar
import com.kosic.app.frontend.components.formatDuration
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpeedAndPitchSheet(
    speed: Float,
    pitch: Float,
    skipSilence: Boolean,
    smoothMix: SmoothMixConfig,
    onSetSpeed: (Float) -> Unit,
    onSetPitch: (Float) -> Unit,
    onReset: () -> Unit,
    onSetSkipSilence: (Boolean) -> Unit,
    onUpdateSmoothMix: ((SmoothMixConfig) -> SmoothMixConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(stringResource(R.string.sheet_speed_title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = stringResource(
                            R.string.sheet_speed_summary,
                            PlaybackSpeedPresets.format(speed),
                            PlaybackSpeedPresets.format(pitch),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onReset) {
                    Text(stringResource(R.string.sheet_reset_1x))
                }
            }

            val presets = PlaybackSpeedPresets.values
            val selectedPresetIdx = presets.indexOfFirst { abs(speed - it) < 0.03f }
            FluidSegmentedBar(
                items = presets,
                selectedIndex = selectedPresetIdx,
                onSelect = { idx -> onSetSpeed(presets[idx]) },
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

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.sheet_fine_speed), style = MaterialTheme.typography.titleSmall)
                    Text(
                        PlaybackSpeedPresets.format(speed),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = speed.coerceIn(0.5f, 2.0f),
                    onValueChange = { raw -> onSetSpeed((raw * 20f).roundToInt() / 20f) },
                    valueRange = 0.5f..2.0f,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.sheet_pitch), style = MaterialTheme.typography.titleSmall)
                    Text(
                        PlaybackSpeedPresets.format(pitch),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = pitch.coerceIn(0.5f, 2.0f),
                    onValueChange = { raw -> onSetPitch((raw * 20f).roundToInt() / 20f) },
                    valueRange = 0.5f..2.0f,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.mix_title), style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (smoothMix.durationSec > 0) {
                            "${stringResource(R.string.duration_seconds_short, smoothMix.durationSec)} · ${stringResource(smoothMix.style.labelRes)}"
                        } else {
                            stringResource(R.string.state_off_title)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                DetailedSmoothMixPanel(config = smoothMix, onUpdate = onUpdateSmoothMix)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.sheet_skip_silence), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.sheet_skip_silence_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = skipSilence, onCheckedChange = onSetSkipSilence)
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QueueSheet(
    queue: List<PlayerConnection.QueueEntry>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
        ) {
            Text(
                text = stringResource(R.string.sheet_queue_title, queue.size),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            if (queue.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.sheet_queue_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.height(380.dp),
                ) {
                    itemsIndexed(queue) { index, item ->
                        val active = index == currentIndex
                        Surface(
                            onClick = { onSelectIndex(index) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AlbumArt(
                                    albumId = item.albumId,
                                    size = 42.dp,
                                    iconSize = 18.dp,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (active) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = item.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { if (index > 0) onMove(index, index - 1) },
                                    enabled = index > 0,
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(painterResource(R.drawable.ic_arrow_up), contentDescription = stringResource(R.string.action_move_up), modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { if (index < queue.lastIndex) onMove(index, index + 1) },
                                    enabled = index < queue.lastIndex,
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(painterResource(R.drawable.ic_keyboard_arrow_down), contentDescription = stringResource(R.string.action_move_down), modifier = Modifier.size(18.dp))
                                }
                                if (queue.size > 1) {
                                    IconButton(
                                        onClick = { onRemove(index) },
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_remove), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SleepTimerSheet(
    remainingMs: Long,
    endOfTrack: Boolean,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val options = listOf(15, 30, 45, 60)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.sheet_timer_title), style = MaterialTheme.typography.titleLarge)
                if (remainingMs > 0L || endOfTrack) {
                    TextButton(
                        onClick = {
                            onCancel()
                            onDismiss()
                        },
                    ) {
                        Text(stringResource(R.string.action_turn_off))
                    }
                }
            }

            if (remainingMs > 0L) {
                Text(
                    text = stringResource(R.string.sheet_timer_pausing_in, formatDuration(remainingMs)),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else if (endOfTrack) {
                Text(
                    text = stringResource(R.string.sheet_timer_pausing_eot),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            val activeIdx = if (remainingMs > 0L) {
                val mins = ((remainingMs + 30_000L) / 60_000L).toInt()
                options.indexOfFirst { abs(it - mins) <= 2 }
            } else -1

            FluidSegmentedBar(
                items = options,
                selectedIndex = activeIdx,
                onSelect = { idx ->
                    onSelectMinutes(options[idx])
                    onDismiss()
                },
                height = 46.dp,
                cornerRadius = 23.dp,
            ) { min, _, tint ->
                Text(
                    text = stringResource(R.string.duration_minutes_short, min),
                    style = MaterialTheme.typography.labelLarge,
                    color = tint,
                    maxLines = 1,
                )
            }

            FilledTonalButton(
                onClick = {
                    onSelectEndOfTrack()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.sheet_timer_eot_button))
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}
