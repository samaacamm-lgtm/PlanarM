package com.example.planarm.ui.screens

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.planarm.data.download.DownloadState
import com.example.planarm.data.local.entity.DownloadedSongEntity
import com.example.planarm.data.local.entity.SavedPlaylistEntity
import com.example.planarm.data.local.entity.SubscribedArtistEntity
import com.example.planarm.ui.components.CoverPlaceholder
import com.example.planarm.ui.components.GlassSurface
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.library.ConfirmDialog
import com.example.planarm.ui.library.PlaylistNameDialog
import com.example.planarm.ui.library.SongLibraryMenuItems
import com.example.planarm.ui.main.PlaylistSummary
import com.example.planarm.ui.theme.CoverBlue
import com.example.planarm.ui.theme.CoverPurple
import com.example.planarm.ui.theme.LocalHazeState
import com.example.planarm.ui.theme.PlanarAccent
import com.example.planarm.ui.theme.PlanarBackground
import com.example.planarm.ui.theme.PlanarDimens
import com.example.planarm.ui.theme.PlanarOnAccent
import com.example.planarm.ui.theme.PlanarSurface
import com.example.planarm.ui.theme.PlanarTextPrimary
import com.example.planarm.ui.theme.PlanarTextSecondary
import dev.chrisbanes.haze.hazeSource

// ---------------------------------------------------------------------------------------
// Kerangka & komponen bersama
// ---------------------------------------------------------------------------------------

/** Kerangka satu bagian Koleksi: tombol kembali, judul, aksi opsional, lalu isi daftar. */
@Composable
internal fun SectionScaffold(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit
) {
    val hazeState = LocalHazeState.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PlanarBackground)
            .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier),
        contentPadding = PaddingValues(
            top = statusBarTop + 8.dp,
            bottom = PlanarDimens.ScrollBottomContentPadding
        )
    ) {
        item(key = "section_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PlanarDimens.ScreenPadding)
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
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
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    color = PlanarTextPrimary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                actions()
            }
        }
        content()
    }
}

@Composable
internal fun GlassIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        GlassSurface(
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
            hazeState = null
        ) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = PlanarTextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
internal fun EmptyHint(text: String) {
    Text(
        text = text,
        color = PlanarTextSecondary,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp)
    )
}

@Composable
internal fun SubsectionTitle(text: String) {
    Text(
        text = text,
        color = PlanarTextPrimary,
        fontSize = 20.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier
            .padding(horizontal = PlanarDimens.ScreenPadding)
            .padding(top = 20.dp, bottom = 6.dp)
    )
}

/** Baris standar: sampul, judul, subjudul, dan elemen di kanan (biasanya menu). */
@Composable
internal fun LibraryRow(
    title: String,
    subtitle: String?,
    coverUrl: String?,
    coverColor: Color,
    onClick: () -> Unit,
    circleCover: Boolean = false,
    titleColor: Color = PlanarTextPrimary,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .clickable(onClick = onClick)
            .padding(start = PlanarDimens.ScreenPadding, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverPlaceholder(
            color = coverColor,
            size = 52.dp,
            cornerRadius = if (circleCover) 26.dp else PlanarDimens.ListCoverRadius,
            imageUrl = coverUrl,
            contentDescription = "Sampul $title",
            modifier = if (circleCover) Modifier.clip(CircleShape) else Modifier
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = titleColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = PlanarTextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing()
    }
}

/** Tombol titik tiga dengan menu; isi menu menerima fungsi `dismiss`. */
@Composable
internal fun RowMenu(
    contentDescription: String,
    items: @Composable (dismiss: () -> Unit) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = contentDescription,
                tint = PlanarTextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = PlanarSurface
        ) {
            items { expanded = false }
        }
    }
}

@Composable
internal fun MenuEntry(text: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, color = PlanarTextPrimary) },
        onClick = onClick
    )
}

