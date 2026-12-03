package io.github.ricker72.clipvault

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricker72.clipvault.ui.ClipVaultIntroOverlay
import io.github.ricker72.clipvault.ui.theme.ClipVaultTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ClipVaultIntroOverlayTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun elTituloYLasTarjetasSeMuestran() {
        composeRule.setContent {
            ClipVaultTheme {
                ClipVaultIntroOverlay(onFinished = {})
            }
        }

        // El titulo y el subtitulo aparecen de forma escalonada.
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("ClipVault")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Tu bóveda inteligente para vídeo, música e imágenes en un solo lugar.")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Vídeo")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Música")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Imágenes")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    @Test
    fun elBotonOmitirCompletaLaIntro() {
        var finished = false
        composeRule.setContent {
            ClipVaultTheme {
                ClipVaultIntroOverlay(onFinished = { finished = true })
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Omitir")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Omitir").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { finished }
        assertTrue(finished)
    }

    @Test
    fun laIntroTerminaSolaTrasElCierreAutomatico() {
        var finished = false
        composeRule.setContent {
            ClipVaultTheme {
                ClipVaultIntroOverlay(onFinished = { finished = true })
            }
        }

        // El delay total es ~3.9 s (3500 + 400 de salida); esperamos hasta 6 s.
        composeRule.waitUntil(timeoutMillis = 6_000) { finished }
        assertTrue(finished)
    }
}
