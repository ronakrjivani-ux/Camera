package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val ApertureDarkColorScheme = darkColorScheme(
    primary = ApertureAmber,
    onPrimary = Obsidian,
    primaryContainer = Color(0xFF33240C),
    onPrimaryContainer = ApertureAmber,
    secondary = EmeraldLock,
    onSecondary = Obsidian,
    secondaryContainer = Color(0xFF0E2B22),
    onSecondaryContainer = EmeraldLock,
    tertiary = SoftSilver,
    onTertiary = Obsidian,
    background = Obsidian,
    onBackground = Alabaster,
    surface = Charcoal,
    onSurface = Alabaster,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = SoftSilver,
    surfaceContainerLowest = Obsidian,
    surfaceContainerLow = Charcoal,
    surfaceContainer = ElevatedSlate,
    surfaceContainerHigh = SurfaceHighlight,
    surfaceContainerHighest = Color(0xFF2B303B),
    outline = Hairline,
    outlineVariant = HairlineSubtle,
    error = HighlightCoral,
    onError = Obsidian,
)

private val ApertureShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ApertureTheme(
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = ApertureDarkColorScheme,
        typography = ApertureTypography,
        shapes = ApertureShapes,
        content = content,
    )
}
