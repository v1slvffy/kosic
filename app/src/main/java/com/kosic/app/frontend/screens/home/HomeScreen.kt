package com.kosic.app.frontend.screens.home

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import com.kosic.app.backend.model.AlbumSummary
import com.kosic.app.backend.model.ArtistSummary
import com.kosic.app.backend.model.Track
import com.kosic.app.backend.state.KosicUiState
import java.util.Calendar

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    state: KosicUiState,
    currentTrackId: Long,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlayTrackInContext: (Track, List<Track>) -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onOpenArtist: (ArtistSummary) -> Unit,
    onOpenSmartPlaylist: (String) -> Unit,
    onOpenNewestAll: () -> Unit,
    onTrackMore: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val greetingRes = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> R.string.greeting_morning
            in 12..17 -> R.string.greeting_afternoon
            else -> R.string.greeting_evening
        }
    }

    if (!state.permissionGranted) {
        HomePermissionState(
            onRequestPermission = onRequestPermission,
            onOpenSettings = onOpenSettings,
            modifier = modifier,
        )
        return
    }

    if (state.loading && state.tracks.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LoadingIndicator(modifier = Modifier.size(56.dp))
                Text(
                    text = stringResource(R.string.home_scanning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    if (state.tracks.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(24.dp),
            ) {
                Text(stringResource(R.string.home_empty_title), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.home_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Button(onClick = onRefresh) {
                    Icon(painterResource(R.drawable.ic_refresh), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_rescan_device))
                }
            }
        }
        return
    }

    val newest = state.newestTracks
    val recent = state.recentlyPlayedTracks
    val featuredAlbums = state.featuredAlbums
    val artists = state.artists.take(12)

    val cookie9Shape = MaterialShapes.Cookie9Sided.toShape()
    val softBurstShape = MaterialShapes.SoftBurst.toShape()
    val sunnyShape = MaterialShapes.Sunny.toShape()
    val cookie6Shape = MaterialShapes.Cookie6Sided.toShape()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 14.dp, top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(greetingRes),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.home_listen_now),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilledTonalIconButton(onClick = { onPlayTracks(state.tracks, 0, true) }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_shuffle),
                            contentDescription = stringResource(R.string.action_shuffle_all),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    FilledTonalIconButton(onClick = onOpenSettings) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.action_settings),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        if (featuredAlbums.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.home_top_picks),
                        subtitle = stringResource(R.string.home_top_picks_sub),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(featuredAlbums.take(8), key = { "hero_${it.albumId}" }) { album ->
                            TopPickHeroCard(
                                album = album,
                                onOpen = { onOpenAlbum(album) },
                                onPlay = { onPlayTracks(album.tracks, 0, false) },
                            )
                        }
                    }
                }
            }
        }

        if (recent.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.home_recently_played),
                        actionLabel = if (recent.size > 6) stringResource(R.string.action_see_all) else null,
                        onAction = { onOpenSmartPlaylist("smart_recent") },
                    )
                    val gridItems = recent.take(6)
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        gridItems.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { track ->
                                    RecentCompactCard(
                                        track = track,
                                        isCurrent = track.id == currentTrackId,
                                        onClick = { onPlayTrackInContext(track, recent) },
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

        if (newest.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.home_newest_music),
                        subtitle = stringResource(R.string.home_newest_music_sub),
                        actionLabel = stringResource(R.string.action_see_all),
                        onAction = onOpenNewestAll,
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(newest.take(12), key = { "new_${it.id}" }) { track ->
                            NewestMusicCard(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                onPlay = { onPlayTrackInContext(track, newest) },
                                onMore = { onTrackMore(track) },
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = stringResource(R.string.home_made_for_you),
                    subtitle = stringResource(R.string.home_made_for_you_sub),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        ExpressiveMixCard(
                            title = stringResource(R.string.playlists_favorites),
                            subtitle = stringResource(R.string.tracks_count, state.favoriteTracks.size),
                            iconRes = R.drawable.ic_favorite,
                            badgeShape = cookie9Shape,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = { onOpenSmartPlaylist("smart_favorites") },
                        )
                    }
                    item {
                        ExpressiveMixCard(
                            title = stringResource(R.string.playlists_most_played),
                            subtitle = stringResource(R.string.tracks_count, state.mostPlayedTracks.size),
                            iconRes = R.drawable.ic_most_played,
                            badgeShape = softBurstShape,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = { onOpenSmartPlaylist("smart_most_played") },
                        )
                    }
                    item {
                        ExpressiveMixCard(
                            title = stringResource(R.string.home_newest_mix),
                            subtitle = stringResource(R.string.tracks_count, newest.size),
                            iconRes = R.drawable.ic_music_note,
                            badgeShape = sunnyShape,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            onClick = { onOpenSmartPlaylist("smart_newest") },
                        )
                    }
                    item {
                        ExpressiveMixCard(
                            title = stringResource(R.string.home_quick_shuffle),
                            subtitle = stringResource(R.string.tracks_count, state.tracks.size),
                            iconRes = R.drawable.ic_shuffle,
                            badgeShape = cookie6Shape,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            onClick = { onPlayTracks(state.tracks, 0, true) },
                        )
                    }
                }
            }
        }

        if (state.albums.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.tab_albums),
                        subtitle = stringResource(R.string.albums_on_device, state.albums.size),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.albums.take(12), key = { "alb_${it.albumId}" }) { album ->
                            AlbumCard(album = album, onClick = { onOpenAlbum(album) })
                        }
                    }
                }
            }
        }

        if (artists.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.tab_artists),
                        subtitle = stringResource(R.string.artists_count, state.artists.size),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(artists, key = { "art_${it.name}" }) { artist ->
                            ArtistSpotlightItem(
                                artist = artist,
                                shape = cookie9Shape,
                                onClick = { onOpenArtist(artist) },
                            )
                        }
                    }
                }
            }
        }
    }
}
