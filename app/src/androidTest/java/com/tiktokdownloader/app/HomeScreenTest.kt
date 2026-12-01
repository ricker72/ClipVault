package com.tiktokdownloader.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tiktokdownloader.app.data.InnertubePlayerResult
import com.tiktokdownloader.app.data.YouTubeResolver
import com.tiktokdownloader.app.ui.HomeScreen
import com.tiktokdownloader.app.ui.theme.TikTokDownloaderTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val fakeResolver = YouTubeResolver(
    playerCall = { _, _ -> InnertubePlayerResult("Demo", 1L, emptyList()) }
)

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun setHome() {
        composeRule.setContent {
            TikTokDownloaderTheme {
                HomeScreen(
                    youtubeResolver = fakeResolver,
                    onDownloadStarted = { _, _, _, _ -> },
                    autoDetectClipboard = false
                )
            }
        }
    }

    @Test
    fun muestraPlataformasCampoYEstadoVacio() {
        setHome()

        composeRule.onNodeWithText("Descarga sin marca de agua").assertIsDisplayed()
        composeRule.onNodeWithTag("platform_TIKTOK").assertIsDisplayed()
        composeRule.onNodeWithTag("platform_YOUTUBE").assertIsDisplayed()
        composeRule.onNodeWithTag("platform_FACEBOOK").assertIsDisplayed()
        composeRule.onNodeWithText("Enlace de TikTok").assertIsDisplayed()
        composeRule.onNodeWithText("Pega un enlace para ver la vista previa").assertIsDisplayed()
    }

    @Test
    fun alSeleccionarYouTubeCambiaElCampo() {
        setHome()

        composeRule.onNodeWithTag("platform_YOUTUBE").performClick()
        composeRule.onNodeWithText("Enlace de YouTube").assertIsDisplayed()
    }

    @Test
    fun alEscribirUnEnlaceYouTubeCambiaLaPlataforma() {
        setHome()

        composeRule.onNodeWithTag("home_link_input").performTextInput(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
        )
        composeRule.onNodeWithText("Enlace de YouTube").assertIsDisplayed()
    }
}
