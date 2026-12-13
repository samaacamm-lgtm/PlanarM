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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.material.icons.outlined.Person
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.planarm.ui.components.GlassSurface
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.Role
import com.example.planarm.ui.theme.PlanarAccent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.example.planarm.ui.components.CoverPlaceholder
import com.example.planarm.ui.components.MoodChip
import com.example.planarm.ui.data.DummyData
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.library.SongLibraryMenuItems
import com.example.planarm.ui.main.MainViewModel
import com.example.planarm.ui.theme.LocalHazeState
import com.example.planarm.ui.theme.PlanarBackground
import com.example.planarm.ui.theme.PlanarDimens
import com.example.planarm.ui.theme.PlanarMTheme
import com.example.planarm.ui.theme.PlanarSurface
import com.example.planarm.ui.theme.PlanarTextPrimary
import com.example.planarm.ui.theme.PlanarTextSecondary
import dev.chrisbanes.haze.hazeSource

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onOpenArtist: (DummySong) -> Unit = {},
    onOpenAccount: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val playHistory by viewModel.playHistory.collectAsState()
    val accountProfile by viewModel.account.profile.collectAsState()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val filteredRecommendations = viewModel.getFilteredRecommendations(uiState.selectedCategory)
    val greetingText = viewModel.getGreeting()

    Box(modifier = Modifier.fillMaxSize()) {
        HomeScreenContent(
            greetingText = greetingText,
            selectedCategory = uiState.selectedCategory,
            categories = DummyData.categories,
            recentlyPlayed = playHistory,
            recommendations = filteredRecommendations,
            onCategoryClick = { category -> viewModel.onCategorySelected(category) },
            onSongClick = { song -> viewModel.playSong(song, filteredRecommendations) },
            onViewArtistClick = onOpenArtist,
            recommendationSubtitle = uiState.personalizedLabel
                ?.takeIf { uiState.selectedCategory == "Semua" && uiState.personalizedRecommendations.isNotEmpty() },
            isRefreshingRecommendations = uiState.isLoadingPersonalized,
            onRefreshRecommendations = { viewModel.refreshRecommendations() }
        )

        AccountButton(
            photo = accountProfile?.photoModel,
            onClick = onOpenAccount,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = statusBarTop + 10.dp, end = 16.dp)
        )
    }
}

/** Tombol kaca 40dp di kanan atas Beranda: ikon orang, atau foto profil kalau sudah masuk. */
@Composable
private fun AccountButton(
    photo: Any?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier.size(40.dp),
        shape = CircleShape
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = "Akun" },
            contentAlignment = Alignment.Center
        ) {
            if (photo != null) {
                AsyncImage(
                    model = photo,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = null,
                    tint = PlanarTextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun HomeScreenContent(
    greetingText: String,
    selectedCategory: String,
    categories: List<String>,
    recentlyPlayed: List<DummySong>,
    recommendations: List<DummySong>,
    onCategoryClick: (String) -> Unit,
    onSongClick: (DummySong) -> Unit,
    onViewArtistClick: (DummySong) -> Unit = {},
    recommendationSubtitle: String? = null,
    isRefreshingRecommendations: Boolean = false,
    onRefreshRecommendations: (() -> Unit)? = null
) {
    val listState = rememberLazyListState()
    val hazeState = LocalHazeState.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val collapseFraction by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 180f).coerceIn(0f, 1f)
        }
    }
    val titleFontSize = lerp(30.sp, 22.sp, collapseFraction)

    val gridRows = remember(recentlyPlayed) {
        recentlyPlayed.take(4).chunked(2)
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = PlanarDimens.ScreenPadding, end = 64.dp)
                    .padding(bottom = 16.dp)
            ) {
                Text(
                    text = greetingText,
                    color = PlanarTextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Mau dengar apa hari ini?",
                    color = PlanarTextPrimary,
                    fontSize = titleFontSize,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 36.sp
                )
            }
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = PlanarDimens.ScreenPadding),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 26.dp)
            ) {
                items(categories) { category ->
                    MoodChip(
                        label = category,
                        isSelected = category == selectedCategory,
                        onClick = { onCategoryClick(category) }
                    )
                }
            }
        }

        if (gridRows.isNotEmpty()) {
            item {
                Text(
                    text = "Baru diputar",
                    color = PlanarTextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .padding(horizontal = PlanarDimens.ScreenPadding)
                        .padding(bottom = 14.dp)
                )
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
                        RecentlyPlayedGridCard(
                            song = song,
                            onClick = { onSongClick(song) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowSongs.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(14.dp))
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PlanarDimens.ScreenPadding)
                    .padding(bottom = if (recommendationSubtitle != null) 2.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rekomendasi untukmu",
                    color = PlanarTextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
                if (onRefreshRecommendations != null) {
                    Text(
                        text = if (isRefreshingRecommendations) "Memuat…" else "Segarkan",
                        color = if (isRefreshingRecommendations) PlanarTextSecondary else PlanarAccent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(
                                enabled = !isRefreshingRecommendations,
                                role = Role.Button,
                                onClick = onRefreshRecommendations
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
            if (recommendationSubtitle != null) {
                Text(
                    text = recommendationSubtitle,
                    color = PlanarTextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .padding(horizontal = PlanarDimens.ScreenPadding)
                        .padding(bottom = 10.dp)
                )
            }
        }

        items(recommendations, key = { it.id }) { song ->
            RecommendationListItem(
                song = song,
                onClick = { onSongClick(song) },
                onViewArtistClick = { onViewArtistClick(song) }
            )
        }
    }
}

@Composable
private fun RecentlyPlayedGridCard(
    song: DummySong,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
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
}

@Composable
private fun RecommendationListItem(
    song: DummySong,
    onClick: () -> Unit,
    onViewArtistClick: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val hasArtistUrl = true

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = PlanarDimens.ScreenPadding, end = 8.dp, top = 8.dp, bottom = 8.dp)
            .semantics { contentDescription = "${song.title} oleh ${song.artist}, durasi ${song.duration}" },
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverPlaceholder(
            color = song.coverColor,
            size = 52.dp,
            cornerRadius = PlanarDimens.ListCoverRadius,
            imageUrl = song.thumbUrl,
            contentDescription = "Sampul ${song.title}"
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = song.title,
                color = PlanarTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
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

        Spacer(modifier = Modifier.width(8.dp))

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

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10, widthDp = 390, heightDp = 844)
@Composable
private fun HomeScreenPreview() {
    PlanarMTheme(liquidGlassEnabled = false) {
        HomeScreenContent(
            greetingText = "Selamat malam",
            selectedCategory = "Semua",
            categories = DummyData.categories,
            recentlyPlayed = DummyData.recentlyPlayed,
            recommendations = DummyData.recommendations,
            onCategoryClick = {},
            onSongClick = {}
        )
    }
}
