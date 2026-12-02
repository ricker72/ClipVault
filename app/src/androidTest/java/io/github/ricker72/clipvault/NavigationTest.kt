package io.github.ricker72.clipvault

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricker72.clipvault.data.DownloadFormat
import io.github.ricker72.clipvault.data.DownloadPreview
import io.github.ricker72.clipvault.data.DownloadSource
import io.github.ricker72.clipvault.data.InnertubePlayerResult
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.YouTubeResolver
import io.github.ricker72.clipvault.ui.theme.ClipVaultTheme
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
            ClipVaultTheme {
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
            ClipVaultTheme {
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
