package com.tiktokdownloader.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tiktokdownloader.app.data.AppSettings
import com.tiktokdownloader.app.data.ThemeMode
import com.tiktokdownloader.app.ui.theme.TikTokDownloaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * El estado inyectado por la raiz llega a Ajustes y los cambios vuelven por los
 * callbacks. No toca el repositorio real: aisla el cableado de navegacion.
 */
@RunWith(AndroidJUnit4::class)
class SettingsIntegrationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun elEstadoYLaVersionLleganALaPantallaYLosCambiosVuelven() {
        var selected: ThemeMode? = null
        var amoled: Boolean? = null
        composeRule.setContent {
            TikTokDownloaderTheme {
                AppNavigation(
                    initialScreen = Screen.Root(tab = AppTab.SETTINGS),
                    settings = AppSettings(themeMode = ThemeMode.DARK, amoled = true),
                    systemDark = false,
                    versionName = "8.8",
                    onThemeModeChange = { selected = it },
                    onAmoledChange = { amoled = it }
                )
            }
        }

        composeRule.onNodeWithTag("theme_DARK").assertIsSelected()
        composeRule.onNodeWithText("Versión 8.8").assertIsDisplayed()

        composeRule.onNodeWithTag("theme_LIGHT").performClick()
        assertEquals(ThemeMode.LIGHT, selected)

        composeRule.onNodeWithTag("amoled_switch").performClick()
        assertTrue("Debe pedir desactivar AMOLED", amoled == false)
    }
}
