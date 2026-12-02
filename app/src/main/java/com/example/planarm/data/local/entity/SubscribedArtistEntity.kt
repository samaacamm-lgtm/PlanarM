package com.example.planarm.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "subscribed_artists")
data class SubscribedArtistEntity(
    @PrimaryKey val channelUrl: String,
    val serviceId: Int = 0,
    val name: String,
    val avatarUrl: String? = null,
    val subscriberCountText: String? = null,
    val subscribedAt: Long = System.currentTimeMillis()
)
