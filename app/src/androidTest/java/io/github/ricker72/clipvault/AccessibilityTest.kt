package io.github.ricker72.clipvault

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricker72.clipvault.data.DownloadFormat
import io.github.ricker72.clipvault.data.DownloadOutcome
import io.github.ricker72.clipvault.data.DownloadPreview
import io.github.ricker72.clipvault.data.DownloadRecord
import io.github.ricker72.clipvault.data.DownloadSnapshot
import io.github.ricker72.clipvault.data.DownloadSource
import io.github.ricker72.clipvault.data.InnertubePlayerResult
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.YouTubeResolver
import io.github.ricker72.clipvault.ui.DownloadScreen
import io.github.ricker72.clipvault.ui.HomeScreen
import io.github.ricker72.clipvault.ui.LoadingOverlay
import io.github.ricker72.clipvault.ui.components.EmptyState
import io.github.ricker72.clipvault.ui.components.PlatformSelectorRow
import io.github.ricker72.clipvault.ui.components.SectionHeader
import io.github.ricker72.clipvault.ui.components.preview.PreviewGallery
import io.github.ricker72.clipvault.ui.downloads.DownloadItemCard
import io.github.ricker72.clipvault.ui.downloads.DownloadItemState
import io.github.ricker72.clipvault.ui.downloads.DownloadsContent
import io.github.ricker72.clipvault.ui.theme.ClipVaultTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val accessibilityResolver = YouTubeResolver(
    playerCall = { _, _ -> InnertubePlayerResult("Demo", 1L, emptyList()) }
)

@RunWith(AndroidJUnit4::class)
class AccessibilityTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val headingMatcher = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    @Test
    fun elTituloDeInicioEsUnEncabezado() {
        composeRule.setContent {
            ClipVaultTheme {
                HomeScreen(
                    youtubeResolver = accessibilityResolver,
                    onDownloadStarted = { _, _, _, _, _ -> },
                    autoDetectClipboard = false
                )
            }
        }

        composeRule.onNodeWithText("Descarga sin marca de agua").assert(headingMatcher)
    }

    @Test
    fun elTituloDeDescargasEsUnEncabezado() {
        composeRule.setContent {
            ClipVaultTheme {
                DownloadsContent(
                    records = emptyList(),
                    states = emptyMap(),
                    onOpen = { _, _ -> },
                    onCancel = {},
                    onRemove = {},
                    onClearHistory = {},
                    onGoHome = {}
                )
            }
        }

        composeRule.onNodeWithText("Descargas").assert(headingMatcher)
        composeRule.onNodeWithTag("downloads_empty").assertIsDisplayed()
    }

    @Test
    fun losEncabezadosDeSeccionSonNavegables() {
        composeRule.setContent {
            ClipVaultTheme {
                SectionHeader(title = "En curso", subtitle = "1 descarga activa")
            }
        }

        composeRule.onNodeWithText("En curso").assert(headingMatcher)
    }

    @Test
    fun elSelectorDePlataformaSeAnunciaComoRadio() {
        composeRule.setContent {
            ClipVaultTheme {
                PlatformSelectorRow(selected = Platform.TIKTOK, onSelect = {})
            }
        }

        composeRule.onNodeWithTag("platform_TIKTOK")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsSelected()
        listOf("platform_YOUTUBE", "platform_FACEBOOK").forEach { tag ->
            composeRule.onNodeWithTag(tag)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        }
    }

    @Test
    fun lasAccionesDeLaTarjetaTienenObjetivoDe48Dp() {
        val record = DownloadRecord(
            id = "done",
            source = DownloadSource.System(listOf(1L)),
            platform = Platform.TIKTOK,
            label = "Video",
            preview = DownloadPreview(format = DownloadFormat.VIDEO),
            createdAt = 1L,
            lastSnapshot = DownloadSnapshot(
                status = android.app.DownloadManager.STATUS_SUCCESSFUL,
                progress = 100
            )
        )
        composeRule.setContent {
            ClipVaultTheme {
                Column {
                    DownloadItemCard(
                        record = record,
                        state = DownloadItemState(record.lastSnapshot!!, DownloadOutcome.DONE),
                        onOpen = {},
                        onCancel = {},
                        onRemove = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("download_open").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("download_open").assertWidthIsAtLeast(48.dp)
        composeRule.onNodeWithTag("download_remove").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("download_remove").assertWidthIsAtLeast(48.dp)
    }

    @Test
    fun cancelarTambienTieneObjetivoDe48Dp() {
        val record = DownloadRecord(
            id = "active",
            source = DownloadSource.System(listOf(1L)),
            platform = Platform.TIKTOK,
            label = "Video",
            preview = DownloadPreview(format = DownloadFormat.VIDEO),
            createdAt = 1L
        )
        composeRule.setContent {
            ClipVaultTheme {
                Column {
                    DownloadItemCard(
                        record = record,
                        state = DownloadItemState(DownloadSnapshot(), DownloadOutcome.PENDING),
                        onOpen = {},
                        onCancel = {},
                        onRemove = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("download_cancel").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("download_cancel").assertWidthIsAtLeast(48.dp)
    }

    @Test
    fun elTituloDeProgresoEsUnEncabezado() {
        composeRule.setContent {
            ClipVaultTheme {
                DownloadScreen(
                    platform = Platform.TIKTOK,
                    source = DownloadSource.System(listOf(Long.MAX_VALUE)),
                    label = "Video",
                    preview = DownloadPreview(format = DownloadFormat.VIDEO),
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("Descarga").assert(headingMatcher)
    }

    @Test
    fun laGaleriaAnunciaSuAccionDeAbrir() {
        composeRule.setContent {
            ClipVaultTheme {
                PreviewGallery(
                    imageUrls = listOf("https://invalid.test/image.jpg"),
                    accent = Color.Magenta
                )
            }
        }

        composeRule.onNodeWithTag("preview_gallery_page_0")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertContentDescriptionEquals("Imagen 1 de 1")
            .assert(
                SemanticsMatcher("anuncia abrir imagen") { node ->
                    node.config.getOrNull(SemanticsActions.OnClick)?.label == "Abrir imagen"
                }
            )
    }

    @Test
    fun laCargaSeAnunciaComoRegionViva() {
        composeRule.setContent {
            ClipVaultTheme {
                LoadingOverlay(visible = true, accent = Color.Magenta)
            }
        }

        composeRule.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        ).assertIsDisplayed()
    }

    @Test
    fun laCargaDejaDeAnunciarseAlOcultarse() {
        composeRule.setContent {
            ClipVaultTheme {
                LoadingOverlay(visible = false, accent = Color.Magenta)
            }
        }

        composeRule.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        ).assertDoesNotExist()
    }

    @Test
    fun elEstadoVacioResisteFuenteGrande() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                ClipVaultTheme {
                    EmptyState(
                        title = "Pega un enlace para ver la vista previa",
                        subtitle = "TikTok · sin marca de agua"
                    )
                }
            }
        }

        composeRule.onNodeWithText("Sin marca de agua").assertIsDisplayed()
        composeRule.onNodeWithText("Súper rápido").assertIsDisplayed()
        composeRule.onNodeWithText("HD y MP3").assertIsDisplayed()
    }
}
