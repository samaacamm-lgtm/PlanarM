package com.example.planarm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.example.planarm.data.local.entity.SavedPlaylistEntity
import com.example.planarm.data.local.entity.SubscribedArtistEntity
import com.example.planarm.ui.library.PlaylistNameDialog
import com.example.planarm.ui.library.SpotifyImportDialog
import com.example.planarm.ui.library.SongLibraryMenuItems
import com.example.planarm.ui.components.CoverPlaceholder
import com.example.planarm.ui.components.GlassSurface
import com.example.planarm.ui.data.DummyData
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.main.MainViewModel
import com.example.planarm.ui.main.SpotifyImportState
import com.example.planarm.ui.theme.CoverPurple
import com.example.planarm.ui.theme.LocalHazeState
import com.example.planarm.ui.theme.PlanarAccent
import com.example.planarm.ui.theme.PlanarBackground
import com.example.planarm.ui.theme.PlanarDimens
import com.example.planarm.ui.theme.PlanarDivider
import com.example.planarm.ui.theme.PlanarMTheme
import com.example.planarm.ui.theme.PlanarSurface
import com.example.planarm.ui.theme.PlanarTextPrimary
import com.example.planarm.ui.theme.PlanarTextSecondary
import dev.chrisbanes.haze.hazeSource

/** Bagian-bagian di tab Koleksi. */
enum class CollectionSection(val title: String, val icon: ImageVector) {
    PLAYLISTS("Daftar Putar", Icons.AutoMirrored.Outlined.QueueMusic),
    ARTISTS("Artis", Icons.Outlined.Mic),
    ALBUMS("Album", Icons.Outlined.Album),
    SONGS("Lagu", Icons.Outlined.MusicNote),
    DOWNLOADS("Unduhan", Icons.Outlined.DownloadForOffline)
}

/**
 * Tab Koleksi. Semua isinya berasal dari database: daftar putar buatan pengguna, artis yang
 * dilanggan, album yang disimpan, lagu yang disukai, dan unduhan.
 *
 * [section] di-hoist ke MainActivity supaya tombol kembali sistem bisa menutup sebuah bagian
 * tanpa bertabrakan dengan layar Album/Playlist yang terbuka di atasnya.
 */
