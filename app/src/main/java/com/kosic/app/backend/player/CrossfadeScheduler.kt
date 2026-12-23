package com.kosic.app.backend.player

import android.os.Handler
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.kosic.app.backend.dsp.KosicEqualizerProcessor
import com.kosic.app.backend.model.SmoothMixConfig
import com.kosic.app.backend.model.SmoothMixCurves
import com.kosic.app.backend.model.SmoothMixStyle

/**
 * Orchestrates seamless dual-ExoPlayer crossfading, Rust DSP Bass Swap / Filter Sweep,
 * and RMS quiet-tail detection for [PlaybackService].
 */
@UnstableApi
internal class CrossfadeScheduler(
    private val mainHandler: Handler,
    private val getActivePlayer: () -> ExoPlayer?,
    private val getStandbyPlayer: () -> ExoPlayer?,
    private val getActiveDsp: () -> KosicEqualizerProcessor,
    private val getStandbyDsp: () -> KosicEqualizerProcessor,
    private val getDuckMultiplier: () -> Float,
    private val onPerformDeckSwap: () -> Unit,
) {
    var config: SmoothMixConfig = SmoothMixConfig()
        private set

    var isCrossfadeActive: Boolean = false
        private set

    var hasPreloadedNext: Boolean = false
        private set

    private var crossfadeStartWallMs: Long = 0L
    private var crossfadeDurationMs: Long = 0L
    private var preloadedKey: String? = null
    private var triggeredForKey: String? = null
    private var quietTailSinceWallMs: Long = 0L
    private var monitorRunning: Boolean = false

    private val ticker = object : Runnable {
        override fun run() {
            if (!monitorRunning) return
            tick()
            if (monitorRunning) {
                mainHandler.postDelayed(this, 35L)
            }
        }
    }

    fun updateConfig(newConfig: SmoothMixConfig) {
        config = newConfig
        resetTracking()
        if (config.durationSec <= 0) {
            cancelActiveCrossfade()
            stopMonitor()
        } else if (getActivePlayer()?.playWhenReady == true) {
            startMonitor()
        }
    }

    fun startMonitor() {
        if (monitorRunning || config.durationSec <= 0) return
        monitorRunning = true
        mainHandler.removeCallbacks(ticker)
        mainHandler.post(ticker)
    }

    fun stopMonitor() {
        monitorRunning = false
        mainHandler.removeCallbacks(ticker)
    }

    fun resetTracking() {
        preloadedKey = null
        hasPreloadedNext = false
        triggeredForKey = null
        quietTailSinceWallMs = 0L
    }

    fun onSwapCompleted() {
        isCrossfadeActive = false
        resetTracking()
    }

    fun cancelActiveCrossfade() {
        isCrossfadeActive = false
        quietTailSinceWallMs = 0L
        val xoHz = config.bassCrossoverHz.toFloat()
        getActiveDsp().updateTransition(0f, xoHz, 0f)
        getStandbyDsp().updateTransition(0f, xoHz, 0f)
        getStandbyPlayer()?.let { s ->
            s.pause()
            s.stop()
            s.clearMediaItems()
            s.volume = 0f
        }
        getActivePlayer()?.volume = getDuckMultiplier()
    }

    private fun prepareStandbyForNext(active: ExoPlayer, standby: ExoPlayer, nextIndex: Int) {
        val count = active.mediaItemCount
        if (nextIndex !in 0 until count) return
        val items = ArrayList<MediaItem>(count)
        for (i in 0 until count) {
            items += active.getMediaItemAt(i)
        }
        standby.pause()
        standby.stop()
        standby.shuffleModeEnabled = active.shuffleModeEnabled
        standby.repeatMode = active.repeatMode
        standby.playbackParameters = active.playbackParameters
        standby.skipSilenceEnabled = active.skipSilenceEnabled
        standby.setMediaItems(items, nextIndex, 0L)
        standby.volume = 0f
        val initBassCut = if (config.style == SmoothMixStyle.BASS_SWAP) 1f else 0f
        val initFilter = if (config.style == SmoothMixStyle.FILTER_SWEEP) 0.85f else 0f
        getStandbyDsp().updateTransition(initBassCut, config.bassCrossoverHz.toFloat(), initFilter)
        standby.prepare()
    }

    private fun tick() {
        val active = getActivePlayer() ?: return
        val standby = getStandbyPlayer() ?: return

        if (!active.playWhenReady) {
            cancelActiveCrossfade()
            stopMonitor()
            return
        }

        val xoHz = config.bassCrossoverHz.toFloat()
        val duck = getDuckMultiplier()

        if (isCrossfadeActive) {
            val elapsed = (SystemClock.elapsedRealtime() - crossfadeStartWallMs).coerceAtLeast(0L)
            val t = (elapsed.toFloat() / crossfadeDurationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

            val (outGain, inGain) = SmoothMixCurves.evaluateGains(t, config.style, config.curveBias)
            active.volume = (outGain * duck).coerceIn(0f, 1f)
            standby.volume = (inGain * duck).coerceIn(0f, 1f)

            when (config.style) {
                SmoothMixStyle.SMOOTH, SmoothMixStyle.S_CURVE -> {
                    getActiveDsp().updateTransition(0f, xoHz, 0f)
                    getStandbyDsp().updateTransition(0f, xoHz, 0f)
                }

                SmoothMixStyle.BASS_SWAP -> {
                    val swap = ((t - 0.30f) / 0.35f).coerceIn(0f, 1f)
                    getActiveDsp().updateTransition(swap, xoHz, 0f)
                    getStandbyDsp().updateTransition(1f - swap, xoHz, 0f)
                }

                SmoothMixStyle.FILTER_SWEEP -> {
                    getActiveDsp().updateTransition(0f, xoHz, t)
                    getStandbyDsp().updateTransition(0f, xoHz, (1f - t) * 0.85f)
                }
            }

            if (t >= 0.98f || active.playbackState == Player.STATE_ENDED) {
                onPerformDeckSwap()
            }
            return
        }

        if (config.durationSec <= 0) {
            stopMonitor()
            return
        }
        if (active.repeatMode == Player.REPEAT_MODE_ONE) return

        val nextIdx = active.nextMediaItemIndex
        if (nextIdx == C.INDEX_UNSET) return

        val duration = active.duration
        val position = active.currentPosition
        val speed = active.playbackParameters.speed.coerceIn(0.5f, 2.0f)
        val fadeWallMs = config.durationSec * 1_000L
        val fadeTrackMs = (fadeWallMs * speed).toLong()

        if (duration <= 0L || duration < fadeTrackMs * 2L + 4_000L) return

        val curItem = active.currentMediaItem ?: return
        val curKey = "${active.currentMediaItemIndex}:${curItem.mediaId}"
        if (curKey == triggeredForKey) return

        val fadeStartMs = duration - fadeTrackMs
        val silenceWatchStartMs = (fadeStartMs - (8_000L * speed).toLong()).coerceAtLeast(duration / 2L)
        val preloadStartMs = (silenceWatchStartMs - (4_000L * speed).toLong()).coerceAtLeast(0L)

        if (position >= preloadStartMs && position < fadeStartMs && preloadedKey != curKey) {
            prepareStandbyForNext(active, standby, nextIdx)
            preloadedKey = curKey
            hasPreloadedNext = true
        }

        var quietTailTriggered = false
        if (config.smartSilenceTrim && position >= silenceWatchStartMs && position < fadeStartMs) {
            val rmsDb = getActiveDsp().lastRmsDb
            if (rmsDb <= -42f) {
                val now = SystemClock.elapsedRealtime()
                if (quietTailSinceWallMs == 0L) {
                    quietTailSinceWallMs = now
                } else if (now - quietTailSinceWallMs >= 450L) {
                    quietTailTriggered = true
                }
            } else {
                quietTailSinceWallMs = 0L
            }
        } else {
            quietTailSinceWallMs = 0L
        }

        if (position >= fadeStartMs || quietTailTriggered) {
            if (preloadedKey != curKey) {
                prepareStandbyForNext(active, standby, nextIdx)
                preloadedKey = curKey
                hasPreloadedNext = true
            }
            triggeredForKey = curKey
            quietTailSinceWallMs = 0L
            standby.playbackParameters = active.playbackParameters
            standby.volume = 0f
            val initBassCut = if (config.style == SmoothMixStyle.BASS_SWAP) 1f else 0f
            val initFilter = if (config.style == SmoothMixStyle.FILTER_SWEEP) 0.85f else 0f
            getStandbyDsp().updateTransition(initBassCut, xoHz, initFilter)
            getActiveDsp().updateTransition(0f, xoHz, 0f)
            standby.play()

            val remainingWallMs = (((duration - position).coerceAtLeast(1_000L)) / speed)
                .toLong()
                .coerceIn(1_000L, fadeWallMs)
            crossfadeStartWallMs = SystemClock.elapsedRealtime()
            crossfadeDurationMs = if (quietTailTriggered) {
                minOf(remainingWallMs, fadeWallMs.coerceAtMost(4_500L))
            } else {
                remainingWallMs
            }
            isCrossfadeActive = true
        }
    }
}
