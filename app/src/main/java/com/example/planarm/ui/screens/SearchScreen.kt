package com.example.planarm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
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
import com.example.planarm.data.model.SearchResultItem
import com.example.planarm.ui.components.CoverPlaceholder
import com.example.planarm.ui.components.MoodChip
import com.example.planarm.ui.data.DummyData
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.data.GenreTile
import com.example.planarm.ui.library.SongOptionsSheet
import com.example.planarm.ui.main.MainViewModel
import com.example.planarm.ui.theme.CoverBlue
import com.example.planarm.ui.theme.CoverPurple
import com.example.planarm.ui.theme.LocalHazeState
import com.example.planarm.ui.theme.PlanarAccent
import com.example.planarm.ui.theme.PlanarBackground
import com.example.planarm.ui.theme.PlanarDimens
import com.example.planarm.ui.theme.PlanarMTheme
import com.example.planarm.ui.theme.PlanarSurface
import com.example.planarm.ui.theme.PlanarTextPrimary
import com.example.planarm.ui.theme.PlanarTextSecondary
import dev.chrisbanes.haze.hazeSource

private enum class SearchFilter(val label: String) {
    ALL("Semua"),
    SONGS("Lagu"),
    ARTISTS("Artis"),
    PLAYLISTS("Album")
}

@Composable
fun SearchScreen(
    viewModel: MainViewModel,
    onOpenArtist: (serviceId: Int, channelUrl: String, artistName: String, avatarUrl: String?, subscriberText: String?) -> Unit = { _, _, _, _, _ -> },
    onOpenPlaylist: (SearchResultItem.Playlist) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()

    SearchScreenContent(
        searchQuery = uiState.searchQuery,
        isSearching = uiState.isSearching,
        searchError = uiState.searchError,
        searchResults = uiState.searchResults,
        recentSearches = recentSearches,
        onQueryChange = { query -> viewModel.onSearchQueryChange(query) },
        onSearchSubmit = { viewModel.performSearch(uiState.searchQuery) },
        onGenreClick = { genre -> viewModel.onSearchQueryChange(genre.name) },
        onRecentSearchClick = { query -> viewModel.onSearchQueryChange(query) },
        onRemoveRecentSearch = { query -> viewModel.removeRecentSearch(query) },
        // Satu lagu saja di antrean: setelah selesai, lanjut ke lagu acak yang berhubungan
        // dengan lagu itu (bukan lagu yang sama dan bukan hasil pencarian berikutnya).
        onSongClick = { song -> viewModel.playSong(song, listOf(song)) },
        onSongArtistClick = { song ->
            val url = song.uploaderUrl
            if (!url.isNullOrBlank()) {
                onOpenArtist(song.serviceId, url, song.artist, null, null)
            }
        },
        onArtistClick = { artist ->
            onOpenArtist(
                0,
                artist.channelUrl,
                artist.name,
                artist.avatarUrl,
                artist.subscriberCountText
            )
        },
        onPlaylistClick = onOpenPlaylist
    )
}