@Composable
fun CollectionScreen(
    viewModel: MainViewModel,
    section: CollectionSection?,
    onSectionChange: (CollectionSection?) -> Unit,
    onOpenSongArtist: (DummySong) -> Unit = {},
    onOpenSubscribedArtist: (SubscribedArtistEntity) -> Unit = {},
    onOpenLocalPlaylist: (Long) -> Unit = {},
    onOpenSavedPlaylist: (SavedPlaylistEntity) -> Unit = {}
) {
    val library = viewModel.library
    val likedSongs by viewModel.likedSongs.collectAsState()
    val subscribedArtists by viewModel.subscribedArtists.collectAsState()
    val playlists by library.playlists.collectAsState()
    val savedAlbums by library.savedAlbums.collectAsState()
    val savedOthers by library.savedOtherPlaylists.collectAsState()
    val downloads by library.downloads.collectAsState()
    val downloadedSongs by library.downloadedSongs.collectAsState()
    val downloadStates by library.downloadStates.collectAsState()
    val pendingDownloads by library.pendingDownloads.collectAsState()
    val recentlyAdded by library.recentlyAdded.collectAsState()

    // Impor Spotify berjalan di ViewModel; kalau layar ini dibuka lagi saat impor masih berjalan
    // atau baru selesai, dialognya langsung tampil kembali.
    val spotifyImport = viewModel.spotifyImport
    val spotifyState by spotifyImport.state.collectAsState()
    var showSpotifyDialog by remember { mutableStateOf(spotifyImport.state.value !is SpotifyImportState.Idle) }

    val back = { onSectionChange(null) }

    when (section) {
        null -> {
            var showCreateDialog by remember { mutableStateOf(false) }

            CollectionScreenContent(
                newlyAddedSongs = recentlyAdded,
                counts = mapOf(
                    CollectionSection.PLAYLISTS to (playlists.size + savedOthers.size),
                    CollectionSection.ARTISTS to subscribedArtists.size,
                    CollectionSection.ALBUMS to savedAlbums.size,
                    CollectionSection.SONGS to likedSongs.size,
                    CollectionSection.DOWNLOADS to downloads.size
                ),
                onSongClick = { song -> viewModel.playSong(song, recentlyAdded) },
                onViewArtistClick = onOpenSongArtist,
                onCreatePlaylistClick = { showCreateDialog = true },
                onImportSpotifyClick = { showSpotifyDialog = true },
                onCategoryClick = { onSectionChange(it) }
            )

            if (showCreateDialog) {
                PlaylistNameDialog(
                    title = "Daftar putar baru",
                    confirmLabel = "Buat",
                    onConfirm = { name ->
                        showCreateDialog = false
                        library.createPlaylist(name) {
                            onSectionChange(CollectionSection.PLAYLISTS)
                        }
                    },
                    onDismiss = { showCreateDialog = false }
                )
            }
        }

        CollectionSection.PLAYLISTS -> PlaylistsSection(
            playlists = playlists,
            savedPlaylists = savedOthers,
            onBack = back,
            onCreate = { name -> library.createPlaylist(name) },
            onOpenLocal = onOpenLocalPlaylist,
            onRename = { id, name -> library.renamePlaylist(id, name) },
            onDelete = { id -> library.deletePlaylist(id) },
            onOpenSaved = onOpenSavedPlaylist,
            onRemoveSaved = { url -> library.removeSavedPlaylist(url) },
            onImportSpotify = { showSpotifyDialog = true }
        )

        CollectionSection.ARTISTS -> ArtistsSection(
            artists = subscribedArtists,
            onBack = back,
            onOpenArtist = onOpenSubscribedArtist,
            onUnsubscribe = { artist -> viewModel.unsubscribeArtist(artist) }
        )

        CollectionSection.ALBUMS -> AlbumsSection(
            albums = savedAlbums,
            onBack = back,
            onOpenAlbum = onOpenSavedPlaylist,
            onRemove = { url -> library.removeSavedPlaylist(url) }
        )

        CollectionSection.SONGS -> LikedSongsSection(
            songs = likedSongs,
            onBack = back,
            onPlay = { song -> viewModel.playSong(song, likedSongs) },
            onShuffle = {
                val queue = likedSongs.shuffled()
                queue.firstOrNull()?.let { viewModel.playSong(it, queue) }
            },
            onUnlike = { song -> viewModel.toggleLikeSong(song) },
            onOpenArtist = onOpenSongArtist
        )

        CollectionSection.DOWNLOADS -> DownloadsSection(
            downloads = downloads,
            songs = downloadedSongs,
            pending = pendingDownloads,
            states = downloadStates,
            onBack = back,
            onPlay = { song -> viewModel.playSong(song, downloadedSongs) },
            onShuffle = {
                val queue = downloadedSongs.shuffled()
                queue.firstOrNull()?.let { viewModel.playSong(it, queue) }
            },
            onDelete = { id -> library.deleteDownload(id) },
            onCancel = { id -> library.cancelDownload(id) },
            onRetry = { song -> library.download(song) },
            onDeleteAll = { library.deleteAllDownloads() },
            onOpenArtist = onOpenSongArtist
        )
    }

    if (showSpotifyDialog) {
        SpotifyImportDialog(
            state = spotifyState,
            onStart = { input -> spotifyImport.start(input) },
            onCancel = { spotifyImport.cancel() },
            onReset = { spotifyImport.reset() },
            onClose = {
                showSpotifyDialog = false
                spotifyImport.reset()
            },
            onOpenPlaylist = { id ->
                showSpotifyDialog = false
                spotifyImport.reset()
                onOpenLocalPlaylist(id)
            }
        )
    }
}

