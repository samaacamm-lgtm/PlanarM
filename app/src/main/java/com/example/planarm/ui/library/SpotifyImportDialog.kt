package com.example.planarm.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.planarm.data.spotify.SpotifyImportProgress
import com.example.planarm.data.spotify.SpotifyImportSummary
import com.example.planarm.data.spotify.SpotifyPlaylistUrl
import com.example.planarm.data.spotify.SpotifyUrlResult
import com.example.planarm.ui.components.CoverPlaceholder
import com.example.planarm.ui.main.SpotifyImportState
import com.example.planarm.ui.theme.CoverGreen
import com.example.planarm.ui.theme.PlanarAccent
import com.example.planarm.ui.theme.PlanarDivider
import com.example.planarm.ui.theme.PlanarSurface
import com.example.planarm.ui.theme.PlanarTextPrimary
import com.example.planarm.ui.theme.PlanarTextSecondary

private val ErrorColor = Color(0xFFFF6B6B)

/**
 * Dialog "Import dari Spotify": kolom tautan, progres real-time (mis. "Menyinkronkan 10/30 lagu…"),
 * lalu ringkasan jumlah lagu yang masuk beserta daftar lagu yang tidak ditemukan.
 */
@Composable
fun SpotifyImportDialog(
    state: SpotifyImportState,
    onStart: (String) -> Unit,
    onCancel: () -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
    onOpenPlaylist: (Long) -> Unit
) {
    // Tetap di sini (bukan di dalam cabang `when`) supaya tautan tidak hilang saat "Coba lagi".
    var url by remember { mutableStateOf("") }
    var urlError by remember { mutableStateOf<String?>(null) }

    when (state) {
        SpotifyImportState.Idle -> AlertDialog(
            onDismissRequest = onClose,
            containerColor = PlanarSurface,
            title = { DialogTitle("Import dari Spotify") },
            text = {
                Column {
                    Text(
                        text = "Tempel link playlist publik Spotify. Lagunya dicari di aplikasi ini, " +
                            "lalu dimasukkan ke daftar putar baru.",
                        color = PlanarTextSecondary,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = url,
                        onValueChange = {
                            url = it
                            urlError = null
                        },
                        singleLine = true,
                        isError = urlError != null,
                        placeholder = {
                            Text("https://open.spotify.com/playlist/…", color = PlanarTextSecondary)
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = PlanarTextPrimary,
                            unfocusedTextColor = PlanarTextPrimary,
                            focusedBorderColor = PlanarAccent,
                            unfocusedBorderColor = PlanarDivider,
                            errorTextColor = PlanarTextPrimary,
                            errorBorderColor = ErrorColor,
                            cursorColor = PlanarAccent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    urlError?.let { message ->
                        Text(
                            text = message,
                            color = ErrorColor,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (val parsed = SpotifyPlaylistUrl.parse(url)) {
                            is SpotifyUrlResult.Valid -> onStart(url)
                            is SpotifyUrlResult.Invalid -> urlError = parsed.message
                        }
                    },
                    enabled = url.isNotBlank()
                ) {
                    Text(
                        text = "Impor",
                        color = if (url.isNotBlank()) PlanarAccent else PlanarTextSecondary,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onClose) { Text("Batal", color = PlanarTextSecondary) }
            }
        )

        is SpotifyImportState.Running -> RunningDialog(state.progress, onCancel)

        is SpotifyImportState.Finished -> FinishedDialog(state.summary, onClose, onOpenPlaylist)

        is SpotifyImportState.Failed -> AlertDialog(
            onDismissRequest = onClose,
            containerColor = PlanarSurface,
            title = { DialogTitle("Gagal mengimpor") },
            text = { Text(state.message, color = PlanarTextSecondary, fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = onReset) {
                    Text("Coba lagi", color = PlanarAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onClose) { Text("Tutup", color = PlanarTextSecondary) }
            }
        )
    }
}

@Composable
private fun RunningDialog(progress: SpotifyImportProgress, onCancel: () -> Unit) {
    val searching = progress.stage == SpotifyImportProgress.Stage.SEARCHING && progress.total > 0
    AlertDialog(
        // Tidak bisa ditutup dengan ketukan di luar atau tombol kembali: hanya lewat "Batalkan".
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        containerColor = PlanarSurface,
        title = { DialogTitle("Mengimpor playlist") },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CoverPlaceholder(
                        color = CoverGreen,
                        size = 56.dp,
                        cornerRadius = 12.dp,
                        imageUrl = progress.coverUrl
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = progress.playlistName ?: "Playlist Spotify",
                            color = PlanarTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (searching) {
                                "Menyinkronkan ${progress.done}/${progress.total} lagu…"
                            } else {
                                "Mengambil data playlist…"
                            },
                            color = PlanarTextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                if (searching) {
                    LinearProgressIndicator(
                        progress = { progress.done.toFloat() / progress.total },
                        color = PlanarAccent,
                        trackColor = PlanarDivider,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                } else {
                    LinearProgressIndicator(
                        color = PlanarAccent,
                        trackColor = PlanarDivider,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Batalkan", color = PlanarTextSecondary) }
        }
    )
}

@Composable
private fun FinishedDialog(
    summary: SpotifyImportSummary,
    onClose: () -> Unit,
    onOpenPlaylist: (Long) -> Unit
) {
    val playlistId = summary.localPlaylistId
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = PlanarSurface,
        title = { DialogTitle("Impor selesai") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = if (playlistId != null) {
                        "${summary.added} dari ${summary.total} lagu masuk ke daftar putar " +
                            "\"${summary.playlistName}\"."
                    } else {
                        "Tidak ada lagu yang berhasil dimasukkan, jadi daftar putar tidak dibuat."
                    },
                    color = PlanarTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (summary.duplicates > 0) {
                    SummaryNote("${summary.duplicates} lagu tidak dimasukkan dua kali karena hasil pencariannya sama.")
                }
                if (summary.mayBeTruncated) {
                    SummaryNote(
                        "Spotify hanya membagikan sekitar 100 lagu pertama lewat halaman publiknya, " +
                            "jadi playlist aslinya mungkin lebih panjang."
                    )
                }
                if (summary.failedTracks.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Tidak ditemukan (${summary.failedTracks.size}):",
                        color = PlanarTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    summary.failedTracks.forEach { track ->
                        Text(
                            text = "• ${track.label}",
                            color = PlanarTextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (playlistId != null) onOpenPlaylist(playlistId) else onClose() }) {
                Text(
                    text = if (playlistId != null) "Buka daftar putar" else "Selesai",
                    color = PlanarAccent,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            if (playlistId != null) {
                TextButton(onClick = onClose) { Text("Tutup", color = PlanarTextSecondary) }
            }
        }
    )
}

@Composable
private fun SummaryNote(text: String) {
    Text(
        text = text,
        color = PlanarTextSecondary,
        fontSize = 13.sp,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun DialogTitle(text: String) {
    Text(
        text = text,
        color = PlanarTextPrimary,
        fontSize = 20.sp,
        fontWeight = FontWeight.ExtraBold
    )
}