@Composable
fun SearchScreenContent(
    searchQuery: String,
    isSearching: Boolean,
    searchError: String?,
    searchResults: List<SearchResultItem>,
    recentSearches: List<String>,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onGenreClick: (GenreTile) -> Unit,
    onRecentSearchClick: (String) -> Unit,
    onRemoveRecentSearch: (String) -> Unit,
    onSongClick: (DummySong) -> Unit,
    onSongArtistClick: (DummySong) -> Unit = {},
    onArtistClick: (SearchResultItem.Artist) -> Unit = {},
    onPlaylistClick: (SearchResultItem.Playlist) -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val dismissKeyboard = {
        focusManager.clearFocus()
        keyboardController?.hide()
    }
    val hazeState = LocalHazeState.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var selectedFilter by remember { mutableStateOf(SearchFilter.ALL) }

    val filteredResults = remember(searchResults, selectedFilter) {
        when (selectedFilter) {
            SearchFilter.ALL -> searchResults
            SearchFilter.SONGS -> searchResults.filterIsInstance<SearchResultItem.Song>()
            SearchFilter.ARTISTS -> searchResults.filterIsInstance<SearchResultItem.Artist>()
            SearchFilter.PLAYLISTS -> searchResults.filterIsInstance<SearchResultItem.Playlist>()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PlanarBackground)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { dismissKeyboard() }
            .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier),
        contentPadding = PaddingValues(
            start = PlanarDimens.ScreenPadding,
            end = PlanarDimens.ScreenPadding,
            top = statusBarTop + 16.dp,
            bottom = PlanarDimens.ScrollBottomContentPadding
        )
    ) {
        item {
            Text(
                text = "Cari",
                color = PlanarTextPrimary,
                fontSize = 40.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }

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
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = PlanarSurface,
                    unfocusedContainerColor = PlanarSurface,
                    focusedBorderColor = Color.White.copy(alpha = 0.16f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.10f),
                    focusedTextColor = PlanarTextPrimary,
                    unfocusedTextColor = PlanarTextPrimary
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        dismissKeyboard()
                        onSearchSubmit()
                    }
                )
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        if (searchQuery.trim().isNotEmpty()) {
            // Filter Chips: Semua, Lagu, Artis
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    items(SearchFilter.entries) { filter ->
                        MoodChip(
                            label = filter.label,
                            isSelected = filter == selectedFilter,
                            onClick = { selectedFilter = filter }
                        )
                    }
                }
            }

            when {
                isSearching -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = PlanarAccent)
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

                filteredResults.isEmpty() -> {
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
                    items(filteredResults) { item ->
                        when (item) {
                            is SearchResultItem.Song -> {
                                val song = item.song
                                val hasArtistLink = true
                                var showMenu by remember { mutableStateOf(false) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            dismissKeyboard()
                                            onSongClick(song)
                                        }
                                        .padding(vertical = 8.dp)
                                        .semantics {
                                            contentDescription = "${song.title} oleh ${song.artist}, durasi ${song.duration}"
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CoverPlaceholder(
                                        color = song.coverColor,
                                        size = 52.dp,
                                        cornerRadius = PlanarDimens.ListCoverRadius,
                                        imageUrl = song.thumbUrl,
                                        contentDescription = "Sampul ${song.title}"
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            color = PlanarTextPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = song.artist,
                                            color = if (hasArtistLink) PlanarAccent.copy(alpha = 0.90f) else PlanarTextSecondary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.then(
                                                if (hasArtistLink) {
                                                    Modifier.clickable {
                                                        dismissKeyboard()
                                                        onSongArtistClick(song)
                                                    }
                                                } else {
                                                    Modifier
                                                }
                                            )
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = song.duration,
                                        color = PlanarTextSecondary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    IconButton(
                                        onClick = { showMenu = true },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = "Opsi untuk ${song.title}",
                                            tint = PlanarTextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                if (showMenu) {
                                    SongOptionsSheet(song = song, onDismiss = { showMenu = false })
                                }
                            }

                            is SearchResultItem.Artist -> {
                                val hasChannelUrl = true
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = hasChannelUrl) {
                                            dismissKeyboard()
                                            onArtistClick(item)
                                        }
                                        .padding(vertical = 8.dp)
                                        .semantics { contentDescription = "Artis ${item.name}" },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CoverPlaceholder(
                                        color = CoverPurple,
                                        size = 52.dp,
                                        cornerRadius = 26.dp,
                                        imageUrl = item.avatarUrl,
                                        contentDescription = "Foto ${item.name}",
                                        modifier = Modifier.clip(CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            color = PlanarTextPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.subscriberCountText ?: "Artis",
                                            color = PlanarTextSecondary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            is SearchResultItem.Playlist -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            dismissKeyboard()
                                            onPlaylistClick(item)
                                        }
                                        .padding(vertical = 8.dp)
                                        .semantics { contentDescription = "Playlist ${item.title}" },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CoverPlaceholder(
                                        color = CoverBlue,
                                        size = 52.dp,
                                        cornerRadius = PlanarDimens.ListCoverRadius,
                                        imageUrl = item.thumbnailUrl,
                                        contentDescription = "Sampul ${item.title}"
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            color = PlanarTextPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.songCountText ?: item.uploaderName ?: "Daftar Putar",
                                            color = PlanarTextSecondary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Jelajahi genre",
                    color = PlanarTextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(bottom = 14.dp)
                )

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(PlanarDimens.GridSpacing),
                    verticalArrangement = Arrangement.spacedBy(PlanarDimens.GridSpacing),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(292.dp),
                    userScrollEnabled = false
                ) {
                    items(DummyData.genres) { genre ->
                        GenreTileItem(
                            genre = genre,
                            onClick = {
                                dismissKeyboard()
                                onGenreClick(genre)
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))
            }

            if (recentSearches.isNotEmpty()) {
                item {
                    Text(
                        text = "Pencarian terakhir",
                        color = PlanarTextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                items(recentSearches) { searchItem ->
                    RecentSearchListItem(
                        title = searchItem,
                        onClick = {
                            dismissKeyboard()
                            onRecentSearchClick(searchItem)
                        },
                        onRemoveClick = { onRemoveRecentSearch(searchItem) }
                    )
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
            .clip(RoundedCornerShape(PlanarDimens.GridCoverRadius))
            .background(genre.color)
            .clickable(
                role = Role.Button,
                onClick = onClick
            )
            .padding(14.dp)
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
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10, widthDp = 390, heightDp = 844)
@Composable
private fun SearchScreenPreview() {
    PlanarMTheme(liquidGlassEnabled = false) {
        SearchScreenContent(
            searchQuery = "",
            isSearching = false,
            searchError = null,
            searchResults = emptyList(),
            recentSearches = DummyData.recentSearches,
            onQueryChange = {},
            onSearchSubmit = {},
            onGenreClick = {},
            onRecentSearchClick = {},
            onRemoveRecentSearch = {},
            onSongClick = {}
        )
    }
}
