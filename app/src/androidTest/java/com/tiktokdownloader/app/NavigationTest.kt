package com.tiktokdownloader.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tiktokdownloader.app.data.DownloadFormat
import com.tiktokdownloader.app.data.DownloadPreview
import com.tiktokdownloader.app.ui.theme.TikTokDownloaderTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun atrasDesdeDescargaVuelveAlInicio() {
        composeRule.setContent {
            TikTokDownloaderTheme {
                AppNavigation(
                    initialScreen = Screen.Download(
                        ids = listOf(1L),
                        label = "Video MP4",
                        preview = DownloadPreview(format = DownloadFormat.VIDEO)
                    )
                )
            }
        }

        composeRule.onNodeWithText("Descarga").assertIsDisplayed()
        composeRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.onNodeWithText("Videos · Imágenes · MP3").assertIsDisplayed()
    }
}
