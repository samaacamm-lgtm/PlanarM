package com.example.planarm.ui.main

import com.example.planarm.ui.data.DummySong

data class MainUiState(
    val selectedCategory: String = "Semua",
    val searchQuery: String = "",
    val searchResults: List<DummySong> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null
)
