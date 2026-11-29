package com.example.planarm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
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
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    viewModel: MainViewModel,
    onCloseClick: () -> Unit = {}
) {
    val playbackState by viewModel.playbackState.collectAsState()
    val currentSong = playbackState.currentSong ?: DummyData.currentPlaying
    val isLikedFlow = remember(currentSong.id) { viewModel.isSongLiked(currentSong.id) }
    val isLiked by isLikedFlow.collectAsState()

    var showLyricsSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }

    NowPlayingScreenContent(
        song = currentSong,
        playbackState = playbackState,
        isLiked = isLiked,
        onCloseClick = onCloseClick,
        onLikeToggle = { viewModel.toggleLikeSong(currentSong) },
        onPreviousClick = { viewModel.skipPrevious() },
        onPlayPauseClick = { viewModel.togglePlayPause() },
        onNextClick = { viewModel.skipNext() },
        onSeek = { positionMs -> viewModel.seekTo(positionMs) },
        onLyricsClick = { showLyricsSheet = true },
        onQueueClick = { showQueueSheet = true }
    )

    // Lyrics Bottom Sheet
    if (showLyricsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLyricsSheet = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = PlanarSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Lirik Lagu",
                    color = PlanarTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Lirik belum tersedia",
                    color = PlanarTextSecondary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    // Queue Bottom Sheet
    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = PlanarSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Text(
                    text = "Antrean Lagu",
                    color = PlanarTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                val queueList = playbackState.queue.ifEmpty { DummyData.recommendations }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                ) {
                    items(queueList) { queueSong ->
                        val isCurrent = queueSong.id == currentSong.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.playSong(queueSong)
                                    showQueueSheet = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoverPlaceholder(
                                color = queueSong.coverColor,
                                size = 44.dp,
                                cornerRadius = 8.dp,
                                imageUrl = queueSong.thumbUrl
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = queueSong.title,
                                    color = if (isCurrent) PlanarAccent else PlanarTextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = queueSong.artist,
                                    color = PlanarTextSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = queueSong.duration,
                                color = PlanarTextSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NowPlayingScreenContent(
    song: DummySong,
    playbackState: PlaybackState,
    isLiked: Boolean,
    onCloseClick: () -> Unit,
    onLikeToggle: () -> Unit,
    onPreviousClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onSeek: (Long) -> Unit,
    onLyricsClick: () -> Unit,
    onQueueClick: () -> Unit
) {
    Scaffold(
        containerColor = PlanarBackground
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Top Header: Close Button & Screen Title
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = onCloseClick,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Tutup layar sedang diputar",
                        tint = PlanarTextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Text(
                    text = "Sedang diputar",
                    color = PlanarTextSecondary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Large Cover Art Placeholder (310dp)
            CoverPlaceholder(
                color = song.coverColor,
                size = 310.dp,
                cornerRadius = 16.dp,
                showVinylCenter = true,
                imageUrl = song.thumbUrl
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Song Info (Title + Artist) + Like Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = song.title,
                        color = PlanarTextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = song.artist,
                        color = PlanarTextSecondary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onLikeToggle,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isLiked) "Hapus dari lagu disukai" else "Sukai lagu ini",
                        tint = if (isLiked) PlanarAccent else PlanarTextSecondary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Progress Bar & Time Labels
            val durationMs = if (playbackState.durationMs > 0L) playbackState.durationMs else 222000L
            val currentPosMs = playbackState.currentPositionMs.coerceAtMost(durationMs)
            val sliderValue = (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Slider(
                    value = sliderValue,
                    onValueChange = { percent ->
                        onSeek((percent * durationMs).toLong())
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = SliderDefaults.colors(
                        thumbColor = PlanarAccent,
                        activeTrackColor = PlanarAccent,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatTime(currentPosMs),
                        color = PlanarTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = formatTime(durationMs),
                        color = PlanarTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Playback Controls Row (Previous, Play/Pause, Next)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPreviousClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Lagu sebelumnya",
                        tint = PlanarTextPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }

                IconButton(
                    onClick = onPlayPauseClick,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(PlanarAccent)
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Jeda" else "Putar",
                        tint = PlanarOnAccent,
                        modifier = Modifier.size(36.dp)
                    )
                }

                IconButton(
                    onClick = onNextClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Lagu berikutnya",
                        tint = PlanarTextPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(36.dp))

            // Pill Action Buttons (Lirik & Antrean)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(PlanarSurface)
                        .clickable(
                            role = Role.Button,
                            onClick = onLyricsClick
                        )
                        .semantics { contentDescription = "Tampilkan Lirik" },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Lirik",
                        color = PlanarTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(PlanarSurface)
                        .clickable(
                            role = Role.Button,
                            onClick = onQueueClick
                        )
                        .semantics { contentDescription = "Tampilkan Antrean" },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Antrean",
                        color = PlanarTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
fun NowPlayingScreenPreview() {
    PlanarMTheme {
        NowPlayingScreenContent(
            song = DummyData.currentPlaying,
            playbackState = PlaybackState(isPlaying = true, currentPositionMs = 92000L, durationMs = 222000L),
            isLiked = true,
            onCloseClick = {},
            onLikeToggle = {},
            onPreviousClick = {},
            onPlayPauseClick = {},
            onNextClick = {},
            onSeek = {},
            onLyricsClick = {},
            onQueueClick = {}
        )
    }
}
