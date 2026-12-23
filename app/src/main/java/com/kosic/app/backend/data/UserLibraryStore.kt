package com.kosic.app.backend.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Atomic file-backed offline store for [UserLibrarySnapshot].
 */
class UserLibraryStore(context: Context) {

    private val storeFile = File(context.filesDir, "kosic_user_library.json")

    suspend fun load(): UserLibrarySnapshot = withContext(Dispatchers.IO) {
        if (!storeFile.exists()) return@withContext UserLibrarySnapshot()
        runCatching { UserLibrarySerializer.decode(storeFile.readText()) }
            .getOrElse { UserLibrarySnapshot() }
    }

    suspend fun save(snapshot: UserLibrarySnapshot) = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = UserLibrarySerializer.encode(snapshot)
            val tmp = File(storeFile.parentFile, "${storeFile.name}.tmp")
            tmp.writeText(encoded)
            if (!tmp.renameTo(storeFile)) {
                storeFile.writeText(encoded)
                tmp.delete()
            }
        }
    }
}
