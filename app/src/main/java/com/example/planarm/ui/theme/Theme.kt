package com.example.planarm.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import dev.chrisbanes.haze.HazeState

val LocalHazeState = compositionLocalOf<HazeState?> { null }
val LocalLiquidGlassEnabled = compositionLocalOf { true }

private val PlanarMColorScheme = darkColorScheme(
    primary = PlanarAccent,
    onPrimary = PlanarOnAccent,
    primaryContainer = PlanarAccent,
    onPrimaryContainer = PlanarOnAccent,
    background = PlanarBackground,
    onBackground = PlanarTextPrimary,
    surface = PlanarSurface,
    onSurface = PlanarTextPrimary,
    surfaceVariant = PlanarSurfaceVariant,
    onSurfaceVariant = PlanarTextSecondary,
    outline = PlanarDivider,
    outlineVariant = PlanarDivider
)

@Composable
fun PlanarMTheme(
    liquidGlassEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity() ?: return@SideEffect
            val window = activity.window
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.Transparent.value.toInt()
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.Transparent.value.toInt()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = false
        }
    }

    CompositionLocalProvider(
        LocalLiquidGlassEnabled provides liquidGlassEnabled
    ) {
        MaterialTheme(
            colorScheme = PlanarMColorScheme,
            typography = Typography,
            content = content
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
