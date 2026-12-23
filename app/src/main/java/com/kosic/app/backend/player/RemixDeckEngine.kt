package com.kosic.app.backend.player

import android.content.Context
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.kosic.app.backend.model.RemixProject
import com.kosic.app.backend.model.ScheduledRemixClip
import com.kosic.app.backend.model.Track
import com.kosic.app.backend.model.TransitionStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

@UnstableApi
private class RemixTransitionProcessor : BaseAudioProcessor() {

    @Volatile
    var bassCutAmount: Float = 0f

    @Volatile
    var lowPassAmount: Float = 0f

    private var sampleRate = 48_000
    private var channels = 2
    private var lpState = DoubleArray(8)
    private var hpPrevIn = DoubleArray(8)
    private var hpPrevOut = DoubleArray(8)

    @Throws(UnhandledAudioFormatException::class)
    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val ok = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        if (!ok || inputAudioFormat.channelCount <= 0 || inputAudioFormat.sampleRate <= 0) {
            return AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate
        channels = inputAudioFormat.channelCount.coerceAtMost(8)
        clearState()
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val bassCut = bassCutAmount.coerceIn(0f, 1f).toDouble()
        val lowPass = lowPassAmount.coerceIn(0f, 1f).toDouble()
        val out = replaceOutputBuffer(remaining)

        if (bassCut < 0.02 && lowPass < 0.02) {
            out.put(inputBuffer)
            out.flip()
            return
        }

        val hpRc = 1.0 / (2.0 * PI * 190.0)
        val dt = 1.0 / sampleRate.toDouble()
        val hpAlpha = hpRc / (hpRc + dt)
        val lpFreq = 16000.0 * exp(-3.5 * lowPass)
        val lpAlpha = (1.0 - exp(-2.0 * PI * lpFreq / sampleRate.toDouble())).coerceIn(0.01, 1.0)

        val chCount = channels
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            val frames = remaining / (chCount * 2)
            for (f in 0 until frames) {
                for (ch in 0 until chCount) {
                    var s = inputBuffer.short.toDouble() / 32768.0
                    if (bassCut >= 0.02) {
                        val hp = hpAlpha * (hpPrevOut[ch] + s - hpPrevIn[ch])
                        hpPrevIn[ch] = s
                        hpPrevOut[ch] = hp
                        s = s * (1.0 - bassCut) + hp * bassCut
                    }
                    if (lowPass >= 0.02) {
                        val lp = lpState[ch] + lpAlpha * (s - lpState[ch])
                        lpState[ch] = lp
                        s = lp
                    }
                    out.putShort((s.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort())
                }
            }
            while (inputBuffer.hasRemaining()) out.put(inputBuffer.get())
        } else {
            val frames = remaining / (chCount * 4)
            for (f in 0 until frames) {
                for (ch in 0 until chCount) {
                    var s = inputBuffer.float.toDouble()
                    if (bassCut >= 0.02) {
                        val hp = hpAlpha * (hpPrevOut[ch] + s - hpPrevIn[ch])
                        hpPrevIn[ch] = s
                        hpPrevOut[ch] = hp
                        s = s * (1.0 - bassCut) + hp * bassCut
                    }
                    if (lowPass >= 0.02) {
                        val lp = lpState[ch] + lpAlpha * (s - lpState[ch])
                        lpState[ch] = lp
                        s = lp
                    }
                    out.putFloat(s.coerceIn(-1.0, 1.0).toFloat())
                }
            }
            while (inputBuffer.hasRemaining()) out.put(inputBuffer.get())
        }
        out.flip()
    }

    override fun onFlush() = clearState()
    override fun onReset() = clearState()

    private fun clearState() {
        lpState.fill(0.0)
        hpPrevIn.fill(0.0)
        hpPrevOut.fill(0.0)
    }
}

