package com.example.planarm.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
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
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.planarm.data.model.ArtistDetail
import com.example.planarm.data.model.ArtistTab
import com.example.planarm.data.model.SearchResultItem
import com.example.planarm.ui.components.CoverPlaceholder
import com.example.planarm.ui.components.DiagonalStripePattern
import com.example.planarm.ui.components.GlassSurface
import com.example.planarm.ui.data.DummyData
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.library.SongLibraryMenuItems
import com.example.planarm.ui.main.MainViewModel
import com.example.planarm.ui.theme.CoverBlue
import com.example.planarm.ui.theme.LocalHazeState
import com.example.planarm.ui.theme.PlanarAccent
import com.example.planarm.ui.theme.PlanarBackground
import com.example.planarm.ui.theme.PlanarDimens
import com.example.planarm.ui.theme.PlanarMTheme
import com.example.planarm.ui.theme.PlanarOnAccent
import com.example.planarm.ui.theme.PlanarSurface
import com.example.planarm.ui.theme.PlanarTextPrimary
import com.example.planarm.ui.theme.PlanarTextSecondary
import dev.chrisbanes.haze.hazeSource

@Composable
fun ArtistDetailScreen(
    viewModel: MainViewModel,
    artistDetail: ArtistDetail,
    onBackClick: () -> Unit,
    onOpenPlaylist: (SearchResultItem.Playlist) -> Unit = {}
) {
    val subscriptionKey = artistDetail.channelUrl.ifBlank { artistDetail.id }
    val isSubscribedFlow = remember(subscriptionKey) {
        viewModel.isArtistSubscribed(subscriptionKey)
    }
    val isSubscribed by isSubscribedFlow.collectAsState()

    ArtistDetailScreenContent(
        artist = artistDetail,
        isSubscribed = isSubscribed,
        onBackClick = onBackClick,
        onPlayAllClick = {
            if (artistDetail.songs.isNotEmpty()) {
                viewModel.playSong(artistDetail.songs.first(), artistDetail.songs)
            }
        },
        onSubscribeClick = { viewModel.toggleSubscribeArtist(artistDetail) },
        onRetryClick = { viewModel.retryArtistProfile() },
        onSongClick = { song ->
            val index = artistDetail.songs.indexOfFirst { it.id == song.id }
            val queueFromHere = if (index >= 0) {
                artistDetail.songs.drop(index) + artistDetail.songs.take(index)
            } else {
                artistDetail.songs
            }
            viewModel.playSong(song, queueFromHere)
        },
        onToggleLikeSong = { song -> viewModel.toggleLikeSong(song) },
        onAlbumClick = onOpenPlaylist
    )
}

