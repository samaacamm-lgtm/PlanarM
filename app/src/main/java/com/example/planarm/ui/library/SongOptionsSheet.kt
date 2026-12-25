package com.example.planarm.ui.library

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.planarm.data.download.DownloadState
import com.example.planarm.ui.components.CoverPlaceholder
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.theme.PlanarAccent
import com.example.planarm.ui.theme.PlanarDivider
import com.example.planarm.ui.theme.PlanarSurface
import com.example.planarm.ui.theme.PlanarTextPrimary
import com.example.planarm.ui.theme.PlanarTextSecondary

/** Pilihan tambahan khusus sebuah layar (mis. "Hapus dari daftar putar"), ditaruh di akhir daftar. */
data class SongOption(
    val icon: ImageVector,
    val label: String,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

private val DestructiveColor = Color(0xFFFF6B6B)
private val VideoIdPattern = Regex("""^[A-Za-z0-9_-]{11}$""")

/**
 * Popup menu titik tiga untuk sebuah lagu: lembar bawah berisi sampul, judul, dan artis, lalu
 * Bagikan, Tambahkan ke Lagu yang Disukai, Tambahkan ke playlist, Tambahkan ke Antrean, Buka
 * Antrean, Unduh, dan Buka artis. Aksinya disediakan lewat [LocalSongLibraryActions].
 *
 * @param onOpenQueue ganti perilaku "Buka Antrean" (mis. di layar pemutar yang sudah punya antrean).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongOptionsSheet(
    song: DummySong,
    onDismiss: () -> Unit,
    onOpenQueue: (() -> Unit)? = null,
    extraOptions: List<SongOption> = emptyList()
) {
    val actions = LocalSongLibraryActions.current
    val context = LocalContext.current
    val liked by remember(song.id) { actions.likedFlow(song.id) }.collectAsState()

    // Menutup lembar dulu, baru menjalankan aksinya.
    fun choose(action: () -> Unit): () -> Unit = {
        onDismiss()
        action()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = PlanarSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoverPlaceholder(
                    color = song.coverColor,
                    size = 64.dp,
                    cornerRadius = 8.dp,
                    imageUrl = song.thumbUrl,
                    contentDescription = "Sampul ${song.title}"
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = PlanarTextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        color = PlanarTextSecondary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(PlanarDivider)
            )

            OptionRow(
                icon = { OptionIcon(Icons.Outlined.Share) },
                label = "Bagikan",
                onClick = choose { shareSong(context, song) }
            )
            OptionRow(
                icon = { HeartTile() },
                label = if (liked) "Hapus dari Lagu yang Disukai" else "Tambahkan ke Lagu yang Disukai",
                onClick = choose { actions.onToggleLike(song) }
            )
            OptionRow(
                icon = { OptionIcon(Icons.Outlined.AddCircleOutline) },
                label = "Tambahkan ke playlist",
                onClick = choose { actions.onAddToPlaylist(song) }
            )
            OptionRow(
                icon = { OptionIcon(Icons.AutoMirrored.Outlined.PlaylistAdd) },
                label = "Tambahkan ke Antrean",
                onClick = choose { actions.onAddToQueue(song) }
            )
            OptionRow(
                icon = { OptionIcon(Icons.AutoMirrored.Outlined.QueueMusic) },
                label = "Buka Antrean",
                onClick = choose { (onOpenQueue ?: actions.onOpenQueue)() }
            )

            DownloadOption(song, actions, onDismiss)

            if (!song.uploaderUrl.isNullOrBlank()) {
                OptionRow(
                    icon = { OptionIcon(Icons.Outlined.PersonOutline) },
                    label = "Buka artis",
                    onClick = choose { actions.onOpenArtist(song) }
                )
            }

            extraOptions.forEach { option ->
                OptionRow(
                    icon = {
                        OptionIcon(option.icon, tint = if (option.destructive) DestructiveColor else PlanarTextPrimary)
                    },
                    label = option.label,
                    labelColor = if (option.destructive) DestructiveColor else PlanarTextPrimary,
                    onClick = choose(option.onClick)
                )
            }
        }
    }
}

/** Unduh / Batalkan unduhan / Hapus unduhan, sesuai status unduhan lagu ini. */
@Composable
private fun DownloadOption(song: DummySong, actions: SongLibraryActions, onDismiss: () -> Unit) {
    val state = actions.downloadStates[song.id]
    val isDownloaded = song.id in actions.downloadedIds

    when {
        isDownloaded -> OptionRow(
            icon = { OptionIcon(Icons.Outlined.DeleteOutline) },
            label = "Hapus unduhan",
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
            OptionRow(
                icon = { OptionIcon(Icons.Outlined.Cancel) },
                label = "Batalkan unduhan$percent",
                onClick = {
                    onDismiss()
                    actions.onCancelDownload(song.id)
                }
            )
        }

        else -> OptionRow(
            icon = { OptionIcon(Icons.Outlined.Download) },
            label = if (state is DownloadState.Failed) "Unduh lagi" else "Unduh",
            onClick = {
                onDismiss()
                actions.onDownload(song)
            }
        )
    }
}

@Composable
private fun OptionRow(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
    labelColor: Color = PlanarTextPrimary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = label,
            color = labelColor,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OptionIcon(imageVector: ImageVector, tint: Color = PlanarTextPrimary) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(28.dp)
    )
}

/** Ikon hati dalam kotak berwarna aksen, penanda "Lagu yang Disukai". */
@Composable
private fun HeartTile() {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(PlanarAccent),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Favorite,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp)
        )
    }
}

/** Membuka lembar bagikan Android dengan judul, artis, dan tautan YouTube lagunya. */
private fun shareSong(context: Context, song: DummySong) {
    val link = if (VideoIdPattern.matches(song.id)) "https://www.youtube.com/watch?v=${song.id}" else null
    val text = listOfNotNull("${song.title} - ${song.artist}", link).joinToString("\n")
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, song.title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        context.startActivity(Intent.createChooser(send, "Bagikan lagu"))
    } catch (_: ActivityNotFoundException) {
        // Tidak ada aplikasi yang bisa menerima; tidak ada yang bisa dilakukan.
    }
}
