package com.example.planarm.ui.screens

import android.content.Intent
import android.widget.Toast
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.planarm.data.model.PlaylistDetail
import com.example.planarm.ui.components.CoverPlaceholder
import com.example.planarm.ui.components.DiagonalStripePattern
import com.example.planarm.ui.components.GlassSurface
import com.example.planarm.ui.library.ConfirmDialog
import com.example.planarm.ui.library.PlaylistNameDialog
import com.example.planarm.ui.library.SongLibraryMenuItems
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.main.MainViewModel
import com.example.planarm.ui.theme.CoverPurple
import com.example.planarm.ui.theme.LocalHazeState
import com.example.planarm.ui.theme.PlanarAccent
import com.example.planarm.ui.theme.PlanarBackground
import com.example.planarm.ui.theme.PlanarDimens
import com.example.planarm.ui.theme.PlanarDivider
import com.example.planarm.ui.theme.PlanarMTheme
import com.example.planarm.ui.theme.PlanarOnAccent
import com.example.planarm.ui.theme.PlanarSurface
import com.example.planarm.ui.theme.PlanarTextPrimary
import com.example.planarm.ui.theme.PlanarTextSecondary
import dev.chrisbanes.haze.hazeSource

/**
 * Halaman album / daftar putar. Data dan pagination berasal dari NewPipeExtractor
 * (lihat [MainViewModel.openPlaylist]).
 */
@Composable
fun PlaylistDetailScreen(
    viewModel: MainViewModel,
    playlist: PlaylistDetail,
    onBackClick: () -> Unit,
    onOpenArtist: (serviceId: Int, channelUrl: String, artistName: String, avatarUrl: String?, subscriberText: String?) -> Unit = { _, _, _, _, _ -> }
) {
    val playbackState by viewModel.playbackState.collectAsState()
    val likedSongs by viewModel.likedSongs.collectAsState()
    val likedSongIds = remember(likedSongs) { likedSongs.map { it.id }.toSet() }
    val isSaved by remember(playlist.url) {
        viewModel.library.isPlaylistSaved(playlist.url)
    }.collectAsState()
    val localId = playlist.localPlaylistId

    PlaylistDetailScreenContent(
        playlist = playlist,
        currentSongId = playbackState.currentSong?.id,
        isPlaying = playbackState.isPlaying,
        likedSongIds = likedSongIds,
        onBackClick = onBackClick,
        onPlayClick = { viewModel.playPlaylist(shuffle = false) },
        onShuffleClick = { viewModel.playPlaylist(shuffle = true) },
        onRetryClick = { viewModel.retryPlaylist() },
        onLoadMore = { viewModel.loadMorePlaylistSongs() },
        onSongClick = { song -> viewModel.playPlaylistSong(song) },
        onToggleLikeSong = { song -> viewModel.toggleLikeSong(song) },
        onHeaderArtistClick = {
            val url = playlist.uploaderUrl.orEmpty()
            if (url.isNotBlank()) {
                onOpenArtist(playlist.serviceId, url, playlist.uploaderName.orEmpty(), null, null)
            }
        },
        onSongArtistClick = { song ->
            val url = song.uploaderUrl.orEmpty()
            if (url.isNotBlank()) {
                onOpenArtist(song.serviceId, url, song.artist, null, null)
            }
        },
        isSaved = isSaved,
        onToggleSave = { viewModel.toggleSaveCurrentPlaylist() },
        onDownloadAll = { viewModel.downloadCurrentPlaylist() },
        onRenameLocal = { name ->
            if (localId != null) viewModel.library.renamePlaylist(localId, name)
        },
        onDeleteLocal = {
            if (localId != null) viewModel.library.deletePlaylist(localId)
            onBackClick()
        },
        onRemoveSong = { song ->
            if (localId != null) viewModel.library.removeSongFromPlaylist(localId, song.id)
        }
    )
}

