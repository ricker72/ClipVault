package io.github.ricker72.clipvault

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricker72.clipvault.data.AppSettings
import io.github.ricker72.clipvault.data.ThemeMode
import io.github.ricker72.clipvault.ui.theme.ClipVaultTheme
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
            ClipVaultTheme {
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
        composeRule.onNodeWithText("ClipVault").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Versión 8.8").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("theme_LIGHT").performScrollTo().performClick()
        assertEquals(ThemeMode.LIGHT, selected)

        composeRule.onNodeWithTag("amoled_switch").performScrollTo().performClick()
        assertTrue("Debe pedir desactivar AMOLED", amoled == false)
    }
}
