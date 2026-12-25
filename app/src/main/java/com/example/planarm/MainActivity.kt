package com.example.planarm

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.planarm.data.model.SearchResultItem
import com.example.planarm.data.repository.AddSongResult
import com.example.planarm.ui.components.MiniPlayerBar
import com.example.planarm.ui.components.NavigationTab
import com.example.planarm.ui.components.PlanarBottomNavigation
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.library.AddToPlaylistSheet
import com.example.planarm.player.QueueAddResult
import com.example.planarm.ui.library.LocalSongLibraryActions
import com.example.planarm.ui.library.PlaylistNameDialog
import com.example.planarm.ui.library.SongLibraryActions
import com.example.planarm.ui.main.MainViewModel
import com.example.planarm.ui.screens.AccountScreen
import com.example.planarm.ui.screens.ArtistDetailScreen
import com.example.planarm.ui.screens.CollectionScreen
import com.example.planarm.ui.screens.CollectionSection
import com.example.planarm.ui.screens.HomeScreen
import com.example.planarm.ui.screens.NowPlayingScreen
import com.example.planarm.ui.screens.PlaylistDetailScreen
import com.example.planarm.ui.screens.SearchScreen
import com.example.planarm.ui.theme.LocalHazeState
import com.example.planarm.ui.theme.PlanarDimens
import com.example.planarm.ui.theme.PlanarMTheme
import dagger.hilt.android.AndroidEntryPoint
import dev.chrisbanes.haze.HazeState

sealed interface AppRoute {
    data class MainTab(val tab: NavigationTab) : AppRoute

