package com.example.planarm.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.planarm.data.download.DownloadState
import com.example.planarm.ui.components.CoverPlaceholder
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.main.PlaylistSummary
import com.example.planarm.ui.theme.CoverPurple
import com.example.planarm.ui.theme.PlanarAccent
import com.example.planarm.ui.theme.PlanarBackground
import com.example.planarm.ui.theme.PlanarDimens
import com.example.planarm.ui.theme.PlanarDivider
import com.example.planarm.ui.theme.PlanarSurface
import com.example.planarm.ui.theme.PlanarTextPrimary
import com.example.planarm.ui.theme.PlanarTextSecondary

/**
 * Aksi perpustakaan yang tersedia di menu "titik tiga" setiap lagu (tambah ke daftar putar,
 * unduh, hapus unduhan). Disediakan sekali di MainActivity lewat [LocalSongLibraryActions]
 * supaya semua layar cukup memanggil [SongLibraryMenuItems].
 */
data class SongLibraryActions(
    val downloadStates: Map<String, DownloadState> = emptyMap(),
    val downloadedIds: Set<String> = emptySet(),
    val onAddToPlaylist: (DummySong) -> Unit = {},
    val onDownload: (DummySong) -> Unit = {},
    val onCancelDownload: (String) -> Unit = {},
    val onDeleteDownload: (String) -> Unit = {}
)

val LocalSongLibraryActions = compositionLocalOf { SongLibraryActions() }

/** Item menu perpustakaan untuk satu lagu. Panggil di dalam `DropdownMenu { ... }`. */
@Composable
fun SongLibraryMenuItems(song: DummySong, onDismiss: () -> Unit) {
    val actions = LocalSongLibraryActions.current
    val state = actions.downloadStates[song.id]
    val isDownloaded = song.id in actions.downloadedIds

    DropdownMenuItem(
        text = { Text("Tambah ke daftar putar", color = PlanarTextPrimary) },
        onClick = {
            onDismiss()
            actions.onAddToPlaylist(song)
        }
    )

    when {
        isDownloaded -> DropdownMenuItem(
            text = { Text("Hapus unduhan", color = PlanarTextPrimary) },
            onClick = {
                onDismiss()
                actions.onDeleteDownload(song.id)
            }
        )

        state is DownloadState.Downloading || state is DownloadState.Queued -> {
            val percent = (state as? DownloadState.Downloading)
                ?.progress
                ?.takeIf { it >= 0f }
                ?.let { " (${(it * 100).toInt()}%)" }
                .orEmpty()
            DropdownMenuItem(
                text = { Text("Batalkan unduhan$percent", color = PlanarTextPrimary) },
                onClick = {
                    onDismiss()
                    actions.onCancelDownload(song.id)
                }
            )
        }

        else -> DropdownMenuItem(
            text = {
                Text(
                    if (state is DownloadState.Failed) "Unduh lagi" else "Unduh",
                    color = PlanarTextPrimary
                )
            },
            onClick = {
                onDismiss()
                actions.onDownload(song)
            }
        )
    }
}

/** Dialog satu kolom teks untuk membuat / mengganti nama daftar putar. */
@Composable
fun PlaylistNameDialog(
    title: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    initialName: String = "",
    placeholder: String = "Nama daftar putar"
) {
    var name by remember { mutableStateOf(initialName) }
    val canConfirm = name.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PlanarSurface,
        title = {
            Text(
                text = title,
                color = PlanarTextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= MAX_PLAYLIST_NAME_LENGTH) name = it },
                singleLine = true,
                placeholder = { Text(placeholder, color = PlanarTextSecondary) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = PlanarTextPrimary,
                    unfocusedTextColor = PlanarTextPrimary,
                    focusedBorderColor = PlanarAccent,
                    unfocusedBorderColor = PlanarDivider,
                    cursorColor = PlanarAccent
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim()) }, enabled = canConfirm) {
                Text(
                    text = confirmLabel,
                    color = if (canConfirm) PlanarAccent else PlanarTextSecondary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = PlanarTextSecondary)
            }
        }
    )
}

/** Dialog konfirmasi untuk aksi yang menghapus sesuatu. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PlanarSurface,
        title = {
            Text(
                text = title,
                color = PlanarTextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = { Text(text = message, color = PlanarTextSecondary, fontSize = 15.sp) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = PlanarAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = PlanarTextSecondary)
            }
        }
    )
}

/** Lembar bawah untuk memilih daftar putar tujuan penambahan [song]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    song: DummySong,
    playlists: List<PlaylistSummary>,
    onPickPlaylist: (PlaylistSummary) -> Unit,
    onCreatePlaylist: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        containerColor = PlanarSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PlanarDimens.ScreenPadding)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Tambah ke daftar putar",
                color = PlanarTextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = song.title,
                color = PlanarTextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onCreatePlaylist)
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(PlanarDimens.ListCoverRadius))
                        .background(PlanarBackground),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = PlanarAccent,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = "Daftar putar baru",
                    color = PlanarAccent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (playlists.isEmpty()) {
                Text(
                    text = "Kamu belum punya daftar putar. Buat yang pertama dulu.",
                    color = PlanarTextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 8.dp, bottom = 12.dp)
                )
            } else {
                Spacer(modifier = Modifier.height(4.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(playlists, key = { it.id }) { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPickPlaylist(playlist) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoverPlaceholder(
                                color = CoverPurple,
                                size = 52.dp,
                                cornerRadius = PlanarDimens.ListCoverRadius,
                                imageUrl = playlist.coverUrl,
                                contentDescription = "Sampul ${playlist.name}"
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    color = PlanarTextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${playlist.songCount} lagu",
                                    color = PlanarTextSecondary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val MAX_PLAYLIST_NAME_LENGTH = 60
