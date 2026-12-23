package com.kosic.app.backend.player

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.kosic.app.backend.model.EqualizerConfig
import com.kosic.app.backend.model.SmoothMixConfig
import com.kosic.app.backend.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Connects the frontend UI to [PlaybackService] through a Media3 [MediaController].
 */
class PlayerConnection(private val context: Context) {

    private companion object {
        const val KEY_ALBUM_ID = "albumId"
        const val KEY_DURATION_MS = "durationMs"
    }

    data class QueueEntry(
        val trackId: Long,
        val albumId: Long,
        val title: String,
        val artist: String,
        val album: String,
        val durationMs: Long,
    )

    data class State(
        val currentTrackId: Long = -1L,
        val albumId: Long = -1L,
        val title: String = "",
        val artist: String = "",
        val album: String = "",
        val isPlaying: Boolean = false,
        val positionMs: Long = 0L,
        val durationMs: Long = 0L,
        val shuffle: Boolean = false,
        val repeatMode: Int = Player.REPEAT_MODE_OFF,
        val playbackSpeed: Float = 1.0f,
        val playbackPitch: Float = 1.0f,
        val skipSilence: Boolean = false,
        val currentIndex: Int = -1,
        val queue: List<QueueEntry> = emptyList(),
        val hasItem: Boolean = false,
    )

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var lastReportedTrackId: Long = -1L
    private var skipSilenceState: Boolean = false

