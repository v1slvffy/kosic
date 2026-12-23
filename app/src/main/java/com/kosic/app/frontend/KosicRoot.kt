package com.kosic.app.frontend

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kosic.app.R
import com.kosic.app.backend.data.AlbumArtLoader
import com.kosic.app.backend.data.AudioPermission
import com.kosic.app.backend.data.LocaleManagerHelper
import com.kosic.app.backend.model.PlaybackSpeedPresets
import com.kosic.app.backend.model.ThemeMode
import com.kosic.app.backend.model.Track
import com.kosic.app.backend.state.MainViewModel
import com.kosic.app.frontend.components.AddToPlaylistDialog
import com.kosic.app.frontend.components.DockNavItem
import com.kosic.app.frontend.components.DockPlayerItem
import com.kosic.app.frontend.components.MiniPlayer
import com.kosic.app.frontend.components.TrackOptionsSheet
import com.kosic.app.frontend.components.UnifiedFloatingDock
import com.kosic.app.frontend.screens.equalizer.EqualizerScreen
import com.kosic.app.frontend.screens.home.HomeScreen
import com.kosic.app.frontend.screens.library.CollectionDetail
import com.kosic.app.frontend.screens.library.LibraryScreen
import com.kosic.app.frontend.screens.player.NowPlayingScreen
import com.kosic.app.frontend.screens.playlists.PlaylistsScreen
import com.kosic.app.frontend.screens.search.SearchScreen
import com.kosic.app.frontend.screens.settings.SettingsScreen
import com.kosic.app.frontend.theme.KosicMotion
import com.kosic.app.frontend.theme.adaptivePlayerColorScheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private enum class KosicDestination(@StringRes val labelRes: Int, val iconRes: Int) {
    HOME(R.string.nav_home, R.drawable.ic_home),
    LIBRARY(R.string.nav_library, R.drawable.ic_library),
    PLAYLISTS(R.string.nav_playlists, R.drawable.ic_playlist),
    SEARCH(R.string.nav_search, R.drawable.ic_search),
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KosicRoot(
    viewModel: MainViewModel = viewModel(),
) {
    val uiState by viewModel.ui.collectAsState()
    val playerState by viewModel.player.state.collectAsState()

    var destination by remember { mutableStateOf(KosicDestination.HOME) }
    var showSettings by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var libraryDetail by remember { mutableStateOf<CollectionDetail?>(null) }
    var openPlaylistId by remember { mutableStateOf<String?>(null) }
    var optionsTrack by remember { mutableStateOf<Track?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<Track?>(null) }

    var showSpeedSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showTimerSheet by remember { mutableStateOf(false) }
    var showLyricsStage by remember { mutableStateOf(false) }

    val playerExpand = remember { Animatable(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(1f) }
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val expandSpring = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        )
    }
    val sheetShape = remember { RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.player.refreshPosition()
                viewModel.savePlaybackProgressIfNeeded(force = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val systemDark = isSystemInDarkTheme()
    val isDark = when (uiState.settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    var seedColor by remember(playerState.albumId) {
        mutableStateOf(AlbumArtLoader.peekSeedColorArgb(playerState.albumId)?.let { Color(it) })
    }
    LaunchedEffect(playerState.albumId) {
        if (seedColor == null && playerState.albumId > 0L) {
            seedColor = AlbumArtLoader.loadSeedColorArgb(context, playerState.albumId)?.let { Color(it) }
        }
    }
    val baseScheme = MaterialTheme.colorScheme
    val playerColorScheme = remember(baseScheme, seedColor, isDark, uiState.settings.adaptivePlayerColors) {
        if (uiState.settings.adaptivePlayerColors) {
            adaptivePlayerColorScheme(baseScheme, seedColor, isDark)
        } else {
            baseScheme
        }
    }

    fun openNowPlaying() {
        if (!playerState.hasItem) return
        coroutineScope.launch {
            if (playerExpand.value <= 0.001f) playerExpand.snapTo(0.01f)
            playerExpand.animateTo(1f, animationSpec = expandSpring)
        }
    }

    fun closeNowPlaying() {
        coroutineScope.launch {
            playerExpand.animateTo(0f, animationSpec = expandSpring)
        }
    }

    fun onPlayerDragDelta(deltaPx: Float) {
        if (!playerState.hasItem) return
        val next = (playerExpand.value - (deltaPx / containerHeightPx)).coerceIn(0f, 1f)
        coroutineScope.launch { playerExpand.snapTo(next) }
    }

    fun onPlayerDragEnd(velocityY: Float, startedExpanded: Boolean) {
        val safeVelocity = if (velocityY.isFinite()) velocityY else 0f
        val shouldExpand = when {
            safeVelocity < -700f -> true
            safeVelocity > 700f -> false
            !startedExpanded -> playerExpand.value > 0.14f
            else -> playerExpand.value > 0.82f
        }
        if (shouldExpand) openNowPlaying() else closeNowPlaying()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onPermissionResult(granted)
    }

    LaunchedEffect(playerState.isPlaying) {
        while (isActive && playerState.isPlaying) {
            viewModel.player.refreshPosition()
            viewModel.savePlaybackProgressIfNeeded()
            delay(350L)
        }
    }

    LaunchedEffect(playerState.hasItem) {
        if (!playerState.hasItem && playerExpand.value > 0f) {
            playerExpand.snapTo(0f)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val isPlayerExpanded by remember {
        derivedStateOf { playerExpand.value > 0.5f || playerExpand.targetValue > 0.5f }
    }
    val showNowPlayingSheet by remember {
        derivedStateOf { playerExpand.value > 0.001f }
    }

    BackHandler(
        enabled = showEqualizer || isPlayerExpanded || showSettings || libraryDetail != null || openPlaylistId != null || destination != KosicDestination.HOME,
    ) {
        when {
            showEqualizer -> showEqualizer = false
            showSettings -> showSettings = false
            isPlayerExpanded -> closeNowPlaying()
            destination == KosicDestination.LIBRARY && libraryDetail != null -> libraryDetail = null
            destination == KosicDestination.PLAYLISTS && openPlaylistId != null -> openPlaylistId = null
            destination != KosicDestination.HOME -> destination = KosicDestination.HOME
        }
    }

    val currentTrack = remember(uiState.tracks, playerState.currentTrackId) {
        uiState.tracks.firstOrNull { it.id == playerState.currentTrackId }
    }

    val navItems = KosicDestination.entries.map {
        DockNavItem(label = stringResource(it.labelRes), iconRes = it.iconRes)
    }
    val hasSleepTimer = uiState.sleepTimerRemainingMs > 0L || uiState.sleepTimerEndOfTrack
    val speedModified = playerState.playbackSpeed != 1.0f || playerState.playbackPitch != 1.0f
    val playerDockItems = listOf(
        DockPlayerItem(
            label = PlaybackSpeedPresets.format(playerState.playbackSpeed),
            iconRes = R.drawable.ic_speed,
            active = speedModified,
        ),
        DockPlayerItem(
            label = stringResource(R.string.player_dock_queue, playerState.queue.size),
            iconRes = R.drawable.ic_queue,
            active = showQueueSheet,
        ),
        DockPlayerItem(
            label = stringResource(if (hasSleepTimer) R.string.player_dock_timer_on else R.string.player_dock_timer),
            iconRes = R.drawable.ic_timer,
            active = hasSleepTimer,
        ),
        DockPlayerItem(
            label = stringResource(R.string.player_dock_lyrics),
            iconRes = R.drawable.ic_lyrics,
            active = showLyricsStage,
        ),
    )

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .onSizeChanged { containerHeightPx = it.height.toFloat().coerceAtLeast(1f) },
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f)) {
                    when (destination) {
                        KosicDestination.HOME -> HomeScreen(
                            state = uiState,
                            currentTrackId = playerState.currentTrackId,
                            onRequestPermission = { permissionLauncher.launch(AudioPermission.required()) },
                            onRefresh = viewModel::refreshLibrary,
                            onOpenSettings = { showSettings = true },
                            onPlayTrackInContext = viewModel::playTrackInContext,
                            onPlayTracks = viewModel::playTracks,
                            onOpenAlbum = { album ->
                                libraryDetail = CollectionDetail(
                                    title = album.name,
                                    subtitle = context.getString(R.string.artist_tracks_subtitle, album.artist, album.tracks.size),
                                    albumId = album.albumId,
                                    tracks = album.tracks,
                                    collageAlbumIds = listOf(album.albumId),
                                    fallbackIconRes = R.drawable.ic_album,
                                )
                                destination = KosicDestination.LIBRARY
                            },
                            onOpenArtist = { artist ->
                                libraryDetail = CollectionDetail(
                                    title = artist.name,
                                    subtitle = context.getString(R.string.tracks_count, artist.tracks.size),
                                    albumId = artist.representativeAlbumId,
                                    tracks = artist.tracks,
                                    collageAlbumIds = artist.tracks.map { it.albumId }.filter { it > 0L }.distinct().take(4),
                                    fallbackIconRes = R.drawable.ic_person,
                                )
                                destination = KosicDestination.LIBRARY
                            },
                            onOpenSmartPlaylist = { smartId ->
                                openPlaylistId = smartId
                                destination = KosicDestination.PLAYLISTS
                            },
                            onOpenNewestAll = {
                                openPlaylistId = "smart_newest"
                                destination = KosicDestination.PLAYLISTS
                            },
                            onTrackMore = { optionsTrack = it },
                        )

                        KosicDestination.LIBRARY -> LibraryScreen(
                            state = uiState,
                            currentTrackId = playerState.currentTrackId,
                            selectedDetail = libraryDetail,
                            onSelectDetail = { libraryDetail = it },
                            onSelectTab = viewModel::setLibraryTab,
                            onSelectSortOrder = viewModel::setSortOrder,
                            onRequestPermission = { permissionLauncher.launch(AudioPermission.required()) },
                            onRefresh = viewModel::refreshLibrary,
                            onPlayTrackInContext = viewModel::playTrackInContext,
                            onPlayTracks = viewModel::playTracks,
                            onTrackMore = { optionsTrack = it },
                        )

                        KosicDestination.PLAYLISTS -> PlaylistsScreen(
                            state = uiState,
                            currentTrackId = playerState.currentTrackId,
                            openPlaylistId = openPlaylistId,
                            onOpenPlaylist = { openPlaylistId = it },
                            onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                            onRenamePlaylist = viewModel::renamePlaylist,
                            onDeletePlaylist = viewModel::deletePlaylist,
                            onAddTracksToPlaylist = viewModel::addTracksToPlaylist,
                            onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                            onMovePlaylistTrack = viewModel::movePlaylistTrack,
                            onPlayTrackInContext = viewModel::playTrackInContext,
                            onPlayTracks = viewModel::playTracks,
                            onTrackMore = { optionsTrack = it },
                        )

                        KosicDestination.SEARCH -> SearchScreen(
                            state = uiState,
                            currentTrackId = playerState.currentTrackId,
                            onQueryChange = viewModel::setSearchQuery,
                            onCommitQuery = viewModel::commitSearchQuery,
                            onRemoveRecent = viewModel::removeRecentSearch,
                            onPlayTrackInContext = viewModel::playTrackInContext,
                            onOpenAlbum = { album ->
                                libraryDetail = CollectionDetail(
                                    title = album.name,
                                    subtitle = context.getString(R.string.artist_tracks_subtitle, album.artist, album.tracks.size),
                                    albumId = album.albumId,
                                    tracks = album.tracks,
                                    collageAlbumIds = listOf(album.albumId),
                                    fallbackIconRes = R.drawable.ic_album,
                                )
                                destination = KosicDestination.LIBRARY
                            },
                            onOpenArtist = { artist ->
                                libraryDetail = CollectionDetail(
                                    title = artist.name,
                                    subtitle = context.getString(R.string.tracks_count, artist.tracks.size),
                                    albumId = artist.representativeAlbumId,
                                    tracks = artist.tracks,
                                    collageAlbumIds = artist.tracks.map { it.albumId }.filter { it > 0L }.distinct().take(4),
                                    fallbackIconRes = R.drawable.ic_person,
                                )
                                destination = KosicDestination.LIBRARY
                            },
                            onTrackMore = { optionsTrack = it },
                        )
                    }
                }

                if (playerState.hasItem) {
                    MiniPlayer(
                        albumId = playerState.albumId,
                        title = playerState.title,
                        artist = playerState.artist,
                        isPlaying = playerState.isPlaying,
                        isFavorite = playerState.currentTrackId in uiState.favoriteIds,
                        playbackSpeed = playerState.playbackSpeed,
                        progress = if (playerState.durationMs > 0L) {
                            playerState.positionMs.toFloat() / playerState.durationMs.toFloat()
                        } else 0f,
                        onTogglePlay = viewModel.player::togglePlayPause,
                        onNext = viewModel.player::next,
                        onToggleFavorite = { viewModel.toggleFavorite(playerState.currentTrackId) },
                        onOpen = ::openNowPlaying,
                        onDragStart = { coroutineScope.launch { playerExpand.stop() } },
                        onVerticalDrag = ::onPlayerDragDelta,
                        onDragEnd = { vy -> onPlayerDragEnd(vy, startedExpanded = false) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }

                Spacer(Modifier.height(82.dp))
            }

            if (playerState.hasItem && showNowPlayingSheet) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = playerExpand.value.coerceIn(0f, 1f)
                            translationY = (1f - p) * containerHeightPx
                            val rounded = p < 0.99f
                            shape = if (rounded) sheetShape else RectangleShape
                            clip = rounded
                        },
                ) {
                    NowPlayingScreen(
                        state = playerState,
                        currentTrack = currentTrack,
                        isFavorite = playerState.currentTrackId in uiState.favoriteIds,
                        lyrics = uiState.currentLyrics,
                        sleepTimerRemainingMs = uiState.sleepTimerRemainingMs,
                        sleepTimerEndOfTrack = uiState.sleepTimerEndOfTrack,
                        eqEnabled = uiState.equalizer.enabled,
                        smoothMix = uiState.settings.smoothMix,
                        hiResBadge = uiState.currentHiResBadge,
                        playerColorScheme = playerColorScheme,
                        showSpeedSheet = showSpeedSheet,
                        showQueueSheet = showQueueSheet,
                        showTimerSheet = showTimerSheet,
                        showLyricsStage = showLyricsStage,
                        onDismissSpeedSheet = { showSpeedSheet = false },
                        onDismissQueueSheet = { showQueueSheet = false },
                        onDismissTimerSheet = { showTimerSheet = false },
                        onOpenEqualizer = { showEqualizer = true },
                        onTogglePlay = viewModel.player::togglePlayPause,
                        onNext = viewModel.player::next,
                        onPrevious = viewModel.player::previous,
                        onSeek = viewModel.player::seekTo,
                        onToggleShuffle = viewModel.player::toggleShuffle,
                        onCycleRepeat = viewModel.player::cycleRepeat,
                        onToggleFavorite = { viewModel.toggleFavorite(playerState.currentTrackId) },
                        onOpenAddToPlaylist = { if (currentTrack != null) addToPlaylistTrack = currentTrack },
                        onOpenTrackOptions = { if (currentTrack != null) optionsTrack = currentTrack },
                        onSetSpeed = viewModel::setPlaybackSpeed,
                        onSetPitch = viewModel::setPlaybackPitch,
                        onResetSpeedAndPitch = viewModel::resetSpeedAndPitch,
                        onSetSkipSilence = viewModel::setSkipSilence,
                        onUpdateSmoothMix = viewModel::updateSmoothMix,
                        onSkipToQueueIndex = viewModel.player::skipToQueueIndex,
                        onRemoveFromQueue = viewModel.player::removeFromQueue,
                        onMoveQueueItem = viewModel.player::moveQueueItem,
                        onStartSleepTimer = viewModel::startSleepTimer,
                        onStartSleepTimerEndOfTrack = viewModel::startSleepTimerEndOfTrack,
                        onCancelSleepTimer = viewModel::cancelSleepTimer,
                        onBack = ::closeNowPlaying,
                        onDismissDragStart = { coroutineScope.launch { playerExpand.stop() } },
                        onDismissDrag = ::onPlayerDragDelta,
                        onDismissDragEnd = { vy -> onPlayerDragEnd(vy, startedExpanded = true) },
                    )
                }
            }

            UnifiedFloatingDock(
                expandProgressProvider = { if (playerState.hasItem) playerExpand.value else 0f },
                isPlayerInteractive = isPlayerExpanded && playerState.hasItem,
                navItems = navItems,
                selectedNavIndex = KosicDestination.entries.indexOf(destination),
                onSelectNav = { idx ->
                    val dest = KosicDestination.entries[idx]
                    if (destination == dest) {
                        if (dest == KosicDestination.LIBRARY) libraryDetail = null
                        if (dest == KosicDestination.PLAYLISTS) openPlaylistId = null
                    } else {
                        destination = dest
                    }
                },
                playerItems = playerDockItems,
                onSelectPlayerAction = { idx ->
                    when (idx) {
                        0 -> showSpeedSheet = true
                        1 -> showQueueSheet = true
                        2 -> showTimerSheet = true
                        3 -> showLyricsStage = !showLyricsStage
                    }
                },
                browseScheme = baseScheme,
                playerScheme = playerColorScheme,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )

            KosicOverlays(
                uiState = uiState,
                showSettings = showSettings,
                showEqualizer = showEqualizer,
                viewModel = viewModel,
                onDismissSettings = { showSettings = false },
                onOpenEqualizer = { showEqualizer = true },
                onDismissEqualizer = { showEqualizer = false },
            )

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 92.dp),
            )
        }
    }

    optionsTrack?.let { track ->
        TrackOptionsSheet(
            track = track,
            isFavorite = track.id in uiState.favoriteIds,
            onDismiss = { optionsTrack = null },
            onPlayNext = { viewModel.playNext(track) },
            onAddToQueue = { viewModel.addToQueue(track) },
            onToggleFavorite = { viewModel.toggleFavorite(track.id) },
            onAddToPlaylist = { addToPlaylistTrack = track },
        )
    }

    addToPlaylistTrack?.let { track ->
        AddToPlaylistDialog(
            track = track,
            playlists = uiState.playlists,
            onDismiss = { addToPlaylistTrack = null },
            onSelectPlaylist = { plId -> viewModel.addTrackToPlaylist(plId, track.id) },
            onCreatePlaylistWithTrack = { name -> viewModel.createPlaylist(name, listOf(track.id)) },
        )
    }
}

