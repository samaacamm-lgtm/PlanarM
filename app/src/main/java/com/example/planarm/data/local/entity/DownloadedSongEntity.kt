package com.example.planarm.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Lagu yang sudah diunduh ke penyimpanan aplikasi dan bisa diputar offline. */
@Entity(tableName = "downloaded_songs")
data class DownloadedSongEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val duration: String,
    val thumbUrl: String,
    val uploaderUrl: String? = null,
    val serviceId: Int = 0,
    val filePath: String,
    val fileSize: Long,
    val downloadedAt: Long = System.currentTimeMillis()
)
