package com.example.planarm.data.model

import com.example.planarm.ui.data.DummySong

sealed class SearchResultItem {
    data class Song(
        val song: DummySong
    ) : SearchResultItem()

    data class Artist(
        val id: String,
        val name: String,
        val subscriberCountText: String? = null,
        val avatarUrl: String? = null,
        val channelUrl: String
    ) : SearchResultItem()

    data class Playlist(
        val id: String,
        val title: String,
        val songCountText: String? = null,
        val uploaderName: String? = null,
        val thumbnailUrl: String? = null,
        val playlistUrl: String
    ) : SearchResultItem()
}