@Composable
internal fun PlayShuffleRow(
    onPlay: () -> Unit,
    onShuffle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PlanarDimens.ScreenPadding)
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(46.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(PlanarAccent)
                .clickable(role = Role.Button, onClick = onPlay),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = PlanarOnAccent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Putar", color = PlanarOnAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        GlassSurface(
            modifier = Modifier
                .weight(1f)
                .height(46.dp),
            shape = RoundedCornerShape(999.dp),
            hazeState = null
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(role = Role.Button, onClick = onShuffle),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shuffle,
                    contentDescription = null,
                    tint = PlanarTextPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Acak", color = PlanarTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------
// Daftar Putar
// ---------------------------------------------------------------------------------------

@Composable
internal fun PlaylistsSection(
    playlists: List<PlaylistSummary>,
    savedPlaylists: List<SavedPlaylistEntity>,
    onBack: () -> Unit,
    onCreate: (String) -> Unit,
    onOpenLocal: (Long) -> Unit,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
    onOpenSaved: (SavedPlaylistEntity) -> Unit,
    onRemoveSaved: (String) -> Unit,
    onImportSpotify: () -> Unit = {}
) {
    var showCreate by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistSummary?>(null) }
    var deleteTarget by remember { mutableStateOf<PlaylistSummary?>(null) }

    SectionScaffold(
        title = "Daftar Putar",
        onBack = onBack,
        actions = {
            GlassIconAction(Icons.Default.Link, "Import dari Spotify") { onImportSpotify() }
            GlassIconAction(Icons.Default.Add, "Buat daftar putar") { showCreate = true }
        }
    ) {
        if (playlists.isEmpty() && savedPlaylists.isEmpty()) {
            item(key = "empty") {
                EmptyHint("Belum ada daftar putar. Ketuk + di kanan atas untuk membuatnya, lalu tambahkan lagu dari menu titik tiga. Atau ketuk ikon tautan untuk mengimpor playlist dari Spotify.")
            }
        }

        items(playlists, key = { "local_${it.id}" }) { playlist ->
            LibraryRow(
                title = playlist.name,
                subtitle = "${playlist.songCount} lagu",
                coverUrl = playlist.coverUrl,
                coverColor = CoverPurple,
                onClick = { onOpenLocal(playlist.id) }
            ) {
                RowMenu("Opsi ${playlist.name}") { dismiss ->
                    MenuEntry("Buka") {
                        dismiss()
                        onOpenLocal(playlist.id)
                    }
                    MenuEntry("Ganti nama") {
                        dismiss()
                        renameTarget = playlist
                    }
                    MenuEntry("Hapus daftar putar") {
                        dismiss()
                        deleteTarget = playlist
                    }
                }
            }
        }

        if (savedPlaylists.isNotEmpty()) {
            item(key = "saved_title") { SubsectionTitle("Disimpan dari YouTube") }
            items(savedPlaylists, key = { "saved_${it.playlistUrl}" }) { saved ->
                LibraryRow(
                    title = saved.title,
                    subtitle = saved.uploaderName,
                    coverUrl = saved.thumbnailUrl,
                    coverColor = CoverBlue,
                    onClick = { onOpenSaved(saved) }
                ) {
                    RowMenu("Opsi ${saved.title}") { dismiss ->
                        MenuEntry("Hapus dari koleksi") {
                            dismiss()
                            onRemoveSaved(saved.playlistUrl)
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        PlaylistNameDialog(
            title = "Daftar putar baru",
            confirmLabel = "Buat",
            onConfirm = { name ->
                showCreate = false
                onCreate(name)
            },
            onDismiss = { showCreate = false }
        )
    }

    renameTarget?.let { target ->
        PlaylistNameDialog(
            title = "Ganti nama",
            confirmLabel = "Simpan",
            initialName = target.name,
            onConfirm = { name ->
                renameTarget = null
                onRename(target.id, name)
            },
            onDismiss = { renameTarget = null }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "Hapus daftar putar?",
            message = "\"${target.name}\" akan dihapus. Lagu di dalamnya tidak ikut terhapus dari perpustakaanmu.",
            confirmLabel = "Hapus",
            onConfirm = {
                deleteTarget = null
                onDelete(target.id)
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

// ---------------------------------------------------------------------------------------
// Artis
// ---------------------------------------------------------------------------------------

@Composable
internal fun ArtistsSection(
    artists: List<SubscribedArtistEntity>,
    onBack: () -> Unit,
    onOpenArtist: (SubscribedArtistEntity) -> Unit,
    onUnsubscribe: (SubscribedArtistEntity) -> Unit
) {
    SectionScaffold(title = "Artis", onBack = onBack) {
        if (artists.isEmpty()) {
            item(key = "empty") {
                EmptyHint("Belum ada artis yang kamu ikuti. Buka profil artis lalu tekan Berlangganan.")
            }
        }
        items(artists, key = { it.channelUrl }) { artist ->
            LibraryRow(
                title = artist.name,
                subtitle = artist.subscriberCountText ?: "Artis",
                coverUrl = artist.avatarUrl,
                coverColor = CoverPurple,
                circleCover = true,
                onClick = { onOpenArtist(artist) }
            ) {
                RowMenu("Opsi ${artist.name}") { dismiss ->
                    MenuEntry("Buka profil") {
                        dismiss()
                        onOpenArtist(artist)
                    }
                    MenuEntry("Berhenti berlangganan") {
                        dismiss()
                        onUnsubscribe(artist)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------
// Album
// ---------------------------------------------------------------------------------------

@Composable
internal fun AlbumsSection(
    albums: List<SavedPlaylistEntity>,
    onBack: () -> Unit,
    onOpenAlbum: (SavedPlaylistEntity) -> Unit,
    onRemove: (String) -> Unit
) {
    SectionScaffold(title = "Album", onBack = onBack) {
        if (albums.isEmpty()) {
            item(key = "empty") {
                EmptyHint("Belum ada album tersimpan. Buka sebuah album lalu pilih \"Simpan ke koleksi\" di menu titik tiga.")
            }
        }
        items(albums.chunked(2), key = { row -> row.first().playlistUrl }) { rowAlbums ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PlanarDimens.ScreenPadding)
                    .padding(bottom = PlanarDimens.GridSpacing),
                horizontalArrangement = Arrangement.spacedBy(PlanarDimens.GridSpacing)
            ) {
                rowAlbums.forEach { album ->
                    AlbumGridCard(
                        album = album,
                        onClick = { onOpenAlbum(album) },
                        onRemove = { onRemove(album.playlistUrl) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowAlbums.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AlbumGridCard(
    album: SavedPlaylistEntity,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Buka album ${album.title}" }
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = album.title,
                    color = PlanarTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = album.uploaderName.orEmpty(),
                    color = PlanarTextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            RowMenu("Opsi ${album.title}") { dismiss ->
                MenuEntry("Buka album") {
                    dismiss()
                    onClick()
                }
                MenuEntry("Hapus dari koleksi") {
                    dismiss()
                    onRemove()
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------
// Lagu (yang disukai)
// ---------------------------------------------------------------------------------------

@Composable
internal fun LikedSongsSection(
    songs: List<DummySong>,
    onBack: () -> Unit,
    onPlay: (DummySong) -> Unit,
    onShuffle: () -> Unit,
    onUnlike: (DummySong) -> Unit,
    onOpenArtist: (DummySong) -> Unit
) {
    SectionScaffold(title = "Lagu", onBack = onBack) {
        if (songs.isEmpty()) {
            item(key = "empty") {
                EmptyHint("Belum ada lagu yang kamu sukai. Pilih \"Sukai lagu\" di menu titik tiga atau tombol hati di pemutar.")
            }
        } else {
            item(key = "play_shuffle") {
                PlayShuffleRow(onPlay = { onPlay(songs.first()) }, onShuffle = onShuffle)
            }
            items(songs, key = { it.id }) { song ->
                SongLibraryRow(
                    song = song,
                    subtitle = song.artist,
                    onClick = { onPlay(song) }
                ) { dismiss ->
                    MenuEntry("Putar sekarang") {
                        dismiss()
                        onPlay(song)
                    }
                    SongLibraryMenuItems(song, dismiss)
                    MenuEntry("Hapus dari lagu disukai") {
                        dismiss()
                        onUnlike(song)
                    }
                    if (!song.uploaderUrl.isNullOrBlank()) {
                        MenuEntry("Lihat artis") {
                            dismiss()
                            onOpenArtist(song)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SongLibraryRow(
    song: DummySong,
    subtitle: String?,
    onClick: () -> Unit,
    menu: @Composable (dismiss: () -> Unit) -> Unit
) {
    LibraryRow(
        title = song.title,
        subtitle = subtitle,
        coverUrl = song.thumbUrl,
        coverColor = song.coverColor,
        onClick = onClick
    ) {
        RowMenu("Opsi untuk ${song.title}", menu)
    }
}

// ---------------------------------------------------------------------------------------
// Unduhan
// ---------------------------------------------------------------------------------------

@Composable
internal fun DownloadsSection(
    downloads: List<DownloadedSongEntity>,
    songs: List<DummySong>,
    pending: Map<String, DummySong>,
    states: Map<String, DownloadState>,
    onBack: () -> Unit,
    onPlay: (DummySong) -> Unit,
    onShuffle: () -> Unit,
    onDelete: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRetry: (DummySong) -> Unit,
    onDeleteAll: () -> Unit,
    onOpenArtist: (DummySong) -> Unit
) {
    val context = LocalContext.current
    var confirmDeleteAll by remember { mutableStateOf(false) }
    val hasAnything = downloads.isNotEmpty() || pending.isNotEmpty()
    val totalSize = downloads.sumOf { it.fileSize }

    SectionScaffold(
        title = "Unduhan",
        onBack = onBack,
        actions = {
            if (hasAnything) {
                TextButton(onClick = { confirmDeleteAll = true }) {
                    Text("Hapus semua", color = PlanarAccent, fontWeight = FontWeight.Bold)
                }
            }
        }
    ) {
        if (!hasAnything) {
            item(key = "empty") {
                EmptyHint("Belum ada lagu yang diunduh. Pilih \"Unduh\" di menu titik tiga sebuah lagu supaya bisa diputar offline.")
            }
        }

        if (pending.isNotEmpty()) {
            item(key = "pending_title") { SubsectionTitle("Sedang diunduh") }
            items(pending.values.toList(), key = { "pending_${it.id}" }) { song ->
                val state = states[song.id]
                PendingDownloadRow(
                    song = song,
                    state = state,
                    onCancel = { onCancel(song.id) },
                    onRetry = { onRetry(song) }
                )
            }
        }

        if (downloads.isNotEmpty()) {
            item(key = "downloaded_title") {
                SubsectionTitle(
                    "Tersimpan di perangkat · ${downloads.size} lagu · " +
                        Formatter.formatShortFileSize(context, totalSize)
                )
            }
            item(key = "play_shuffle") {
                PlayShuffleRow(onPlay = { onPlay(songs.first()) }, onShuffle = onShuffle)
            }
            items(downloads, key = { "downloaded_${it.id}" }) { entity ->
                val song = songs.firstOrNull { it.id == entity.id } ?: return@items
                SongLibraryRow(
                    song = song,
                    subtitle = "${song.artist} · ${Formatter.formatShortFileSize(context, entity.fileSize)}",
                    onClick = { onPlay(song) }
                ) { dismiss ->
                    MenuEntry("Putar sekarang") {
                        dismiss()
                        onPlay(song)
                    }
                    SongLibraryMenuItems(song, dismiss)
                    if (!song.uploaderUrl.isNullOrBlank()) {
                        MenuEntry("Lihat artis") {
                            dismiss()
                            onOpenArtist(song)
                        }
                    }
                }
            }
        }
    }

    if (confirmDeleteAll) {
        ConfirmDialog(
            title = "Hapus semua unduhan?",
            message = "Semua file unduhan di perangkat ini akan dihapus dan unduhan yang berjalan dibatalkan. Lagu tetap bisa diputar lewat streaming.",
            confirmLabel = "Hapus semua",
            onConfirm = {
                confirmDeleteAll = false
                onDeleteAll()
            },
            onDismiss = { confirmDeleteAll = false }
        )
    }
}

@Composable
private fun PendingDownloadRow(
    song: DummySong,
    state: DownloadState?,
    onCancel: () -> Unit,
    onRetry: () -> Unit
) {
    val failed = state as? DownloadState.Failed
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clickable(enabled = failed != null, onClick = onRetry)
            .padding(start = PlanarDimens.ScreenPadding, end = 4.dp),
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
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = PlanarTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (failed != null) {
                Text(
                    text = "Gagal: ${failed.message}. Ketuk untuk coba lagi.",
                    color = PlanarTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = if (state is DownloadState.Downloading) "Mengunduh…" else "Menunggu antrean…",
                    color = PlanarTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(6.dp))
                val progress = (state as? DownloadState.Downloading)?.progress ?: -1f
                if (progress >= 0f) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = PlanarAccent,
                        trackColor = PlanarSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                } else {
                    LinearProgressIndicator(
                        color = PlanarAccent,
                        trackColor = PlanarSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
            }
        }
        IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = if (failed != null) "Hapus dari daftar" else "Batalkan unduhan",
                tint = PlanarTextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
