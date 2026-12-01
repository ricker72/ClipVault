package com.tiktokdownloader.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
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
    fun atrasDesdeDescargaVuelveAlHubDeLaPlataforma() {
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
    fun atrasDesdeElHubVuelveAlSelector() {
        composeRule.setContent {
            TikTokDownloaderTheme {
                AppNavigation(
                    initialScreen = Screen.Hub(Platform.YOUTUBE),
                    testYouTubeResolver = fakeYouTubeResolver
                )
            }
        }

        composeRule.onNodeWithText("Descarga videos y MP3 de YouTube").assertIsDisplayed()
        composeRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.onNodeWithText("¿Qué quieres descargar?").assertIsDisplayed()
    }
}
