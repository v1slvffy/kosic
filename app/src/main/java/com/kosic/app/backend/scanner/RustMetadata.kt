package com.kosic.app.backend.scanner

import org.json.JSONObject

data class RustTrackInfo(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val durationMs: Long = 0L,
    val sampleRate: Int = 0,
    val channels: Int = 0,
    val bitDepth: Int = 0,
    val lyrics: String? = null,
    val coverLen: Int = 0,
) {
    val hiResBadge: String?
        get() {
            if (sampleRate <= 0 && bitDepth <= 0) return null
            val parts = mutableListOf<String>()
            if (bitDepth > 0) parts += "${bitDepth}-bit"
            if (sampleRate > 0) {
                val khz = sampleRate / 1000.0
                parts += if (sampleRate % 1000 == 0) {
                    "${sampleRate / 1000} kHz"
                } else {
                    "%.1f kHz".format(khz)
                }
            }
            return parts.joinToString(" · ")
        }
}

/**
 * Kotlin JNI bridge to `rust-core` (`lofty`) metadata, hi-res audio properties,
 * embedded cover art, and embedded lyrics parser.
 */
object RustMetadata {

    val isAvailable: Boolean = runCatching {
        System.loadLibrary("rust_core")
        true
    }.getOrDefault(false)

    @JvmStatic
    private external fun nativeParsePath(path: String): String?

    @JvmStatic
    private external fun nativeReadCover(path: String): ByteArray?

    fun parse(path: String): RustTrackInfo? {
        if (!isAvailable || path.isBlank()) return null
        val raw = runCatching { nativeParsePath(path) }.getOrNull() ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            RustTrackInfo(
                title = obj.optString("title").takeIf { it.isNotBlank() && it != "null" },
                artist = obj.optString("artist").takeIf { it.isNotBlank() && it != "null" },
                album = obj.optString("album").takeIf { it.isNotBlank() && it != "null" },
                durationMs = obj.optLong("duration_ms", 0L),
                sampleRate = obj.optInt("sample_rate", 0),
                channels = obj.optInt("channels", 0),
                bitDepth = obj.optInt("bit_depth", 0),
                lyrics = obj.optString("lyrics").takeIf { it.isNotBlank() && it != "null" },
                coverLen = obj.optInt("cover_len", 0),
            )
        }.getOrNull()
    }

    fun readCoverBytes(path: String): ByteArray? {
        if (!isAvailable || path.isBlank()) return null
        return runCatching { nativeReadCover(path) }.getOrNull()?.takeIf { it.isNotEmpty() }
    }
}