@Composable
fun CollectionScreenContent(
    newlyAddedSongs: List<DummySong>,
    onSongClick: (DummySong) -> Unit,
    onViewArtistClick: (DummySong) -> Unit = {},
    onCreatePlaylistClick: () -> Unit = {},
    onImportSpotifyClick: () -> Unit = {},
    onCategoryClick: (CollectionSection) -> Unit,
    counts: Map<CollectionSection, Int> = emptyMap()
) {
    var showTopMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val hazeState = LocalHazeState.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val collapseFraction by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 160f).coerceIn(0f, 1f)
        }
    }
    val titleSize = lerp(40.sp, 26.sp, collapseFraction)

    val gridRows = remember(newlyAddedSongs) {
        newlyAddedSongs.chunked(2)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(PlanarBackground)
            .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier),
        contentPadding = PaddingValues(
            top = statusBarTop + 16.dp,
            bottom = PlanarDimens.ScrollBottomContentPadding
        )
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PlanarDimens.ScreenPadding)
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Koleksi",
                    color = PlanarTextPrimary,
                    fontSize = titleSize,
                    fontWeight = FontWeight.ExtraBold
                )

                Box {
                    IconButton(
                        onClick = { showTopMenu = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        GlassSurface(
                            modifier = Modifier.size(46.dp),
                            shape = CircleShape,
                            hazeState = null
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "Menu koleksi",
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
                            text = { Text("Buat daftar putar", color = PlanarTextPrimary) },
                            onClick = {
                                showTopMenu = false
                                onCreatePlaylistClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Import dari Spotify", color = PlanarTextPrimary) },
                            onClick = {
                                showTopMenu = false
                                onImportSpotifyClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Lihat unduhan", color = PlanarTextPrimary) },
                            onClick = {
                                showTopMenu = false
                                onCategoryClick(CollectionSection.DOWNLOADS)
                            }
                        )
                    }
                }
            }
        }

        items(CollectionSection.entries) { category ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCategoryClick(category) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .padding(horizontal = PlanarDimens.ScreenPadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = category.icon,
                        contentDescription = category.title,
                        tint = PlanarAccent,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = category.title,
                        color = PlanarTextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    val count = counts[category] ?: 0
                    if (count > 0) {
                        Text(
                            text = count.toString(),
                            color = PlanarTextSecondary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                HorizontalDivider(
                    color = PlanarDivider,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(
                        start = PlanarDimens.ScreenPadding + 42.dp,
                        end = PlanarDimens.ScreenPadding
                    )
                )
            }
        }

        item {
            Text(
                text = "Baru ditambahkan",
                color = PlanarTextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .padding(horizontal = PlanarDimens.ScreenPadding)
                    .padding(top = 26.dp, bottom = 14.dp)
            )
        }

        if (newlyAddedSongs.isEmpty()) {
            item(key = "recent_empty") {
                Text(
                    text = "Lagu yang kamu sukai, unduh, atau masukkan ke daftar putar akan muncul di sini.",
                    color = PlanarTextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .padding(horizontal = PlanarDimens.ScreenPadding)
                        .padding(bottom = 12.dp)
                )
            }
        }

        items(gridRows) { rowSongs ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PlanarDimens.ScreenPadding)
                    .padding(bottom = PlanarDimens.GridSpacing),
                horizontalArrangement = Arrangement.spacedBy(PlanarDimens.GridSpacing)
            ) {
                rowSongs.forEach { song ->
                    CollectionGridCard(
                        song = song,
                        onClick = { onSongClick(song) },
                        onViewArtistClick = { onViewArtistClick(song) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowSongs.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CollectionGridCard(
    song: DummySong,
    onClick: () -> Unit,
    onViewArtistClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val hasArtistUrl = !song.uploaderUrl.isNullOrBlank()

    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Putar ${song.title} oleh ${song.artist}" }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            CoverPlaceholder(
                color = song.coverColor,
                size = maxWidth,
                cornerRadius = PlanarDimens.GridCoverRadius,
                imageUrl = song.thumbUrl,
                contentDescription = "Sampul ${song.title}"
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                    color = PlanarTextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Opsi untuk ${song.title}",
                        tint = PlanarTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = PlanarSurface
                ) {
                    DropdownMenuItem(
                        text = { Text("Putar lagu", color = PlanarTextPrimary) },
                        onClick = {
                            showMenu = false
                            onClick()
                        }
                    )
                    SongLibraryMenuItems(song) { showMenu = false }
                    DropdownMenuItem(
                        text = {
                            Text(
                                "Lihat artis",
                                color = if (hasArtistUrl) PlanarTextPrimary else PlanarTextSecondary
                            )
                        },
                        enabled = hasArtistUrl,
                        onClick = {
                            showMenu = false
                            onViewArtistClick()
                        }
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10, widthDp = 390, heightDp = 844)
@Composable
private fun CollectionScreenPreview() {
    PlanarMTheme(liquidGlassEnabled = false) {
        CollectionScreenContent(
            newlyAddedSongs = DummyData.recentlyPlayed,
            onSongClick = {},
            onCategoryClick = {},
            counts = mapOf(CollectionSection.SONGS to 3)
        )
    }
}
