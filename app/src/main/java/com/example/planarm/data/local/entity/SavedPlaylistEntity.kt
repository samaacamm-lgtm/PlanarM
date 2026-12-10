package com.example.planarm.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Album atau daftar putar YouTube yang disimpan pengguna ke koleksinya. */
@Entity(tableName = "saved_playlists")
data class SavedPlaylistEntity(
    @PrimaryKey val playlistUrl: String,
    val serviceId: Int = 0,
    val title: String,
    val uploaderName: String? = null,
    val thumbnailUrl: String? = null,
    val isAlbum: Boolean = false,
    val savedAt: Long = System.currentTimeMillis()
)