/**
 * Isolated overlay host so 350ms playback position ticks in KosicRoot do not
 * recompose Settings or Equalizer while they are animating or open.
 */
@Composable
private fun KosicOverlays(
    uiState: com.kosic.app.backend.state.KosicUiState,
    showSettings: Boolean,
    showEqualizer: Boolean,
    viewModel: MainViewModel,
    onDismissSettings: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onDismissEqualizer: () -> Unit,
) {
    val context = LocalContext.current

    AnimatedVisibility(
        visible = showSettings,
        enter = KosicMotion.overlayEnter(),
        exit = KosicMotion.overlayExit(),
        label = "settingsOverlay",
    ) {
        SettingsScreen(
            state = uiState,
            onBack = onDismissSettings,
            onOpenEqualizer = onOpenEqualizer,
            onLanguageChange = { lang ->
                viewModel.setLanguage(lang)
                LocaleManagerHelper.applyLanguage(context as? Activity, context, lang)
            },
            onThemeModeChange = viewModel::setThemeMode,
            onDynamicColorChange = viewModel::setDynamicColor,
            onPaletteChange = viewModel::setPalette,
            onAdaptivePlayerColorsChange = viewModel::setAdaptivePlayerColors,
            onDefaultSpeedChange = viewModel::setDefaultSpeed,
            onSkipSilenceChange = viewModel::setSkipSilence,
            onUpdateSmoothMix = viewModel::updateSmoothMix,
            onRefreshLibrary = viewModel::refreshLibrary,
        )
    }

    AnimatedVisibility(
        visible = showEqualizer,
        enter = KosicMotion.overlayEnter(),
        exit = KosicMotion.overlayExit(),
        label = "equalizerOverlay",
    ) {
        EqualizerScreen(
            config = uiState.equalizer,
            customPresets = uiState.customEqPresets,
            onBack = onDismissEqualizer,
            onSetEnabled = viewModel::setEqEnabled,
            onSetBand = viewModel::setEqBand,
            onSetPreamp = viewModel::setEqPreamp,
            onSetBass = viewModel::setEqBass,
            onSetTreble = viewModel::setEqTreble,
            onSetBalance = viewModel::setEqBalance,
            onSetLimiter = viewModel::setEqLimiter,
            onApplyPreset = viewModel::applyEqPreset,
            onResetFlat = viewModel::resetEqFlat,
            onSaveCustomPreset = viewModel::saveCustomEqPreset,
            onDeleteCustomPreset = viewModel::deleteCustomEqPreset,
        )
    }
}
