package com.example.inventoryapp.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = AppPrimary,
    onPrimary = Color.White,
    primaryContainer = AppPrimary.copy(alpha = 0.22f),
    onPrimaryContainer = AppPrimaryLight,
    secondary = AppGradientEnd,
    onSecondary = Color.White,
    secondaryContainer = AppDarkCard,
    onSecondaryContainer = AppSecondaryLight,
    tertiary = AppEmerald,
    onTertiary = Color.White,
    error = AppRose,
    onError = Color.White,
    errorContainer = Color(0xFF4C1D24),
    onErrorContainer = Color(0xFFFFCDD2),
    background = AppDarkBackground,
    onBackground = AppTextPrimaryDark,
    surface = AppDarkSurface,
    onSurface = AppTextPrimaryDark,
    surfaceVariant = AppDarkCard,
    onSurfaceVariant = AppTextSecondaryDark,
    surfaceContainer = AppDarkSurface,
    surfaceContainerHigh = AppDarkCard,
    surfaceContainerHighest = Color(0xFF2A2D5E),
    outline = AppDarkOutline,
    outlineVariant = Color(0xFF252857)
)

private val LightColorScheme = lightColorScheme(
    primary = AppPrimary,
    onPrimary = Color.White,
    primaryContainer = AppPrimaryContainer,
    onPrimaryContainer = AppPrimary,
    secondary = AppGradientEnd,
    onSecondary = Color.White,
    secondaryContainer = AppSecondaryLight,
    onSecondaryContainer = Color(0xFF5B21B6),
    tertiary = AppEmerald,
    onTertiary = Color.White,
    error = AppRose,
    onError = Color.White,
    errorContainer = Color(0xFFFDE8E8),
    onErrorContainer = Color(0xFF991B1B),
    background = AppLightBackground,
    onBackground = AppTextPrimaryLight,
    surface = AppLightSurface,
    onSurface = AppTextPrimaryLight,
    surfaceVariant = AppPrimaryContainer,
    onSurfaceVariant = AppTextSecondaryLight,
    surfaceContainer = AppLightSurface,
    surfaceContainerHigh = AppLightBackground,
    surfaceContainerHighest = Color(0xFFEDEDF7),
    outline = AppLightOutline,
    outlineVariant = Color(0xFFE2E4F0)
)

@Composable
fun InventoryAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false, // Set to false so the signature Purple & White brand palette takes priority
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
