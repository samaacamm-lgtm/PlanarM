package com.example.planarm

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.planarm.ui.components.NavigationTab
import com.example.planarm.ui.main.MainViewModel
import com.example.planarm.ui.screens.CollectionScreen
import com.example.planarm.ui.screens.HomeScreen
import com.example.planarm.ui.screens.NowPlayingScreen
import com.example.planarm.ui.screens.SearchScreen
import com.example.planarm.ui.theme.PlanarMTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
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

@Composable
fun PlanarMAppContent(viewModel: MainViewModel) {
    var currentTab by remember { mutableStateOf(NavigationTab.BERANDA) }
    var isNowPlayingOpen by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        when (currentTab) {
            NavigationTab.BERANDA -> HomeScreen(
                viewModel = viewModel,
                onTabSelected = { tab -> currentTab = tab },
                onOpenNowPlaying = { isNowPlayingOpen = true }
            )
            NavigationTab.CARI -> SearchScreen(
                viewModel = viewModel,
                onTabSelected = { tab -> currentTab = tab },
                onOpenNowPlaying = { isNowPlayingOpen = true }
            )
            NavigationTab.KOLEKSI -> CollectionScreen(
                viewModel = viewModel,
                onTabSelected = { tab -> currentTab = tab },
                onOpenNowPlaying = { isNowPlayingOpen = true }
            )
        }

        AnimatedVisibility(
            visible = isNowPlayingOpen,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            NowPlayingScreen(
                viewModel = viewModel,
                onCloseClick = { isNowPlayingOpen = false }
            )
        }
    }
}
