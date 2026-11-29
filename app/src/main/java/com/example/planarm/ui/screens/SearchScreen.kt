package com.example.planarm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.planarm.ui.components.CoverPlaceholder
import com.example.planarm.ui.components.MiniPlayerBar
import com.example.planarm.ui.components.NavigationTab
import com.example.planarm.ui.components.PlanarBottomNavigation
import com.example.planarm.ui.data.DummyData
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.data.GenreTile
import com.example.planarm.ui.main.MainViewModel
import com.example.planarm.ui.theme.PlanarBackground
import com.example.planarm.ui.theme.PlanarMTheme
import com.example.planarm.ui.theme.PlanarSurface
import com.example.planarm.ui.theme.PlanarTextPrimary
import com.example.planarm.ui.theme.PlanarTextSecondary

@Composable
fun SearchScreen(
    viewModel: MainViewModel,
    onTabSelected: (NavigationTab) -> Unit = {},
    onOpenNowPlaying: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()

    SearchScreenContent(
        searchQuery = uiState.searchQuery,
        isSearching = uiState.isSearching,
        searchError = uiState.searchError,
        searchResults = uiState.searchResults,
        recentSearches = recentSearches,
        playbackState = playbackState,
        onQueryChange = { query -> viewModel.onSearchQueryChange(query) },
        onSearchSubmit = { viewModel.performSearch(uiState.searchQuery) },
        onGenreClick = { genre -> viewModel.onSearchQueryChange(genre.name) },
        onRecentSearchClick = { query -> viewModel.onSearchQueryChange(query) },
        onRemoveRecentSearch = { query -> viewModel.removeRecentSearch(query) },
        onSongClick = { song -> viewModel.playSong(song, uiState.searchResults) },
        onPlayPauseClick = { viewModel.togglePlayPause() },
        onOpenNowPlaying = onOpenNowPlaying,
        onTabSelected = onTabSelected
    )
}

@Composable
fun SearchScreenContent(
    searchQuery: String,
    isSearching: Boolean,
    searchError: String?,
    searchResults: List<DummySong>,
    recentSearches: List<String>,
    playbackState: com.example.planarm.player.PlaybackState,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onGenreClick: (GenreTile) -> Unit,
    onRecentSearchClick: (String) -> Unit,
    onRemoveRecentSearch: (String) -> Unit,
    onSongClick: (DummySong) -> Unit,
    onPlayPauseClick: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onTabSelected: (NavigationTab) -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current

    Scaffold(
        containerColor = PlanarBackground,
        bottomBar = {
            Column {
                playbackState.currentSong?.let { activeSong ->
                    MiniPlayerBar(
                        song = activeSong,
                        isPlaying = playbackState.isPlaying,
                        isLoading = playbackState.isLoading,
                        onPlayerClick = onOpenNowPlaying,
                        onPlayPauseClick = onPlayPauseClick
                    )
                }
                PlanarBottomNavigation(
                    selectedTab = NavigationTab.CARI,
                    onTabSelected = onTabSelected
                )
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp)
        ) {
            // Screen Title: "Cari"
            item {
                Text(
                    text = "Cari",
                    color = PlanarTextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            // Search TextField (48dp height)
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = "Lagu, artis, atau album",
                            color = PlanarTextSecondary,
                            fontSize = 14.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Ikon Cari",
                            tint = PlanarTextSecondary
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Hapus teks pencarian",
                                    tint = PlanarTextSecondary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = PlanarSurface,
                        unfocusedContainerColor = PlanarSurface,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = PlanarTextPrimary,
                        unfocusedTextColor = PlanarTextPrimary
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboardController?.hide()
                            onSearchSubmit()
                        }
                    )
                )
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Search Results Section (if query is not empty)
            if (searchQuery.trim().isNotEmpty()) {
                when {
                    isSearching -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    searchError != null -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = searchError,
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }

                    searchResults.isEmpty() -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Tidak ada hasil ditemukan",
                                    color = PlanarTextSecondary,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }

                    else -> {
                        items(searchResults) { song ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSongClick(song) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CoverPlaceholder(
                                    color = song.coverColor,
                                    size = 52.dp,
                                    cornerRadius = 8.dp,
                                    imageUrl = song.thumbUrl
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        color = PlanarTextPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = song.artist,
                                        color = PlanarTextSecondary,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = song.duration,
                                    color = PlanarTextSecondary,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            } else {
                // Section 1: "Jelajahi genre"
                item {
                    Text(
                        text = "Jelajahi genre",
                        color = PlanarTextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(288.dp),
                        userScrollEnabled = false
                    ) {
                        items(DummyData.genres) { genre ->
                            GenreTileItem(
                                genre = genre,
                                onClick = { onGenreClick(genre) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                }

                // Section 2: "Pencarian terakhir"
                if (recentSearches.isNotEmpty()) {
                    item {
                        Text(
                            text = "Pencarian terakhir",
                            color = PlanarTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    items(recentSearches) { searchItem ->
                        RecentSearchListItem(
                            title = searchItem,
                            onClick = { onRecentSearchClick(searchItem) },
                            onRemoveClick = { onRemoveRecentSearch(searchItem) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreTileItem(
    genre: GenreTile,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(genre.color)
            .clickable(
                role = Role.Button,
                onClick = onClick
            )
            .padding(12.dp)
            .semantics { contentDescription = "Genre ${genre.name}" },
        contentAlignment = Alignment.BottomStart
    ) {
        Text(
            text = genre.name,
            color = PlanarTextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun RecentSearchListItem(
    title: String,
    onClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Pencarian terakhir: $title" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = PlanarTextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        TextButton(
            onClick = onRemoveClick,
            contentPadding = PaddingValues(horizontal = 8.dp)
        ) {
            Text(
                text = "Hapus",
                color = PlanarTextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
fun SearchScreenPreview() {
    PlanarMTheme {
        SearchScreenContent(
            searchQuery = "",
            isSearching = false,
            searchError = null,
            searchResults = emptyList(),
            recentSearches = DummyData.recentSearches,
            playbackState = com.example.planarm.player.PlaybackState(),
            onQueryChange = {},
            onSearchSubmit = {},
            onGenreClick = {},
            onRecentSearchClick = {},
            onRemoveRecentSearch = {},
            onSongClick = {},
            onPlayPauseClick = {},
            onOpenNowPlaying = {},
            onTabSelected = {}
        )
    }
}
