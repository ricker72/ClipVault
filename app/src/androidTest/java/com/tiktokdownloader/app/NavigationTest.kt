package com.tiktokdownloader.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tiktokdownloader.app.data.DownloadFormat
import com.tiktokdownloader.app.data.DownloadPreview
import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.data.SignedRequestBridge
import com.tiktokdownloader.app.data.YouTubeSession
import com.tiktokdownloader.app.ui.theme.TikTokDownloaderTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val fakeYouTubeBridge = object : SignedRequestBridge {
    override suspend fun session(): YouTubeSession = YouTubeSession(
        token = "1764400000000." + "a".repeat(64),
        cookies = null,
        userAgent = "test-agent"
    )
}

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
                        ids = listOf(1L),
                        label = "Video MP4",
                        preview = DownloadPreview(format = DownloadFormat.VIDEO)
                    ),
                    testBridge = fakeYouTubeBridge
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
                    testBridge = fakeYouTubeBridge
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
