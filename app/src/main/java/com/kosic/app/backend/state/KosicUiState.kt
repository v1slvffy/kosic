package com.kosic.app.backend.state

import com.kosic.app.backend.model.AlbumSummary
import com.kosic.app.backend.model.AppSettings
import com.kosic.app.backend.model.ArtistSummary
import com.kosic.app.backend.model.EqualizerConfig
import com.kosic.app.backend.model.EqualizerPreset
import com.kosic.app.backend.model.FolderSummary
import com.kosic.app.backend.model.LibraryTab
import com.kosic.app.backend.model.LyricsLine
import com.kosic.app.backend.model.RemixProject
import com.kosic.app.backend.model.SortOrder
import com.kosic.app.backend.model.Track
import com.kosic.app.backend.model.UserPlaylist

data class KosicUiState(
    val permissionGranted: Boolean = false,
    val loading: Boolean = false,
    val tracks: List<Track> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val favoriteIds: Set<Long> = emptySet(),
    val recentTrackIds: List<Long> = emptyList(),
    val playCounts: Map<Long, Int> = emptyMap(),
    val recentSearches: List<String> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val equalizer: EqualizerConfig = EqualizerConfig(),
    val customEqPresets: List<EqualizerPreset> = emptyList(),
    val remixProjects: List<RemixProject> = emptyList(),
    val sortOrder: SortOrder = SortOrder.TITLE,
    val libraryTab: LibraryTab = LibraryTab.SONGS,
    val searchQuery: String = "",
    val sleepTimerRemainingMs: Long = 0L,
    val sleepTimerEndOfTrack: Boolean = false,
    val currentLyrics: List<LyricsLine> = emptyList(),
    val currentHiResBadge: String? = null,
    val statusMessage: String? = null,
) {
    val trackMap: Map<Long, Track>
        get() = tracks.associateBy { it.id }

    val sortedTracks: List<Track>
        get() = when (sortOrder) {
            SortOrder.TITLE -> tracks.sortedBy { it.title.lowercase() }
            SortOrder.ARTIST -> tracks.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
            SortOrder.NEWEST -> tracks.sortedByDescending { it.dateAdded }
            SortOrder.DURATION -> tracks.sortedByDescending { it.durationMs }
        }

    val newestTracks: List<Track>
        get() = tracks.sortedByDescending { it.dateAdded }.take(24)

    val recentlyPlayedTracks: List<Track>
        get() {
            val map = trackMap
            return recentTrackIds.mapNotNull { map[it] }
        }

    val favoriteTracks: List<Track>
        get() = tracks.filter { it.id in favoriteIds }

    val mostPlayedTracks: List<Track>
        get() = tracks
            .filter { (playCounts[it.id] ?: 0) > 0 }
            .sortedByDescending { playCounts[it.id] ?: 0 }
            .take(30)

    val albums: List<AlbumSummary>
        get() = tracks
            .groupBy { it.albumId }
            .map { (albumId, group) ->
                val sorted = group.sortedWith(compareBy({ it.trackNumber }, { it.title.lowercase() }))
                val first = sorted.first()
                AlbumSummary(
                    albumId = albumId,
                    name = first.album,
                    artist = first.artist,
                    year = sorted.maxOfOrNull { it.year } ?: 0,
                    newestDateAdded = sorted.maxOfOrNull { it.dateAdded } ?: 0L,
                    tracks = sorted,
                )
            }
            .sortedBy { it.name.lowercase() }

    val featuredAlbums: List<AlbumSummary>
        get() = albums.sortedByDescending { it.newestDateAdded }.take(12)

    val artists: List<ArtistSummary>
        get() = tracks
            .groupBy { it.artist }
            .map { (name, group) ->
                val sorted = group.sortedBy { it.title.lowercase() }
                ArtistSummary(
                    name = name,
                    representativeAlbumId = sorted.firstOrNull { it.albumId > 0L }?.albumId ?: -1L,
                    tracks = sorted,
                )
            }
            .sortedBy { it.name.lowercase() }

    val folders: List<FolderSummary>
        get() = tracks
            .groupBy { it.folderName }
            .map { (name, group) ->
                val sorted = group.sortedBy { it.title.lowercase() }
                FolderSummary(
                    name = name,
                    representativeAlbumId = sorted.firstOrNull { it.albumId > 0L }?.albumId ?: -1L,
                    tracks = sorted,
                )
            }
            .sortedBy { it.name.lowercase() }

    fun tracksForPlaylist(playlist: UserPlaylist): List<Track> {
        val map = trackMap
        return playlist.trackIds.mapNotNull { map[it] }
    }
}