@Composable
fun ArtistDetailScreenContent(
    artist: ArtistDetail,
    isSubscribed: Boolean,
    onBackClick: () -> Unit,
    onPlayAllClick: () -> Unit,
    onSubscribeClick: () -> Unit,
    onRetryClick: () -> Unit,
    onSongClick: (DummySong) -> Unit,
    onToggleLikeSong: (DummySong) -> Unit = {},
    onAlbumClick: (SearchResultItem.Playlist) -> Unit = {}
) {
    val listState = rememberLazyListState()
    val hazeState = LocalHazeState.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val availableTabs = artist.availableTabs
    var selectedTab by remember(artist.id, availableTabs) {
        mutableStateOf(availableTabs.firstOrNull() ?: ArtistTab.SONGS)
    }

    val isScrolledPastBanner by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 520
        }
    }

    val bannerParallaxOffset by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                -listState.firstVisibleItemScrollOffset * 0.35f
            } else {
                -400f
            }
        }
    }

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
            // 1. Edge-to-Edge Banner (380dp) with Parallax, Scrim, Artist Name, Subscribers & Action Buttons
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                ) {
                    val bannerUrl = artist.bannerUrl ?: artist.avatarUrl
                    val placeholderColor = Color(0xFF5A2E1A)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { translationY = bannerParallaxOffset }
                    ) {
                        if (!bannerUrl.isNullOrBlank()) {
                            SubcomposeAsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(bannerUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Banner kanal ${artist.name}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                                loading = { DiagonalStripePattern(baseColor = placeholderColor) },
                                error = { DiagonalStripePattern(baseColor = placeholderColor) }
                            )
                        } else {
                            DiagonalStripePattern(baseColor = placeholderColor)
                        }
                    }

                    // Bottom gradient scrim fading cleanly into #0B0C10
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.20f),
                                        Color.Transparent,
                                        PlanarBackground.copy(alpha = 0.72f),
                                        PlanarBackground
                                    )
                                )
                            )
                    )

                    // Bottom overlay: Artist Name (42sp ExtraBold), Subscribers (15sp #D5D7E0), Buttons
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = PlanarDimens.ScreenPadding)
                            .padding(bottom = 16.dp)
                    ) {
                        Text(
                            text = artist.name.ifBlank { "Artis" },
                            color = PlanarTextPrimary,
                            fontSize = 42.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 46.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (!artist.subscriberCountText.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = artist.subscriberCountText,
                                color = Color(0xFFD5D7E0),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Play Button (Solid Orange, 48dp height)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(PlanarAccent)
                                    .clickable(
                                        enabled = artist.songs.isNotEmpty(),
                                        role = Role.Button,
                                        onClick = onPlayAllClick
                                    )
                                    .semantics { contentDescription = "Putar lagu ${artist.name}" },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = PlanarOnAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Putar",
                                        color = PlanarOnAccent,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Subscribe Button (Glass Pill, 48dp height)
                            GlassSurface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable(role = Role.Button, onClick = onSubscribeClick)
                                    .semantics {
                                        contentDescription = if (isSubscribed) {
                                            "Berhenti berlangganan ${artist.name}"
                                        } else {
                                            "Berlangganan ${artist.name}"
                                        }
                                    },
                                shape = RoundedCornerShape(999.dp),
                                hazeState = null,
                                tintColor = if (isSubscribed) {
                                    PlanarAccent.copy(alpha = 0.22f)
                                } else {
                                    Color.White.copy(alpha = 0.10f)
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = if (isSubscribed) Icons.Default.Check else Icons.Default.Add,
                                        contentDescription = null,
                                        tint = if (isSubscribed) PlanarAccent else PlanarTextPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isSubscribed) "Dilanggan" else "Berlangganan",
                                        color = if (isSubscribed) PlanarAccent else PlanarTextPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Glass Segmented Control (padding 4dp, segment height 36dp)
            if (availableTabs.size > 1) {
                item {
                    GlassSegmentedControl(
                        tabs = availableTabs,
                        selectedTab = selectedTab,
                        onTabSelected = { selectedTab = it },
                        modifier = Modifier
                            .padding(horizontal = PlanarDimens.ScreenPadding)
                            .padding(top = 6.dp, bottom = 20.dp)
                    )
                }
            } else {
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // 3. Content Area: Loading Skeleton / Error / Selected Tab
            when {
                artist.isLoading && artist.songs.isEmpty() -> {
                    item {
                        Text(
                            text = "Lagu populer",
                            color = PlanarTextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .padding(horizontal = PlanarDimens.ScreenPadding)
                                .padding(bottom = 12.dp)
                        )
                    }
                    items(5) {
                        ArtistSongSkeletonRow()
                    }
                }

                artist.error != null && artist.songs.isEmpty() -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = artist.error,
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
                }

                selectedTab == ArtistTab.SONGS -> {
                    item {
                        Text(
                            text = "Lagu populer",
                            color = PlanarTextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .padding(horizontal = PlanarDimens.ScreenPadding)
                                .padding(bottom = 8.dp)
                        )
                    }

                    itemsIndexed(artist.songs, key = { index, song -> "${song.id}_$index" }) { index, song ->
                        NumberedArtistSongRow(
                            trackNumber = index + 1,
                            song = song,
                            onClick = { onSongClick(song) },
                            onToggleLike = { onToggleLikeSong(song) }
                        )
                    }
                }

                selectedTab == ArtistTab.ALBUMS -> {
                    val albumRows = artist.albums.chunked(2)
                    item {
                        Text(
                            text = "Album & Daftar Putar",
                            color = PlanarTextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .padding(horizontal = PlanarDimens.ScreenPadding)
                                .padding(bottom = 14.dp)
                        )
                    }
                    items(albumRows) { rowAlbums ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PlanarDimens.ScreenPadding)
                                .padding(bottom = PlanarDimens.GridSpacing),
                            horizontalArrangement = Arrangement.spacedBy(PlanarDimens.GridSpacing)
                        ) {
                            rowAlbums.forEach { album ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onAlbumClick(album) }
                                ) {
                                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                        CoverPlaceholder(
                                            color = CoverBlue,
                                            size = maxWidth,
                                            cornerRadius = PlanarDimens.GridCoverRadius,
                                            imageUrl = album.thumbnailUrl,
                                            contentDescription = "Sampul ${album.title}"
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = album.title,
                                        color = PlanarTextPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = album.songCountText ?: "Album",
                                        color = PlanarTextSecondary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (rowAlbums.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                selectedTab == ArtistTab.ABOUT -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PlanarDimens.ScreenPadding)
                        ) {
                            Text(
                                text = "Tentang ${artist.name}",
                                color = PlanarTextPrimary,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                            Text(
                                text = artist.description.orEmpty(),
                                color = PlanarTextSecondary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                lineHeight = 22.sp
                            )
                        }
                    }
                }
            }
        }

        // 4. Floating Glass Top Bar (Collapsing Artist Title + 44dp Back & Menu Buttons)
        val topPadding = maxOf(statusBarTop + 8.dp, 40.dp)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        ) {
            AnimatedVisibility(
                visible = isScrolledPastBanner,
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
                            text = artist.name,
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
                    .padding(top = topPadding, start = PlanarDimens.ScreenPadding, end = PlanarDimens.ScreenPadding),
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
                                contentDescription = "Opsi artis",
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
                            text = { Text("Putar semua lagu", color = PlanarTextPrimary) },
                            onClick = {
                                showTopMenu = false
                                onPlayAllClick()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (isSubscribed) "Berhenti berlangganan" else "Berlangganan",
                                    color = PlanarTextPrimary
                                )
                            },
                            onClick = {
                                showTopMenu = false
                                onSubscribeClick()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassSegmentedControl(
    tabs: List<ArtistTab>,
    selectedTab: ArtistTab,
    onTabSelected: (ArtistTab) -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp),
        shape = RoundedCornerShape(999.dp),
        hazeState = null
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val isSelected = tab == selectedTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (isSelected) PlanarAccent.copy(alpha = 0.22f) else Color.Transparent
                        )
                        .clickable(role = Role.Tab, onClick = { onTabSelected(tab) }),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        color = if (isSelected) PlanarAccent else PlanarTextSecondary,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberedArtistSongRow(
    trackNumber: Int,
    song: DummySong,
    onClick: () -> Unit,
    onToggleLike: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clickable(onClick = onClick)
            .padding(start = PlanarDimens.ScreenPadding, end = 8.dp)
            .semantics {
                contentDescription = "Putar $trackNumber ${song.title}, durasi ${song.duration}"
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = trackNumber.toString(),
            color = PlanarTextSecondary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(28.dp),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.width(10.dp))

        CoverPlaceholder(
            color = song.coverColor,
            size = 48.dp,
            cornerRadius = 10.dp,
            imageUrl = song.thumbUrl,
            contentDescription = "Sampul ${song.title}"
        )

        Spacer(modifier = Modifier.width(14.dp))

        Text(
            text = song.title,
            color = PlanarTextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = song.duration,
            color = PlanarTextSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )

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
                DropdownMenuItem(
                    text = { Text("Sukai lagu", color = PlanarTextPrimary) },
                    onClick = {
                        showMenu = false
                        onToggleLike()
                    }
                )
                SongLibraryMenuItems(song) { showMenu = false }
            }
        }
    }
}

