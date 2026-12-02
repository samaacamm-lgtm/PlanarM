package com.example.planarm.data.model

import com.example.planarm.ui.data.DummySong

data class ArtistChannelData(
    val name: String? = null,
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val subscriberCountText: String? = null,
    val description: String? = null,
    val songs: List<DummySong> = emptyList(),
    val albums: List<SearchResultItem.Playlist> = emptyList(),
    val channelUrl: String? = null
)
