package com.example.planarm.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.planarm.ui.theme.GlassBorder
import com.example.planarm.ui.theme.GlassFallbackFill
import com.example.planarm.ui.theme.GlassFill
import com.example.planarm.ui.theme.GlassTopHighlight
import com.example.planarm.ui.theme.LocalHazeState
import com.example.planarm.ui.theme.LocalLiquidGlassEnabled
import com.example.planarm.ui.theme.PlanarBackground
import com.example.planarm.ui.theme.PlanarMTheme
import com.example.planarm.ui.theme.PlanarTextPrimary
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Apple Music-style Liquid Glass container with backdrop blur (API 31+)
 * and a clean translucent solid fallback for API < 31 or when disabled.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(999.dp),
    hazeState: HazeState? = LocalHazeState.current,
    blurRadius: Dp = 24.dp,
    tintColor: Color = GlassFill,
    borderColor: Color = GlassBorder,
    topHighlightColor: Color = GlassTopHighlight,
    shadowElevation: Dp = 12.dp,
    enabled: Boolean = LocalLiquidGlassEnabled.current,
    content: @Composable BoxScope.() -> Unit
) {
    val canUseBackdropBlur = enabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        hazeState != null

    val surfaceModifier = modifier
        .shadow(
            elevation = shadowElevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.40f),
            spotColor = Color.Black.copy(alpha = 0.50f)
        )
        .clip(shape)
        .then(
            if (canUseBackdropBlur && hazeState != null) {
                Modifier.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = PlanarBackground,
                        tint = HazeTint(color = tintColor),
                        blurRadius = blurRadius,
                        noiseFactor = 0.02f
                    )
                )
            } else {
                Modifier.background(
                    if (tintColor == GlassFill) GlassFallbackFill else tintColor
                )
            }
        )
        .border(width = 1.dp, color = borderColor, shape = shape)
        .drawWithContent {
            drawContent()
            // Subtle specular highlight along the top edge
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        topHighlightColor,
                        topHighlightColor,
                        Color.Transparent
                    )
                ),
                start = Offset(size.width * 0.08f, 1.dp.toPx()),
                end = Offset(size.width * 0.92f, 1.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
        }

    Box(
        modifier = surfaceModifier,
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0C10)
@Composable
private fun GlassSurfacePreview() {
    PlanarMTheme(liquidGlassEnabled = false) {
        Box(
            modifier = Modifier
                .background(PlanarBackground)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassSurface(
                modifier = Modifier.size(width = 240.dp, height = 64.dp),
                shape = CircleShape
            ) {
                Text(
                    text = "Liquid Glass Pill",
                    color = PlanarTextPrimary
                )
            }
        }
    }
}