    var onTrackChanged: ((Long) -> Unit)? = null
    var onTrackTransitionedForSleepTimer: (() -> Unit)? = null
    var onPlaybackSnapshotChanged: ((State) -> Unit)? = null

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                onTrackTransitionedForSleepTimer?.invoke()
            }
            val id = mediaItem?.mediaId?.toLongOrNull() ?: -1L
            if (id > 0L && id != lastReportedTrackId) {
                lastReportedTrackId = id
                onTrackChanged?.invoke(id)
            }
        }

        override fun onEvents(player: Player, events: Player.Events) {
            publish(player)
        }
    }

    fun connect(onReady: () -> Unit = {}) {
        if (controller != null) {
            onReady()
            return
        }
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            val c = runCatching { future.get() }.getOrNull()
            if (c != null) {
                c.addListener(listener)
                controller = c
                publish(c)
                onReady()
            }
        }, { runnable -> context.mainExecutor.execute(runnable) })
    }

    fun playQueue(
        tracks: List<Track>,
        startIndex: Int = 0,
        shuffle: Boolean? = null,
    ) {
        val c = controller ?: return
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val items = tracks.map { it.toMediaItem() }
        if (shuffle != null) {
            c.shuffleModeEnabled = shuffle
        }
        c.setMediaItems(items, safeIndex, 0L)
        c.prepare()
        c.play()
        val startedId = tracks[safeIndex].id
        if (startedId != lastReportedTrackId) {
            lastReportedTrackId = startedId
            onTrackChanged?.invoke(startedId)
        }
    }

    fun restoreQueue(
        tracks: List<Track>,
        startIndex: Int,
        positionMs: Long,
        shuffle: Boolean,
        repeatMode: Int,
    ) {
        val c = controller ?: return
        if (tracks.isEmpty() || c.currentMediaItem != null) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val safePos = positionMs.coerceAtLeast(0L)
        val items = tracks.map { it.toMediaItem() }
        c.shuffleModeEnabled = shuffle
        c.repeatMode = repeatMode
        c.setMediaItems(items, safeIndex, safePos)
        c.prepare()
        lastReportedTrackId = tracks[safeIndex].id
        publish(c)
    }

    fun playNext(track: Track) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playQueue(listOf(track), 0)
            return
        }
        val insertIndex = (c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount)
        c.addMediaItem(insertIndex, track.toMediaItem())
        publish(c)
    }

    fun addToQueue(track: Track) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playQueue(listOf(track), 0)
            return
        }
        c.addMediaItem(track.toMediaItem())
        publish(c)
    }

    fun skipToQueueIndex(index: Int) {
        val c = controller ?: return
        if (index !in 0 until c.mediaItemCount) return
        c.seekTo(index, 0L)
        c.prepare()
        c.play()
    }

    fun removeFromQueue(index: Int) {
        val c = controller ?: return
        if (index !in 0 until c.mediaItemCount) return
        c.removeMediaItem(index)
        publish(c)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val c = controller ?: return
        if (fromIndex !in 0 until c.mediaItemCount || toIndex !in 0 until c.mediaItemCount) return
        if (fromIndex == toIndex) return
        c.moveMediaItem(fromIndex, toIndex)
        publish(c)
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun pause() {
        controller?.pause()
    }

    fun next() {
        controller?.seekToNextMediaItem()
    }

    fun previous() {
        val c = controller ?: return
        if (c.currentPosition > 3500L) {
            c.seekTo(0L)
        } else {
            c.seekToPreviousMediaItem()
        }
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
    }

    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setPlaybackParameters(speed: Float, pitch: Float) {
        val c = controller ?: return
        val safeSpeed = speed.coerceIn(0.5f, 2.0f)
        val safePitch = pitch.coerceIn(0.5f, 2.0f)
        c.setPlaybackParameters(PlaybackParameters(safeSpeed, safePitch))
        publish(c)
    }

    fun setPlaybackSpeed(speed: Float) = setPlaybackParameters(speed, _state.value.playbackPitch)
    fun setPlaybackPitch(pitch: Float) = setPlaybackParameters(_state.value.playbackSpeed, pitch)

    fun setSkipSilence(enabled: Boolean) {
        skipSilenceState = enabled
        val c = controller
        if (c != null) {
            val args = Bundle().apply { putBoolean(PlaybackCommands.ARG_ENABLED, enabled) }
            c.sendCustomCommand(SessionCommand(PlaybackCommands.CMD_SET_SKIP_SILENCE, Bundle.EMPTY), args)
        }
        _state.value = _state.value.copy(skipSilence = enabled)
    }

    fun setEqualizer(config: EqualizerConfig) {
        val c = controller ?: return
        c.sendCustomCommand(
            SessionCommand(PlaybackCommands.CMD_SET_EQ, Bundle.EMPTY),
            PlaybackCommands.encodeEqualizer(config),
        )
    }

    fun setSmoothMix(config: SmoothMixConfig) {
        val c = controller ?: return
        c.sendCustomCommand(
            SessionCommand(PlaybackCommands.CMD_SET_CROSSFADE, Bundle.EMPTY),
            PlaybackCommands.encodeSmoothMix(config),
        )
    }

    fun refreshPosition() {
        val c = controller ?: return
        _state.value = _state.value.copy(
            positionMs = c.currentPosition.coerceAtLeast(0L),
            durationMs = c.duration.takeIf { it > 0 } ?: _state.value.durationMs,
        )
    }

    fun release() {
        controller?.removeListener(listener)
        controller = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
    }

    private fun Track.toMediaItem(): MediaItem =
        MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setExtras(
                        Bundle().apply {
                            putLong(KEY_ALBUM_ID, albumId)
                            putLong(KEY_DURATION_MS, durationMs)
                        }
                    )
                    .build()
            )
            .build()

    private fun publish(player: Player) {
        val current = player.currentMediaItem
        val meta = current?.mediaMetadata
        val params = player.playbackParameters
        val queueList = buildList {
            for (i in 0 until player.mediaItemCount) {
                val item = player.getMediaItemAt(i)
                val itemMeta = item.mediaMetadata
                add(
                    QueueEntry(
                        trackId = item.mediaId.toLongOrNull() ?: -1L,
                        albumId = itemMeta.extras?.getLong(KEY_ALBUM_ID, -1L) ?: -1L,
                        title = itemMeta.title?.toString().orEmpty(),
                        artist = itemMeta.artist?.toString().orEmpty(),
                        album = itemMeta.albumTitle?.toString().orEmpty(),
                        durationMs = itemMeta.extras?.getLong(KEY_DURATION_MS, 0L) ?: 0L,
                    )
                )
            }
        }

        val newState = State(
            currentTrackId = current?.mediaId?.toLongOrNull() ?: -1L,
            albumId = meta?.extras?.getLong(KEY_ALBUM_ID, -1L) ?: -1L,
            title = meta?.title?.toString().orEmpty(),
            artist = meta?.artist?.toString().orEmpty(),
            album = meta?.albumTitle?.toString().orEmpty(),
            isPlaying = player.isPlaying,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.takeIf { it > 0 }
                ?: meta?.extras?.getLong(KEY_DURATION_MS, 0L)
                ?: 0L,
            shuffle = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            playbackSpeed = params.speed,
            playbackPitch = params.pitch,
            skipSilence = skipSilenceState,
            currentIndex = player.currentMediaItemIndex,
            queue = queueList,
            hasItem = current != null,
        )
        _state.value = newState
        if (newState.hasItem) {
            onPlaybackSnapshotChanged?.invoke(newState)
        }
    }
}
