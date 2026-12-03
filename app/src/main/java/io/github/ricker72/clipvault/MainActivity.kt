package io.github.ricker72.clipvault

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ricker72.clipvault.data.AppSettings
import io.github.ricker72.clipvault.data.DownloadPreview
import io.github.ricker72.clipvault.data.DownloadRegistry
import io.github.ricker72.clipvault.data.DownloadSource
import io.github.ricker72.clipvault.data.NativeFallbackPolicy
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.SettingsRepository
import io.github.ricker72.clipvault.data.ThemeMode
import io.github.ricker72.clipvault.data.YouTubeResolver
import io.github.ricker72.clipvault.data.downloadRecord
import io.github.ricker72.clipvault.ui.ClipVaultIntroOverlay
import io.github.ricker72.clipvault.ui.DownloadScreen
import io.github.ricker72.clipvault.ui.HomeScreen
import io.github.ricker72.clipvault.ui.components.AppBottomBar
import io.github.ricker72.clipvault.ui.downloads.DownloadsScreen
import io.github.ricker72.clipvault.ui.settings.SettingsScreen
import io.github.ricker72.clipvault.ui.theme.LocalAppColors
import io.github.ricker72.clipvault.ui.theme.ClipVaultTheme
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
        val preview: DownloadPreview,
        val returnTab: AppTab = AppTab.HOME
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
        // El historial y las preferencias se leen antes del primer frame para
        // que Descargas no parpadee y el tema guardado se aplique desde la intro.
        DownloadRegistry.ensureLoaded(applicationContext)
        SettingsRepository.ensureLoaded(applicationContext)
        val versionName = packageManager.versionName(packageName)
        setContent {
            val systemDark = isSystemInDarkTheme()
            val settings by SettingsRepository.settings.collectAsStateWithLifecycle()
            ClipVaultTheme(
                darkTheme = settings.themeMode.isDark(systemDark),
                amoled = settings.usesAmoled(systemDark)
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(
                        settings = settings,
                        systemDark = systemDark,
                        versionName = versionName,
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
    settings: AppSettings = AppSettings(),
    systemDark: Boolean = isSystemInDarkTheme(),
    versionName: String = "",
    testYouTubeResolver: YouTubeResolver? = null,
    onThemeModeChange: ((ThemeMode) -> Unit)? = null,
    onAmoledChange: ((Boolean) -> Unit)? = null,
    onNativeFallbackChange: ((NativeFallbackPolicy) -> Unit)? = null,
    requestNotifications: () -> Unit = {},
    requestStorage: () -> Unit = {}
) {
    var screen by rememberSaveable(initialScreen) { mutableStateOf<Screen>(initialScreen) }
    val defaultResolver = remember { YouTubeResolver() }
    val youtubeResolver = testYouTubeResolver ?: defaultResolver
    val context = LocalContext.current
    val themeModeChange = onThemeModeChange ?: { mode: ThemeMode ->
        SettingsRepository.setThemeMode(context, mode)
    }
    val amoledChange = onAmoledChange ?: { enabled: Boolean ->
        SettingsRepository.setAmoled(context, enabled)
    }
    val nativeFallbackChange = onNativeFallbackChange ?: { policy: NativeFallbackPolicy ->
        SettingsRepository.setNativeFallback(context, policy)
    }

    when (val current = screen) {
        Screen.Intro -> ClipVaultIntroOverlay(onFinished = { screen = Screen.Root() })
        is Screen.Root -> AppShell(
            tab = current.tab,
            initialUrl = current.initialUrl,
            youtubeResolver = youtubeResolver,
            settings = settings,
            systemDark = systemDark,
            versionName = versionName,
            onThemeModeChange = themeModeChange,
            onAmoledChange = amoledChange,
            onNativeFallbackChange = nativeFallbackChange,
            onTabChange = { screen = current.copy(tab = it, initialUrl = null) },
            onDownloadStarted = { platform, source, label, preview ->
                DownloadRegistry.add(
                    context,
                    downloadRecord(platform, source, label, preview)
                )
                screen = Screen.Download(
                    platform = platform,
                    source = source,
                    label = label,
                    preview = preview,
                    returnTab = current.tab
                )
            },
            requestNotifications = requestNotifications,
            requestStorage = requestStorage
        )
        is Screen.Download -> DownloadScreen(
            platform = current.platform,
            source = current.source,
            label = current.label,
            preview = current.preview,
            onBack = { screen = Screen.Root(tab = current.returnTab) }
        )
    }
}

@Composable
private fun AppShell(
    tab: AppTab,
    initialUrl: String?,
    youtubeResolver: YouTubeResolver,
    settings: AppSettings,
    systemDark: Boolean,
    versionName: String,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAmoledChange: (Boolean) -> Unit,
    onNativeFallbackChange: (NativeFallbackPolicy) -> Unit,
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
                        onRequestStorage = requestStorage,
                        nativeFallback = settings.nativeFallback,
                        onNativeFallbackChange = onNativeFallbackChange
                    )

                    AppTab.DOWNLOADS -> DownloadsScreen(
                        onGoHome = { onTabChange(AppTab.HOME) }
                    )

                    AppTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        systemDark = systemDark,
                        versionName = versionName,
                        onThemeModeChange = onThemeModeChange,
                        onAmoledChange = onAmoledChange,
                        onNativeFallbackChange = onNativeFallbackChange
                    )
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
private fun PackageManager.versionName(packageName: String): String =
    runCatching { getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()
