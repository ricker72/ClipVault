package com.tiktokdownloader.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tiktokdownloader.app.data.DownloadFormat
import com.tiktokdownloader.app.data.DownloadPreview
import com.tiktokdownloader.app.data.DownloadSource
import com.tiktokdownloader.app.data.InnertubePlayerResult
import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.data.YouTubeResolver
import com.tiktokdownloader.app.ui.theme.TikTokDownloaderTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val fakeYouTubeResolver = YouTubeResolver(
    playerCall = { _, _ -> InnertubePlayerResult("Demo", 1L, emptyList()) }
)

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
                        platform = Platform.TIKTOK,
                        source = DownloadSource.System(listOf(1L)),
                        label = "Video MP4",
                        preview = DownloadPreview(format = DownloadFormat.VIDEO)
                    ),
                    testYouTubeResolver = fakeYouTubeResolver
                )
            }
        }

        composeRule.onNodeWithText("Descarga").assertIsDisplayed()
        composeRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.onNodeWithText("Descarga sin marca de agua").assertIsDisplayed()
    }

    @Test
    fun laBarraInferiorNavegaEntrePestanas() {
        composeRule.setContent {
            TikTokDownloaderTheme {
                AppNavigation(
                    initialScreen = Screen.Root(),
                    testYouTubeResolver = fakeYouTubeResolver
                )
            }
        }

        composeRule.onNodeWithText("Descarga sin marca de agua").assertIsDisplayed()

        composeRule.onNodeWithTag("tab_descargas").performClick()
        composeRule.onNodeWithTag("downloads_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("tab_ajustes").performClick()
        composeRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Apariencia").assertIsDisplayed()

        composeRule.onNodeWithTag("tab_inicio").performClick()
        composeRule.onNodeWithText("Descarga sin marca de agua").assertIsDisplayed()
    }
}
