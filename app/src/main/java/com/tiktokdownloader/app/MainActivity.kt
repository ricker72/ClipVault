package com.tiktokdownloader.app

import android.Manifest
import android.os.Build
import android.os.Parcelable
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.tiktokdownloader.app.data.DownloadPreview
import com.tiktokdownloader.app.ui.DownloadScreen
import com.tiktokdownloader.app.ui.HomeScreen
import com.tiktokdownloader.app.ui.IntroScreen
import com.tiktokdownloader.app.ui.theme.TikTokBlack
import com.tiktokdownloader.app.ui.theme.TikTokDownloaderTheme
import kotlinx.parcelize.Parcelize

@Parcelize
internal sealed interface Screen : Parcelable {
    @Parcelize object Intro : Screen
    @Parcelize object Home : Screen

    @Parcelize
    data class Download(val ids: List<Long>, val label: String, val preview: DownloadPreview) : Screen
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
internal fun AppNavigation(initialScreen: Screen = Screen.Intro) {
    var screen by rememberSaveable(initialScreen) { mutableStateOf<Screen>(initialScreen) }

    when (val current = screen) {
        Screen.Intro -> IntroScreen(onFinished = { screen = Screen.Home })
        Screen.Home -> HomeScreen(
            onDownloadStarted = { ids, label, preview ->
                screen = Screen.Download(ids, label, preview)
            }
        )
        is Screen.Download -> DownloadScreen(
            downloadIds = current.ids,
            label = current.label,
            preview = current.preview,
            onBack = { screen = Screen.Home }
        )
    }
}
