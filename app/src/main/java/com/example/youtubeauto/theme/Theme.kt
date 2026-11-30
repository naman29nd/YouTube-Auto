package com.example.youtubeauto.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = AppColors.RedPrimary,
    onPrimary = AppColors.TextPrimary,
    background = AppColors.BgBlack,
    onBackground = AppColors.TextPrimary,
    surface = AppColors.CardPrimary,
    onSurface = AppColors.TextPrimary,
    surfaceVariant = AppColors.SurfaceSecondary,
    onSurfaceVariant = AppColors.TextSecondary,
    outline = AppColors.BorderSubtle
)

@Composable
fun YouTubeAutoTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
