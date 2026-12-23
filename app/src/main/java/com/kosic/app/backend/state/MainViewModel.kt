package com.kosic.app.backend.state

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kosic.app.R
import com.kosic.app.backend.data.AudioPermission
import com.kosic.app.backend.data.LocaleManagerHelper
import com.kosic.app.backend.data.LyricsLoader
import com.kosic.app.backend.data.MusicRepository
import com.kosic.app.backend.data.UserLibrarySnapshot
import com.kosic.app.backend.data.UserLibraryStore
import com.kosic.app.backend.model.AppLanguage
import com.kosic.app.backend.model.AppPalette
import com.kosic.app.backend.model.AppSettings
import com.kosic.app.backend.model.EqualizerConfig
import com.kosic.app.backend.model.EqualizerPreset
import com.kosic.app.backend.model.LastPlaybackState
import com.kosic.app.backend.model.LibraryTab
import com.kosic.app.backend.model.RemixClip
import com.kosic.app.backend.model.RemixProject
import com.kosic.app.backend.model.SmoothMixConfig
import com.kosic.app.backend.model.SortOrder
import com.kosic.app.backend.model.ThemeMode
import com.kosic.app.backend.model.Track
import com.kosic.app.backend.model.UserPlaylist
import com.kosic.app.backend.player.PlayerConnection
import com.kosic.app.backend.player.RemixDeckEngine
import com.kosic.app.backend.scanner.RustMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.abs

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = MusicRepository(app)
    private val store = UserLibraryStore(app)
    val player = PlayerConnection(app)
    val remixEngine = RemixDeckEngine(app)

    private val _ui = MutableStateFlow(KosicUiState())
    val ui: StateFlow<KosicUiState> = _ui.asStateFlow()

    private var sleepTimerJob: Job? = null
    private var eqPersistJob: Job? = null
    private var lyricsTrackId: Long = -1L
    private var pendingLastPlayback: LastPlaybackState? = null
    private var lastSavedPlayback: LastPlaybackState? = null
    private var playerReady: Boolean = false
    private var restoredLastSession: Boolean = false
    private var lastPeriodicSaveAtMs: Long = 0L

    private fun str(@StringRes resId: Int, vararg args: Any): String =
        LocaleManagerHelper
            .wrapWithLanguage(getApplication(), _ui.value.settings.language)
            .getString(resId, *args)

    init {
        player.onTrackChanged = { trackId ->
            recordTrackPlayed(trackId)
            loadLyricsForTrackId(trackId)
        }
        player.onPlaybackSnapshotChanged = { pState ->
            capturePlaybackState(pState, forceSave = !pState.isPlaying)
        }
        player.onTrackTransitionedForSleepTimer = {
            if (_ui.value.sleepTimerEndOfTrack) {
                player.pause()
                _ui.value = _ui.value.copy(
                    sleepTimerEndOfTrack = false,
                    sleepTimerRemainingMs = 0L,
                    statusMessage = str(R.string.status_sleep_timer_paused),
                )
            }
        }

        viewModelScope.launch {
            val saved = store.load()
            pendingLastPlayback = saved.lastPlayback
            lastSavedPlayback = saved.lastPlayback
            _ui.value = _ui.value.copy(
                playlists = saved.playlists,
                favoriteIds = saved.favoriteIds,
                recentTrackIds = saved.recentTrackIds,
                playCounts = saved.playCounts,
                recentSearches = saved.recentSearches,
                settings = saved.settings,
                equalizer = saved.equalizer,
                customEqPresets = saved.customEqPresets,
                remixProjects = saved.remixProjects,
            )
            player.connect {
                playerReady = true
                val s = _ui.value.settings
                player.setPlaybackParameters(s.defaultSpeed, s.defaultPitch)
                player.setSkipSilence(s.skipSilence)
                player.setEqualizer(_ui.value.equalizer)
                player.setSmoothMix(s.smoothMix)
                maybeRestoreLastPlayback()
                val currentId = player.state.value.currentTrackId
                if (currentId > 0L) loadLyricsForTrackId(currentId)
            }
        }

        checkPermissionAndLoad()
    }

    fun checkPermissionAndLoad() {
        val granted = AudioPermission.granted(getApplication())
        _ui.value = _ui.value.copy(permissionGranted = granted)
        if (granted) refreshLibrary()
    }

    fun onPermissionResult(granted: Boolean) {
        _ui.value = _ui.value.copy(permissionGranted = granted)
        if (granted) refreshLibrary()
    }

    fun refreshLibrary() {
        if (_ui.value.loading) return
        _ui.value = _ui.value.copy(loading = true)
        viewModelScope.launch {
            val tracks = repository.loadTracks()
            _ui.value = _ui.value.copy(loading = false, tracks = tracks)
            maybeRestoreLastPlayback()
            val currentId = player.state.value.currentTrackId
            if (currentId > 0L) loadLyricsForTrackId(currentId)
        }
    }

    fun savePlaybackProgressIfNeeded(force: Boolean = false) {
        val pState = player.state.value
        if (!pState.hasItem || pState.currentTrackId <= 0L) return
        val now = System.currentTimeMillis()
        if (force || now - lastPeriodicSaveAtMs >= 4_000L) {
            lastPeriodicSaveAtMs = now
            capturePlaybackState(pState, forceSave = true)
        }
    }

    fun clearStatusMessage() {
        _ui.value = _ui.value.copy(statusMessage = null)
    }

    fun setLibraryTab(tab: LibraryTab) {
        _ui.value = _ui.value.copy(libraryTab = tab)
    }

    fun setSortOrder(order: SortOrder) {
        _ui.value = _ui.value.copy(sortOrder = order)
    }

    fun setSearchQuery(query: String) {
        _ui.value = _ui.value.copy(searchQuery = query)
    }

    fun commitSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        val updated = (listOf(trimmed) + _ui.value.recentSearches.filterNot { it.equals(trimmed, ignoreCase = true) })
            .take(10)
        _ui.value = _ui.value.copy(recentSearches = updated)
        persistSnapshot()
    }

    fun removeRecentSearch(term: String) {
        _ui.value = _ui.value.copy(recentSearches = _ui.value.recentSearches.filterNot { it == term })
        persistSnapshot()
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        remixEngine.stop()
        val list = if (shuffle) tracks.shuffled() else tracks
        val index = if (shuffle) 0 else startIndex.coerceIn(0, list.lastIndex)
        player.playQueue(list, index, shuffle = shuffle)
    }

    fun playTrackInContext(track: Track, contextList: List<Track>) {
        remixEngine.stop()
        val list = contextList.ifEmpty { listOf(track) }
        val index = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        player.playQueue(list, index)
    }

    fun playNext(track: Track) {
        player.playNext(track)
        _ui.value = _ui.value.copy(statusMessage = str(R.string.status_play_next, track.title))
    }

    fun addToQueue(track: Track) {
        player.addToQueue(track)
        _ui.value = _ui.value.copy(statusMessage = str(R.string.status_added_to_queue, track.title))
    }

    fun toggleFavorite(trackId: Long) {
        if (trackId <= 0L) return
        val current = _ui.value.favoriteIds
        val updated = if (trackId in current) current - trackId else current + trackId
        _ui.value = _ui.value.copy(favoriteIds = updated)
        persistSnapshot()
    }

    // --- Playlist Operations ---

    fun createPlaylist(name: String, initialTrackIds: List<Long> = emptyList()) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val playlist = UserPlaylist(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            trackIds = initialTrackIds.distinct(),
            createdAt = System.currentTimeMillis(),
        )
        _ui.value = _ui.value.copy(
            playlists = listOf(playlist) + _ui.value.playlists,
            statusMessage = str(R.string.status_playlist_created, trimmed),
        )
        persistSnapshot()
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        _ui.value = _ui.value.copy(
            playlists = _ui.value.playlists.map {
                if (it.id == playlistId) it.copy(name = trimmed) else it
            }
        )
        persistSnapshot()
    }

    fun deletePlaylist(playlistId: String) {
        _ui.value = _ui.value.copy(
            playlists = _ui.value.playlists.filterNot { it.id == playlistId },
            statusMessage = str(R.string.status_playlist_deleted),
        )
        persistSnapshot()
    }

    fun addTrackToPlaylist(playlistId: String, trackId: Long) {
        addTracksToPlaylist(playlistId, listOf(trackId))
    }

    fun addTracksToPlaylist(playlistId: String, trackIds: Collection<Long>) {
        val target = _ui.value.playlists.firstOrNull { it.id == playlistId } ?: return
        val existing = target.trackIds.toSet()
        val toAdd = trackIds.distinct().filterNot { it in existing }
        if (toAdd.isEmpty()) {
            _ui.value = _ui.value.copy(statusMessage = str(R.string.status_already_in_playlist, target.name))
            return
        }
        _ui.value = _ui.value.copy(
            playlists = _ui.value.playlists.map {
                if (it.id == playlistId) it.copy(trackIds = it.trackIds + toAdd) else it
            },
            statusMessage = if (toAdd.size == 1) {
                str(R.string.status_added_to_playlist, target.name)
            } else {
                str(R.string.status_added_multi_to_playlist, toAdd.size, target.name)
            },
        )
        persistSnapshot()
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: Long) {
        _ui.value = _ui.value.copy(
            playlists = _ui.value.playlists.map {
                if (it.id == playlistId) it.copy(trackIds = it.trackIds.filterNot { id -> id == trackId }) else it
            }
        )
        persistSnapshot()
    }

    fun movePlaylistTrack(playlistId: String, fromIndex: Int, toIndex: Int) {
        _ui.value = _ui.value.copy(
            playlists = _ui.value.playlists.map { pl ->
                if (pl.id != playlistId) pl else {
                    if (fromIndex !in pl.trackIds.indices || toIndex !in pl.trackIds.indices) pl
                    else {
                        val mutable = pl.trackIds.toMutableList()
                        val item = mutable.removeAt(fromIndex)
                        mutable.add(toIndex, item)
                        pl.copy(trackIds = mutable)
                    }
                }
            }
        )
        persistSnapshot()
    }

    // --- Playback & Settings Operations ---

    fun setPlaybackSpeed(speed: Float) = player.setPlaybackSpeed(speed.coerceIn(0.5f, 2.0f))
    fun setPlaybackPitch(pitch: Float) = player.setPlaybackPitch(pitch.coerceIn(0.5f, 2.0f))
    fun resetSpeedAndPitch() = player.setPlaybackParameters(1.0f, 1.0f)

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_ui.value.settings)
        _ui.value = _ui.value.copy(settings = updated)
        player.setSkipSilence(updated.skipSilence)
        player.setSmoothMix(updated.smoothMix)
        persistSnapshot()
    }

    fun setDefaultSpeed(speed: Float) {
        val safe = speed.coerceIn(0.5f, 2.0f)
        updateSettings { it.copy(defaultSpeed = safe) }
        player.setPlaybackSpeed(safe)
    }

    fun setLanguage(language: AppLanguage) {
        LocaleManagerHelper.saveTag(getApplication(), language)
        updateSettings { it.copy(language = language) }
    }

    fun setThemeMode(mode: ThemeMode) = updateSettings { it.copy(themeMode = mode) }
    fun setDynamicColor(enabled: Boolean) = updateSettings { it.copy(dynamicColor = enabled) }
    fun setPalette(palette: AppPalette) = updateSettings { it.copy(palette = palette) }
    fun setAdaptivePlayerColors(enabled: Boolean) = updateSettings { it.copy(adaptivePlayerColors = enabled) }
    fun setSkipSilence(enabled: Boolean) = updateSettings { it.copy(skipSilence = enabled) }
    fun updateSmoothMix(transform: (SmoothMixConfig) -> SmoothMixConfig) = updateSettings {
        it.copy(smoothMix = transform(it.smoothMix))
    }

    // --- 10-Band DSP Equalizer Operations ---

    private fun updateEqualizer(immediateSave: Boolean = false, transform: (EqualizerConfig) -> EqualizerConfig) {
        val updated = transform(_ui.value.equalizer)
        _ui.value = _ui.value.copy(equalizer = updated)
        player.setEqualizer(updated)
        eqPersistJob?.cancel()
        if (immediateSave) {
            persistSnapshot()
        } else {
            eqPersistJob = viewModelScope.launch {
                delay(350L)
                persistSnapshot()
            }
        }
    }

    fun setEqEnabled(enabled: Boolean) = updateEqualizer(immediateSave = true) { it.copy(enabled = enabled) }

    fun setEqBand(index: Int, gainDb: Float) {
        if (index !in 0..9) return
        val clamped = gainDb.coerceIn(-15f, 15f)
        updateEqualizer { cfg ->
            val nextBands = cfg.bandGainsDb.toMutableList().apply {
                while (size < 10) add(0f)
                this[index] = clamped
            }
            cfg.copy(enabled = true, bandGainsDb = nextBands, presetName = str(R.string.eq_preset_custom))
        }
    }

    fun setEqPreamp(db: Float) = updateEqualizer {
        it.copy(enabled = true, preampDb = db.coerceIn(-12f, 12f), presetName = str(R.string.eq_preset_custom))
    }

    fun setEqBass(db: Float) = updateEqualizer {
        it.copy(enabled = true, bassDb = db.coerceIn(-12f, 12f), presetName = str(R.string.eq_preset_custom))
    }

    fun setEqTreble(db: Float) = updateEqualizer {
        it.copy(enabled = true, trebleDb = db.coerceIn(-12f, 12f), presetName = str(R.string.eq_preset_custom))
    }

    fun setEqBalance(balance: Float) = updateEqualizer {
        it.copy(enabled = true, balance = balance.coerceIn(-1f, 1f))
    }

    fun setEqLimiter(enabled: Boolean) = updateEqualizer(immediateSave = true) { it.copy(limiterEnabled = enabled) }

    fun applyEqPreset(preset: EqualizerPreset) = updateEqualizer(immediateSave = true) {
        it.copy(
            enabled = true,
            preampDb = preset.preampDb,
            bandGainsDb = preset.bandGainsDb.take(10).let { list ->
                if (list.size == 10) list else List(10) { idx -> list.getOrElse(idx) { 0f } }
            },
            bassDb = preset.bassDb,
            trebleDb = preset.trebleDb,
            presetName = preset.name,
        )
    }

    fun resetEqFlat() = updateEqualizer(immediateSave = true) {
        it.copy(
            preampDb = 0f,
            bandGainsDb = List(10) { 0f },
            bassDb = 0f,
            trebleDb = 0f,
            balance = 0f,
            presetName = "Flat",
        )
    }

    fun saveCustomEqPreset(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val eq = _ui.value.equalizer
        val preset = EqualizerPreset(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            preampDb = eq.preampDb,
            bandGainsDb = eq.bandGainsDb,
            bassDb = eq.bassDb,
            trebleDb = eq.trebleDb,
            isBuiltIn = false,
        )
        _ui.value = _ui.value.copy(
            customEqPresets = listOf(preset) + _ui.value.customEqPresets,
            equalizer = eq.copy(presetName = trimmed),
            statusMessage = str(R.string.status_eq_preset_saved, trimmed),
        )
        persistSnapshot()
    }

    fun deleteCustomEqPreset(presetId: String) {
        _ui.value = _ui.value.copy(
            customEqPresets = _ui.value.customEqPresets.filterNot { it.id == presetId },
            statusMessage = str(R.string.status_eq_preset_deleted),
        )
        persistSnapshot()
    }

    // --- Sleep Timer Operations ---

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            cancelSleepTimer()
            return
        }
        val totalMs = minutes * 60_000L
        _ui.value = _ui.value.copy(
            sleepTimerRemainingMs = totalMs,
            sleepTimerEndOfTrack = false,
            statusMessage = str(R.string.status_sleep_timer_set, minutes),
        )
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalMs
            while (isActive && remaining > 0L) {
                delay(1_000L)
                remaining = (remaining - 1_000L).coerceAtLeast(0L)
                _ui.value = _ui.value.copy(sleepTimerRemainingMs = remaining)
            }
            if (isActive) {
                player.pause()
                _ui.value = _ui.value.copy(
                    sleepTimerRemainingMs = 0L,
                    sleepTimerEndOfTrack = false,
                    statusMessage = str(R.string.status_sleep_timer_paused),
                )
            }
        }
    }

    fun startSleepTimerEndOfTrack() {
        sleepTimerJob?.cancel()
        _ui.value = _ui.value.copy(
            sleepTimerRemainingMs = 0L,
            sleepTimerEndOfTrack = true,
            statusMessage = str(R.string.status_sleep_timer_eot),
        )
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        _ui.value = _ui.value.copy(
            sleepTimerRemainingMs = 0L,
            sleepTimerEndOfTrack = false,
        )
    }

    // --- Dormant Remix Studio Operations (preserved intact) ---

    fun createRemixProject(name: String, initialTracks: List<Track> = emptyList()): String {
        val trimmed = name.trim().ifBlank { "Untitled Mix" }
        val id = UUID.randomUUID().toString()
        val clips = initialTracks.map { t ->
            RemixClip(id = UUID.randomUUID().toString(), trackId = t.id, startMs = 0L, endMs = t.durationMs)
        }
        val project = RemixProject(id = id, name = trimmed, clips = clips)
        _ui.value = _ui.value.copy(remixProjects = listOf(project) + _ui.value.remixProjects)
        persistSnapshot()
        return id
    }

    fun renameRemixProject(projectId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        updateRemixProject(projectId) { it.copy(name = trimmed) }
    }

    fun deleteRemixProject(projectId: String) {
        if (remixEngine.state.value.projectId == projectId) remixEngine.stop()
        _ui.value = _ui.value.copy(remixProjects = _ui.value.remixProjects.filterNot { it.id == projectId })
        persistSnapshot()
    }

    fun addClipToRemix(projectId: String, track: Track) {
        val clip = RemixClip(id = UUID.randomUUID().toString(), trackId = track.id, startMs = 0L, endMs = track.durationMs)
        updateRemixProject(projectId) { it.copy(clips = it.clips + clip) }
    }

    fun updateRemixClip(projectId: String, clipId: String, transform: (RemixClip) -> RemixClip) {
        updateRemixProject(projectId) { proj ->
            proj.copy(clips = proj.clips.map { if (it.id == clipId) transform(it) else it })
        }
    }

    fun splitRemixClip(projectId: String, clipId: String) {
        val trackMap = _ui.value.trackMap
        updateRemixProject(projectId) { proj ->
            val idx = proj.clips.indexOfFirst { it.id == clipId }
            if (idx < 0) return@updateRemixProject proj
            val target = proj.clips[idx]
            val track = trackMap[target.trackId] ?: return@updateRemixProject proj
            val start = target.startMs.coerceIn(0L, (track.durationMs - 2_000L).coerceAtLeast(0L))
            val end = target.resolvedEndMs(track.durationMs)
            if (end - start < 4_000L) return@updateRemixProject proj
            val mid = start + (end - start) / 2L
            val firstHalf = target.copy(endMs = mid, crossfadeNextMs = 2_000L)
            val secondHalf = target.copy(id = UUID.randomUUID().toString(), startMs = mid, endMs = end)
            val updated = proj.clips.toMutableList().apply {
                this[idx] = firstHalf
                add(idx + 1, secondHalf)
            }
            proj.copy(clips = updated)
        }
    }

    fun duplicateRemixClip(projectId: String, clipId: String) {
        updateRemixProject(projectId) { proj ->
            val idx = proj.clips.indexOfFirst { it.id == clipId }
            if (idx < 0) return@updateRemixProject proj
            val copy = proj.clips[idx].copy(id = UUID.randomUUID().toString())
            proj.copy(clips = proj.clips.toMutableList().apply { add(idx + 1, copy) })
        }
    }

    fun moveRemixClip(projectId: String, fromIndex: Int, toIndex: Int) {
        updateRemixProject(projectId) { proj ->
            if (fromIndex !in proj.clips.indices || toIndex !in proj.clips.indices) return@updateRemixProject proj
            val mutable = proj.clips.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            proj.copy(clips = mutable)
        }
    }

    fun removeRemixClip(projectId: String, clipId: String) {
        updateRemixProject(projectId) { proj ->
            proj.copy(clips = proj.clips.filterNot { it.id == clipId })
        }
    }

    fun playRemix(projectId: String, startTimelineMs: Long = 0L) {
        val proj = _ui.value.remixProjects.firstOrNull { it.id == projectId } ?: return
        player.pause()
        remixEngine.playProject(proj, _ui.value.trackMap, startTimelineMs)
    }

    fun toggleRemixPlayPause(projectId: String) {
        val proj = _ui.value.remixProjects.firstOrNull { it.id == projectId } ?: return
        if (!remixEngine.state.value.isPlaying) player.pause()
        remixEngine.togglePlayPause(proj, _ui.value.trackMap)
    }

    fun seekRemix(projectId: String, timelineMs: Long) {
        val proj = _ui.value.remixProjects.firstOrNull { it.id == projectId } ?: return
        remixEngine.seekTimeline(proj, _ui.value.trackMap, timelineMs)
    }

    fun previewRemixTransition(projectId: String, clipIndex: Int) {
        val proj = _ui.value.remixProjects.firstOrNull { it.id == projectId } ?: return
        player.pause()
        remixEngine.previewTransition(proj, _ui.value.trackMap, clipIndex)
    }

    fun stopRemix() = remixEngine.stop()

    // --- Internal Helpers ---

    private fun updateRemixProject(projectId: String, transform: (RemixProject) -> RemixProject) {
        var updatedProj: RemixProject? = null
        _ui.value = _ui.value.copy(
            remixProjects = _ui.value.remixProjects.map { proj ->
                if (proj.id == projectId) {
                    transform(proj).copy(updatedAt = System.currentTimeMillis()).also { updatedProj = it }
                } else {
                    proj
                }
            }
        )
        updatedProj?.let { remixEngine.updateLiveProject(it, _ui.value.trackMap) }
        persistSnapshot()
    }

    private fun maybeRestoreLastPlayback() {
        if (restoredLastSession || !playerReady) return
        if (player.state.value.hasItem) {
            restoredLastSession = true
            return
        }
        val tracks = _ui.value.tracks
        if (tracks.isEmpty()) return

        val saved = pendingLastPlayback
        val map = tracks.associateBy { it.id }

        if (saved != null && map.containsKey(saved.trackId)) {
            val restoredQueue = saved.queueTrackIds.mapNotNull { map[it] }.ifEmpty {
                listOfNotNull(map[saved.trackId])
            }
            val startIndex = restoredQueue.indexOfFirst { it.id == saved.trackId }.coerceAtLeast(0)
            player.restoreQueue(restoredQueue, startIndex, saved.positionMs, saved.shuffle, saved.repeatMode)
            loadLyricsForTrackId(saved.trackId)
            restoredLastSession = true
        } else if (saved == null && _ui.value.recentTrackIds.isNotEmpty()) {
            val lastTrack = _ui.value.recentTrackIds.firstNotNullOfOrNull { map[it] }
            if (lastTrack != null) {
                val idx = tracks.indexOfFirst { it.id == lastTrack.id }.coerceAtLeast(0)
                player.restoreQueue(tracks, idx, 0L, shuffle = false, repeatMode = 0)
                loadLyricsForTrackId(lastTrack.id)
                restoredLastSession = true
            }
        }
    }

    private fun capturePlaybackState(pState: PlayerConnection.State, forceSave: Boolean) {
        if (!pState.hasItem || pState.currentTrackId <= 0L) return
        val queueIds = pState.queue.mapNotNull { entry -> entry.trackId.takeIf { it > 0L } }
        val next = LastPlaybackState(
            trackId = pState.currentTrackId,
            queueTrackIds = queueIds.ifEmpty { listOf(pState.currentTrackId) },
            positionMs = pState.positionMs.coerceAtLeast(0L),
            shuffle = pState.shuffle,
            repeatMode = pState.repeatMode,
        )
        val prev = lastSavedPlayback
        val materiallyChanged = prev == null ||
            prev.trackId != next.trackId ||
            prev.shuffle != next.shuffle ||
            prev.repeatMode != next.repeatMode ||
            prev.queueTrackIds.size != next.queueTrackIds.size ||
            abs(prev.positionMs - next.positionMs) >= 3_000L

        lastSavedPlayback = next
        if (forceSave || materiallyChanged) persistSnapshot()
    }

    private fun recordTrackPlayed(trackId: Long) {
        if (trackId <= 0L) return
        val updatedRecents = (listOf(trackId) + _ui.value.recentTrackIds.filterNot { it == trackId }).take(40)
        val updatedCounts = _ui.value.playCounts.toMutableMap().apply {
            this[trackId] = (this[trackId] ?: 0) + 1
        }
        _ui.value = _ui.value.copy(recentTrackIds = updatedRecents, playCounts = updatedCounts)
        persistSnapshot()
    }

    private fun loadLyricsForTrackId(trackId: Long) {
        if (trackId <= 0L) {
            _ui.value = _ui.value.copy(currentLyrics = emptyList(), currentHiResBadge = null)
            return
        }
        val track = _ui.value.tracks.firstOrNull { it.id == trackId } ?: return
        if (lyricsTrackId == trackId && _ui.value.currentLyrics.isNotEmpty()) return
        lyricsTrackId = trackId
        viewModelScope.launch {
            val parsed = LyricsLoader.loadForTrack(track)
            val hiRes = withContext(Dispatchers.IO) { RustMetadata.parse(track.filePath)?.hiResBadge }
            if (player.state.value.currentTrackId == trackId) {
                _ui.value = _ui.value.copy(currentLyrics = parsed, currentHiResBadge = hiRes)
            }
        }
    }

    private fun persistSnapshot() {
        val current = _ui.value
        val snapshot = UserLibrarySnapshot(
            playlists = current.playlists,
            favoriteIds = current.favoriteIds,
            recentTrackIds = current.recentTrackIds,
            playCounts = current.playCounts,
            recentSearches = current.recentSearches,
            settings = current.settings,
            lastPlayback = lastSavedPlayback,
            equalizer = current.equalizer,
            customEqPresets = current.customEqPresets,
            remixProjects = current.remixProjects,
        )
        viewModelScope.launch { store.save(snapshot) }
    }

    override fun onCleared() {
        savePlaybackProgressIfNeeded(force = true)
        sleepTimerJob?.cancel()
        remixEngine.release()
        player.release()
        super.onCleared()
    }
}
