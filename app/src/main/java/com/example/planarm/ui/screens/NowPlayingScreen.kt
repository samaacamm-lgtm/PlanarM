package com.example.planarm.ui.screens

import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.planarm.player.PlaybackState
import com.example.planarm.ui.components.CoverPlaceholder
import com.example.planarm.ui.components.GlassSurface
import com.example.planarm.ui.data.DummyData
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.library.SongLibraryMenuItems
import com.example.planarm.ui.main.MainViewModel
import com.example.planarm.ui.theme.PlanarAccent
import com.example.planarm.ui.theme.PlanarBackground
import com.example.planarm.ui.theme.PlanarDimens
import com.example.planarm.ui.theme.PlanarMTheme
import com.example.planarm.ui.theme.PlanarOnAccent
import com.example.planarm.ui.theme.PlanarSurface
import com.example.planarm.ui.theme.PlanarTextPrimary
import com.example.planarm.ui.theme.PlanarTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    viewModel: MainViewModel,
    onCloseClick: () -> Unit = {},
    onOpenArtist: (DummySong) -> Unit = {},
    coverModifier: Modifier = Modifier
) {
    val playbackState by viewModel.playbackState.collectAsState()
    val currentSong = playbackState.currentSong ?: DummyData.currentPlaying
    val isLikedFlow = remember(currentSong.id) { viewModel.isSongLiked(currentSong.id) }
    val isLiked by isLikedFlow.collectAsState()

    var showLyricsSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }

    val context = LocalContext.current
    var extractedColor by remember(currentSong.id) { mutableStateOf(currentSong.coverColor) }

    LaunchedEffect(currentSong.thumbUrl, currentSong.coverColor) {
        val url = currentSong.thumbUrl
        if (url.isNullOrBlank()) {
            extractedColor = currentSong.coverColor
        } else {
            val dominant = withContext(Dispatchers.IO) {
                try {
                    val loader = ImageLoader(context)
                    val request = ImageRequest.Builder(context)
                        .data(url)
                        .allowHardware(false)
                        .build()
                    val result = loader.execute(request)
                    val bitmap = ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
                    bitmap?.let { bmp ->
                        val palette = Palette.from(bmp).generate()
                        val rgb = palette.getVibrantColor(
                            palette.getDominantColor(currentSong.coverColor.value.toInt())
                        )
                        Color(rgb)
                    }
                } catch (_: Exception) {
                    null
                }
            }
            if (dominant != null) {
                extractedColor = dominant
            }
        }
    }

    NowPlayingScreenContent(
        song = currentSong,
        playbackState = playbackState,
        isLiked = isLiked,
        ambientColor = extractedColor,
        onCloseClick = onCloseClick,
        onArtistClick = { onOpenArtist(currentSong) },
        onLikeToggle = { viewModel.toggleLikeSong(currentSong) },
        onPreviousClick = { viewModel.skipPrevious() },
        onPlayPauseClick = { viewModel.togglePlayPause() },
        onNextClick = { viewModel.skipNext() },
        onSeek = { positionMs -> viewModel.seekTo(positionMs) },
        onLyricsClick = { showLyricsSheet = true },
        onQueueClick = { showQueueSheet = true },
        coverModifier = coverModifier
    )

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
                        var showRowMenu by remember { mutableStateOf(false) }
                        val hasArtistLink = !queueSong.uploaderUrl.isNullOrBlank()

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
                                size = 48.dp,
                                cornerRadius = PlanarDimens.ListCoverRadius,
                                imageUrl = queueSong.thumbUrl,
                                contentDescription = "Sampul ${queueSong.title}"
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = queueSong.title,
                                    color = if (isCurrent) PlanarAccent else PlanarTextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = queueSong.artist,
                                    color = PlanarTextSecondary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = queueSong.duration,
                                color = PlanarTextSecondary,
                                fontSize = 14.sp
                            )
                            Box {
                                IconButton(
                                    onClick = { showRowMenu = true },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Opsi untuk ${queueSong.title}",
                                        tint = PlanarTextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showRowMenu,
                                    onDismissRequest = { showRowMenu = false },
                                    containerColor = PlanarSurface
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Putar sekarang", color = PlanarTextPrimary) },
                                        onClick = {
                                            showRowMenu = false
                                            viewModel.playSong(queueSong)
                                            showQueueSheet = false
                                        }
                                    )
                                    SongLibraryMenuItems(queueSong) { showRowMenu = false }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "Lihat artis",
                                                color = if (hasArtistLink) PlanarTextPrimary else PlanarTextSecondary
                                            )
                                        },
                                        enabled = hasArtistLink,
                                        onClick = {
                                            showRowMenu = false
                                            showQueueSheet = false
                                            onOpenArtist(queueSong)
                                        }
                                    )
                                }
                            }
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
    ambientColor: Color,
    onCloseClick: () -> Unit,
    onArtistClick: () -> Unit = {},
    onLikeToggle: () -> Unit,
    onPreviousClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onSeek: (Long) -> Unit,
    onLyricsClick: () -> Unit,
    onQueueClick: () -> Unit,
    coverModifier: Modifier = Modifier
) {
    val animatedAmbient by animateColorAsState(
        targetValue = ambientColor,
        animationSpec = tween(durationMillis = 600),
        label = "AmbientColor"
    )
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hasArtistUrl = true
    var showTopOptions by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PlanarBackground)
    ) {
        if (!song.thumbUrl.isNullOrBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AsyncImage(
                model = song.thumbUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(64.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            animatedAmbient.copy(alpha = 0.58f),
                            animatedAmbient.copy(alpha = 0.28f),
                            PlanarBackground.copy(alpha = 0.94f),
                            PlanarBackground
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = statusTop + 8.dp,
                    bottom = navBottom + 20.dp,
                    start = 24.dp,
                    end = 24.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header: 44dp Glass Close Button + Centered Title + 44dp Options Menu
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
                        .size(48.dp)
                ) {
                    GlassSurface(
                        modifier = Modifier.size(44.dp),
                        shape = CircleShape,
                        hazeState = null,
                        tintColor = animatedAmbient.copy(alpha = 0.28f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Tutup layar sedang diputar",
                            tint = PlanarTextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Text(
                    text = "Sedang diputar",
                    color = PlanarTextPrimary.copy(alpha = 0.88f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )

                Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                    IconButton(
                        onClick = { showTopOptions = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        GlassSurface(
                            modifier = Modifier.size(44.dp),
                            shape = CircleShape,
                            hazeState = null,
                            tintColor = animatedAmbient.copy(alpha = 0.28f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Opsi lagu sedang diputar",
                                tint = PlanarTextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showTopOptions,
                        onDismissRequest = { showTopOptions = false },
                        containerColor = PlanarSurface
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Buka halaman artis",
                                    color = if (hasArtistUrl) PlanarTextPrimary else PlanarTextSecondary
                                )
                            },
                            enabled = hasArtistUrl,
                            onClick = {
                                showTopOptions = false
                                onArtistClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Tampilkan antrean", color = PlanarTextPrimary) },
                            onClick = {
                                showTopOptions = false
                                onQueueClick()
                            }
                        )
                        SongLibraryMenuItems(song) { showTopOptions = false }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.6f))

            CoverPlaceholder(
                color = song.coverColor,
                size = 326.dp,
                cornerRadius = PlanarDimens.PlayerCoverRadius,
                imageUrl = song.thumbUrl,
                contentDescription = "Sampul ${song.title}",
                modifier = coverModifier,
                highRes = true
            )

            Spacer(modifier = Modifier.weight(0.6f))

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
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = song.artist,
                        color = if (hasArtistUrl) PlanarAccent.copy(alpha = 0.92f) else PlanarTextSecondary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .then(
                                if (hasArtistUrl) {
                                    Modifier
                                        .clickable(role = Role.Button, onClick = onArtistClick)
                                        .semantics { contentDescription = "Buka profil artis ${song.artist}" }
                                } else {
                                    Modifier
                                }
                            )
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                IconButton(
                    onClick = onLikeToggle,
                    modifier = Modifier.size(48.dp)
                ) {
                    GlassSurface(
                        modifier = Modifier.size(44.dp),
                        shape = CircleShape,
                        hazeState = null
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (isLiked) "Hapus dari lagu disukai" else "Sukai lagu ini",
                            tint = if (isLiked) PlanarAccent else PlanarTextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            val durationMs = if (playbackState.durationMs > 0L) playbackState.durationMs else 222000L
            val currentPosMs = playbackState.currentPositionMs.coerceAtMost(durationMs)
            val progress = (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

            OrangeProgressBar(
                progress = progress,
                onSeekFraction = { fraction -> onSeek((fraction * durationMs).toLong()) }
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

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPreviousClick,
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Lagu sebelumnya",
                        tint = PlanarTextPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                }

                IconButton(
                    onClick = onPlayPauseClick,
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(PlanarAccent)
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Jeda" else "Putar",
                        tint = PlanarOnAccent,
                        modifier = Modifier.size(38.dp)
                    )
                }

                IconButton(
                    onClick = onNextClick,
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Lagu berikutnya",
                        tint = PlanarTextPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GlassSurface(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clickable(role = Role.Button, onClick = onLyricsClick)
                        .semantics { contentDescription = "Tampilkan Lirik" },
                    shape = RoundedCornerShape(999.dp),
                    hazeState = null
                ) {
                    Text(
                        text = "Lirik",
                        color = PlanarTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                GlassSurface(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clickable(role = Role.Button, onClick = onQueueClick)
                        .semantics { contentDescription = "Tampilkan Antrean" },
                    shape = RoundedCornerShape(999.dp),
                    hazeState = null
                ) {
                    Text(
                        text = "Antrean",
                        color = PlanarTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun OrangeProgressBar(
    progress: Float,
    onSeekFraction: (Float) -> Unit
) {
    var barWidthPx by remember { mutableFloatStateOf(1f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onSeekFraction((offset.x / barWidthPx).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onSeekFraction((change.position.x / barWidthPx).coerceIn(0f, 1f))
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.18f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(PlanarAccent)
            )
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10, widthDp = 390, heightDp = 844)
@Composable
private fun NowPlayingScreenPreview() {
    PlanarMTheme(liquidGlassEnabled = false) {
        NowPlayingScreenContent(
            song = DummyData.currentPlaying,
            playbackState = PlaybackState(
                isPlaying = false,
                currentPositionMs = 52000L,
                durationMs = 195000L
            ),
            isLiked = false,
            ambientColor = DummyData.currentPlaying.coverColor,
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
