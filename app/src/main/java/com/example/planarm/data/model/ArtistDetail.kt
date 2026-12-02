package com.example.planarm.data.model

import com.example.planarm.ui.data.DummySong

data class ArtistDetail(
    val id: String = "",
    val serviceId: Int = 0,
    val channelUrl: String = "",
    val name: String = "",
    val subscriberCountText: String? = null,
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val description: String? = null,
    val songs: List<DummySong> = emptyList(),
    val albums: List<SearchResultItem.Playlist> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
) {
    val availableTabs: List<ArtistTab>
        get() = buildList {
            if (songs.isNotEmpty() || isLoading) add(ArtistTab.SONGS)
            if (albums.isNotEmpty()) add(ArtistTab.ALBUMS)
            if (!description.isNullOrBlank()) add(ArtistTab.ABOUT)
            if (isEmpty()) add(ArtistTab.SONGS)
        }
}

enum class ArtistTab(val label: String) {
    SONGS("Lagu"),
    ALBUMS("Album"),
    ABOUT("Tentang")
}
