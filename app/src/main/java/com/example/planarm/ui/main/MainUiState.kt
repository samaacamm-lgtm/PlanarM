package com.example.planarm.ui.main

import com.example.planarm.data.model.ArtistDetail
import com.example.planarm.data.model.PlaylistDetail
import com.example.planarm.data.model.SearchResultItem
import com.example.planarm.ui.data.DummySong

data class MainUiState(
    val selectedCategory: String = "Semua",
    val searchQuery: String = "",
    val searchResults: List<SearchResultItem> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val categoryRecommendations: Map<String, List<DummySong>> = emptyMap(),
    val isLoadingCategory: Boolean = false,
    val selectedArtistDetail: ArtistDetail? = null,
    val isArtistScreenOpen: Boolean = false,
    val selectedPlaylistDetail: PlaylistDetail? = null,
    /** Rekomendasi yang disesuaikan dengan lagu yang disukai (kosong kalau belum ada selera). */
    val personalizedRecommendations: List<DummySong> = emptyList(),
    /** Penjelasan singkat dasar rekomendasi, mis. "Disesuaikan dengan lagu Jepang yang kamu sukai". */
    val personalizedLabel: String? = null,
    val isLoadingPersonalized: Boolean = false
)
