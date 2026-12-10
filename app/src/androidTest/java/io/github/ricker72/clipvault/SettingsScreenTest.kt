package io.github.ricker72.clipvault

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricker72.clipvault.data.AppLanguage
import io.github.ricker72.clipvault.data.AppSettings
import io.github.ricker72.clipvault.data.ExternalFallbackPolicy
import io.github.ricker72.clipvault.data.ThemeMode
import io.github.ricker72.clipvault.ui.settings.SettingsScreen
import io.github.ricker72.clipvault.ui.ClipVaultIntroOverlay
import io.github.ricker72.clipvault.ui.PrivacyDialog
import io.github.ricker72.clipvault.ui.theme.ClipVaultTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun setSettings(
        settings: AppSettings = AppSettings(),
        systemDark: Boolean = true,
        onLanguageChange: (AppLanguage) -> Unit = {},
        onThemeModeChange: (ThemeMode) -> Unit = {},
        onAmoledChange: (Boolean) -> Unit = {},
        onExternalFallbackChange: (ExternalFallbackPolicy) -> Unit = {},
        onAutoCompressChange: (Boolean) -> Unit = {}
    ) {
        composeRule.setContent {
            ClipVaultTheme(darkTheme = settings.themeMode.isDark(systemDark)) {
                SettingsScreen(
                    settings = settings,
                    systemDark = systemDark,
                    versionName = "9.9",
                    onLanguageChange = onLanguageChange,
                    onThemeModeChange = onThemeModeChange,
                    onAmoledChange = onAmoledChange,
                    onExternalFallbackChange = onExternalFallbackChange,
                    onAutoCompressChange = onAutoCompressChange
                )
            }
        }
    }

    @Test
    fun elTituloEsUnEncabezadoYLaVersionEsVisible() {
        setSettings()

        composeRule.onNodeWithText("Ajustes").assert(heading)
        composeRule.onNodeWithText("Versión 9.9").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun seMarcaElModoActualmenteElegido() {
        setSettings(settings = AppSettings(themeMode = ThemeMode.DARK))

        composeRule.onNodeWithTag("theme_DARK").assertIsSelected()
    }

    @Test
    fun alElegirUnModoSeNotificaAlLlamador() {
        var selected: ThemeMode? = null
        setSettings(onThemeModeChange = { selected = it })

        composeRule.onNodeWithTag("theme_LIGHT").performClick()

        assertEquals(ThemeMode.LIGHT, selected)
    }

    @Test
    fun amoledSoloSeHabilitaCuandoElTemaEsOscuro() {
        setSettings(settings = AppSettings(themeMode = ThemeMode.LIGHT), systemDark = true)

        composeRule.onNodeWithTag("amoled_switch").assertIsNotEnabled()
    }

    @Test
    fun amoledSeHabilitaConSistemaOscuroEnModoSistema() {
        setSettings(settings = AppSettings(themeMode = ThemeMode.SYSTEM), systemDark = true)

        composeRule.onNodeWithTag("amoled_switch").assertIsEnabled()
    }

    @Test
    fun amoledSeDeshabilitaConSistemaClaroEnModoSistema() {
        setSettings(settings = AppSettings(themeMode = ThemeMode.SYSTEM), systemDark = false)

        composeRule.onNodeWithTag("amoled_switch").assertIsNotEnabled()
    }

    @Test
    fun unaFilaDeshabilitadaNoNotifica() {
        var called = false
        setSettings(
            settings = AppSettings(themeMode = ThemeMode.LIGHT, amoled = true),
            systemDark = true,
            onAmoledChange = { called = true }
        )

        composeRule.onNodeWithTag("amoled_switch")
            .assertIsNotEnabled()
            .performClick()
        assertTrue("No debe notificar con la fila deshabilitada", !called)
    }

    @Test
    fun amoledSePuedeActivarEnTemaOscuro() {
        var enabled: Boolean? = null
        setSettings(
            settings = AppSettings(themeMode = ThemeMode.DARK, amoled = false),
            onAmoledChange = { enabled = it }
        )

        composeRule.onNodeWithTag("amoled_switch").performClick()

        assertTrue("Debe pedir activar AMOLED", enabled == true)
    }

    @Test
    fun laSeccionDescargasMuestraLaPoliticaElegida() {
        setSettings(settings = AppSettings(externalFallback = ExternalFallbackPolicy.DENY))

        composeRule.onNodeWithTag("native_fallback_DENY").performScrollTo().assertIsSelected()
    }

    @Test
    fun elegirLaPoliticaDeRespaldoNotificaAlLlamador() {
        var selected: ExternalFallbackPolicy? = null
        setSettings(onExternalFallbackChange = { selected = it })

        composeRule.onNodeWithTag("native_fallback_ALLOW").performScrollTo().performClick()

        assertEquals(ExternalFallbackPolicy.ALLOW, selected)
    }

    @Test
    fun compresionAutomaticaAlCompartirSePuedeActivar() {
        var enabled: Boolean? = null
        setSettings(onAutoCompressChange = { enabled = it })

        composeRule.onNodeWithTag("share_auto_compress_switch")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()

        assertEquals(true, enabled)
    }

    @Test
    fun laPoliticaDePrivacidadAbreElDialogo() {
        composeRule.setContent {
            ClipVaultTheme {
                PrivacyDialog(onDismiss = {})
            }
        }

        composeRule.onNodeWithText("Política de privacidad").assertIsDisplayed()
        composeRule.onNodeWithText("Entendido").assertIsDisplayed()
    }

    @Test
    fun laPantallaResisteUnaFuenteDoble() {
        var selected: ThemeMode? = null
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = density.density, fontScale = 2f)
            ) {
                ClipVaultTheme {
                    SettingsScreen(
                        settings = AppSettings(),
                        systemDark = true,
                        versionName = "9.9",
                        onLanguageChange = {},
                        onThemeModeChange = { selected = it },
                        onAmoledChange = {},
                        onExternalFallbackChange = {},
                        onAutoCompressChange = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("Apariencia").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_LIGHT").performScrollTo().performClick()

        assertEquals(ThemeMode.LIGHT, selected)
        composeRule.onNodeWithText("Negro puro (AMOLED)").performScrollTo().assertIsDisplayed()
    }
}
