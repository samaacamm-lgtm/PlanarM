package com.example.planarm.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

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
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity() ?: return@SideEffect
            val window = activity.window
            window.statusBarColor = PlanarBackground.toArgb()
            window.navigationBarColor = PlanarBackground.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = false
        }
    }

    MaterialTheme(
        colorScheme = PlanarMColorScheme,
        typography = Typography,
        content = content
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
