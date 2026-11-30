package com.example.youtubeauto.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFFF0000), // YouTube Red
    background = Color(0xFF000000), // AMOLED Black
    surface = Color(0xFF000000), // AMOLED Black
    onBackground = Color.White,
    onSurface = Color.White
)

private val LightColorScheme = DarkColorScheme // Force dark theme globally for AMOLED video remote UI

@Composable
fun YouTubeAutoTheme(
  darkTheme: Boolean = true,
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  MaterialTheme(colorScheme = DarkColorScheme, typography = Typography, content = content)
}

