package com.kosic.app.frontend.screens.search

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import com.kosic.app.backend.model.AlbumSummary
import com.kosic.app.backend.model.ArtistSummary
import com.kosic.app.backend.model.Track
import com.kosic.app.backend.state.KosicUiState
import com.kosic.app.frontend.components.AlbumArt
import com.kosic.app.frontend.components.ExpressiveTrackRow
import com.kosic.app.frontend.components.FluidSegmentedBar

private enum class SearchScope(@StringRes val labelRes: Int) {
    ALL(R.string.tab_all),
    SONGS(R.string.tab_songs),
    ALBUMS(R.string.tab_albums),
    ARTISTS(R.string.tab_artists),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    state: KosicUiState,
    currentTrackId: Long,
    onQueryChange: (String) -> Unit,
    onCommitQuery: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onPlayTrackInContext: (Track, List<Track>) -> Unit,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onOpenArtist: (ArtistSummary) -> Unit,
    onTrackMore: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    var scope by remember { mutableStateOf(SearchScope.ALL) }
    val q = state.searchQuery.trim()

    val matchingTracks = remember(q, state.tracks) {
        if (q.isBlank()) emptyList()
        else state.tracks.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true)
        }
    }
    val matchingAlbums = remember(q, state.albums) {
        if (q.isBlank()) emptyList()
        else state.albums.filter {
            it.name.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
        }
    }
    val matchingArtists = remember(q, state.artists) {
        if (q.isBlank()) emptyList()
        else state.artists.filter { it.name.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.nav_search),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onQueryChange,
            placeholder = { Text(stringResource(R.string.search_placeholder)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_clear))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(22.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onCommitQuery(state.searchQuery) }),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(12.dp))

        if (q.isBlank()) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                if (state.recentSearches.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.search_recent), style = MaterialTheme.typography.titleMedium)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                state.recentSearches.forEach { term ->
                                    InputChip(
                                        selected = false,
                                        onClick = { onQueryChange(term) },
                                        label = { Text(term) },
                                        trailingIcon = {
                                            IconButton(
                                                onClick = { onRemoveRecent(term) },
                                                modifier = Modifier.size(18.dp),
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_close),
                                                    contentDescription = stringResource(R.string.action_remove),
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.newestTracks.isNotEmpty()) {
                    item {
                        Text(stringResource(R.string.search_newest_on_device), style = MaterialTheme.typography.titleLarge)
                    }
                    items(state.newestTracks.take(8), key = { "s_new_${it.id}" }) { track ->
                        ExpressiveTrackRow(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            isFavorite = track.id in state.favoriteIds,
                            onClick = { onPlayTrackInContext(track, state.newestTracks) },
                            onMoreClick = { onTrackMore(track) },
                        )
                    }
                }
            }
        } else {
            val scopes = SearchScope.entries
            FluidSegmentedBar(
                items = scopes,
                selectedIndex = scopes.indexOf(scope),
                onSelect = { idx -> scope = scopes[idx] },
                height = 44.dp,
                cornerRadius = 22.dp,
            ) { s, _, tint ->
                Text(
                    text = stringResource(s.labelRes),
                    style = MaterialTheme.typography.labelLarge,
                    color = tint,
                    maxLines = 1,
                )
            }

            Spacer(Modifier.height(12.dp))

            val showSongs = (scope == SearchScope.ALL || scope == SearchScope.SONGS) && matchingTracks.isNotEmpty()
            val showAlbums = (scope == SearchScope.ALL || scope == SearchScope.ALBUMS) && matchingAlbums.isNotEmpty()
            val showArtists = (scope == SearchScope.ALL || scope == SearchScope.ARTISTS) && matchingArtists.isNotEmpty()

            if (!showSongs && !showAlbums && !showArtists) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.search_no_results, q),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    if (showAlbums) {
                        item {
                            Text(
                                stringResource(R.string.tab_albums),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        items(matchingAlbums.take(6), key = { "sa_${it.albumId}" }) { album ->
                            Surface(
                                onClick = {
                                    onCommitQuery(q)
                                    onOpenAlbum(album)
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    AlbumArt(
                                        albumId = album.albumId,
                                        size = 44.dp,
                                        iconSize = 20.dp,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(album.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            stringResource(R.string.artist_tracks_subtitle, album.artist, album.tracks.size),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (showArtists) {
                        item {
                            Text(
                                stringResource(R.string.tab_artists),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        items(matchingArtists.take(6), key = { "sar_${it.name}" }) { artist ->
                            Surface(
                                onClick = {
                                    onCommitQuery(q)
                                    onOpenArtist(artist)
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_person),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(artist.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            stringResource(R.string.tracks_count, artist.tracks.size),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (showSongs) {
                        item {
                            Text(
                                stringResource(R.string.tab_songs),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        items(matchingTracks, key = { "st_${it.id}" }) { track ->
                            ExpressiveTrackRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isFavorite = track.id in state.favoriteIds,
                                onClick = {
                                    onCommitQuery(q)
                                    onPlayTrackInContext(track, matchingTracks)
                                },
                                onMoreClick = { onTrackMore(track) },
                            )
                        }
                    }
                }
            }
        }
    }
}
