package com.tiktokdownloader.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.tiktokdownloader.app.data.DownloadPreview
import com.tiktokdownloader.app.ui.DownloadScreen
import com.tiktokdownloader.app.ui.HomeScreen
import com.tiktokdownloader.app.ui.IntroScreen
import com.tiktokdownloader.app.ui.theme.TikTokBlack
import com.tiktokdownloader.app.ui.theme.TikTokDownloaderTheme

private sealed interface Screen {
    object Intro : Screen
    object Home : Screen
    data class Download(val id: Long, val label: String, val preview: DownloadPreview) : Screen
}

class MainActivity : ComponentActivity() {

    private val requestNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        enableEdgeToEdge()
        setContent {
            TikTokDownloaderTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = TikTokBlack) {
                    AppNavigation()
                }
            }
        }
    }
}

@Composable
private fun AppNavigation() {
    var screen by remember { mutableStateOf<Screen>(Screen.Intro) }

    when (val current = screen) {
        Screen.Intro -> IntroScreen(onFinished = { screen = Screen.Home })
        Screen.Home -> HomeScreen(
            onDownloadStarted = { id, label, preview ->
                screen = Screen.Download(id, label, preview)
            }
        )
        is Screen.Download -> DownloadScreen(
            downloadId = current.id,
            label = current.label,
            preview = current.preview,
            onBack = { screen = Screen.Home }
        )
    }
}
