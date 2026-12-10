package com.example.planarm.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.planarm.ui.theme.CoverBlue
import com.example.planarm.ui.theme.CoverBrown
import com.example.planarm.ui.theme.CoverPurple
import com.example.planarm.ui.theme.PlanarBackground
import com.example.planarm.ui.theme.PlanarMTheme
import com.example.planarm.ui.util.ThumbnailUrls

/**
 * Displays a song's NewPipe thumbnail via Coil, falling back to a diagonal-striped
 * placeholder pattern matching the target visual design.
 */
@Composable
fun CoverPlaceholder(
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    imageUrl: String? = null,
    contentDescription: String? = null,
    /** Untuk sampul besar: coba URL beresolusi lebih tinggi dulu, lalu turun ke URL asli. */
    highRes: Boolean = false
) {
    val shape = RoundedCornerShape(cornerRadius)
    val candidates = remember(imageUrl, highRes) {
        if (highRes) {
            ThumbnailUrls.candidates(imageUrl)
        } else {
            listOfNotNull(imageUrl?.takeIf { it.isNotBlank() })
        }
    }
    var attempt by remember(candidates) { mutableIntStateOf(0) }
    val currentUrl = candidates.getOrNull(attempt)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        if (currentUrl != null) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(currentUrl)
                    .crossfade(true)
                    .allowHardware(false) // Allows Palette extraction when needed
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onError = {
                    // URL beresolusi tinggi tidak ada -> coba kandidat berikutnya
                    if (attempt < candidates.lastIndex) attempt += 1
                },
                loading = {
                    DiagonalStripePattern(baseColor = color)
                },
                error = {
                    DiagonalStripePattern(baseColor = color)
                }
            )
        } else {
            DiagonalStripePattern(baseColor = color)
        }
    }
}

@Composable
fun DiagonalStripePattern(
    baseColor: Color,
    modifier: Modifier = Modifier
) {
    val stripeColor = Color.Black.copy(alpha = 0.22f)
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor)
    ) {
        val step = 10.dp.toPx()
        val strokeWidth = 3.5.dp.toPx()
        val totalSpan = this.size.width + this.size.height
        var x = -this.size.height
        while (x < totalSpan) {
            drawLine(
                color = stripeColor,
                start = Offset(x, this.size.height),
                end = Offset(x + this.size.height, 0f),
                strokeWidth = strokeWidth
            )
            x += step
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10)
@Composable
private fun CoverPlaceholderPreview() {
    PlanarMTheme {
        Row(
            modifier = Modifier
                .background(PlanarBackground)
                .padding(16.dp)
        ) {
            CoverPlaceholder(color = CoverPurple, size = 100.dp, cornerRadius = 16.dp)
            Spacer(modifier = Modifier.width(12.dp))
            CoverPlaceholder(color = CoverBlue, size = 100.dp, cornerRadius = 16.dp)
            Spacer(modifier = Modifier.width(12.dp))
            CoverPlaceholder(color = CoverBrown, size = 100.dp, cornerRadius = 28.dp)
        }
    }
}