data class RemixPlaybackState(
    val projectId: String? = null,
    val isPlaying: Boolean = false,
    val timelinePositionMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val activeClipIndex: Int = 0,
    val isInTransition: Boolean = false,
    val transitionLabel: String = "",
    val transitionProgress: Float = 0f,
    val deckATitle: String = "",
    val deckAVolume: Float = 0f,
    val deckBTitle: String = "",
    val deckBVolume: Float = 0f,
)

/**
 * Dormant Dual-Deck ExoPlayer engine for Kosic Remix Studio (preserved intact).
 */
@OptIn(UnstableApi::class)
class RemixDeckEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var deckA: ExoPlayer? = null
    private var deckB: ExoPlayer? = null
    private val procA = RemixTransitionProcessor()
    private val procB = RemixTransitionProcessor()

    private var loadedIndexA: Int = -1
    private var loadedIndexB: Int = -1
    private var startedIndexA: Boolean = false
    private var startedIndexB: Boolean = false

    private var currentProjectId: String? = null
    private var schedule: List<ScheduledRemixClip> = emptyList()
    private var totalDurationMs: Long = 0L

    private var playAnchorWallMs: Long = 0L
    private var playAnchorTimelineMs: Long = 0L
    private var isPlayingInternal: Boolean = false
    private var tickJob: Job? = null

    private val _state = MutableStateFlow(RemixPlaybackState())
    val state: StateFlow<RemixPlaybackState> = _state.asStateFlow()

    private fun ensureDecks() {
        if (deckA == null) deckA = buildDeck(procA)
        if (deckB == null) deckB = buildDeck(procB)
    }

    private fun buildDeck(processor: RemixTransitionProcessor): ExoPlayer {
        val factory = object : DefaultRenderersFactory(context) {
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
        return ExoPlayer.Builder(context, factory)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                false
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    private fun deckForSlot(index: Int): ExoPlayer? = if (index % 2 == 0) deckA else deckB
    private fun procForSlot(index: Int): RemixTransitionProcessor = if (index % 2 == 0) procA else procB

    fun playProject(project: RemixProject, trackMap: Map<Long, Track>, startTimelineMs: Long = 0L) {
        val built = project.buildSchedule(trackMap)
        if (built.isEmpty()) {
            stop()
            return
        }
        ensureDecks()
        currentProjectId = project.id
        schedule = built
        totalDurationMs = built.last().timelineEndMs

        val clampedStart = startTimelineMs.coerceIn(0L, (totalDurationMs - 100L).coerceAtLeast(0L))
        resetDecks()
        playAnchorTimelineMs = clampedStart
        playAnchorWallMs = SystemClock.elapsedRealtime()
        isPlayingInternal = true

        syncDecksAt(clampedStart, shouldPlay = true)
        startTicker()
    }

    fun updateLiveProject(project: RemixProject, trackMap: Map<Long, Track>) {
        if (currentProjectId != project.id) return
        val built = project.buildSchedule(trackMap)
        if (built.isEmpty()) {
            stop()
            return
        }
        val currentPos = currentTimelinePosMs()
        schedule = built
        totalDurationMs = built.last().timelineEndMs
        val safePos = currentPos.coerceIn(0L, (totalDurationMs - 100L).coerceAtLeast(0L))
        if (isPlayingInternal) {
            resetDecks()
            playAnchorTimelineMs = safePos
            playAnchorWallMs = SystemClock.elapsedRealtime()
            syncDecksAt(safePos, shouldPlay = true)
        } else {
            playAnchorTimelineMs = safePos
            publishState(safePos)
        }
    }

    fun togglePlayPause(project: RemixProject, trackMap: Map<Long, Track>) {
        if (currentProjectId != project.id || schedule.isEmpty()) {
            playProject(project, trackMap, 0L)
            return
        }
        if (isPlayingInternal) {
            val pos = currentTimelinePosMs()
            isPlayingInternal = false
            playAnchorTimelineMs = pos
            tickJob?.cancel()
            deckA?.pause()
            deckB?.pause()
            publishState(pos)
        } else {
            val startPos = if (playAnchorTimelineMs >= totalDurationMs - 150L) 0L else playAnchorTimelineMs
            playProject(project, trackMap, startPos)
        }
    }

    fun seekTimeline(project: RemixProject, trackMap: Map<Long, Track>, timelineMs: Long) {
        val built = project.buildSchedule(trackMap)
        if (built.isEmpty()) return
        currentProjectId = project.id
        schedule = built
        totalDurationMs = built.last().timelineEndMs
        val clamped = timelineMs.coerceIn(0L, (totalDurationMs - 100L).coerceAtLeast(0L))

        if (isPlayingInternal) {
            ensureDecks()
            resetDecks()
            playAnchorTimelineMs = clamped
            playAnchorWallMs = SystemClock.elapsedRealtime()
            syncDecksAt(clamped, shouldPlay = true)
            startTicker()
        } else {
            playAnchorTimelineMs = clamped
            publishState(clamped)
        }
    }

    fun previewTransition(project: RemixProject, trackMap: Map<Long, Track>, clipIndex: Int) {
        val built = project.buildSchedule(trackMap)
        val slot = built.getOrNull(clipIndex) ?: return
        val transitionStart = (slot.timelineEndMs - slot.overlapNextMs).coerceAtLeast(slot.timelineStartMs)
        val previewStart = (transitionStart - 3_000L).coerceAtLeast(slot.timelineStartMs)
        playProject(project, trackMap, previewStart)
    }

    fun stop() {
        isPlayingInternal = false
        tickJob?.cancel()
        tickJob = null
        resetDecks()
        playAnchorTimelineMs = 0L
        _state.value = RemixPlaybackState(
            projectId = currentProjectId,
            isPlaying = false,
            timelinePositionMs = 0L,
            totalDurationMs = totalDurationMs,
        )
    }

    fun release() {
        stop()
        deckA?.release()
        deckB?.release()
        deckA = null
        deckB = null
        scope.cancel()
    }

    private fun resetDecks() {
        deckA?.pause()
        deckA?.stop()
        deckB?.pause()
        deckB?.stop()
        procA.bassCutAmount = 0f
        procA.lowPassAmount = 0f
        procB.bassCutAmount = 0f
        procB.lowPassAmount = 0f
        loadedIndexA = -1
        loadedIndexB = -1
        startedIndexA = false
        startedIndexB = false
    }

    private fun currentTimelinePosMs(): Long =
        if (isPlayingInternal) {
            (playAnchorTimelineMs + (SystemClock.elapsedRealtime() - playAnchorWallMs))
                .coerceIn(0L, totalDurationMs)
        } else {
            playAnchorTimelineMs.coerceIn(0L, totalDurationMs)
        }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive && isPlayingInternal) {
                val pos = currentTimelinePosMs()
                if (pos >= totalDurationMs) {
                    stop()
                    break
                }
                syncDecksAt(pos, shouldPlay = true)
                delay(40L)
            }
        }
    }

    private fun loadSlotOnDeck(slot: ScheduledRemixClip, seekOffsetInClipTimelineMs: Long) {
        val isA = slot.index % 2 == 0
        val deck = (if (isA) deckA else deckB) ?: return
        val alreadyLoaded = if (isA) loadedIndexA == slot.index else loadedIndexB == slot.index
        if (alreadyLoaded) return

        val sourceSeekMs = (slot.resolvedStartMs + (seekOffsetInClipTimelineMs * slot.clip.speed).toLong())
            .coerceIn(slot.resolvedStartMs, slot.resolvedEndMs)

        deck.setMediaItem(MediaItem.fromUri(slot.track.uri), sourceSeekMs)
        deck.setPlaybackParameters(
            PlaybackParameters(
                slot.clip.speed.coerceIn(0.5f, 2.0f),
                slot.clip.pitch.coerceIn(0.5f, 2.0f),
            )
        )
        deck.volume = 0f
        deck.prepare()

        if (isA) {
            loadedIndexA = slot.index
            startedIndexA = false
            procA.bassCutAmount = 0f
            procA.lowPassAmount = 0f
        } else {
            loadedIndexB = slot.index
            startedIndexB = false
            procB.bassCutAmount = 0f
            procB.lowPassAmount = 0f
        }
    }

    private fun startSlotIfNeeded(slot: ScheduledRemixClip) {
        val isA = slot.index % 2 == 0
        val deck = (if (isA) deckA else deckB) ?: return
        val started = if (isA) startedIndexA else startedIndexB
        if (!started) {
            deck.play()
            if (isA) startedIndexA = true else startedIndexB = true
        }
    }

    private fun syncDecksAt(posMs: Long, shouldPlay: Boolean) {
        val activeSlots = schedule.filter { posMs >= it.timelineStartMs && posMs < it.timelineEndMs }
        if (activeSlots.isEmpty()) {
            publishState(posMs)
            return
        }

        val lastActiveIdx = activeSlots.maxOf { it.index }
        val nextSlot = schedule.getOrNull(lastActiveIdx + 1)
        if (nextSlot != null && posMs >= nextSlot.timelineStartMs - 2_500L && posMs < nextSlot.timelineStartMs) {
            loadSlotOnDeck(nextSlot, 0L)
        }

        if (activeSlots.size == 1) {
            val sole = activeSlots.first()
            loadSlotOnDeck(sole, (posMs - sole.timelineStartMs).coerceAtLeast(0L))
            if (shouldPlay) startSlotIfNeeded(sole)
            val deck = deckForSlot(sole.index)
            val proc = procForSlot(sole.index)
            deck?.volume = sole.clip.volume.coerceIn(0f, 1.5f).coerceAtMost(1f)
            proc.bassCutAmount = 0f
            proc.lowPassAmount = 0f

            val otherDeck = if (sole.index % 2 == 0) deckB else deckA
            val otherStarted = if (sole.index % 2 == 0) startedIndexB else startedIndexA
            if (otherStarted) {
                otherDeck?.pause()
                otherDeck?.volume = 0f
                if (sole.index % 2 == 0) startedIndexB = false else startedIndexA = false
            }

            publishState(
                posMs = posMs,
                activeIndex = sole.index,
                inTransition = false,
                transitionLabel = "",
                transitionProgress = 0f,
                deckATitle = if (sole.index % 2 == 0) sole.track.title else "",
                deckAVol = if (sole.index % 2 == 0) (deck?.volume ?: 0f) else 0f,
                deckBTitle = if (sole.index % 2 == 1) sole.track.title else "",
                deckBVol = if (sole.index % 2 == 1) (deck?.volume ?: 0f) else 0f,
            )
        } else {
            val outgoing = activeSlots.first()
            val incoming = activeSlots.last()
            loadSlotOnDeck(outgoing, (posMs - outgoing.timelineStartMs).coerceAtLeast(0L))
            loadSlotOnDeck(incoming, (posMs - incoming.timelineStartMs).coerceAtLeast(0L))
            if (shouldPlay) {
                startSlotIfNeeded(outgoing)
                startSlotIfNeeded(incoming)
            }

            val overlapDur = (outgoing.timelineEndMs - incoming.timelineStartMs).coerceAtLeast(1L)
            val t = ((posMs - incoming.timelineStartMs).toFloat() / overlapDur.toFloat()).coerceIn(0f, 1f)

            val outProc = procForSlot(outgoing.index)
            val inProc = procForSlot(incoming.index)

            val outVolFactor: Float
            val inVolFactor: Float

            when (outgoing.clip.transitionStyle) {
                TransitionStyle.SMOOTH -> {
                    outVolFactor = cos(t * (PI / 2.0)).toFloat()
                    inVolFactor = sin(t * (PI / 2.0)).toFloat()
                    outProc.bassCutAmount = 0f
                    outProc.lowPassAmount = 0f
                    inProc.bassCutAmount = 0f
                    inProc.lowPassAmount = 0f
                }

                TransitionStyle.BASS_SWAP -> {
                    outVolFactor = (1f - t * 0.85f).coerceIn(0f, 1f)
                    inVolFactor = (0.25f + t * 0.75f).coerceIn(0f, 1f)
                    val swap = ((t - 0.35f) / 0.30f).coerceIn(0f, 1f)
                    outProc.bassCutAmount = swap
                    inProc.bassCutAmount = 1f - swap
                    outProc.lowPassAmount = 0f
                    inProc.lowPassAmount = 0f
                }

                TransitionStyle.FILTER_SWEEP -> {
                    outVolFactor = cos(t * (PI / 2.0)).toFloat()
                    inVolFactor = sin(t * (PI / 2.0)).toFloat()
                    outProc.lowPassAmount = t
                    inProc.lowPassAmount = (1f - t) * 0.85f
                    outProc.bassCutAmount = 0f
                    inProc.bassCutAmount = 0f
                }

                TransitionStyle.HARD_DROP -> {
                    if (t < 0.82f) {
                        outVolFactor = 1f
                        inVolFactor = 0f
                    } else {
                        val dropT = ((t - 0.82f) / 0.18f).coerceIn(0f, 1f)
                        outVolFactor = 1f - dropT
                        inVolFactor = dropT
                    }
                    outProc.bassCutAmount = 0f
                    outProc.lowPassAmount = 0f
                    inProc.bassCutAmount = 0f
                    inProc.lowPassAmount = 0f
                }
            }

            val outFinalVol = (outVolFactor * outgoing.clip.volume).coerceIn(0f, 1f)
            val inFinalVol = (inVolFactor * incoming.clip.volume).coerceIn(0f, 1f)
            deckForSlot(outgoing.index)?.volume = outFinalVol
            deckForSlot(incoming.index)?.volume = inFinalVol

            val aSlot = if (outgoing.index % 2 == 0) outgoing else incoming
            val bSlot = if (outgoing.index % 2 == 1) outgoing else incoming
            val aVol = if (outgoing.index % 2 == 0) outFinalVol else inFinalVol
            val bVol = if (outgoing.index % 2 == 1) outFinalVol else inFinalVol

            publishState(
                posMs = posMs,
                activeIndex = if (t < 0.5f) outgoing.index else incoming.index,
                inTransition = true,
                transitionLabel = outgoing.clip.transitionStyle.label,
                transitionProgress = t,
                deckATitle = aSlot.track.title,
                deckAVol = aVol,
                deckBTitle = bSlot.track.title,
                deckBVol = bVol,
            )
        }
    }

    private fun publishState(
        posMs: Long,
        activeIndex: Int = _state.value.activeClipIndex,
        inTransition: Boolean = false,
        transitionLabel: String = "",
        transitionProgress: Float = 0f,
        deckATitle: String = _state.value.deckATitle,
        deckAVol: Float = _state.value.deckAVolume,
        deckBTitle: String = _state.value.deckBTitle,
        deckBVol: Float = _state.value.deckBVolume,
    ) {
        _state.value = RemixPlaybackState(
            projectId = currentProjectId,
            isPlaying = isPlayingInternal,
            timelinePositionMs = posMs,
            totalDurationMs = totalDurationMs,
            activeClipIndex = activeIndex,
            isInTransition = inTransition,
            transitionLabel = transitionLabel,
            transitionProgress = transitionProgress,
            deckATitle = deckATitle,
            deckAVolume = deckAVol,
            deckBTitle = deckBTitle,
            deckBVolume = deckBVol,
        )
    }
}
