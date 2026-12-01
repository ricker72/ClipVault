package com.tiktokdownloader.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tiktokdownloader.app.ui.PlatformSelectorScreen
import com.tiktokdownloader.app.ui.theme.TikTokDownloaderTheme
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlatformSelectorTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun conAutoDeteccionDesactivadaNoSeNavegaSolo() {
        composeRule.activity.runOnUiThread {
            val clipboard = composeRule.activity
                .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(
                ClipData.newPlainText("link", "https://www.tiktok.com/@demo/video/123456789")
            )
        }

        var autoDetected = false
        composeRule.setContent {
            TikTokDownloaderTheme {
                PlatformSelectorScreen(
                    autoDetect = false,
                    onSelected = {},
                    onAutoDetected = { _, _ -> autoDetected = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("¿Qué quieres descargar?").assertIsDisplayed()
        assertFalse(autoDetected)
    }
}
