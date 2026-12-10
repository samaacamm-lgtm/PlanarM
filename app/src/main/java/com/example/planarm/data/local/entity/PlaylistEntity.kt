package com.example.planarm.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Daftar putar buatan pengguna. */
@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
