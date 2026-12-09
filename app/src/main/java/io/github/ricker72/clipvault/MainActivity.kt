package io.github.ricker72.clipvault

import android.Manifest
import android.content.Context
import android.content.Intent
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
import io.github.ricker72.clipvault.data.AppLanguage
import io.github.ricker72.clipvault.data.DownloadPreview
import io.github.ricker72.clipvault.data.DownloadRegistry
import io.github.ricker72.clipvault.data.DownloadLabelSpec
import io.github.ricker72.clipvault.data.DownloadSource
import io.github.ricker72.clipvault.data.ExternalFallbackPolicy
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.SettingsRepository
import io.github.ricker72.clipvault.data.SettingsStore
import io.github.ricker72.clipvault.data.ThemeMode
import io.github.ricker72.clipvault.data.YouTubeResolver
import io.github.ricker72.clipvault.data.downloadRecord
import io.github.ricker72.clipvault.data.localizedFor
import io.github.ricker72.clipvault.ui.ClipVaultIntroOverlay
import io.github.ricker72.clipvault.ui.DownloadScreen
import io.github.ricker72.clipvault.ui.HomeScreen
import io.github.ricker72.clipvault.ui.components.AppBottomBar
import io.github.ricker72.clipvault.ui.downloads.DownloadsScreen
import io.github.ricker72.clipvault.ui.downloads.ClipVaultDownloadSection
import io.github.ricker72.clipvault.ui.downloads.ClipVaultDownloadViewModel
import io.github.ricker72.clipvault.ui.library.MediaLibraryScreen
import io.github.ricker72.clipvault.ui.library.MediaLibraryViewModel
import io.github.ricker72.clipvault.ui.settings.SettingsScreen
import io.github.ricker72.clipvault.ui.theme.LocalAppColors
import io.github.ricker72.clipvault.ui.theme.ClipVaultTheme
import java.io.File
import kotlinx.parcelize.Parcelize

/** Pestanas de la navegacion principal. */
internal enum class AppTab { HOME, DOWNLOADS, SETTINGS, LIBRARY }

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
        val labelSpec: DownloadLabelSpec = DownloadLabelSpec.Legacy(label),
        val preview: DownloadPreview,
        val returnTab: AppTab = AppTab.HOME
    ) : Screen
}

class MainActivity : ComponentActivity() {

    private val requestNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val requestStorage =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    /** Enlace recibido del "Compartir" del sistema o de un enlace directo http(s). */
    private val sharedUrl = mutableStateOf<String?>(null)

    override fun attachBaseContext(newBase: Context?) {
        if (newBase == null) {
            super.attachBaseContext(null)
            return
        }
        val language = runCatching { SettingsStore(newBase).read().language }
            .getOrDefault(AppLanguage.SYSTEM)
        super.attachBaseContext(newBase.localizedFor(language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // El historial y las preferencias se leen antes del primer frame para
        // que Descargas no parpadee y el tema guardado se aplique desde la intro.
        DownloadRegistry.ensureLoaded(applicationContext)
        SettingsRepository.ensureLoaded(applicationContext)
        val versionName = packageManager.versionName(packageName)
        sharedUrl.value = extractSharedUrl(intent)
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
                        onLanguageChange = ::changeLanguage,
                        requestNotifications = ::requestNotificationsIfNeeded,
                        requestStorage = ::requestStorageIfNeeded,
                        initialScreen = if (sharedUrl.value.isNullOrBlank()) {
                            Screen.Intro
                        } else {
                            Screen.Root(initialUrl = sharedUrl.value)
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedUrl.value = extractSharedUrl(intent)
    }

    /** Extrae el enlace compartido desde ACTION_SEND (EXTRA_TEXT) o ACTION_VIEW (data). */
    private fun extractSharedUrl(intent: Intent): String? {
        return intent.data?.toString()
            ?: intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }
    }

    private fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** Persiste el cambio y recrea la Activity para renovar recursos y diálogos. */
    private fun changeLanguage(language: AppLanguage) {
        if (SettingsRepository.settings.value.language == language) return
        SettingsRepository.setLanguage(this, language)
        recreate()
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
    onLanguageChange: ((AppLanguage) -> Unit)? = null,
    onThemeModeChange: ((ThemeMode) -> Unit)? = null,
    onAmoledChange: ((Boolean) -> Unit)? = null,
    onExternalFallbackChange: ((ExternalFallbackPolicy) -> Unit)? = null,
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
    val languageChanged = onLanguageChange ?: { language: AppLanguage ->
        SettingsRepository.setLanguage(context, language)
    }
    val externalFallbackChange = onExternalFallbackChange ?: { policy: ExternalFallbackPolicy ->
        SettingsRepository.setExternalFallback(context, policy)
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
            onLanguageChange = languageChanged,
            onThemeModeChange = themeModeChange,
            onAmoledChange = amoledChange,
            onExternalFallbackChange = externalFallbackChange,
            onTabChange = { screen = current.copy(tab = it, initialUrl = null) },
            onDownloadStarted = { platform, source, labelSpec, preview, label ->
                DownloadRegistry.add(
                    context,
                    downloadRecord(platform, source, label, preview, labelSpec)
                )
                screen = Screen.Download(
                    platform = platform,
                    source = source,
                    label = label,
                    labelSpec = labelSpec,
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
            labelSpec = current.labelSpec,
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
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAmoledChange: (Boolean) -> Unit,
    onExternalFallbackChange: (ExternalFallbackPolicy) -> Unit,
    onTabChange: (AppTab) -> Unit,
    onDownloadStarted: (Platform, DownloadSource, DownloadLabelSpec, DownloadPreview, String) -> Unit,
    requestNotifications: () -> Unit,
    requestStorage: () -> Unit
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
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
                        externalFallback = settings.externalFallback,
                        onExternalFallbackChange = onExternalFallbackChange
                    )
                    val downloadViewModel = remember { ClipVaultDownloadViewModel() }
                    ClipVaultDownloadSection(
                        viewModel = downloadViewModel,
                        outputDir = File(context.cacheDir, "clipvault_downloads")
                    )

                    AppTab.DOWNLOADS -> DownloadsScreen(
                        onGoHome = { onTabChange(AppTab.HOME) }
                    )

                    AppTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        systemDark = systemDark,
                        versionName = versionName,
                        onLanguageChange = onLanguageChange,
                        onThemeModeChange = onThemeModeChange,
                        onAmoledChange = onAmoledChange,
                        onExternalFallbackChange = onExternalFallbackChange,
                        onAutoCompressChange = { enabled ->
                            SettingsRepository.setShareSheetAutoCompressDefault(context, enabled)
                        }
                    )

                    AppTab.LIBRARY -> MediaLibraryScreen(
                        viewModel = MediaLibraryViewModel(context),
                        onOpenFile = { file ->
                            // Abrir archivo desde la biblioteca
                        },
                        onCompressVideo = { file ->
                            viewModel.compress(file, CompressionPreset.BALANCED_CRF_23)
                        }
                    )
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
private fun PackageManager.versionName(packageName: String): String =
    runCatching { getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()