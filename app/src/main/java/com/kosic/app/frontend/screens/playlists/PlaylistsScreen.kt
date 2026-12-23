package com.kosic.app.frontend.screens.playlists

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import com.kosic.app.backend.model.Track
import com.kosic.app.backend.model.UserPlaylist
import com.kosic.app.backend.state.KosicUiState
import com.kosic.app.frontend.components.ArtworkMorphBoundsTransform
import com.kosic.app.frontend.components.CollectionCoverArt
import com.kosic.app.frontend.components.formatDuration
import com.kosic.app.frontend.screens.library.CollectionDetail
import com.kosic.app.frontend.screens.library.CollectionDetailView
import com.kosic.app.frontend.theme.KosicMotion

@OptIn(
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class,
)
@Composable
fun PlaylistsScreen(
    state: KosicUiState,
    currentTrackId: Long,
    openPlaylistId: String?,
    onOpenPlaylist: (String?) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddTracksToPlaylist: (String, Collection<Long>) -> Unit,
    onRemoveTrackFromPlaylist: (String, Long) -> Unit,
    onMovePlaylistTrack: (String, Int, Int) -> Unit,
    onPlayTrackInContext: (Track, List<Track>) -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onTrackMore: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<UserPlaylist?>(null) }
    var deleteTarget by remember { mutableStateOf<UserPlaylist?>(null) }

    SharedTransitionLayout(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds(),
    ) {
        AnimatedContent(
            targetState = openPlaylistId,
            transitionSpec = { KosicMotion.pageTransition(forward = targetState != null) },
            label = "playlistsSharedMorph",
        ) { targetId ->
            if (targetId != null) {
                when (targetId) {
                    "smart_favorites" -> {
                        val favCovers = remember(state.favoriteTracks) {
                            state.favoriteTracks.map { it.albumId }.filter { it > 0L }.distinct().take(4)
                        }
                        CollectionDetailView(
                            detail = CollectionDetail(
                                title = stringResource(R.string.playlists_favorites),
                                subtitle = stringResource(R.string.playlists_favorites_sub, state.favoriteTracks.size),
                                albumId = state.favoriteTracks.firstOrNull()?.albumId ?: -1L,
                                tracks = state.favoriteTracks,
                                collageAlbumIds = favCovers,
                                fallbackIconRes = R.drawable.ic_favorite,
                            ),
                            currentTrackId = currentTrackId,
                            favoriteIds = state.favoriteIds,
                            onBack = { onOpenPlaylist(null) },
                            onPlayAll = { onPlayTracks(state.favoriteTracks, 0, false) },
                            onShuffle = { onPlayTracks(state.favoriteTracks, 0, true) },
                            onPlayTrack = { onPlayTrackInContext(it, state.favoriteTracks) },
                            onTrackMore = onTrackMore,
                        )
                    }

                    "smart_most_played" -> {
                        val mostCovers = remember(state.mostPlayedTracks) {
                            state.mostPlayedTracks.map { it.albumId }.filter { it > 0L }.distinct().take(4)
                        }
                        CollectionDetailView(
                            detail = CollectionDetail(
                                title = stringResource(R.string.playlists_most_played),
                                subtitle = stringResource(R.string.playlists_most_played_sub, state.mostPlayedTracks.size),
                                albumId = state.mostPlayedTracks.firstOrNull()?.albumId ?: -1L,
                                tracks = state.mostPlayedTracks,
                                collageAlbumIds = mostCovers,
                                fallbackIconRes = R.drawable.ic_most_played,
                            ),
                            currentTrackId = currentTrackId,
                            favoriteIds = state.favoriteIds,
                            onBack = { onOpenPlaylist(null) },
                            onPlayAll = { onPlayTracks(state.mostPlayedTracks, 0, false) },
                            onShuffle = { onPlayTracks(state.mostPlayedTracks, 0, true) },
                            onPlayTrack = { onPlayTrackInContext(it, state.mostPlayedTracks) },
                            onTrackMore = onTrackMore,
                        )
                    }

                    "smart_newest" -> {
                        val newestCovers = remember(state.newestTracks) {
                            state.newestTracks.map { it.albumId }.filter { it > 0L }.distinct().take(4)
                        }
                        CollectionDetailView(
                            detail = CollectionDetail(
                                title = stringResource(R.string.home_newest_music),
                                subtitle = stringResource(R.string.playlists_newest_sub, state.newestTracks.size),
                                albumId = state.newestTracks.firstOrNull()?.albumId ?: -1L,
                                tracks = state.newestTracks,
                                collageAlbumIds = newestCovers,
                                fallbackIconRes = R.drawable.ic_music_note,
                            ),
                            currentTrackId = currentTrackId,
                            favoriteIds = state.favoriteIds,
                            onBack = { onOpenPlaylist(null) },
                            onPlayAll = { onPlayTracks(state.newestTracks, 0, false) },
                            onShuffle = { onPlayTracks(state.newestTracks, 0, true) },
                            onPlayTrack = { onPlayTrackInContext(it, state.newestTracks) },
                            onTrackMore = onTrackMore,
                        )
                    }

                    "smart_recent" -> {
                        val recentCovers = remember(state.recentlyPlayedTracks) {
                            state.recentlyPlayedTracks.map { it.albumId }.filter { it > 0L }.distinct().take(4)
                        }
                        CollectionDetailView(
                            detail = CollectionDetail(
                                title = stringResource(R.string.home_recently_played),
                                subtitle = stringResource(R.string.playlists_recent_sub, state.recentlyPlayedTracks.size),
                                albumId = state.recentlyPlayedTracks.firstOrNull()?.albumId ?: -1L,
                                tracks = state.recentlyPlayedTracks,
                                collageAlbumIds = recentCovers,
                                fallbackIconRes = R.drawable.ic_queue,
                            ),
                            currentTrackId = currentTrackId,
                            favoriteIds = state.favoriteIds,
                            onBack = { onOpenPlaylist(null) },
                            onPlayAll = { onPlayTracks(state.recentlyPlayedTracks, 0, false) },
                            onShuffle = { onPlayTracks(state.recentlyPlayedTracks, 0, true) },
                            onPlayTrack = { onPlayTrackInContext(it, state.recentlyPlayedTracks) },
                            onTrackMore = onTrackMore,
                        )
                    }

                    else -> {
                        val custom = state.playlists.firstOrNull { it.id == targetId }
                        if (custom != null) {
                            val customTracks = remember(custom.trackIds, state.tracks) {
                                state.tracksForPlaylist(custom)
                            }
                            CustomPlaylistDetailView(
                                playlist = custom,
                                tracks = customTracks,
                                allTracks = state.tracks,
                                currentTrackId = currentTrackId,
                                favoriteIds = state.favoriteIds,
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedVisibilityScope = this@AnimatedContent,
                                onBack = { onOpenPlaylist(null) },
                                onPlayAll = { onPlayTracks(customTracks, 0, false) },
                                onShuffle = { onPlayTracks(customTracks, 0, true) },
                                onPlayTrack = { onPlayTrackInContext(it, customTracks) },
                                onAddTracks = { ids -> onAddTracksToPlaylist(custom.id, ids) },
                                onRemoveTrack = { trackId -> onRemoveTrackFromPlaylist(custom.id, trackId) },
                                onMoveTrack = { from, to -> onMovePlaylistTrack(custom.id, from, to) },
                                onRename = { renameTarget = custom },
                                onDelete = { deleteTarget = custom },
                            )
                        } else {
                            onOpenPlaylist(null)
                        }
                    }
                }
            } else {
                val cookie9 = MaterialShapes.Cookie9Sided.toShape()
                val softBurst = MaterialShapes.SoftBurst.toShape()
                val sunny = MaterialShapes.Sunny.toShape()
                val cookie6 = MaterialShapes.Cookie6Sided.toShape()

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(stringResource(R.string.nav_playlists), style = MaterialTheme.typography.displaySmall)
                                Text(
                                    stringResource(R.string.playlists_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(onClick = { showCreateDialog = true }) {
                                Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.playlists_new))
                            }
                        }
                    }

                    item {
                        Text(
                            stringResource(R.string.playlists_smart_header),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SmartPlaylistTile(
                                    title = stringResource(R.string.playlists_favorites),
                                    count = state.favoriteTracks.size,
                                    iconRes = R.drawable.ic_favorite,
                                    shape = cookie9,
                                    container = MaterialTheme.colorScheme.primaryContainer,
                                    content = MaterialTheme.colorScheme.onPrimaryContainer,
                                    onClick = { onOpenPlaylist("smart_favorites") },
                                    modifier = Modifier.weight(1f),
                                )
                                SmartPlaylistTile(
                                    title = stringResource(R.string.playlists_most_played),
                                    count = state.mostPlayedTracks.size,
                                    iconRes = R.drawable.ic_most_played,
                                    shape = softBurst,
                                    container = MaterialTheme.colorScheme.secondaryContainer,
                                    content = MaterialTheme.colorScheme.onSecondaryContainer,
                                    onClick = { onOpenPlaylist("smart_most_played") },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SmartPlaylistTile(
                                    title = stringResource(R.string.home_newest_music),
                                    count = state.newestTracks.size,
                                    iconRes = R.drawable.ic_music_note,
                                    shape = sunny,
                                    container = MaterialTheme.colorScheme.tertiaryContainer,
                                    content = MaterialTheme.colorScheme.onTertiaryContainer,
                                    onClick = { onOpenPlaylist("smart_newest") },
                                    modifier = Modifier.weight(1f),
                                )
                                SmartPlaylistTile(
                                    title = stringResource(R.string.home_recently_played),
                                    count = state.recentlyPlayedTracks.size,
                                    iconRes = R.drawable.ic_queue,
                                    shape = cookie6,
                                    container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    content = MaterialTheme.colorScheme.onSurface,
                                    onClick = { onOpenPlaylist("smart_recent") },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    item {
                        Text(
                            stringResource(R.string.playlists_yours_header),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }

                    if (state.playlists.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(stringResource(R.string.playlists_empty_title), style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        stringResource(R.string.playlists_empty_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Button(onClick = { showCreateDialog = true }) {
                                        Text(stringResource(R.string.playlists_create))
                                    }
                                }
                            }
                        }
                    } else {
                        val rows = state.playlists.chunked(2)
                        items(rows.size, key = { idx -> "pl_row_${rows[idx].first().id}" }) { rowIdx ->
                            val pair = rows[rowIdx]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                pair.forEach { pl ->
                                    val plTracks = remember(pl.trackIds, state.tracks) {
                                        state.tracksForPlaylist(pl)
                                    }
                                    PlaylistGridCard(
                                        playlist = pl,
                                        tracks = plTracks,
                                        sharedTransitionScope = this@SharedTransitionLayout,
                                        animatedVisibilityScope = this@AnimatedContent,
                                        onOpen = { onOpenPlaylist(pl.id) },
                                        onQuickPlay = { if (plTracks.isNotEmpty()) onPlayTracks(plTracks, 0, false) },
                                        onRename = { renameTarget = pl },
                                        onDelete = { deleteTarget = pl },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        PlaylistNameDialog(
            title = stringResource(R.string.playlists_create),
            initialName = "",
            confirmLabel = stringResource(R.string.action_create),
            onDismiss = { showCreateDialog = false },
            onConfirm = {
                onCreatePlaylist(it)
                showCreateDialog = false
            },
        )
    }

    renameTarget?.let { target ->
        PlaylistNameDialog(
            title = stringResource(R.string.playlists_rename),
            initialName = target.name,
            confirmLabel = stringResource(R.string.action_save),
            onDismiss = { renameTarget = null },
            onConfirm = {
                onRenamePlaylist(target.id, it)
                renameTarget = null
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.playlists_delete_title, target.name)) },
            text = { Text(stringResource(R.string.playlists_delete_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlaylist(target.id)
                        if (openPlaylistId == target.id) onOpenPlaylist(null)
                        deleteTarget = null
                    },
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun PlaylistGridCard(
    playlist: UserPlaylist,
    tracks: List<Track>,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onOpen: () -> Unit,
    onQuickPlay: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val coverIds = remember(tracks) {
        tracks.map { it.albumId }.filter { it > 0L }.distinct().take(4)
    }
    val totalMs = remember(tracks) { tracks.sumOf { it.durationMs.coerceAtLeast(0L) } }

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            ) {
                with(sharedTransitionScope) {
                    CollectionCoverArt(
                        albumIds = coverIds,
                        size = 170.dp,
                        cornerRadius = 18.dp,
                        fallbackIconRes = R.drawable.ic_playlist,
                        modifier = Modifier
                            .fillMaxSize()
                            .sharedElement(
                                sharedContentState = rememberSharedContentState(key = "playlist_${playlist.id}"),
                                animatedVisibilityScope = animatedVisibilityScope,
                                boundsTransform = ArtworkMorphBoundsTransform,
                                zIndexInOverlay = 1f,
                            ),
                    )
                }

                if (tracks.isNotEmpty()) {
                    FilledIconButton(
                        onClick = onQuickPlay,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_play),
                            contentDescription = stringResource(R.string.action_play_playlist),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(start = 2.dp)) {
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (totalMs > 0L) {
                            stringResource(R.string.collection_duration_summary, tracks.size, formatDuration(totalMs))
                        } else {
                            stringResource(R.string.tracks_count, tracks.size)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onRename, modifier = Modifier.size(28.dp)) {
                    Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.action_rename), modifier = Modifier.size(15.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.action_delete), modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
private fun SmartPlaylistTile(
    title: String,
    count: Int,
    iconRes: Int,
    shape: Shape,
    container: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = container,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(shape)
                    .background(content.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(R.string.tracks_count, count),
                    style = MaterialTheme.typography.labelSmall,
                    color = content.copy(alpha = 0.78f),
                )
            }
        }
    }
}
