package com.immodi.chesstrainer.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// A calm, "study room" palette: deep green, warm paper, brass accents.
private val LightColors = lightColorScheme(
    primary = Color(0xFF24513D),
    onPrimary = Color(0xFFF7F2E5),
    primaryContainer = Color(0xFFD3E6D8),
    onPrimaryContainer = Color(0xFF0B2418),
    secondary = Color(0xFF7A5A2E),
    onSecondary = Color(0xFFFFF8ED),
    secondaryContainer = Color(0xFFF2E2C4),
    onSecondaryContainer = Color(0xFF2E210C),
    tertiary = Color(0xFF335B73),
    onTertiary = Color(0xFFF2F8FC),
    background = Color(0xFFF7F3E9),
    onBackground = Color(0xFF1B1D19),
    surface = Color(0xFFFFFCF5),
    onSurface = Color(0xFF1B1D19),
    surfaceVariant = Color(0xFFE7E1D4),
    onSurfaceVariant = Color(0xFF4A4A41),
    outline = Color(0xFF7A7B70),
    outlineVariant = Color(0xFFCEC9BC),
    error = Color(0xFF9B2C2C),
    onError = Color(0xFFFFF6F3)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DD3B6),
    onPrimary = Color(0xFF0B2418),
    primaryContainer = Color(0xFF1D3D2D),
    onPrimaryContainer = Color(0xFFD3E6D8),
    secondary = Color(0xFFE4C58D),
    onSecondary = Color(0xFF3A2A0D),
    secondaryContainer = Color(0xFF4A3A1D),
    onSecondaryContainer = Color(0xFFF2E2C4),
    tertiary = Color(0xFF9DC7DC),
    onTertiary = Color(0xFF112B39),
    background = Color(0xFF0F1713),
    onBackground = Color(0xFFE6E5DD),
    surface = Color(0xFF141D18),
    onSurface = Color(0xFFE6E5DD),
    surfaceVariant = Color(0xFF2A342D),
    onSurfaceVariant = Color(0xFFC4C9C0),
    outline = Color(0xFF8E958D),
    outlineVariant = Color(0xFF404A43),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

@Composable
fun ChessTrainerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
        }
    }
    MaterialTheme(
        colorScheme = colors,
        typography = ChessTypography,
        content = content
    )
}
