package com.example.planarm.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Satu lagu di dalam daftar putar buatan pengguna (urutan mengikuti [id]). */
@Entity(tableName = "playlist_songs")
data class PlaylistSongEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val songId: String,
    val title: String,
    val artist: String,
    val duration: String,
    val thumbUrl: String,
    val uploaderUrl: String? = null,
    val serviceId: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)
