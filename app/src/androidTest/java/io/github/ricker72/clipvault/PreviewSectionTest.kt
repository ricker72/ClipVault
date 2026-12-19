package io.github.ricker72.clipvault

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.VideoQuality
import io.github.ricker72.clipvault.data.storage.SaveDestination
import io.github.ricker72.clipvault.ui.components.preview.PreviewSection
import io.github.ricker72.clipvault.ui.theme.ClipVaultTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PreviewSectionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun setPreview(
        media: DownloadMedia,
        platform: Platform = Platform.YOUTUBE,
        onDownloadVideo: (VideoQuality, SaveDestination) -> Unit = { _, _ -> },
        onDownloadAudio: (SaveDestination) -> Unit = {},
        onDownloadImages: (List<String>, SaveDestination) -> Unit = { _, _ -> }
    ) {
        composeRule.setContent {
            ClipVaultTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    PreviewSection(
                        media = media,
                        platform = platform,
                        onDownloadVideo = onDownloadVideo,
                        onDownloadAudio = onDownloadAudio,
                        onDownloadImages = onDownloadImages
                    )
                }
            }
        }
    }

    @Test
    fun muestraHeroMetadatosYAcciones() {
        setPreview(youtubeMedia())

        composeRule.onNodeWithTag("preview_hero").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("preview_platform_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Título de prueba").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Canal de prueba").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Hasta 1080p").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("M4A").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("3 imágenes").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("preview_play_cta").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("preview_download_cta").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun laHojaListaCalidadesYDescargaLaElegida() {
        var selected: VideoQuality? = null
        setPreview(
            media = youtubeMedia(),
            onDownloadVideo = { quality, _ -> selected = quality }
        )

        composeRule.onNodeWithTag("preview_download_cta").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("download_options_sheet")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeRule.onNodeWithTag("quality_row_1080p").assertIsDisplayed()
        composeRule.onNodeWithTag("quality_row_720p").assertIsDisplayed()
        composeRule.onNodeWithTag("option_audio").assertIsDisplayed()

        composeRule.onNodeWithTag("quality_row_1080p").performClick()
        composeRule.runOnIdle { assertEquals("1080p", selected?.label) }
    }

    @Test
    fun elModoSlideshowPermiteDescargarSoloLasImagenesSeleccionadas() {
        var selectedImages: List<String> = emptyList()
        setPreview(
            media = DownloadMedia(
                imageUrls = listOf(
                    "https://example.com/1.jpg",
                    "https://example.com/2.jpg",
                    "https://example.com/3.jpg"
                ),
                title = "Slideshow"
            ),
            platform = Platform.TIKTOK,
            onDownloadImages = { urls, _ -> selectedImages = urls }
        )

        composeRule.onNodeWithTag("preview_download_cta").performScrollTo().performClick()
        composeRule.onNodeWithTag("slideshow_image_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("option_download_selected_images").performScrollTo().performClick()

        composeRule.runOnIdle {
            assertEquals(
                listOf("https://example.com/1.jpg", "https://example.com/3.jpg"),
                selectedImages
            )
        }
    }

    @Test
    fun elPlayAbreYElCierreCierraElReproductor() {
        setPreview(youtubeMedia())

        composeRule.onNodeWithTag("preview_play").performClick()
        composeRule.onNodeWithTag("preview_player").assertIsDisplayed()
        // El preview lleva sonido activado por defecto.
        composeRule.onNodeWithText("Con sonido").assertIsDisplayed()

        // Silenciar y volver a activar.
        composeRule.onNodeWithTag("preview_player_mute").performClick()
        composeRule.onNodeWithText("Silenciado").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_player_mute").performClick()
        composeRule.onNodeWithText("Con sonido").assertIsDisplayed()

        composeRule.onNodeWithTag("preview_player_close").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("preview_player")
                .fetchSemanticsNodes()
                .isEmpty()
        }
    }

    @Test
    fun elCarruselAbreElVisor() {
        setPreview(
            DownloadMedia(
                imageUrls = listOf(
                    "https://example.com/1.jpg",
                    "https://example.com/2.jpg",
                    "https://example.com/3.jpg"
                ),
                title = "Carrusel de prueba"
            )
        )

        composeRule.onNodeWithTag("preview_gallery").assertIsDisplayed()
        composeRule.onNodeWithText("3 imágenes").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_gallery_page_0").performClick()
        composeRule.onNodeWithTag("preview_gallery_fullscreen").assertIsDisplayed()

        composeRule.onNodeWithTag("preview_gallery_close").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("preview_gallery_fullscreen")
                .fetchSemanticsNodes()
                .isEmpty()
        }
    }

    private fun youtubeMedia() = DownloadMedia(
        videoUrl = "https://example.com/video.mp4",
        previewUrl = "https://example.com/preview.mp4",
        posterUrl = "https://example.com/poster.jpg",
        mp3Url = "https://example.com/audio.m4a",
        audioExtension = "m4a",
        imageUrls = listOf(
            "https://example.com/1.jpg",
            "https://example.com/2.jpg",
            "https://example.com/3.jpg"
        ),
        title = "Título de prueba",
        author = "Canal de prueba",
        duration = "1:23",
        videoQualities = listOf(
            VideoQuality(
                label = "1080p",
                height = 1080,
                videoUrl = "https://example.com/1080.mp4",
                audioUrl = "https://example.com/1080-audio.m4a",
                sizeBytes = 24L * 1024 * 1024
            ),
            VideoQuality(
                label = "720p",
                height = 720,
                videoUrl = "https://example.com/720.mp4",
                sizeBytes = 12L * 1024 * 1024
            )
        )
    )
}
