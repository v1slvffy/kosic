package com.kosic.app.backend.player

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.kosic.app.backend.dsp.KosicEqualizerProcessor

/**
 * Background Media3 playback service hosting dual symmetric ExoPlayer decks,
 * delegating AudioFocus to [AudioFocusController] and Smooth Mix transitions to [CrossfadeScheduler].
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var playerA: ExoPlayer? = null
    private var playerB: ExoPlayer? = null
    private val dspA = KosicEqualizerProcessor()
    private val dspB = KosicEqualizerProcessor()

    private var activeIsA: Boolean = true
    private var swappingPlayers: Boolean = false

    private val activePlayer: ExoPlayer?
        get() = if (activeIsA) playerA else playerB
    private val standbyPlayer: ExoPlayer?
        get() = if (activeIsA) playerB else playerA
    private val activeDsp: KosicEqualizerProcessor
        get() = if (activeIsA) dspA else dspB
    private val standbyDsp: KosicEqualizerProcessor
        get() = if (activeIsA) dspB else dspA

    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var focusController: AudioFocusController
    private lateinit var crossfadeScheduler: CrossfadeScheduler

    private val activeListener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (swappingPlayers) return
            if (playWhenReady) {
                focusController.requestFocus()
                crossfadeScheduler.startMonitor()
            } else {
                crossfadeScheduler.cancelActiveCrossfade()
                crossfadeScheduler.stopMonitor()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (swappingPlayers) return
            if (playbackState == Player.STATE_ENDED && crossfadeScheduler.isCrossfadeActive) {
                completeCrossfadeSwap()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (swappingPlayers) return
            if (crossfadeScheduler.isCrossfadeActive && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                completeCrossfadeSwap()
                return
            }
            crossfadeScheduler.cancelActiveCrossfade()
            crossfadeScheduler.resetTracking()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (swappingPlayers) return
            if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                crossfadeScheduler.cancelActiveCrossfade()
                crossfadeScheduler.resetTracking()
            }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            if (crossfadeScheduler.isCrossfadeActive || crossfadeScheduler.hasPreloadedNext) {
                standbyPlayer?.playbackParameters = playbackParameters
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        focusController = AudioFocusController(
            context = this,
            mainHandler = mainHandler,
            onPauseRequested = {
                crossfadeScheduler.cancelActiveCrossfade()
                activePlayer?.pause()
            },
            onResumeRequested = { activePlayer?.play() },
            onDuckMultiplierChanged = { mult ->
                if (!crossfadeScheduler.isCrossfadeActive) {
                    activePlayer?.volume = mult
                }
            },
            isActivePlaying = { activePlayer?.playWhenReady == true },
        )
        crossfadeScheduler = CrossfadeScheduler(
            mainHandler = mainHandler,
            getActivePlayer = { activePlayer },
            getStandbyPlayer = { standbyPlayer },
            getActiveDsp = { activeDsp },
            getStandbyDsp = { standbyDsp },
            getDuckMultiplier = { focusController.duckMultiplier },
            onPerformDeckSwap = ::completeCrossfadeSwap,
        )

        playerA = buildExoPlayer(dspA)
        playerB = buildExoPlayer(dspB)
        activeIsA = true
        playerA?.addListener(activeListener)

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
            ): MediaSession.ConnectionResult {
                val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(SessionCommand(PlaybackCommands.CMD_SET_SKIP_SILENCE, Bundle.EMPTY))
                    .add(SessionCommand(PlaybackCommands.CMD_SET_EQ, Bundle.EMPTY))
                    .add(SessionCommand(PlaybackCommands.CMD_SET_CROSSFADE, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(commands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle,
            ): ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    PlaybackCommands.CMD_SET_SKIP_SILENCE -> {
                        val enabled = args.getBoolean(PlaybackCommands.ARG_ENABLED, false)
                        playerA?.skipSilenceEnabled = enabled
                        playerB?.skipSilenceEnabled = enabled
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }

                    PlaybackCommands.CMD_SET_EQ -> {
                        val cfg = PlaybackCommands.decodeEqualizer(args)
                        dspA.updateConfig(cfg)
                        dspB.updateConfig(cfg)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }

                    PlaybackCommands.CMD_SET_CROSSFADE -> {
                        crossfadeScheduler.updateConfig(PlaybackCommands.decodeSmoothMix(args))
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }
        }

        mediaSession = MediaSession.Builder(this, requireNotNull(playerA))
            .setCallback(callback)
            .build()
    }

    private fun buildExoPlayer(processor: KosicEqualizerProcessor): ExoPlayer {
        val factory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioOutputPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setAudioProcessors(arrayOf(processor))
                    .build()
            }
        }
        return ExoPlayer.Builder(this, factory)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ false
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    private fun completeCrossfadeSwap() {
        val outgoing = activePlayer ?: return
        val incoming = standbyPlayer ?: return

        swappingPlayers = true
        try {
            val xoHz = crossfadeScheduler.config.bassCrossoverHz.toFloat()
            standbyDsp.updateTransition(0f, xoHz, 0f)
            incoming.volume = focusController.duckMultiplier

            outgoing.removeListener(activeListener)
            activeDsp.updateTransition(0f, xoHz, 0f)
            outgoing.pause()
            outgoing.stop()
            outgoing.clearMediaItems()
            outgoing.volume = 0f

            activeIsA = !activeIsA
            incoming.addListener(activeListener)
            mediaSession?.setPlayer(incoming)
        } finally {
            crossfadeScheduler.onSwapCompleted()
            swappingPlayers = false
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        crossfadeScheduler.stopMonitor()
        focusController.abandonFocus()
        playerA?.removeListener(activeListener)
        playerB?.removeListener(activeListener)
        mediaSession?.release()
        mediaSession = null
        playerA?.release()
        playerB?.release()
        playerA = null
        playerB = null
        dspA.releaseNative()
        dspB.releaseNative()
        super.onDestroy()
    }
}
