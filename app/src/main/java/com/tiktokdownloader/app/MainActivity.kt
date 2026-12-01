package com.tiktokdownloader.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.tiktokdownloader.app.data.DownloadPreview
import com.tiktokdownloader.app.data.DownloadSource
import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.data.YouTubeResolver
import com.tiktokdownloader.app.ui.DownloadHubScreen
import com.tiktokdownloader.app.ui.DownloadScreen
import com.tiktokdownloader.app.ui.IntroScreen
import com.tiktokdownloader.app.ui.PlatformSelectorScreen
import com.tiktokdownloader.app.ui.theme.TikTokDownloaderTheme
import kotlinx.parcelize.Parcelize

@Parcelize
internal sealed interface Screen : Parcelable {
    @Parcelize object Intro : Screen
    @Parcelize object Selector : Screen

    @Parcelize
    data class Hub(
        val platform: Platform,
        /** Reservado para auto-resolve cuando DownloadHubScreen acepte initialUrl. */
        val initialUrl: String? = null
    ) : Screen

    @Parcelize
    data class Download(
        val platform: Platform,
        val source: DownloadSource,
        val label: String,
        val preview: DownloadPreview
    ) : Screen
}

class MainActivity : ComponentActivity() {

    private val requestNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val requestStorage =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TikTokDownloaderTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(
                        requestNotifications = ::requestNotificationsIfNeeded,
                        requestStorage = ::requestStorageIfNeeded
                    )
                }
            }
        }
    }

    private fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun requestStorageIfNeeded() {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            requestStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }
}

@Composable
internal fun AppNavigation(
    initialScreen: Screen = Screen.Intro,
    testYouTubeResolver: YouTubeResolver? = null,
    requestNotifications: () -> Unit = {},
    requestStorage: () -> Unit = {}
) {
    var screen by rememberSaveable(initialScreen) { mutableStateOf<Screen>(initialScreen) }
    // La deteccion automatica del portapapeles solo se permite una vez por sesion.
    // Sin esto, volver del Hub al selector relanzaba la deteccion y atrapaba al usuario.
    var autoDetectDone by rememberSaveable { mutableStateOf(false) }
    val defaultResolver = remember { YouTubeResolver() }
    val youtubeResolver = testYouTubeResolver ?: defaultResolver

    when (val current = screen) {
        Screen.Intro -> IntroScreen(onFinished = { screen = Screen.Selector })
        Screen.Selector -> PlatformSelectorScreen(
            autoDetect = !autoDetectDone,
            onSelected = {
                autoDetectDone = true
                screen = Screen.Hub(it)
            },
            onAutoDetected = { platform, url ->
                autoDetectDone = true
                screen = Screen.Hub(platform, url)
            }
        )
        is Screen.Hub -> DownloadHubScreen(
            platform = current.platform,
            initialUrl = current.initialUrl,
            youtubeResolver = youtubeResolver,
            onBack = {
                autoDetectDone = true
                screen = Screen.Selector
            },
            onDownloadStarted = { platform, source, label, preview ->
                screen = Screen.Download(platform, source, label, preview)
            },
            onRequestNotifications = requestNotifications,
            onRequestStorage = requestStorage
        )
        is Screen.Download -> DownloadScreen(
            platform = current.platform,
            source = current.source,
            label = current.label,
            preview = current.preview,
            onBack = { screen = Screen.Hub(current.platform) }
        )
    }
}
