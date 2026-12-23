package com.kosic.app.backend.model

import androidx.annotation.StringRes
import com.kosic.app.R

/**
 * One offline audio file discovered on the device via MediaStore.
 */
data class Track(
    val id: Long,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val dateAdded: Long = 0L,
    val year: Int = 0,
    val trackNumber: Int = 0,
    val folderName: String = "",
    val filePath: String = "",
    val mimeType: String = "",
    val bitrate: Int = 0,
) {
    val formatLabel: String
        get() {
            val subtype = mimeType.substringAfter('/', "").uppercase()
            val codec = when {
                subtype.contains("MPEG") || subtype == "MP3" -> "MP3"
                subtype.contains("FLAC") -> "FLAC"
                subtype.contains("MP4") || subtype.contains("AAC") || subtype.contains("M4A") -> "AAC"
                subtype.contains("OGG") || subtype.contains("VORBIS") -> "OGG"
                subtype.contains("OPUS") -> "OPUS"
                subtype.contains("WAV") -> "WAV"
                subtype.isNotBlank() -> subtype.take(6)
                else -> "AUDIO"
            }
            val kbps = if (bitrate > 0) " · ${bitrate / 1000} kbps" else ""
            return "$codec$kbps"
        }
}

data class AlbumSummary(
    val albumId: Long,
    val name: String,
    val artist: String,
    val year: Int,
    val newestDateAdded: Long,
    val tracks: List<Track>,
)

data class ArtistSummary(
    val name: String,
    val representativeAlbumId: Long,
    val tracks: List<Track>,
)

data class FolderSummary(
    val name: String,
    val representativeAlbumId: Long,
    val tracks: List<Track>,
)

data class LyricsLine(
    val timeMs: Long,
    val text: String,
)

enum class SortOrder(@StringRes val labelRes: Int) {
    TITLE(R.string.sort_title),
    ARTIST(R.string.sort_artist),
    NEWEST(R.string.sort_newest),
    DURATION(R.string.sort_duration),
}

enum class LibraryTab(@StringRes val labelRes: Int) {
    SONGS(R.string.tab_songs),
    ALBUMS(R.string.tab_albums),
    ARTISTS(R.string.tab_artists),
    FOLDERS(R.string.tab_folders),
}
