package com.example.youtubeauto.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.example.youtubeauto.theme.YouTubeAutoTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** UI tests for [com.example.youtubeauto.ui.main.MainScreen]. */
class MainScreenTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Before
  fun setup() {
    composeTestRule.setContent {
      YouTubeAutoTheme {
        MainScreen(onItemClick = {})
      }
    }
  }

  @Test
  fun headerTitle_exists() {
    composeTestRule.onNodeWithText("YouTube Auto").assertExists()
  }
}
