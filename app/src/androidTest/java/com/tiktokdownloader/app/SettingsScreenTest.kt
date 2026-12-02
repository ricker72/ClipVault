package com.tiktokdownloader.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tiktokdownloader.app.data.AppSettings
import com.tiktokdownloader.app.data.ThemeMode
import com.tiktokdownloader.app.ui.settings.SettingsScreen
import com.tiktokdownloader.app.ui.theme.TikTokDownloaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun setSettings(
        settings: AppSettings = AppSettings(),
        systemDark: Boolean = true,
        onThemeModeChange: (ThemeMode) -> Unit = {},
        onAmoledChange: (Boolean) -> Unit = {}
    ) {
        composeRule.setContent {
            TikTokDownloaderTheme(darkTheme = settings.themeMode.isDark(systemDark)) {
                SettingsScreen(
                    settings = settings,
                    systemDark = systemDark,
                    versionName = "9.9",
                    onThemeModeChange = onThemeModeChange,
                    onAmoledChange = onAmoledChange
                )
            }
        }
    }

    @Test
    fun elTituloEsUnEncabezadoYLaVersionEsVisible() {
        setSettings()

        composeRule.onNodeWithText("Ajustes").assert(heading)
        composeRule.onNodeWithText("Versión 9.9").assertIsDisplayed()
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
    fun laPoliticaDePrivacidadAbreElDialogo() {
        setSettings()

        composeRule.onNodeWithTag("settings_privacy").performClick()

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
                TikTokDownloaderTheme {
                    SettingsScreen(
                        settings = AppSettings(),
                        systemDark = true,
                        versionName = "9.9",
                        onThemeModeChange = { selected = it },
                        onAmoledChange = {}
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