@Composable
private fun ArtistSongSkeletonRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = PlanarDimens.ScreenPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 18.dp, height = 14.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(PlanarSurface)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(PlanarSurface)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(PlanarSurface)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.38f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(PlanarSurface.copy(alpha = 0.7f))
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10, widthDp = 390, heightDp = 844)
@Composable
private fun ArtistDetailLoadedPreview() {
    PlanarMTheme(liquidGlassEnabled = false) {
        ArtistDetailScreenContent(
            artist = ArtistDetail(
                id = "kroi",
                name = "Kroi",
                subscriberCountText = "420K pelanggan",
                description = "Band funk/soul asal Tokyo dengan groove modern.",
                songs = DummyData.recommendations
            ),
            isSubscribed = false,
            onBackClick = {},
            onPlayAllClick = {},
            onSubscribeClick = {},
            onRetryClick = {},
            onSongClick = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10, widthDp = 390, heightDp = 844)
@Composable
private fun ArtistDetailSubscribedPreview() {
    PlanarMTheme(liquidGlassEnabled = false) {
        ArtistDetailScreenContent(
            artist = ArtistDetail(
                id = "kroi",
                name = "Kroi",
                subscriberCountText = "420K pelanggan",
                songs = DummyData.recommendations
            ),
            isSubscribed = true,
            onBackClick = {},
            onPlayAllClick = {},
            onSubscribeClick = {},
            onRetryClick = {},
            onSongClick = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10, widthDp = 390, heightDp = 844)
@Composable
private fun ArtistDetailLoadingPreview() {
    PlanarMTheme(liquidGlassEnabled = false) {
        ArtistDetailScreenContent(
            artist = ArtistDetail(
                id = "loading",
                name = "Kroi",
                isLoading = true
            ),
            isSubscribed = false,
            onBackClick = {},
            onPlayAllClick = {},
            onSubscribeClick = {},
            onRetryClick = {},
            onSongClick = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10, widthDp = 390, heightDp = 844)
@Composable
private fun ArtistDetailErrorPreview() {
    PlanarMTheme(liquidGlassEnabled = false) {
        ArtistDetailScreenContent(
            artist = ArtistDetail(
                id = "error",
                name = "Kroi",
                error = "Gagal memuat profil artis. Periksa koneksi internet Anda."
            ),
            isSubscribed = false,
            onBackClick = {},
            onPlayAllClick = {},
            onSubscribeClick = {},
            onRetryClick = {},
            onSongClick = {}
        )
    }
}
