package com.example.planarm.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.planarm.ui.theme.PlanarBackground
import com.example.planarm.ui.theme.PlanarMTheme
import com.example.planarm.ui.theme.PlanarTextPrimary
import com.example.planarm.ui.theme.PlanarTextSecondary

@Composable
fun CollectionScreen(
    viewModel: MainViewModel,
    onTabSelected: (NavigationTab) -> Unit = {},
    onOpenNowPlaying: () -> Unit = {}
) {
    val likedSongs by viewModel.likedSongs.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()

    CollectionScreenContent(
        likedSongs = likedSongs,
        playbackState = playbackState,
        onSongClick = { song -> viewModel.playSong(song, likedSongs) },
        onPlayPauseClick = { viewModel.togglePlayPause() },
        onOpenNowPlaying = onOpenNowPlaying,
        onTabSelected = onTabSelected
    )
}

@Composable
fun CollectionScreenContent(
    likedSongs: List<DummySong>,
    playbackState: PlaybackState,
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
                    selectedTab = NavigationTab.KOLEKSI,
                    onTabSelected = onTabSelected
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            Text(
                text = "Koleksi Saya",
                color = PlanarTextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 20.dp)
            )

            if (likedSongs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Text(
                            text = "Belum ada lagu disukai",
                            color = PlanarTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Tandai lagu favoritmu dengan menekan ikon hati di layar Sedang Diputar",
                            color = PlanarTextSecondary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(likedSongs) { song ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSongClick(song) }
                                .padding(vertical = 8.dp)
                                .semantics { contentDescription = "${song.title} oleh ${song.artist}" },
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
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
fun CollectionScreenPreview() {
    PlanarMTheme {
        CollectionScreenContent(
            likedSongs = DummyData.recommendations,
            playbackState = PlaybackState(currentSong = DummyData.currentPlaying),
            onSongClick = {},
            onPlayPauseClick = {},
            onOpenNowPlaying = {},
            onTabSelected = {}
        )
    }
}
