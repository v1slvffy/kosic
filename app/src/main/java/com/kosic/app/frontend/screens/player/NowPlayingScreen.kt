package com.kosic.app.frontend.screens.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.kosic.app.R
import com.kosic.app.backend.model.LyricsLine
import com.kosic.app.backend.model.SmoothMixConfig
import com.kosic.app.backend.model.Track
import com.kosic.app.backend.player.PlayerConnection
import com.kosic.app.frontend.components.AlbumArt
import com.kosic.app.frontend.components.WavySeekBar
import com.kosic.app.frontend.components.formatDuration

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NowPlayingScreen(
    state: PlayerConnection.State,
    currentTrack: Track?,
    isFavorite: Boolean,
    lyrics: List<LyricsLine>,
    sleepTimerRemainingMs: Long,
    sleepTimerEndOfTrack: Boolean,
    eqEnabled: Boolean,
    smoothMix: SmoothMixConfig,
    hiResBadge: String?,
    playerColorScheme: ColorScheme,
    showSpeedSheet: Boolean,
    showQueueSheet: Boolean,
    showTimerSheet: Boolean,
    showLyricsStage: Boolean,
    onDismissSpeedSheet: () -> Unit,
    onDismissQueueSheet: () -> Unit,
    onDismissTimerSheet: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenAddToPlaylist: () -> Unit,
    onOpenTrackOptions: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetPitch: (Float) -> Unit,
    onResetSpeedAndPitch: () -> Unit,
    onSetSkipSilence: (Boolean) -> Unit,
    onUpdateSmoothMix: ((SmoothMixConfig) -> SmoothMixConfig) -> Unit,
    onSkipToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onStartSleepTimerEndOfTrack: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onBack: () -> Unit,
    onDismissDragStart: () -> Unit = {},
    onDismissDrag: (Float) -> Unit = {},
    onDismissDragEnd: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val currentOnDragStart by rememberUpdatedState(onDismissDragStart)
    val currentOnDrag by rememberUpdatedState(onDismissDrag)
    val currentOnDragEnd by rememberUpdatedState(onDismissDragEnd)

    val animatedBg by animateColorAsState(
        targetValue = playerColorScheme.background,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "playerBg",
    )
    val animatedPrimary by animateColorAsState(
        targetValue = playerColorScheme.primary,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "playerPrimary",
    )
    val animatedPrimaryContainer by animateColorAsState(
        targetValue = playerColorScheme.primaryContainer,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "playerPrimaryContainer",
    )

    val effectiveScheme = playerColorScheme.copy(
        background = animatedBg,
        surface = animatedBg,
        primary = animatedPrimary,
        primaryContainer = animatedPrimaryContainer,
    )

    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val artScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1f else 0.93f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "artScale",
    )
    val artCorner by animateDpAsState(
        targetValue = if (state.isPlaying) 34.dp else 22.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "artCorner",
    )
    val playCorner by animateDpAsState(
        targetValue = if (state.isPlaying) 22.dp else 38.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "playMorphCorner",
    )
    val safeArtCorner = artCorner.coerceAtLeast(0.dp)
    val safePlayCorner = playCorner.coerceAtLeast(0.dp)
    val hasSleepTimer = sleepTimerRemainingMs > 0L || sleepTimerEndOfTrack

    MaterialTheme(colorScheme = effectiveScheme) {
        Surface(
            modifier = modifier
                .fillMaxSize()
                .draggable(
                    state = rememberDraggableState { delta -> currentOnDrag(delta) },
                    orientation = Orientation.Vertical,
                    onDragStarted = { currentOnDragStart() },
                    onDragStopped = { velocity ->
                        currentOnDragEnd(if (velocity.isFinite()) velocity else 0f)
                    },
                ),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 22.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp, bottom = 8.dp)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    FilledTonalIconButton(
                        onClick = onBack,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                            contentDescription = stringResource(R.string.action_minimize_player),
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                    ) {
                        Text(
                            text = state.album.ifBlank { stringResource(R.string.player_now_playing) },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (hasSleepTimer) {
                            Text(
                                text = if (sleepTimerEndOfTrack) {
                                    stringResource(R.string.player_timer_eot)
                                } else {
                                    stringResource(R.string.player_timer_remaining, formatDuration(sleepTimerRemainingMs))
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalIconButton(
                            onClick = onOpenEqualizer,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (eqEnabled) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (eqEnabled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            ),
                        ) {
                            Icon(painterResource(R.drawable.ic_tune), contentDescription = stringResource(R.string.eq_title))
                        }

                        FilledTonalIconButton(
                            onClick = onOpenTrackOptions,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                        ) {
                            Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.action_track_options))
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (showLyricsStage) {
                        LyricsStage(
                            lyrics = lyrics,
                            positionMs = state.positionMs,
                            onSeek = onSeek,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(safeArtCorner),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            tonalElevation = 6.dp,
                            modifier = Modifier
                                .fillMaxWidth(0.88f)
                                .aspectRatio(1f)
                                .graphicsLayer {
                                    scaleX = artScale
                                    scaleY = artScale
                                },
                        ) {
                            AlbumArt(
                                albumId = state.albumId,
                                size = 320.dp,
                                iconSize = 88.dp,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(safeArtCorner)),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.title.ifBlank { stringResource(R.string.player_nothing_playing) },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = state.artist,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    IconButton(onClick = onOpenAddToPlaylist) {
                        Icon(
                            painter = painterResource(R.drawable.ic_playlist),
                            contentDescription = stringResource(R.string.track_opt_add_playlist),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    FilledTonalIconButton(
                        onClick = onToggleFavorite,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (isFavorite) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            contentColor = if (isFavorite) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        ),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (isFavorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border
                            ),
                            contentDescription = stringResource(R.string.action_favorite),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                WavySeekBar(
                    progress = progress,
                    isPlaying = state.isPlaying,
                    enabled = state.hasItem && state.durationMs > 0L,
                    onSeek = { frac -> onSeek((frac * state.durationMs).toLong()) },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatDuration(state.positionMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (currentTrack != null) {
                        val qualityText = if (!hiResBadge.isNullOrBlank()) {
                            "${currentTrack.formatLabel.substringBefore(" · ")} · $hiResBadge"
                        } else {
                            currentTrack.formatLabel
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = qualityText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = formatDuration(state.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    FilledTonalIconButton(
                        onClick = onToggleShuffle,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (state.shuffle) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            contentColor = if (state.shuffle) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Icon(painterResource(R.drawable.ic_shuffle), contentDescription = stringResource(R.string.action_shuffle))
                    }

                    FilledTonalIconButton(
                        onClick = onPrevious,
                        shape = RoundedCornerShape(20.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                        modifier = Modifier.size(56.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_skip_previous), contentDescription = stringResource(R.string.action_previous), modifier = Modifier.size(28.dp))
                    }

                    FilledIconButton(
                        onClick = onTogglePlay,
                        shape = RoundedCornerShape(safePlayCorner),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.size(width = 84.dp, height = 72.dp),
                    ) {
                        Icon(
                            painter = painterResource(if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                            contentDescription = stringResource(if (state.isPlaying) R.string.action_pause else R.string.action_play),
                            modifier = Modifier.size(38.dp),
                        )
                    }

                    FilledTonalIconButton(
                        onClick = onNext,
                        shape = RoundedCornerShape(20.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                        modifier = Modifier.size(56.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_skip_next), contentDescription = stringResource(R.string.action_next), modifier = Modifier.size(28.dp))
                    }

                    val repeatActive = state.repeatMode != Player.REPEAT_MODE_OFF
                    FilledTonalIconButton(
                        onClick = onCycleRepeat,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (repeatActive) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            contentColor = if (repeatActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (state.repeatMode == Player.REPEAT_MODE_ONE) R.drawable.ic_repeat_one else R.drawable.ic_repeat
                            ),
                            contentDescription = stringResource(R.string.action_repeat),
                        )
                    }
                }

                Spacer(Modifier.height(86.dp))
            }

            if (showSpeedSheet) {
                SpeedAndPitchSheet(
                    speed = state.playbackSpeed,
                    pitch = state.playbackPitch,
                    skipSilence = state.skipSilence,
                    smoothMix = smoothMix,
                    onSetSpeed = onSetSpeed,
                    onSetPitch = onSetPitch,
                    onReset = onResetSpeedAndPitch,
                    onSetSkipSilence = onSetSkipSilence,
                    onUpdateSmoothMix = onUpdateSmoothMix,
                    onDismiss = onDismissSpeedSheet,
                )
            }

            if (showQueueSheet) {
                QueueSheet(
                    queue = state.queue,
                    currentIndex = state.currentIndex,
                    onSelectIndex = onSkipToQueueIndex,
                    onMove = onMoveQueueItem,
                    onRemove = onRemoveFromQueue,
                    onDismiss = onDismissQueueSheet,
                )
            }

            if (showTimerSheet) {
                SleepTimerSheet(
                    remainingMs = sleepTimerRemainingMs,
                    endOfTrack = sleepTimerEndOfTrack,
                    onSelectMinutes = onStartSleepTimer,
                    onSelectEndOfTrack = onStartSleepTimerEndOfTrack,
                    onCancel = onCancelSleepTimer,
                    onDismiss = onDismissTimerSheet,
                )
            }
        }
    }
}
