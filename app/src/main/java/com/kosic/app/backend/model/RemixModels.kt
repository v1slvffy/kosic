package com.kosic.app.backend.model

import androidx.annotation.StringRes
import com.kosic.app.R

enum class TransitionStyle(
    val label: String,
    @StringRes val labelRes: Int,
    @StringRes val subtitleRes: Int,
) {
    SMOOTH("Smooth", R.string.transition_smooth, R.string.transition_smooth_sub),
    BASS_SWAP("Bass Swap", R.string.transition_bass_swap, R.string.transition_bass_swap_sub),
    FILTER_SWEEP("Filter", R.string.transition_filter, R.string.transition_filter_sub),
    HARD_DROP("Hard Drop", R.string.transition_hard_drop, R.string.transition_hard_drop_sub),
}

data class RemixClip(
    val id: String,
    val trackId: Long,
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val crossfadeNextMs: Long = 6_000L,
    val transitionStyle: TransitionStyle = TransitionStyle.SMOOTH,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val volume: Float = 1.0f,
) {
    fun resolvedEndMs(trackDurationMs: Long): Long {
        val safeDur = trackDurationMs.coerceAtLeast(1_000L)
        return if (endMs <= startMs || endMs > safeDur) safeDur else endMs
    }

    fun effectivePlayMs(trackDurationMs: Long): Long {
        val safeStart = startMs.coerceIn(0L, (trackDurationMs - 1_000L).coerceAtLeast(0L))
        val safeEnd = resolvedEndMs(trackDurationMs)
        val raw = (safeEnd - safeStart).coerceAtLeast(1_000L)
        return (raw / speed.coerceIn(0.5f, 2.0f)).toLong().coerceAtLeast(1_000L)
    }
}

data class ScheduledRemixClip(
    val index: Int,
    val clip: RemixClip,
    val track: Track,
    val resolvedStartMs: Long,
    val resolvedEndMs: Long,
    val playDurationMs: Long,
    val timelineStartMs: Long,
    val timelineEndMs: Long,
    val overlapNextMs: Long,
)

data class RemixProject(
    val id: String,
    val name: String,
    val clips: List<RemixClip> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun buildSchedule(trackMap: Map<Long, Track>): List<ScheduledRemixClip> {
        val valid = clips.mapNotNull { clip ->
            val track = trackMap[clip.trackId] ?: return@mapNotNull null
            clip to track
        }
        if (valid.isEmpty()) return emptyList()

        val playDurations = valid.map { (clip, track) -> clip.effectivePlayMs(track.durationMs) }
        val result = ArrayList<ScheduledRemixClip>(valid.size)
        var cursor = 0L

        for (i in valid.indices) {
            val (clip, track) = valid[i]
            val dur = playDurations[i]
            val safeStart = clip.startMs.coerceIn(0L, (track.durationMs - 1_000L).coerceAtLeast(0L))
            val safeEnd = clip.resolvedEndMs(track.durationMs)
            val overlap = if (i < valid.lastIndex) {
                val maxAllowed = minOf(dur, playDurations[i + 1]) / 2L
                clip.crossfadeNextMs.coerceIn(0L, maxAllowed.coerceAtMost(16_000L))
            } else {
                0L
            }
            val start = cursor
            val end = start + dur
            result += ScheduledRemixClip(
                index = i,
                clip = clip,
                track = track,
                resolvedStartMs = safeStart,
                resolvedEndMs = safeEnd,
                playDurationMs = dur,
                timelineStartMs = start,
                timelineEndMs = end,
                overlapNextMs = overlap,
            )
            cursor = (end - overlap).coerceAtLeast(start + 500L)
        }
        return result
    }

    fun totalDurationMs(trackMap: Map<Long, Track>): Long =
        buildSchedule(trackMap).lastOrNull()?.timelineEndMs ?: 0L
}
