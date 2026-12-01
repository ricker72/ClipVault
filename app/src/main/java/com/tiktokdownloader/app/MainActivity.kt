package com.tiktokdownloader.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.tiktokdownloader.app.data.DownloadPreview
import com.tiktokdownloader.app.data.DownloadSource
import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.data.YouTubeResolver
import com.tiktokdownloader.app.ui.DownloadScreen
import com.tiktokdownloader.app.ui.HomeScreen
import com.tiktokdownloader.app.ui.IntroScreen
import com.tiktokdownloader.app.ui.components.AppBottomBar
import com.tiktokdownloader.app.ui.components.PlaceholderScreen
import com.tiktokdownloader.app.ui.theme.LocalAppColors
import com.tiktokdownloader.app.ui.theme.TikTokDownloaderTheme
import kotlinx.parcelize.Parcelize

/** Pestanas de la navegacion principal. */
internal enum class AppTab { HOME, DOWNLOADS, SETTINGS }

@Parcelize
internal sealed interface Screen : Parcelable {
    @Parcelize object Intro : Screen

    @Parcelize
    data class Root(
        val tab: AppTab = AppTab.HOME,
        /** Enlace inicial (por ejemplo, desde un intent futuro); se consume una vez. */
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
    val defaultResolver = remember { YouTubeResolver() }
    val youtubeResolver = testYouTubeResolver ?: defaultResolver

    when (val current = screen) {
        Screen.Intro -> IntroScreen(onFinished = { screen = Screen.Root() })
        is Screen.Root -> AppShell(
            tab = current.tab,
            initialUrl = current.initialUrl,
            youtubeResolver = youtubeResolver,
            onTabChange = { screen = current.copy(tab = it, initialUrl = null) },
            onDownloadStarted = { platform, source, label, preview ->
                screen = Screen.Download(platform, source, label, preview)
            },
            requestNotifications = requestNotifications,
            requestStorage = requestStorage
        )
        is Screen.Download -> DownloadScreen(
            platform = current.platform,
            source = current.source,
            label = current.label,
            preview = current.preview,
            onBack = { screen = Screen.Root() }
        )
    }
}

@Composable
private fun AppShell(
    tab: AppTab,
    initialUrl: String?,
    youtubeResolver: YouTubeResolver,
    onTabChange: (AppTab) -> Unit,
    onDownloadStarted: (Platform, DownloadSource, String, DownloadPreview) -> Unit,
    requestNotifications: () -> Unit,
    requestStorage: () -> Unit
) {
    val colors = LocalAppColors.current
    // Conserva el estado de cada pestana (URL, preview) al cambiarse de pestana.
    val stateHolder = rememberSaveableStateHolder()

    BackHandler(enabled = tab != AppTab.HOME) { onTabChange(AppTab.HOME) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.background,
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        ),
        bottomBar = { AppBottomBar(selected = tab, onSelect = onTabChange) }
    ) { inner ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
        ) {
            stateHolder.SaveableStateProvider(tab) {
                when (tab) {
                    AppTab.HOME -> HomeScreen(
                        initialUrl = initialUrl,
                        youtubeResolver = youtubeResolver,
                        onDownloadStarted = onDownloadStarted,
                        onRequestNotifications = requestNotifications,
                        onRequestStorage = requestStorage
                    )

                    AppTab.DOWNLOADS -> PlaceholderScreen(
                        title = "Centro de descargas",
                        message = "Aquí verás el progreso y el historial de tus descargas. Llega en la siguiente etapa.",
                        icon = Icons.Rounded.Download
                    )

                    AppTab.SETTINGS -> PlaceholderScreen(
                        title = "Ajustes",
                        message = "Tema, AMOLED y preferencias. Llegan en una etapa posterior.",
                        icon = Icons.Rounded.Settings
                    )
                }
            }
        }
    }
}
