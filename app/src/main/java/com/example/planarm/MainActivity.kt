package com.example.planarm

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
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
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.planarm.data.model.SearchResultItem
import com.example.planarm.ui.components.MiniPlayerBar
import com.example.planarm.ui.components.NavigationTab
import com.example.planarm.ui.components.PlanarBottomNavigation
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.main.MainViewModel
import com.example.planarm.ui.screens.ArtistDetailScreen
import com.example.planarm.ui.screens.CollectionScreen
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
            PlanarMTheme {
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
    var reopenPlaylistAfterArtist by remember { mutableStateOf(false) }

    val uiState by viewModel.uiState.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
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

    val closePlaylistScreen: () -> Unit = {
        isPlaylistOpen = false
        reopenPlaylistAfterArtist = false
        viewModel.closePlaylist()
    }

    BackHandler(
        enabled = isNowPlayingOpen ||
            isPlaylistOpen ||
            artistRoute != null ||
            currentTab != NavigationTab.BERANDA
    ) {
        when {
            isNowPlayingOpen -> isNowPlayingOpen = false
            isPlaylistOpen -> closePlaylistScreen()
            artistRoute != null -> navigateBackFromArtist()
            currentTab != NavigationTab.BERANDA -> currentTab = NavigationTab.BERANDA
        }
    }

    CompositionLocalProvider(LocalHazeState provides hazeState) {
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
                        // Underlying tab stays mounted so scroll position is preserved
                        when (currentTab) {
                            NavigationTab.BERANDA -> HomeScreen(
                                viewModel = viewModel,
                                onOpenArtist = navigateToSongArtist
                            )
                            NavigationTab.CARI -> SearchScreen(
                                viewModel = viewModel,
                                onOpenArtist = navigateToArtist,
                                onOpenPlaylist = navigateToPlaylist
                            )
                            NavigationTab.KOLEKSI -> CollectionScreen(
                                viewModel = viewModel,
                                onOpenSongArtist = navigateToSongArtist,
                                onOpenSubscribedArtist = { artist ->
                                    navigateToArtist(
                                        artist.serviceId,
                                        artist.channelUrl,
                                        artist.name,
                                        artist.avatarUrl,
                                        artist.subscriberCountText
                                    )
                                }
                            )
                        }

                        // Artist Profile overlay (preserves tab scroll & keeps floating bars visible)
                        val activeArtistDetail = uiState.selectedArtistDetail
                        if (artistRoute != null && activeArtistDetail != null) {
                            ArtistDetailScreen(
                                viewModel = viewModel,
                                artistDetail = activeArtistDetail,
                                onBackClick = navigateBackFromArtist,
                                onOpenPlaylist = navigateToPlaylist
                            )
                        }

                        // Album / Playlist overlay (di atas profil artis, di bawah bar melayang)
                        val activePlaylistDetail = uiState.selectedPlaylistDetail
                        if (isPlaylistOpen && activePlaylistDetail != null) {
                            PlaylistDetailScreen(
                                viewModel = viewModel,
                                playlist = activePlaylistDetail,
                                onBackClick = closePlaylistScreen,
                                onOpenArtist = navigateToArtist
                            )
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
                                    currentTab = tab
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
    }
}
