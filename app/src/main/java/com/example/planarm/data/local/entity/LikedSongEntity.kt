package com.example.planarm.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "liked_songs")
data class LikedSongEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val duration: String,
    val thumbUrl: String,
    val coverColorHex: String? = null,
    val uploaderUrl: String? = null,
    val serviceId: Int = 0,
    val likedAt: Long = System.currentTimeMillis()
)
