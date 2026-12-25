package com.example.planarm.ui.lyrics

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.planarm.data.lyrics.LyricsResult
import com.example.planarm.data.lyrics.LyricsTimeline
import com.example.planarm.data.lyrics.SubtitleTrack
import com.example.planarm.ui.main.LyricsUiState
import com.example.planarm.ui.theme.PlanarAccent
import com.example.planarm.ui.theme.PlanarTextPrimary
import com.example.planarm.ui.theme.PlanarTextSecondary
import kotlin.math.abs

/**
 * Isi lembar Lirik: lirik dari subtitle YouTube yang berjalan mengikuti lagu (baris yang sedang
 * dinyanyikan disorot, ketuk sebuah baris untuk melompat ke sana). Kalau YouTube tidak punya
 * subtitle untuk lagu itu, tampil "Lirik di lagu ini tidak ada".
 */
@Composable
fun LyricsSheetContent(
    state: LyricsUiState,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    onSelectTrack: (SubtitleTrack) -> Unit,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(520.dp)
            .padding(horizontal = 24.dp)
    ) {
        Text(
            text = "Lirik Lagu",
            color = PlanarTextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))

        when (state) {
            LyricsUiState.Idle, LyricsUiState.Loading -> CenteredBox {
                CircularProgressIndicator(color = PlanarAccent)
            }

            is LyricsUiState.Ready -> when (val result = state.result) {
                is LyricsResult.Available -> LyricsLines(result, positionMs, onSeek, onSelectTrack)

                LyricsResult.NotAvailable -> CenteredBox {
                    Text(
                        text = "Lirik di lagu ini tidak ada.",
                        color = PlanarTextSecondary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }

                is LyricsResult.Failed -> CenteredBox {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = result.message,
                            color = PlanarTextSecondary,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = onRetry) {
                            Text("Coba lagi", color = PlanarAccent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.CenteredBox(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
private fun ColumnScope.LyricsLines(
    result: LyricsResult.Available,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    onSelectTrack: (SubtitleTrack) -> Unit
) {
    val selected = result.selected
    Text(
        text = if (selected.autoGenerated) {
            "Subtitle otomatis dari YouTube · ${selected.displayName} · mungkin kurang akurat"
        } else {
            "Subtitle dari YouTube · ${selected.displayName}"
        },
        color = PlanarTextSecondary,
        fontSize = 13.sp
    )

    if (result.tracks.size > 1) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            result.tracks.forEach { track ->
                val isSelected = track.key == selected.key
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) PlanarAccent else Color.White.copy(alpha = 0.10f))
                        .clickable { if (!isSelected) onSelectTrack(track) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = track.label,
                        color = if (isSelected) Color.White else PlanarTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }

    val listState = rememberLazyListState()
    val currentIndex = LyricsTimeline.currentIndex(result.lines, positionMs)
    LaunchedEffect(currentIndex, selected.key) {
        if (currentIndex >= 0) {
            // Baris yang sedang dinyanyikan ditaruh sepertiga dari atas, bukan menempel di tepi.
            val viewportHeight = listState.layoutInfo.viewportSize.height
            listState.animateScrollToItem(currentIndex, scrollOffset = -(viewportHeight / 3))
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        itemsIndexed(result.lines) { index, line ->
            LyricLineItem(
                text = line.text,
                distanceFromCurrent = if (currentIndex < 0) Int.MAX_VALUE else abs(index - currentIndex),
                onClick = { onSeek(line.startMs) }
            )
        }
    }
}

/**
 * Satu baris lirik. Perpindahan baris aktif dianimasikan: baris yang baru dinyanyikan membesar
 * sedikit dan menjadi terang, baris lain meredup (makin jauh makin redup). Perbesarannya lewat
 * graphicsLayer, bukan ukuran huruf, supaya teks tidak berubah pembungkus barisnya saat animasi.
 */
@Composable
private fun LyricLineItem(
    text: String,
    distanceFromCurrent: Int,
    onClick: () -> Unit
) {
    val active = distanceFromCurrent == 0
    val spec = tween<Float>(durationMillis = TRANSITION_MS, easing = FastOutSlowInEasing)
    val emphasis by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = spec,
        label = "LyricEmphasis"
    )
    val brightness by animateFloatAsState(
        targetValue = when (distanceFromCurrent) {
            0 -> 1f
            1 -> 0.62f
            else -> 0.40f
        },
        animationSpec = spec,
        label = "LyricBrightness"
    )

    Text(
        text = text,
        color = PlanarTextPrimary,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            // Lebar dikurangi sebesar perbesaran supaya baris aktif tidak terpotong di tepi kanan.
            .fillMaxWidth(1f / ACTIVE_SCALE)
            .graphicsLayer {
                val scale = 1f + (ACTIVE_SCALE - 1f) * emphasis
                scaleX = scale
                scaleY = scale
                alpha = brightness
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
    )
}

private const val TRANSITION_MS = 420
private const val ACTIVE_SCALE = 1.1f
