package com.kosic.app.backend.data

import com.kosic.app.backend.model.AppSettings
import com.kosic.app.backend.model.EqualizerConfig
import com.kosic.app.backend.model.EqualizerPreset
import com.kosic.app.backend.model.LastPlaybackState
import com.kosic.app.backend.model.RemixProject
import com.kosic.app.backend.model.UserPlaylist

/**
 * Complete offline snapshot of user playlists, history, playback session,
 * equalizer settings, and preferences stored in `kosic_user_library.json`.
 */
data class UserLibrarySnapshot(
    val playlists: List<UserPlaylist> = emptyList(),
    val favoriteIds: Set<Long> = emptySet(),
    val recentTrackIds: List<Long> = emptyList(),
    val playCounts: Map<Long, Int> = emptyMap(),
    val recentSearches: List<String> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val lastPlayback: LastPlaybackState? = null,
    val equalizer: EqualizerConfig = EqualizerConfig(),
    val customEqPresets: List<EqualizerPreset> = emptyList(),
    val remixProjects: List<RemixProject> = emptyList(),
)