    data class ArtistProfile(
        val serviceId: Int,
        val channelUrl: String,
        val artistName: String
    ) : AppRoute {
        val route: String
            get() = "artist/$serviceId/${Uri.encode(channelUrl)}"
    }
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }

        setContent {
            val appSettings by mainViewModel.account.settings.collectAsState()
            PlanarMTheme(liquidGlassEnabled = appSettings.glassEffect) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PlanarMAppContent(viewModel = mainViewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PlanarMAppContent(viewModel: MainViewModel) {
    var currentTab by remember { mutableStateOf(NavigationTab.BERANDA) }
    var artistRoute by remember { mutableStateOf<AppRoute.ArtistProfile?>(null) }
    var reopenedFromNowPlaying by remember { mutableStateOf(false) }
    var isNowPlayingOpen by remember { mutableStateOf(false) }
    var isPlaylistOpen by remember { mutableStateOf(false) }
    var isAccountOpen by remember { mutableStateOf(false) }
    var reopenPlaylistAfterArtist by remember { mutableStateOf(false) }
    var collectionSection by remember { mutableStateOf<CollectionSection?>(null) }
    var songToAdd by remember { mutableStateOf<DummySong?>(null) }
    var createPlaylistForSong by remember { mutableStateOf<DummySong?>(null) }

    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
    val libraryPlaylists by viewModel.library.playlists.collectAsState()
    val downloadStates by viewModel.library.downloadStates.collectAsState()
    val downloadedIds by viewModel.library.downloadedIds.collectAsState()
    val hazeState = remember { HazeState() }

    val navigateToArtist: (Int, String, String, String?, String?) -> Unit = { serviceId, channelUrl, name, avatarUrl, subscriberText ->
        reopenedFromNowPlaying = isNowPlayingOpen
        isNowPlayingOpen = false
        // Dari halaman album/playlist: tutup sementara, lalu buka lagi saat kembali dari artis
        reopenPlaylistAfterArtist = isPlaylistOpen
        isPlaylistOpen = false
        artistRoute = AppRoute.ArtistProfile(serviceId, channelUrl, name)
        viewModel.openArtistProfile(
            serviceId = serviceId,
            channelUrl = channelUrl,
            artistName = name,
            avatarUrl = avatarUrl,
            subscriberText = subscriberText
        )
    }

    val navigateToSongArtist: (DummySong) -> Unit = { song ->
        val url = song.uploaderUrl.orEmpty()
        navigateToArtist(song.serviceId, url, song.artist, song.thumbUrl, null)
    }

    // Aksi menu titik tiga (suka, daftar putar, antrean, unduh, artis) untuk semua layar lewat SongOptionsSheet
    val songLibraryActions = remember(downloadStates, downloadedIds) {
        SongLibraryActions(
            downloadStates = downloadStates,
            downloadedIds = downloadedIds,
            likedFlow = { songId -> viewModel.isSongLiked(songId) },
            onToggleLike = { song -> viewModel.toggleLikeSong(song) },
            onAddToPlaylist = { song -> songToAdd = song },
            onAddToQueue = { song ->
                val message = when (viewModel.addToQueue(song)) {
                    QueueAddResult.STARTED_PLAYING -> "Memutar ${song.title}"
                    QueueAddResult.ADDED -> "Ditambahkan ke antrean"
                    QueueAddResult.ALREADY_QUEUED -> "Lagu ini sudah ada di antrean"
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            },
            onOpenQueue = {
                if (viewModel.playbackState.value.currentSong == null) {
                    Toast.makeText(context, "Belum ada lagu di antrean", Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.requestOpenQueue()
                    isNowPlayingOpen = true
                }
            },
            onOpenArtist = { song -> navigateToSongArtist(song) },
            onDownload = { song ->
                viewModel.library.download(song)
                Toast.makeText(context, "Mengunduh ${song.title}", Toast.LENGTH_SHORT).show()
            },
            onCancelDownload = { id -> viewModel.library.cancelDownload(id) },
            onDeleteDownload = { id ->
                viewModel.library.deleteDownload(id)
                Toast.makeText(context, "Unduhan dihapus", Toast.LENGTH_SHORT).show()
            }
        )
    }

    val navigateBackFromArtist: () -> Unit = {
        artistRoute = null
        viewModel.closeArtistChannel()
        if (reopenPlaylistAfterArtist) {
            reopenPlaylistAfterArtist = false
            isPlaylistOpen = true
        }
        if (reopenedFromNowPlaying) {
            reopenedFromNowPlaying = false
            isNowPlayingOpen = true
        }
    }

    val navigateToPlaylist: (SearchResultItem.Playlist) -> Unit = { playlist ->
        reopenPlaylistAfterArtist = false
        isPlaylistOpen = true
        viewModel.openPlaylist(playlist)
    }

    val navigateToLocalPlaylist: (Long) -> Unit = { playlistId ->
        reopenPlaylistAfterArtist = false
        isPlaylistOpen = true
        viewModel.openLocalPlaylist(playlistId)
    }

    val navigateToSavedPlaylist: (com.example.planarm.data.local.entity.SavedPlaylistEntity) -> Unit = { saved ->
        navigateToPlaylist(
            SearchResultItem.Playlist(
                id = saved.playlistUrl,
                title = saved.title,
                uploaderName = saved.uploaderName,
                thumbnailUrl = saved.thumbnailUrl,
                playlistUrl = saved.playlistUrl
            )
        )
    }

    val closePlaylistScreen: () -> Unit = {
        isPlaylistOpen = false
        reopenPlaylistAfterArtist = false
        viewModel.closePlaylist()
    }

    val isCollectionSectionOpen = currentTab == NavigationTab.KOLEKSI && collectionSection != null

    BackHandler(
        enabled = isNowPlayingOpen ||
            isAccountOpen ||
            isPlaylistOpen ||
            artistRoute != null ||
            isCollectionSectionOpen ||
            currentTab != NavigationTab.BERANDA
    ) {
        when {
            isNowPlayingOpen -> isNowPlayingOpen = false
            isAccountOpen -> isAccountOpen = false
            isPlaylistOpen -> closePlaylistScreen()
            artistRoute != null -> navigateBackFromArtist()
            isCollectionSectionOpen -> collectionSection = null
            currentTab != NavigationTab.BERANDA -> currentTab = NavigationTab.BERANDA
        }
    }

    CompositionLocalProvider(
        LocalHazeState provides hazeState,
        LocalSongLibraryActions provides songLibraryActions
    ) {
        SharedTransitionLayout {
            AnimatedContent(
                targetState = isNowPlayingOpen,
                transitionSpec = {
                    if (targetState) {
                        (slideInVertically { it / 4 } + fadeIn()) togetherWith fadeOut()
                    } else {
                        fadeIn() togetherWith (slideOutVertically { it / 4 } + fadeOut())
                    }
                },
                label = "NowPlayingSharedTransition"
            ) { nowPlaying ->
                if (!nowPlaying) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Haze memburamkan SEMUA sumber yang aktif, termasuk layar yang sudah tertutup
                        // overlay. Layar yang tertutup tidak boleh jadi sumber, kalau tidak bar kaca
                        // di bawah menampilkan isinya (mis. hasil pencarian) secara berantakan.
                        val showArtistOverlay =
                            artistRoute != null && uiState.selectedArtistDetail != null
                        val showPlaylistOverlay =
                            isPlaylistOpen && uiState.selectedPlaylistDetail != null
                        val tabHaze = if (showArtistOverlay || showPlaylistOverlay || isAccountOpen) null else hazeState
                        val artistHaze = if (showPlaylistOverlay || isAccountOpen) null else hazeState
                        val playlistHaze = if (isAccountOpen) null else hazeState

                        // Underlying tab stays mounted so scroll position is preserved
                        CompositionLocalProvider(LocalHazeState provides tabHaze) {
                            when (currentTab) {
                                NavigationTab.BERANDA -> HomeScreen(
                                    viewModel = viewModel,
                                    onOpenArtist = navigateToSongArtist,
                                    onOpenAccount = { isAccountOpen = true }
                                )
                                NavigationTab.CARI -> SearchScreen(
                                    viewModel = viewModel,
                                    onOpenArtist = navigateToArtist,
                                    onOpenPlaylist = navigateToPlaylist
                                )
                                NavigationTab.KOLEKSI -> CollectionScreen(
                                    viewModel = viewModel,
                                    section = collectionSection,
                                    onSectionChange = { collectionSection = it },
                                    onOpenSongArtist = navigateToSongArtist,
                                    onOpenSubscribedArtist = { artist ->
                                        navigateToArtist(
                                            artist.serviceId,
                                            artist.channelUrl,
                                            artist.name,
                                            artist.avatarUrl,
                                            artist.subscriberCountText
                                        )
                                    },
                                    onOpenLocalPlaylist = navigateToLocalPlaylist,
                                    onOpenSavedPlaylist = navigateToSavedPlaylist
                                )
                            }
                        }

                        // Artist Profile overlay (preserves tab scroll & keeps floating bars visible)
                        val activeArtistDetail = uiState.selectedArtistDetail
                        if (artistRoute != null && activeArtistDetail != null) {
                            CompositionLocalProvider(LocalHazeState provides artistHaze) {
                                ArtistDetailScreen(
                                    viewModel = viewModel,
                                    artistDetail = activeArtistDetail,
                                    onBackClick = navigateBackFromArtist,
                                    onOpenPlaylist = navigateToPlaylist
                                )
                            }
                        }

                        // Album / Playlist overlay (di atas profil artis, di bawah bar melayang)
                        val activePlaylistDetail = uiState.selectedPlaylistDetail
                        if (isPlaylistOpen && activePlaylistDetail != null) {
                            CompositionLocalProvider(LocalHazeState provides playlistHaze) {
                                PlaylistDetailScreen(
                                    viewModel = viewModel,
                                    playlist = activePlaylistDetail,
                                    onBackClick = closePlaylistScreen,
                                    onOpenArtist = navigateToArtist
                                )
                            }
                        }

                        // Floating Glass MiniPlayer + BottomBar overlaid above scrollable content
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(
                                    start = PlanarDimens.ScreenPadding,
                                    end = PlanarDimens.ScreenPadding,
                                    bottom = PlanarDimens.BottomBarBottomMargin
                                ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            playbackState.currentSong?.let { activeSong ->
                                MiniPlayerBar(
                                    song = activeSong,
                                    isPlaying = playbackState.isPlaying,
                                    isLoading = playbackState.isLoading,
                                    onPlayerClick = { isNowPlayingOpen = true },
                                    onPlayPauseClick = { viewModel.togglePlayPause() },
                                    coverModifier = Modifier.sharedElement(
                                        state = rememberSharedContentState(key = "cover_${activeSong.id}"),
                                        animatedVisibilityScope = this@AnimatedContent
                                    )
                                )
                            }

                            PlanarBottomNavigation(
                                selectedTab = currentTab,
                                onTabSelected = { tab ->
                                    artistRoute = null
                                    reopenedFromNowPlaying = false
                                    viewModel.closeArtistChannel()
                                    closePlaylistScreen()
                                    if (tab == NavigationTab.KOLEKSI && currentTab == NavigationTab.KOLEKSI) {
                                        collectionSection = null
                                    }
                                    currentTab = tab
                                }
                            )
                        }

                        // Halaman Akun: layar penuh di atas segalanya (termasuk bar melayang)
                        if (isAccountOpen) {
                            AccountScreen(
                                viewModel = viewModel,
                                onClose = { isAccountOpen = false },
                                onOpenDownloads = {
                                    isAccountOpen = false
                                    artistRoute = null
                                    reopenedFromNowPlaying = false
                                    viewModel.closeArtistChannel()
                                    closePlaylistScreen()
                                    currentTab = NavigationTab.KOLEKSI
                                    collectionSection = CollectionSection.DOWNLOADS
                                }
                            )
                        }
                    }
                } else {
                    val activeSong = playbackState.currentSong
                    NowPlayingScreen(
                        viewModel = viewModel,
                        onCloseClick = { isNowPlayingOpen = false },
                        onOpenArtist = navigateToSongArtist,
                        coverModifier = if (activeSong != null) {
                            Modifier.sharedElement(
                                state = rememberSharedContentState(key = "cover_${activeSong.id}"),
                                animatedVisibilityScope = this@AnimatedContent
                            )
                        } else {
                            Modifier
                        }
                    )
                }
            }
        }

        // Lembar "Tambah ke daftar putar" dan dialog buat daftar putar (dipicu dari menu lagu mana pun)
        songToAdd?.let { song ->
            AddToPlaylistSheet(
                song = song,
                playlists = libraryPlaylists,
                onPickPlaylist = { playlist ->
                    songToAdd = null
                    viewModel.library.addSongToPlaylist(playlist.id, song) { result ->
                        val message = if (result == AddSongResult.ADDED) {
                            "Ditambahkan ke ${playlist.name}"
                        } else {
                            "Sudah ada di ${playlist.name}"
                        }
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    }
                },
                onCreatePlaylist = {
                    createPlaylistForSong = song
                    songToAdd = null
                },
                onDismiss = { songToAdd = null }
            )
        }

        createPlaylistForSong?.let { song ->
            PlaylistNameDialog(
                title = "Daftar putar baru",
                confirmLabel = "Buat dan tambahkan",
                onConfirm = { name ->
                    createPlaylistForSong = null
                    viewModel.library.createPlaylist(name, firstSong = song) {
                        Toast.makeText(context, "Ditambahkan ke $name", Toast.LENGTH_SHORT).show()
                    }
                },
                onDismiss = { createPlaylistForSong = null }
            )
        }
    }
}
