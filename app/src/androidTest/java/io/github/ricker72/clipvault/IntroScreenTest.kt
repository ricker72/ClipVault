package io.github.ricker72.clipvault

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricker72.clipvault.ui.IntroScreen
import io.github.ricker72.clipvault.ui.theme.ClipVaultTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IntroScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun elTituloYElSubtituloSeMuestran() {
        composeRule.setContent {
            ClipVaultTheme {
                IntroScreen(onFinished = {})
            }
        }

        // Los textos aparecen de forma escalonada; solo interesa que existan
        // en el arbol antes de que la intro termine (2.8 s + 0.4 s de salida).
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("ClipVault")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Videos · Imágenes · MP3")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Sin marca de agua. Rápido y gratis.")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    @Test
    fun elBotonOmitirCompletaLaIntro() {
        var finished = false
        composeRule.setContent {
            ClipVaultTheme {
                IntroScreen(onFinished = { finished = true })
            }
        }

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Omitir")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Omitir").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) { finished }
        assertTrue(finished)
    }

    @Test
    fun laIntroTerminaSolaAlCaboDelTiempo() {
        var finished = false
        composeRule.setContent {
            ClipVaultTheme {
                IntroScreen(onFinished = { finished = true })
            }
        }

        // El delay total es ~3.2 s (2800 + 400 de salida); esperamos hasta 6 s.
        composeRule.waitUntil(timeoutMillis = 6_000) { finished }
        assertTrue(finished)
    }
}
