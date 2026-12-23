package com.kosic.app.frontend.screens.playlists

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import com.kosic.app.backend.data.AlbumArtLoader
import com.kosic.app.backend.model.Track
import com.kosic.app.backend.model.UserPlaylist
import com.kosic.app.frontend.components.ArtworkMorphBoundsTransform
import com.kosic.app.frontend.components.CollectionCoverArt
import com.kosic.app.frontend.components.ExpressiveTrackRow
import com.kosic.app.frontend.components.formatDuration

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun CustomPlaylistDetailView(
    playlist: UserPlaylist,
    tracks: List<Track>,
    allTracks: List<Track>,
    currentTrackId: Long,
    favoriteIds: Set<Long>,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onAddTracks: (Collection<Long>) -> Unit,
    onRemoveTrack: (Long) -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddTracksSheet by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val coverIds = remember(tracks) {
        tracks.map { it.albumId }.filter { it > 0L }.distinct().take(4)
    }
    val primarySeedAlbumId = coverIds.firstOrNull() ?: -1L
    var seedColor by remember(primarySeedAlbumId) {
        mutableStateOf(AlbumArtLoader.peekSeedColorArgb(primarySeedAlbumId)?.let { Color(it) })
    }
    LaunchedEffect(primarySeedAlbumId) {
        if (seedColor == null && primarySeedAlbumId > 0L) {
            seedColor = AlbumArtLoader.loadSeedColorArgb(context, primarySeedAlbumId)?.let { Color(it) }
        }
    }

    val heroSurfaceColor = if (seedColor != null) {
        lerp(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            seedColor!!,
            if (isDark) 0.20f else 0.12f,
        )
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

    val totalDurationMs = remember(tracks) { tracks.sumOf { it.durationMs.coerceAtLeast(0L) } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    FilledTonalIconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back))
                    }
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row {
                    IconButton(onClick = onRename) {
                        Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.action_rename), modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.action_delete), modifier = Modifier.size(20.dp))
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Expressive Adaptive Playlist Hero Banner with Shared-Element 2x2 Collage Morph
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = heroSurfaceColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    with(sharedTransitionScope) {
                        CollectionCoverArt(
                            albumIds = coverIds,
                            size = 176.dp,
                            cornerRadius = 26.dp,
                            fallbackIconRes = R.drawable.ic_playlist,
                            modifier = Modifier
                                .size(176.dp)
                                .sharedElement(
                                    sharedContentState = rememberSharedContentState(key = "playlist_${playlist.id}"),
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    boundsTransform = ArtworkMorphBoundsTransform,
                                    zIndexInOverlay = 1f,
                                ),
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = playlist.name,
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (totalDurationMs > 0L) {
                                stringResource(R.string.collection_duration_summary, tracks.size, formatDuration(totalDurationMs))
                            } else {
                                stringResource(R.string.tracks_count, tracks.size)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Button(
                            onClick = onPlayAll,
                            enabled = tracks.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(painterResource(R.drawable.ic_play), contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_play))
                        }
                        FilledTonalButton(
                            onClick = onShuffle,
                            enabled = tracks.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(painterResource(R.drawable.ic_shuffle), contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_shuffle))
                        }
                        FilledTonalButton(onClick = { showAddTracksSheet = true }) {
                            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.action_add))
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }

        if (tracks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(stringResource(R.string.playlists_detail_empty), style = MaterialTheme.typography.titleMedium)
                        FilledTonalButton(onClick = { showAddTracksSheet = true }) {
                            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.playlists_add_songs))
                        }
                    }
                }
            }
        } else {
            itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
                ExpressiveTrackRow(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    isFavorite = track.id in favoriteIds,
                    onClick = { onPlayTrack(track) },
                    onMoreClick = {},
                    trailingExtra = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (index > 0) onMoveTrack(index, index - 1) },
                                enabled = index > 0,
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(painterResource(R.drawable.ic_arrow_up), contentDescription = stringResource(R.string.action_move_up), modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { if (index < tracks.lastIndex) onMoveTrack(index, index + 1) },
                                enabled = index < tracks.lastIndex,
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(painterResource(R.drawable.ic_keyboard_arrow_down), contentDescription = stringResource(R.string.action_move_down), modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { onRemoveTrack(track.id) },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = stringResource(R.string.action_remove),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                )
            }
        }
    }

    if (showAddTracksSheet) {
        AddSongsToPlaylistSheet(
            playlist = playlist,
            allTracks = allTracks,
            onAddTracks = onAddTracks,
            onDismiss = { showAddTracksSheet = false },
        )
    }
}
