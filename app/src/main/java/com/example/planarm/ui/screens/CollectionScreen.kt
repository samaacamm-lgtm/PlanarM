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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.planarm.data.local.entity.SubscribedArtistEntity
import com.example.planarm.ui.components.CoverPlaceholder
import com.example.planarm.ui.components.GlassSurface
import com.example.planarm.ui.data.DummyData
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.main.MainViewModel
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

private data class CollectionCategoryItem(
    val title: String,
    val icon: ImageVector
)

private val collectionCategories = listOf(
    CollectionCategoryItem("Daftar Putar", Icons.AutoMirrored.Outlined.QueueMusic),
    CollectionCategoryItem("Artis", Icons.Outlined.Mic),
    CollectionCategoryItem("Album", Icons.Outlined.Album),
    CollectionCategoryItem("Lagu", Icons.Outlined.MusicNote),
    CollectionCategoryItem("Unduhan", Icons.Outlined.DownloadForOffline)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionScreen(
    viewModel: MainViewModel,
    onOpenSongArtist: (DummySong) -> Unit = {},
    onOpenSubscribedArtist: (SubscribedArtistEntity) -> Unit = {}
) {
    val likedSongs by viewModel.likedSongs.collectAsState()
    val subscribedArtists by viewModel.subscribedArtists.collectAsState()
    var showArtistsSheet by remember { mutableStateOf(false) }

    CollectionScreenContent(
        newlyAddedSongs = likedSongs.ifEmpty { DummyData.recentlyPlayed },
        onSongClick = { song -> viewModel.playSong(song, likedSongs.ifEmpty { DummyData.recentlyPlayed }) },
        onViewArtistClick = onOpenSongArtist,
        onMenuClick = {},
        onCategoryClick = { category ->
            if (category == "Artis") {
                showArtistsSheet = true
            }
        }
    )

    if (showArtistsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showArtistsSheet = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = PlanarSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PlanarDimens.ScreenPadding, vertical = 16.dp)
            ) {
                Text(
                    text = "Artis Diikuti",
                    color = PlanarTextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(bottom = 14.dp)
                )

                if (subscribedArtists.isEmpty()) {
                    Text(
                        text = "Belum ada artis yang diikuti. Tekan Berlangganan di halaman profil artis.",
                        color = PlanarTextSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 28.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                    ) {
                        items(subscribedArtists, key = { it.channelUrl }) { artist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showArtistsSheet = false
                                        onOpenSubscribedArtist(artist)
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CoverPlaceholder(
                                    color = CoverPurple,
                                    size = 52.dp,
                                    cornerRadius = 26.dp,
                                    imageUrl = artist.avatarUrl,
                                    contentDescription = "Foto ${artist.name}",
                                    modifier = Modifier.clip(CircleShape)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = artist.name,
                                        color = PlanarTextPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = artist.subscriberCountText ?: "Artis",
                                        color = PlanarTextSecondary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
fun CollectionScreenContent(
    newlyAddedSongs: List<DummySong>,
    onSongClick: (DummySong) -> Unit,
    onViewArtistClick: (DummySong) -> Unit = {},
    onMenuClick: () -> Unit,
    onCategoryClick: (String) -> Unit
) {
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

                IconButton(
                    onClick = onMenuClick,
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
            }
        }

        items(collectionCategories) { category ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCategoryClick(category.title) }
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
                        fontWeight = FontWeight.SemiBold
                    )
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
    val hasArtistUrl = true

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
            onMenuClick = {},
            onCategoryClick = {}
        )
    }
}
