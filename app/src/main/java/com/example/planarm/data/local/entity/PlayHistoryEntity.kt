package com.example.planarm.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "play_history")
data class PlayHistoryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val duration: String,
    val thumbUrl: String,
    val coverColorHex: String? = null,
    val playedAt: Long = System.currentTimeMillis()
)
