package com.kosic.app.backend.data

import com.kosic.app.backend.model.LyricsLine
import com.kosic.app.backend.model.Track
import com.kosic.app.backend.scanner.RustMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Loads synchronized offline .lrc lyrics placed alongside an audio file,
 * falling back to embedded audio tag lyrics parsed natively by Rust (`lofty`).
 */
object LyricsLoader {

    private val timestampRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

    suspend fun loadForTrack(track: Track): List<LyricsLine> = withContext(Dispatchers.IO) {
        if (track.filePath.isBlank()) return@withContext emptyList()
        val audioFile = File(track.filePath)
        val parent = audioFile.parentFile
        if (parent != null) {
            val baseName = audioFile.nameWithoutExtension
            val candidates = listOf(
                File(parent, "$baseName.lrc"),
                File(parent, "$baseName.LRC"),
            )
            val lrcFile = candidates.firstOrNull { it.exists() && it.canRead() }
            if (lrcFile != null) {
                val parsed = runCatching { parseLrc(lrcFile.readText()) }.getOrDefault(emptyList())
                if (parsed.isNotEmpty()) return@withContext parsed
            }
        }

        val embedded = RustMetadata.parse(track.filePath)?.lyrics
        if (!embedded.isNullOrBlank()) {
            val synced = parseLrc(embedded)
            if (synced.isNotEmpty()) return@withContext synced
            return@withContext embedded
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapIndexed { idx, text -> LyricsLine(timeMs = idx * 3_000L, text = text) }
                .toList()
        }

        emptyList()
    }

    fun parseLrc(raw: String): List<LyricsLine> {
        val result = mutableListOf<LyricsLine>()
        raw.lineSequence().forEach { line ->
            val matches = timestampRegex.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = line.replace(timestampRegex, "").trim()
            if (text.isBlank()) return@forEach
            matches.forEach { m ->
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val fracStr = m.groupValues[3]
                val ms = when (fracStr.length) {
                    1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                    3 -> fracStr.toLongOrNull() ?: 0L
                    else -> 0L
                }
                val timeMs = (min * 60_000L) + (sec * 1_000L) + ms
                result += LyricsLine(timeMs = timeMs, text = text)
            }
        }
        return result.sortedBy { it.timeMs }
    }
}
