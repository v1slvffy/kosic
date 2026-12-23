package com.kosic.app.backend.data

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.kosic.app.R
import com.kosic.app.backend.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Reads the device's offline music library from Android MediaStore.
 */
class MusicRepository(private val context: Context) {

    suspend fun loadTracks(): List<Track> = withContext(Dispatchers.IO) {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.MIME_TYPE)
            @Suppress("DEPRECATION")
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.BITRATE)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val unknownArtist = context.getString(R.string.unknown_artist)
        val unknownAlbum = context.getString(R.string.unknown_album)
        val unknownFolder = context.getString(R.string.unknown_folder)
        val fallbackAudioTitle = context.getString(R.string.fallback_audio_title)

        val tracks = mutableListOf<Track>()
        context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dateAddedCol = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val yearCol = c.getColumnIndex(MediaStore.Audio.Media.YEAR)
            val trackCol = c.getColumnIndex(MediaStore.Audio.Media.TRACK)
            val mimeCol = c.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            @Suppress("DEPRECATION")
            val dataCol = c.getColumnIndex(MediaStore.Audio.Media.DATA)
            val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else -1
            val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.Audio.Media.BITRATE)
            } else -1

            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val uri = Uri.withAppendedPath(collection, id.toString())
                val rawTitle = c.getString(titleCol)
                val rawArtist = c.getString(artistCol)
                val rawAlbum = c.getString(albumCol)
                val title = rawTitle?.takeUnless { it.isBlank() || it == "<unknown>" }
                val artist = rawArtist?.takeUnless { it.isBlank() || it == "<unknown>" }
                val album = rawAlbum?.takeUnless { it.isBlank() || it == "<unknown>" }
                val duration = c.getLong(durationCol)
                val dateAdded = if (dateAddedCol >= 0) c.getLong(dateAddedCol) else 0L
                val year = if (yearCol >= 0) c.getInt(yearCol) else 0
                val trackNum = if (trackCol >= 0) c.getInt(trackCol) % 1000 else 0
                val mime = if (mimeCol >= 0) c.getString(mimeCol).orEmpty() else ""
                val filePath = if (dataCol >= 0) c.getString(dataCol).orEmpty() else ""
                val relPath = if (relPathCol >= 0) c.getString(relPathCol).orEmpty() else ""
                val bitrate = if (bitrateCol >= 0) c.getInt(bitrateCol) else 0

                val folderName = resolveFolderName(relPath, filePath, unknownFolder)
                val fallbackTitle = Uri.parse(uri.toString()).lastPathSegment ?: fallbackAudioTitle

                tracks += Track(
                    id = id,
                    uri = uri.toString(),
                    title = title ?: fallbackTitle,
                    artist = artist ?: unknownArtist,
                    album = album ?: unknownAlbum,
                    albumId = c.getLong(albumIdCol),
                    durationMs = duration,
                    dateAdded = dateAdded,
                    year = year,
                    trackNumber = trackNum,
                    folderName = folderName,
                    filePath = filePath,
                    mimeType = mime,
                    bitrate = bitrate,
                )
            }
        }
        tracks
    }

    private fun resolveFolderName(relPath: String, filePath: String, fallback: String): String {
        val fromRel = relPath.trim('/').substringAfterLast('/', "").trim()
        if (fromRel.isNotBlank()) return fromRel
        val parent = if (filePath.isNotBlank()) File(filePath).parentFile?.name else null
        return parent?.takeIf { it.isNotBlank() } ?: fallback
    }
}
