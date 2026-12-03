package io.github.ricker72.clipvault

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.InnertubePlayerResult
import io.github.ricker72.clipvault.data.ExternalFallbackPolicy
import io.github.ricker72.clipvault.data.PlatformResolver
import io.github.ricker72.clipvault.data.PlatformResolverRegistry
import io.github.ricker72.clipvault.data.YouTubeResolver
import io.github.ricker72.clipvault.ui.HomeScreen
import io.github.ricker72.clipvault.ui.theme.ClipVaultTheme
import java.io.IOException
import kotlinx.coroutines.delay
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val fakeResolver = YouTubeResolver(
    playerCall = { _, _ -> InnertubePlayerResult("Demo", 1L, emptyList()) }
)

private const val TIKTOK_POST = "https://www.tiktok.com/@user/video/123"
private const val TIKTOK_VIDEO = "https://p16.tiktokcdn.com/video.mp4"

private class CountingResolver(
    private val block: suspend (String) -> DownloadMedia
) : PlatformResolver {
    var calls = 0
        private set

    override suspend fun resolve(url: String): DownloadMedia {
        calls++
        return block(url)
    }
}

private fun fallbackRegistry(
    primary: PlatformResolver,
    external: PlatformResolver
): PlatformResolverRegistry = PlatformResolverRegistry(
    youtube = fakeResolver,
    tiktokOwn = primary,
    tiktokExternal = external,
    facebookOwn = primary,
    facebookExternal = external
)

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun setHome() {
        composeRule.setContent {
            ClipVaultTheme {
                HomeScreen(
                    youtubeResolver = fakeResolver,
                    onDownloadStarted = { _, _, _, _, _ -> },
                    autoDetectClipboard = false
                )
            }
        }
    }

    @Test
    fun muestraPlataformasCampoYEstadoVacio() {
        setHome()

        composeRule.onNodeWithText("ClipVault").assertIsDisplayed()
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

    @Test
    fun laVistaPreviaApagaElIndicadorAlTerminar() {
        val slowFailingResolver = YouTubeResolver(
            playerCall = { _, _ ->
                delay(300)
                InnertubePlayerResult("Demo", 1L, emptyList())
            }
        )
        composeRule.setContent {
            ClipVaultTheme {
                HomeScreen(
                    youtubeResolver = slowFailingResolver,
                    onDownloadStarted = { _, _, _, _, _ -> },
                    autoDetectClipboard = false
                )
            }
        }

        composeRule.onNodeWithTag("home_link_input").performTextInput(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
        )
        composeRule.onNodeWithTag("home_preview_button").performClick()
        composeRule.onNodeWithText("Buscando el vídeo…").assertIsDisplayed()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Buscando el vídeo…").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("Pega un enlace para ver la vista previa").assertIsDisplayed()
    }

    @Test
    fun siElPrincipalFallaPidePermisoAntesDeUsarElPropio() {
        val primary = CountingResolver { throw IOException("servicio caído") }
        val native = CountingResolver {
            DownloadMedia(videoUrl = TIKTOK_VIDEO, title = "Demo propio")
        }
        var policy: ExternalFallbackPolicy? = null
        composeRule.setContent {
            ClipVaultTheme {
                HomeScreen(
                    youtubeResolver = fakeResolver,
                    onDownloadStarted = { _, _, _, _, _ -> },
                    autoDetectClipboard = false,
                    onExternalFallbackChange = { policy = it },
                    testRegistry = fallbackRegistry(primary, native)
                )
            }
        }

        composeRule.onNodeWithTag("home_link_input").performTextInput(TIKTOK_POST)
        composeRule.onNodeWithTag("home_preview_button").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("fallback_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("El método propio falló. ¿Autorizas usar el servicio externo (ssstik.io / fdownloader.net)?").assertIsDisplayed()
        assertEquals("El servicio externo no debe ejecutarse sin permiso", 0, native.calls)

        composeRule.onNodeWithTag("fallback_remember").performClick()
        composeRule.onNodeWithTag("fallback_allow").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("preview_section").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, native.calls)
        composeRule.onNodeWithText("Demo propio").assertIsDisplayed()
        assertEquals(ExternalFallbackPolicy.ALLOW, policy)
    }

    @Test
    fun conPoliticaPermitirUsaElPropioSinMostrarElDialogo() {
        val primary = CountingResolver { throw IOException("servicio caído") }
        val native = CountingResolver {
            DownloadMedia(videoUrl = TIKTOK_VIDEO, title = "Demo propio")
        }
        composeRule.setContent {
            ClipVaultTheme {
                HomeScreen(
                    youtubeResolver = fakeResolver,
                    onDownloadStarted = { _, _, _, _, _ -> },
                    autoDetectClipboard = false,
                    externalFallback = ExternalFallbackPolicy.ALLOW,
                    testRegistry = fallbackRegistry(primary, native)
                )
            }
        }

        composeRule.onNodeWithTag("home_link_input").performTextInput(TIKTOK_POST)
        composeRule.onNodeWithTag("home_preview_button").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("preview_section").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, native.calls)
        composeRule.onNodeWithText("Demo propio").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("fallback_dialog").fetchSemanticsNodes().size)
    }

    @Test
    fun conPoliticaDenegarNoEjecutaElPropioNiMuestraElDialogo() {
        val primary = CountingResolver { throw IOException("servicio caído") }
        val native = CountingResolver {
            DownloadMedia(videoUrl = TIKTOK_VIDEO, title = "Demo propio")
        }
        composeRule.setContent {
            ClipVaultTheme {
                HomeScreen(
                    youtubeResolver = fakeResolver,
                    onDownloadStarted = { _, _, _, _, _ -> },
                    autoDetectClipboard = false,
                    externalFallback = ExternalFallbackPolicy.DENY,
                    testRegistry = fallbackRegistry(primary, native)
                )
            }
        }

        composeRule.onNodeWithTag("home_link_input").performTextInput(TIKTOK_POST)
        composeRule.onNodeWithTag("home_preview_button").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Buscando el video...").fetchSemanticsNodes().isEmpty()
        }
        assertEquals(0, native.calls)
        assertEquals(0, composeRule.onAllNodesWithTag("fallback_dialog").fetchSemanticsNodes().size)
    }
}
