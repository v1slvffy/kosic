package com.kosic.app.backend.model

data class UserPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<Long>,
    val createdAt: Long,
)

data class LastPlaybackState(
    val trackId: Long,
    val queueTrackIds: List<Long>,
    val positionMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = 0,
)
