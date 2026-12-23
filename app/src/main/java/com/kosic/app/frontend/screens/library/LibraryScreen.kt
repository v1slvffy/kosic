package com.kosic.app.frontend.screens.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import com.kosic.app.backend.model.LibraryTab
import com.kosic.app.backend.model.SortOrder
import com.kosic.app.backend.model.Track
import com.kosic.app.backend.state.KosicUiState
import com.kosic.app.frontend.components.ExpressiveTrackRow
import com.kosic.app.frontend.components.FluidSegmentedBar
import com.kosic.app.frontend.theme.KosicMotion

@OptIn(
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class,
)
@Composable
fun LibraryScreen(
    state: KosicUiState,
    currentTrackId: Long,
    selectedDetail: CollectionDetail?,
    onSelectDetail: (CollectionDetail?) -> Unit,
    onSelectTab: (LibraryTab) -> Unit,
    onSelectSortOrder: (SortOrder) -> Unit,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onPlayTrackInContext: (Track, List<Track>) -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onTrackMore: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    SharedTransitionLayout(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds(),
    ) {
        AnimatedContent(
            targetState = selectedDetail,
            transitionSpec = { KosicMotion.pageTransition(forward = targetState != null) },
            label = "librarySharedMorph",
        ) { detail ->
            if (detail != null) {
                CollectionDetailView(
                    detail = detail,
                    currentTrackId = currentTrackId,
                    favoriteIds = state.favoriteIds,
                    onBack = { onSelectDetail(null) },
                    onPlayAll = { onPlayTracks(detail.tracks, 0, false) },
                    onShuffle = { onPlayTracks(detail.tracks, 0, true) },
                    onPlayTrack = { track -> onPlayTrackInContext(track, detail.tracks) },
                    onTrackMore = onTrackMore,
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@AnimatedContent,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(horizontal = 18.dp),
                ) {
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.nav_library),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = if (state.tracks.isEmpty()) {
                                    stringResource(R.string.library_no_tracks)
                                } else {
                                    stringResource(R.string.library_counts_summary, state.tracks.size, state.albums.size)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalIconButton(onClick = onRefresh) {
                            Icon(
                                painter = painterResource(R.drawable.ic_refresh),
                                contentDescription = stringResource(R.string.action_rescan_library),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    if (!state.permissionGranted) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(stringResource(R.string.library_permission_title), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    stringResource(R.string.library_permission_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(6.dp))
                                Button(onClick = onRequestPermission) {
                                    Text(stringResource(R.string.action_allow_access))
                                }
                            }
                        }
                        return@Column
                    }

                    val tabs = LibraryTab.entries
                    FluidSegmentedBar(
                        items = tabs,
                        selectedIndex = tabs.indexOf(state.libraryTab),
                        onSelect = { idx -> onSelectTab(tabs[idx]) },
                        height = 46.dp,
                        cornerRadius = 23.dp,
                    ) { tab, _, tint ->
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    if (state.tracks.isNotEmpty() && state.libraryTab == LibraryTab.SONGS) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Box {
                                SplitButtonLayout(
                                    leadingButton = {
                                        SplitButtonDefaults.LeadingButton(
                                            onClick = { onPlayTracks(state.sortedTracks, 0, false) },
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_play),
                                                contentDescription = null,
                                                modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize),
                                            )
                                            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                            Text(stringResource(R.string.action_play_all))
                                        }
                                    },
                                    trailingButton = {
                                        val rotation by animateFloatAsState(
                                            targetValue = if (menuExpanded) 180f else 0f,
                                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                            label = "splitArrowRotation",
                                        )
                                        SplitButtonDefaults.TrailingButton(
                                            checked = menuExpanded,
                                            onCheckedChange = { menuExpanded = it },
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                                                contentDescription = stringResource(R.string.library_sort_options),
                                                modifier = Modifier
                                                    .size(SplitButtonDefaults.TrailingIconSize)
                                                    .graphicsLayer { rotationZ = rotation },
                                            )
                                        }
                                    },
                                )
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_shuffle_all)) },
                                        leadingIcon = {
                                            Icon(painterResource(R.drawable.ic_shuffle), contentDescription = null, modifier = Modifier.size(18.dp))
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onPlayTracks(state.sortedTracks, 0, true)
                                        },
                                    )
                                    SortOrder.entries.forEach { order ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(stringResource(R.string.sort_prefix, stringResource(order.labelRes)))
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    painter = painterResource(
                                                        if (state.sortOrder == order) R.drawable.ic_check else R.drawable.ic_sort
                                                    ),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                onSelectSortOrder(order)
                                            },
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = stringResource(state.sortOrder.labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    when {
                        state.loading && state.tracks.isEmpty() -> Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            LoadingIndicator(modifier = Modifier.size(52.dp))
                        }

                        state.tracks.isEmpty() -> Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(R.string.library_no_music), style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = onRefresh) { Text(stringResource(R.string.action_rescan)) }
                            }
                        }

                        else -> when (state.libraryTab) {
                            LibraryTab.SONGS -> {
                                val tracks = state.sortedTracks
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 20.dp),
                                ) {
                                    items(tracks, key = { it.id }) { track ->
                                        ExpressiveTrackRow(
                                            track = track,
                                            isCurrent = track.id == currentTrackId,
                                            isFavorite = track.id in state.favoriteIds,
                                            onClick = { onPlayTrackInContext(track, tracks) },
                                            onMoreClick = { onTrackMore(track) },
                                        )
                                    }
                                }
                            }

                            LibraryTab.ALBUMS -> {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                    contentPadding = PaddingValues(bottom = 20.dp),
                                ) {
                                    items(state.albums, key = { it.albumId }) { album ->
                                        LibraryAlbumGridItem(
                                            album = album,
                                            sharedTransitionScope = this@SharedTransitionLayout,
                                            animatedVisibilityScope = this@AnimatedContent,
                                            onOpen = {
                                                onSelectDetail(
                                                    CollectionDetail(
                                                        title = album.name,
                                                        subtitle = context.getString(R.string.artist_tracks_subtitle, album.artist, album.tracks.size),
                                                        albumId = album.albumId,
                                                        tracks = album.tracks,
                                                        sharedKey = "album_${album.albumId}",
                                                        collageAlbumIds = listOf(album.albumId),
                                                        fallbackIconRes = R.drawable.ic_album,
                                                    )
                                                )
                                            },
                                            onQuickPlay = { onPlayTracks(album.tracks, 0, false) },
                                        )
                                    }
                                }
                            }

                            LibraryTab.ARTISTS -> {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 20.dp),
                                ) {
                                    items(state.artists, key = { it.name }) { artist ->
                                        val subtitle = stringResource(R.string.tracks_count, artist.tracks.size)
                                        val coverIds = remember(artist.tracks) {
                                            artist.tracks.map { it.albumId }.filter { it > 0L }.distinct().take(4)
                                        }
                                        val key = "artist_${artist.name}"
                                        ArtistRowItem(
                                            title = artist.name,
                                            subtitle = subtitle,
                                            albumIds = coverIds,
                                            sharedKey = key,
                                            sharedTransitionScope = this@SharedTransitionLayout,
                                            animatedVisibilityScope = this@AnimatedContent,
                                            onClick = {
                                                onSelectDetail(
                                                    CollectionDetail(
                                                        title = artist.name,
                                                        subtitle = subtitle,
                                                        albumId = artist.representativeAlbumId,
                                                        tracks = artist.tracks,
                                                        sharedKey = key,
                                                        collageAlbumIds = coverIds,
                                                        fallbackIconRes = R.drawable.ic_person,
                                                    )
                                                )
                                            },
                                        )
                                    }
                                }
                            }

                            LibraryTab.FOLDERS -> {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                    contentPadding = PaddingValues(bottom = 20.dp),
                                ) {
                                    items(state.folders, key = { it.name }) { folder ->
                                        val subtitle = stringResource(R.string.audio_files_count, folder.tracks.size)
                                        val coverIds = remember(folder.tracks) {
                                            folder.tracks.map { it.albumId }.filter { it > 0L }.distinct().take(4)
                                        }
                                        FolderGridCard(
                                            folder = folder,
                                            sharedTransitionScope = this@SharedTransitionLayout,
                                            animatedVisibilityScope = this@AnimatedContent,
                                            onOpen = {
                                                onSelectDetail(
                                                    CollectionDetail(
                                                        title = folder.name,
                                                        subtitle = subtitle,
                                                        albumId = folder.representativeAlbumId,
                                                        tracks = folder.tracks,
                                                        sharedKey = "folder_${folder.name}",
                                                        collageAlbumIds = coverIds,
                                                        fallbackIconRes = R.drawable.ic_folder,
                                                    )
                                                )
                                            },
                                            onQuickPlay = { onPlayTracks(folder.tracks, 0, false) },
                                        )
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
