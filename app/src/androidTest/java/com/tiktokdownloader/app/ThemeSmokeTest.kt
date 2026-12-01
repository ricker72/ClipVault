package com.tiktokdownloader.app

import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tiktokdownloader.app.ui.theme.TikTokDownloaderTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThemeSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun assertTheme(darkTheme: Boolean, amoled: Boolean) {
        composeRule.setContent {
            TikTokDownloaderTheme(darkTheme = darkTheme, amoled = amoled) {
                Text(text = "Tema", modifier = Modifier.testTag("tema"))
            }
        }
        composeRule.onNodeWithTag("tema").assertIsDisplayed()
    }

    @Test
    fun temaOscuroCompone() = assertTheme(darkTheme = true, amoled = false)

    @Test
    fun temaClaroCompone() = assertTheme(darkTheme = false, amoled = false)

    @Test
    fun temaAmoledCompone() = assertTheme(darkTheme = true, amoled = true)
}
