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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.planarm.player.PlaybackState
import com.example.planarm.ui.components.CoverPlaceholder
import com.example.planarm.ui.components.MiniPlayerBar
import com.example.planarm.ui.components.NavigationTab
import com.example.planarm.ui.components.PlanarBottomNavigation
import com.example.planarm.ui.data.DummyData
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.main.MainViewModel
import com.example.planarm.ui.theme.PlanarAccent
import com.example.planarm.ui.theme.PlanarBackground
import com.example.planarm.ui.theme.PlanarMTheme
import com.example.planarm.ui.theme.PlanarOnAccent
import com.example.planarm.ui.theme.PlanarSurface
import com.example.planarm.ui.theme.PlanarTextPrimary
import com.example.planarm.ui.theme.PlanarTextSecondary

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onTabSelected: (NavigationTab) -> Unit = {},
    onOpenNowPlaying: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
    val playHistory by viewModel.playHistory.collectAsState()

    val filteredRecommendations = viewModel.getFilteredRecommendations(uiState.selectedCategory)
    val greetingText = viewModel.getGreeting()

    HomeScreenContent(
        greetingText = greetingText,
        selectedCategory = uiState.selectedCategory,
        categories = DummyData.categories,
        recentlyPlayed = playHistory,
        recommendations = filteredRecommendations,
        playbackState = playbackState,
        onCategoryClick = { category -> viewModel.onCategorySelected(category) },
        onSongClick = { song -> viewModel.playSong(song, filteredRecommendations) },
        onPlayPauseClick = { viewModel.togglePlayPause() },
        onOpenNowPlaying = onOpenNowPlaying,
        onTabSelected = onTabSelected
    )
}

@Composable
fun HomeScreenContent(
    greetingText: String,
    selectedCategory: String,
    categories: List<String>,
    recentlyPlayed: List<DummySong>,
    recommendations: List<DummySong>,
    playbackState: PlaybackState,
    onCategoryClick: (String) -> Unit,
    onSongClick: (DummySong) -> Unit,
    onPlayPauseClick: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onTabSelected: (NavigationTab) -> Unit
) {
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
                    selectedTab = NavigationTab.BERANDA,
                    onTabSelected = onTabSelected
                )
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            // Header: Dynamic Greeting & Title
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp)
                ) {
                    Text(
                        text = greetingText,
                        color = PlanarTextSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Mau dengar apa hari ini?",
                        color = PlanarTextPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 34.sp
                    )
                }
            }

            // Category Chips Row
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 28.dp)
                ) {
                    items(categories) { category ->
                        val isSelected = category == selectedCategory
                        val chipBackground = if (isSelected) PlanarAccent else PlanarSurface
                        val chipTextColor = if (isSelected) PlanarOnAccent else PlanarTextPrimary

                        Box(
                            modifier = Modifier
                                .height(44.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(chipBackground)
                                .clickable(
                                    role = Role.Button,
                                    onClick = { onCategoryClick(category) }
                                )
                                .padding(horizontal = 20.dp)
                                .semantics { contentDescription = "Kategori $category" },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = category,
                                color = chipTextColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Section 1: Baru Diputar
            if (recentlyPlayed.isNotEmpty()) {
                item {
                    Text(
                        text = "Baru diputar",
                        color = PlanarTextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(bottom = 28.dp, top = 8.dp)
                    ) {
                        items(recentlyPlayed) { song ->
                            RecentlyPlayedCard(
                                song = song,
                                onClick = { onSongClick(song) }
                            )
                        }
                    }
                }
            }

            // Section 2: Rekomendasi Untukmu
            item {
                Text(
                    text = "Rekomendasi untukmu",
                    color = PlanarTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }

            items(recommendations) { song ->
                RecommendationListItem(
                    song = song,
                    onClick = { onSongClick(song) }
                )
            }
        }
    }
}

@Composable
private fun RecentlyPlayedCard(
    song: DummySong,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(104.dp)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Putar ${song.title} oleh ${song.artist}" }
    ) {
        CoverPlaceholder(
            color = song.coverColor,
            size = 104.dp,
            cornerRadius = 12.dp,
            imageUrl = song.thumbUrl
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = song.title,
            color = PlanarTextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = song.artist,
            color = PlanarTextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RecommendationListItem(
    song: DummySong,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .semantics { contentDescription = "${song.title} oleh ${song.artist}, durasi ${song.duration}" },
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverPlaceholder(
            color = song.coverColor,
            size = 56.dp,
            cornerRadius = 12.dp,
            imageUrl = song.thumbUrl
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = song.title,
                color = PlanarTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = song.artist,
                color = PlanarTextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = song.duration,
            color = PlanarTextSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
fun HomeScreenPreview() {
    PlanarMTheme {
        HomeScreenContent(
            greetingText = "Selamat sore",
            selectedCategory = "Semua",
            categories = DummyData.categories,
            recentlyPlayed = DummyData.recentlyPlayed,
            recommendations = DummyData.recommendations,
            playbackState = PlaybackState(currentSong = DummyData.currentPlaying),
            onCategoryClick = {},
            onSongClick = {},
            onPlayPauseClick = {},
            onOpenNowPlaying = {},
            onTabSelected = {}
        )
    }
}