@Composable
fun PlaylistDetailScreenContent(
    playlist: PlaylistDetail,
    currentSongId: String?,
    isPlaying: Boolean,
    likedSongIds: Set<String>,
    onBackClick: () -> Unit,
    onPlayClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onRetryClick: () -> Unit,
    onLoadMore: () -> Unit,
    onSongClick: (DummySong) -> Unit,
    onToggleLikeSong: (DummySong) -> Unit,
    onHeaderArtistClick: () -> Unit,
    onSongArtistClick: (DummySong) -> Unit,
    isSaved: Boolean = false,
    onToggleSave: () -> Unit = {},
    onDownloadAll: () -> Unit = {},
    onRenameLocal: (String) -> Unit = {},
    onDeleteLocal: () -> Unit = {},
    onRemoveSong: (DummySong) -> Unit = {}
) {
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val hazeState = LocalHazeState.current
    val context = LocalContext.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topPadding = maxOf(statusBarTop + 8.dp, 40.dp)

    val isScrolledPastHeader by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 500
        }
    }

    // Infinite scroll: muat halaman berikutnya begitu daftar hampir habis (seperti di YouTube).
    val isNearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= info.totalItemsCount - 6
        }
    }
    LaunchedEffect(
        isNearEnd,
        playlist.songs.size,
        playlist.hasMore,
        playlist.isLoading,
        playlist.isLoadingMore,
        playlist.loadMoreError
    ) {
        if (isNearEnd &&
            playlist.hasMore &&
            !playlist.isLoading &&
            !playlist.isLoadingMore &&
            playlist.loadMoreError == null
        ) {
            onLoadMore()
        }
    }

    val canPlay = playlist.songs.isNotEmpty() && !playlist.isPreparingPlayback

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PlanarBackground)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier),
            contentPadding = PaddingValues(bottom = PlanarDimens.ScrollBottomContentPadding)
        ) {
            item(key = "header") {
                PlaylistHeader(
                    playlist = playlist,
                    topPadding = topPadding,
                    canPlay = canPlay,
                    onPlayClick = onPlayClick,
                    onShuffleClick = onShuffleClick,
                    onArtistClick = onHeaderArtistClick
                )
            }

            when {
                playlist.isLoading && playlist.songs.isEmpty() -> {
                    items(6) { PlaylistSongSkeletonRow() }
                }

                playlist.error != null && playlist.songs.isEmpty() -> {
                    item(key = "error") {
                        PlaylistErrorBlock(
                            message = playlist.error,
                            onRetryClick = onRetryClick
                        )
                    }
                }

                playlist.songs.isEmpty() && !playlist.hasMore -> {
                    item(key = "empty") {
                        Text(
                            text = if (playlist.isLocal) {
                                "Daftar putar ini masih kosong. Tambahkan lagu lewat menu titik tiga di lagu mana pun."
                            } else {
                                "Belum ada lagu yang bisa diputar di sini."
                            },
                            color = PlanarTextSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 40.dp)
                        )
                    }
                }

                else -> {
                    val lastIndex = playlist.songs.lastIndex
                    itemsIndexed(
                        items = playlist.songs,
                        key = { index, song -> "${song.id}_$index" }
                    ) { index, song ->
                        PlaylistTrackRow(
                            number = index + 1,
                            song = song,
                            showCover = !playlist.isAlbum,
                            showArtist = !playlist.isAlbum ||
                                (song.artist.isNotBlank() && song.artist != playlist.uploaderName),
                            showDivider = playlist.isAlbum && (index < lastIndex || playlist.hasMore),
                            isCurrent = song.id == currentSongId,
                            isPlaying = isPlaying,
                            isLiked = song.id in likedSongIds,
                            onClick = { onSongClick(song) },
                            onToggleLike = { onToggleLikeSong(song) },
                            onArtistClick = { onSongArtistClick(song) },
                            onRemoveFromPlaylist = if (playlist.isLocal) {
                                { onRemoveSong(song) }
                            } else {
                                null
                            }
                        )
                    }

                    if (playlist.isLoadingMore) {
                        item(key = "footer_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = PlanarAccent,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    } else if (playlist.loadMoreError != null) {
                        item(key = "footer_error") {
                            Text(
                                text = "${playlist.loadMoreError} Ketuk untuk mencoba lagi.",
                                color = PlanarTextSecondary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.Button, onClick = onLoadMore)
                                    .padding(horizontal = 24.dp, vertical = 20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Top bar melayang: judul muncul saat header sudah ter-scroll, plus tombol kembali & menu.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        ) {
            AnimatedVisibility(
                visible = isScrolledPastHeader,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(topPadding + 56.dp),
                    shape = RoundedCornerShape(0.dp),
                    shadowElevation = 6.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = topPadding, start = 72.dp, end = 72.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = playlist.title,
                            color = PlanarTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = topPadding,
                        start = PlanarDimens.ScreenPadding,
                        end = PlanarDimens.ScreenPadding
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    GlassSurface(
                        modifier = Modifier.size(44.dp),
                        shape = CircleShape,
                        hazeState = null
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = PlanarTextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                var showTopMenu by remember { mutableStateOf(false) }
                Box {
                    IconButton(
                        onClick = { showTopMenu = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        GlassSurface(
                            modifier = Modifier.size(44.dp),
                            shape = CircleShape,
                            hazeState = null
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Menu",
                                tint = PlanarTextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showTopMenu,
                        onDismissRequest = { showTopMenu = false },
                        containerColor = PlanarSurface
                    ) {
                        DropdownMenuItem(
                            text = { Text("Putar", color = PlanarTextPrimary) },
                            enabled = canPlay,
                            onClick = {
                                showTopMenu = false
                                onPlayClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Acak", color = PlanarTextPrimary) },
                            enabled = canPlay,
                            onClick = {
                                showTopMenu = false
                                onShuffleClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Unduh semua", color = PlanarTextPrimary) },
                            enabled = canPlay,
                            onClick = {
                                showTopMenu = false
                                onDownloadAll()
                                Toast.makeText(
                                    context,
                                    "Mengunduh lagu di ${playlist.title.ifBlank { playlist.kindLabel }}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                        if (playlist.isLocal) {
                            DropdownMenuItem(
                                text = { Text("Ganti nama", color = PlanarTextPrimary) },
                                onClick = {
                                    showTopMenu = false
                                    showRenameDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Hapus daftar putar", color = PlanarTextPrimary) },
                                onClick = {
                                    showTopMenu = false
                                    showDeleteDialog = true
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isSaved) "Hapus dari koleksi" else "Simpan ke koleksi",
                                        color = PlanarTextPrimary
                                    )
                                },
                                enabled = !playlist.isLoading && playlist.error == null,
                                onClick = {
                                    showTopMenu = false
                                    onToggleSave()
                                    Toast.makeText(
                                        context,
                                        if (isSaved) "Dihapus dari koleksi" else "Disimpan ke koleksi",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Bagikan", color = PlanarTextPrimary) },
                                enabled = playlist.url.isNotBlank(),
                                onClick = {
                                    showTopMenu = false
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, playlist.title)
                                        putExtra(Intent.EXTRA_TEXT, playlist.url)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(send, null)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        PlaylistNameDialog(
            title = "Ganti nama",
            confirmLabel = "Simpan",
            initialName = playlist.title,
            onConfirm = { name ->
                showRenameDialog = false
                onRenameLocal(name)
            },
            onDismiss = { showRenameDialog = false }
        )
    }

    if (showDeleteDialog) {
        ConfirmDialog(
            title = "Hapus daftar putar?",
            message = "\"${playlist.title}\" akan dihapus. Lagu di dalamnya tidak ikut terhapus dari perpustakaanmu.",
            confirmLabel = "Hapus",
            onConfirm = {
                showDeleteDialog = false
                onDeleteLocal()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}

@Composable
private fun PlaylistHeader(
    playlist: PlaylistDetail,
    topPadding: Dp,
    canPlay: Boolean,
    onPlayClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onArtistClick: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        PlaylistBackdrop(
            imageUrl = playlist.thumbnailUrl,
            modifier = Modifier.matchParentSize()
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    top = topPadding + 56.dp,
                    start = PlanarDimens.ScreenPadding,
                    end = PlanarDimens.ScreenPadding,
                    bottom = 16.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(240.dp)
                    .shadow(
                        elevation = 24.dp,
                        shape = RoundedCornerShape(20.dp),
                        ambientColor = Color.Black,
                        spotColor = Color.Black
                    )
            ) {
                CoverPlaceholder(
                    color = CoverPurple,
                    size = 240.dp,
                    cornerRadius = 20.dp,
                    imageUrl = playlist.thumbnailUrl,
                    contentDescription = "Sampul ${playlist.title}",
                    highRes = true
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = playlist.title.ifBlank { playlist.kindLabel },
                color = PlanarTextPrimary,
                fontSize = 24.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            val uploader = playlist.uploaderName
            if (!uploader.isNullOrBlank()) {
                val canOpenArtist = !playlist.uploaderUrl.isNullOrBlank()
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = uploader,
                    color = if (canOpenArtist) PlanarAccent else PlanarTextSecondary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            enabled = canOpenArtist,
                            role = Role.Button,
                            onClick = onArtistClick
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .semantics { contentDescription = "Buka profil $uploader" }
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = buildPlaylistMeta(playlist),
                color = PlanarTextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Putar (oranye solid, tinggi 48dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (canPlay) PlanarAccent else PlanarAccent.copy(alpha = 0.45f))
                        .clickable(enabled = canPlay, role = Role.Button, onClick = onPlayClick)
                        .semantics { contentDescription = "Putar ${playlist.title}" },
                    contentAlignment = Alignment.Center
                ) {
                    PlaylistActionLabel(
                        text = "Putar",
                        color = PlanarOnAccent,
                        isBusy = playlist.isPreparingPlayback,
                        icon = Icons.Default.PlayArrow
                    )
                }

                // Acak (glass pill, tinggi 48dp)
                GlassSurface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(999.dp),
                    hazeState = null
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(enabled = canPlay, role = Role.Button, onClick = onShuffleClick)
                            .semantics { contentDescription = "Acak ${playlist.title}" },
                        contentAlignment = Alignment.Center
                    ) {
                        PlaylistActionLabel(
                            text = "Acak",
                            color = if (canPlay) PlanarTextPrimary else PlanarTextSecondary,
                            isBusy = playlist.isPreparingPlayback,
                            icon = Icons.Default.Shuffle
                        )
                    }
                }
            }

            val description = playlist.description
            if (!description.isNullOrBlank()) {
                var expanded by remember(playlist.url) { mutableStateOf(false) }
                Text(
                    text = description,
                    color = PlanarTextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = if (expanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                        .clickable { expanded = !expanded }
                )
            }
        }
    }
}

@Composable
private fun PlaylistActionLabel(
    text: String,
    color: Color,
    isBusy: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                color = color,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            color = color,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** Sampul yang diburamkan sebagai latar header (blur nyata hanya di Android 12+). */
@Composable
private fun PlaylistBackdrop(
    imageUrl: String?,
    modifier: Modifier = Modifier
) {
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    Box(modifier = modifier.clipToBounds()) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (canBlur) Modifier.blur(60.dp) else Modifier)
                    .alpha(if (canBlur) 0.55f else 0.28f)
            )
        } else {
            DiagonalStripePattern(
                baseColor = CoverPurple,
                modifier = Modifier.alpha(0.5f)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, PlanarBackground)
                    )
                )
        )
    }
}

@Composable
private fun PlaylistTrackRow(
    number: Int,
    song: DummySong,
    showCover: Boolean,
    showArtist: Boolean,
    showDivider: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isLiked: Boolean,
    onClick: () -> Unit,
    onToggleLike: () -> Unit,
    onArtistClick: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    var showMenu by remember { mutableStateOf(false) }
    val titleColor = if (isCurrent) PlanarAccent else PlanarTextPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (showCover) 64.dp else 60.dp)
            .clickable(onClick = onClick)
            .drawBehind {
                if (showDivider) {
                    val y = size.height - 0.5f
                    drawLine(
                        color = PlanarDivider,
                        start = Offset((PlanarDimens.ScreenPadding + 40.dp).toPx(), y),
                        end = Offset(size.width - PlanarDimens.ScreenPadding.toPx(), y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
            .padding(start = PlanarDimens.ScreenPadding, end = 4.dp)
            .semantics {
                contentDescription = "Putar $number ${song.title}, durasi ${song.duration}"
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(28.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isCurrent && isPlaying) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = "Sedang diputar",
                    tint = PlanarAccent,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Text(
                    text = number.toString(),
                    color = if (isCurrent) PlanarAccent else PlanarTextSecondary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        if (showCover) {
            CoverPlaceholder(
                color = song.coverColor,
                size = 48.dp,
                cornerRadius = 10.dp,
                imageUrl = song.thumbUrl,
                contentDescription = "Sampul ${song.title}"
            )
            Spacer(modifier = Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = titleColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showArtist) {
                Text(
                    text = song.artist,
                    color = PlanarTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (song.duration.isNotBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = song.duration,
                color = PlanarTextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Box {
            IconButton(
                onClick = { showMenu = true },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Opsi untuk ${song.title}",
                    tint = PlanarTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                containerColor = PlanarSurface
            ) {
                DropdownMenuItem(
                    text = { Text("Putar sekarang", color = PlanarTextPrimary) },
                    onClick = {
                        showMenu = false
                        onClick()
                    }
                )
                SongLibraryMenuItems(song) { showMenu = false }
                if (onRemoveFromPlaylist != null) {
                    DropdownMenuItem(
                        text = { Text("Hapus dari daftar putar", color = PlanarTextPrimary) },
                        onClick = {
                            showMenu = false
                            onRemoveFromPlaylist()
                        }
                    )
                }
                DropdownMenuItem(
                    text = {
                        Text(
                            if (isLiked) "Hapus dari lagu disukai" else "Sukai lagu",
                            color = PlanarTextPrimary
                        )
                    },
                    onClick = {
                        showMenu = false
                        onToggleLike()
                    }
                )
                if (!song.uploaderUrl.isNullOrBlank()) {
                    DropdownMenuItem(
                        text = { Text("Lihat artis", color = PlanarTextPrimary) },
                        onClick = {
                            showMenu = false
                            onArtistClick()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistSongSkeletonRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .padding(horizontal = PlanarDimens.ScreenPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 18.dp, height = 14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(PlanarSurface)
        )
        Spacer(modifier = Modifier.width(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(PlanarSurface)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.34f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(PlanarSurface.copy(alpha = 0.7f))
            )
        }
    }
}

@Composable
private fun PlaylistErrorBlock(
    message: String,
    onRetryClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = message,
            color = PlanarTextSecondary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onRetryClick,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PlanarAccent,
                contentColor = PlanarOnAccent
            ),
            modifier = Modifier.height(48.dp)
        ) {
            Text(
                text = "Coba lagi",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** Contoh: "Album · 12 lagu · 46 mnt". Total durasi hanya ditampilkan kalau semua lagu sudah termuat. */
private fun buildPlaylistMeta(playlist: PlaylistDetail): String {
    val parts = mutableListOf(playlist.kindLabel)

    val countText = when {
        playlist.totalSongs >= 0L -> "${playlist.totalSongs} lagu"
        playlist.songs.isEmpty() -> null
        playlist.hasMore -> "${playlist.songs.size}+ lagu"
        else -> "${playlist.songs.size} lagu"
    }
    if (countText != null) parts += countText

    if (!playlist.hasMore && playlist.songs.isNotEmpty()) {
        val totalSeconds = playlist.songs.sumOf { parseDurationSeconds(it.duration) }
        if (totalSeconds > 0L) parts += formatTotalDuration(totalSeconds)
    }
    return parts.joinToString(" · ")
}

/** "3:42" -> 222, "1:02:03" -> 3723, "" -> 0. */
private fun parseDurationSeconds(text: String): Long {
    if (text.isBlank()) return 0L
    val pieces = text.split(":")
    val numbers = pieces.mapNotNull { it.toLongOrNull() }
    if (numbers.size != pieces.size) return 0L
    return numbers.fold(0L) { acc, value -> acc * 60L + value }
}

private fun formatTotalDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    return if (hours > 0) {
        "$hours j $minutes mnt"
    } else {
        "${maxOf(minutes, 1L)} mnt"
    }
}

private val previewSongs = listOf(
    DummySong("a1", "Judul Lagu 1", "Nama Artis", "3:42", CoverPurple),
    DummySong("a2", "Judul Lagu 2", "Nama Artis", "3:15", CoverPurple),
    DummySong("a3", "Judul Lagu 3", "Nama Artis", "4:10", CoverPurple),
    DummySong("a4", "Judul Lagu 4", "Nama Artis", "2:50", CoverPurple),
    DummySong("a5", "Judul Lagu 5", "Nama Artis", "3:28", CoverPurple)
)

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10, widthDp = 390, heightDp = 844)
@Composable
private fun PlaylistDetailAlbumPreview() {
    PlanarMTheme(liquidGlassEnabled = false) {
        PlaylistDetailScreenContent(
            playlist = PlaylistDetail(
                url = "https://www.youtube.com/playlist?list=OLAK5uy_preview",
                title = "Judul Album",
                uploaderName = "Nama Artis",
                uploaderUrl = "https://www.youtube.com/channel/preview",
                totalSongs = 5,
                isAlbum = true,
                songs = previewSongs
            ),
            currentSongId = "a2",
            isPlaying = true,
            likedSongIds = setOf("a3"),
            onBackClick = {},
            onPlayClick = {},
            onShuffleClick = {},
            onRetryClick = {},
            onLoadMore = {},
            onSongClick = {},
            onToggleLikeSong = {},
            onHeaderArtistClick = {},
            onSongArtistClick = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10, widthDp = 390, heightDp = 844)
@Composable
private fun PlaylistDetailLoadingPreview() {
    PlanarMTheme(liquidGlassEnabled = false) {
        PlaylistDetailScreenContent(
            playlist = PlaylistDetail(
                url = "https://www.youtube.com/playlist?list=PLpreview",
                title = "Lo-Fi Lounge",
                uploaderName = "Nama Kanal",
                isLoading = true
            ),
            currentSongId = null,
            isPlaying = false,
            likedSongIds = emptySet(),
            onBackClick = {},
            onPlayClick = {},
            onShuffleClick = {},
            onRetryClick = {},
            onLoadMore = {},
            onSongClick = {},
            onToggleLikeSong = {},
            onHeaderArtistClick = {},
            onSongArtistClick = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10, widthDp = 390, heightDp = 844)
@Composable
private fun PlaylistDetailErrorPreview() {
    PlanarMTheme(liquidGlassEnabled = false) {
        PlaylistDetailScreenContent(
            playlist = PlaylistDetail(
                url = "https://www.youtube.com/playlist?list=PLpreview",
                title = "Lo-Fi Lounge",
                error = "Tidak bisa terhubung. Periksa koneksi internet Anda."
            ),
            currentSongId = null,
            isPlaying = false,
            likedSongIds = emptySet(),
            onBackClick = {},
            onPlayClick = {},
            onShuffleClick = {},
            onRetryClick = {},
            onLoadMore = {},
            onSongClick = {},
            onToggleLikeSong = {},
            onHeaderArtistClick = {},
            onSongArtistClick = {}
        )
    }
}
