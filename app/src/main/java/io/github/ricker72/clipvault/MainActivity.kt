package io.github.ricker72.clipvault

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.text.InputType
import kotlinx.parcelize.RawValue
import android.widget.EditText
import android.widget.Toast
import android.app.AlertDialog
import androidx.activity.ComponentActivity
import androidx.fragment.app.FragmentActivity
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
import io.github.ricker72.clipvault.data.MediaFile
import io.github.ricker72.clipvault.data.MediaScanner
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.SettingsRepository
import io.github.ricker72.clipvault.data.SettingsStore
import io.github.ricker72.clipvault.data.ThemeMode
import io.github.ricker72.clipvault.data.YouTubeResolver
import io.github.ricker72.clipvault.data.security.VaultLockController
import io.github.ricker72.clipvault.data.storage.VaultStorage
import io.github.ricker72.clipvault.data.backup.PortableBackupService
import io.github.ricker72.clipvault.data.downloadRecord
import io.github.ricker72.clipvault.data.localizedFor
import io.github.ricker72.clipvault.ui.ClipVaultIntroOverlay
import io.github.ricker72.clipvault.ui.DownloadScreen
import io.github.ricker72.clipvault.ui.HomeScreen
import io.github.ricker72.clipvault.ui.components.AppBottomBar
import io.github.ricker72.clipvault.ui.downloads.DownloadsScreen
import io.github.ricker72.clipvault.ui.library.MediaLibraryScreen
import io.github.ricker72.clipvault.ui.library.MediaLibraryViewModel
import io.github.ricker72.clipvault.ui.library.VaultLockedScreen
import io.github.ricker72.clipvault.ui.player.VideoPlayerScreen
import io.github.ricker72.clipvault.ui.settings.SettingsScreen
import io.github.ricker72.clipvault.ui.share.extractSharedUrl
import io.github.ricker72.clipvault.ui.theme.LocalAppColors
import io.github.ricker72.clipvault.ui.theme.ClipVaultTheme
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

    @Parcelize
    data class VideoPlayer(
        val mediaFile: @RawValue io.github.ricker72.clipvault.data.MediaFile,
        val returnScreen: Screen
    ) : Screen
}

class MainActivity : FragmentActivity() {

    private val vaultLockController = VaultLockController()

    private val requestNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val requestStorage =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private var backupPassword: CharArray? = null
    private val createBackup = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val password = backupPassword
        backupPassword = null
        if (uri != null && password != null) {
            val ok = PortableBackupService(this).exportVault(uri, password)
            Toast.makeText(this, if (ok) "Backup exported" else "Backup export failed", Toast.LENGTH_SHORT).show()
            password.fill('\u0000')
        }
    }
    private val openBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val password = backupPassword
        backupPassword = null
        if (uri != null && password != null) {
            val count = PortableBackupService(this).importVault(uri, password)
            Toast.makeText(this, "Imported $count vault items", Toast.LENGTH_SHORT).show()
            password.fill('\u0000')
        }
    }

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
                        onExportBackup = ::requestBackupExport,
                        onImportBackup = ::requestBackupImport,
                        vaultHost = this@MainActivity,
                        vaultLockController = vaultLockController,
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

    private fun requestBackupExport() = promptBackupPassword { password ->
        backupPassword = password
        createBackup.launch("clipvault-backup.cvbk")
    }

    private fun requestBackupImport() = promptBackupPassword { password ->
        backupPassword = password
        openBackup.launch(arrayOf("application/octet-stream", "application/zip"))
    }

    private fun promptBackupPassword(onConfirmed: (CharArray) -> Unit) {
        val input = EditText(this).apply {
            hint = "Backup password"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle("Backup password")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Continue") { _, _ ->
                if (input.text.isNullOrBlank()) {
                    Toast.makeText(this, "Password cannot be empty", Toast.LENGTH_SHORT).show()
                } else onConfirmed(input.text.toString().toCharArray())
            }
            .show()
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
    requestStorage: () -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    vaultHost: FragmentActivity? = null,
    vaultLockController: VaultLockController? = null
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
            onOpenVideoPlayer = { mediaFile, returnScreen ->
                screen = Screen.VideoPlayer(mediaFile = mediaFile, returnScreen = returnScreen)
            },
            requestNotifications = requestNotifications,
            requestStorage = requestStorage,
            onExportBackup = onExportBackup,
            onImportBackup = onImportBackup,
            vaultHost = vaultHost,
            vaultLockController = vaultLockController
        )
        is Screen.Download -> DownloadScreen(
            platform = current.platform,
            source = current.source,
            label = current.label,
            labelSpec = current.labelSpec,
            preview = current.preview,
            onBack = { screen = Screen.Root(tab = current.returnTab) }
        )
        is Screen.VideoPlayer -> VideoPlayerScreen(
            mediaFile = current.mediaFile,
            returnScreen = current.returnScreen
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
    onOpenVideoPlayer: (io.github.ricker72.clipvault.data.MediaFile, Screen) -> Unit,
    requestNotifications: () -> Unit,
    requestStorage: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    vaultHost: FragmentActivity? = null,
    vaultLockController: VaultLockController? = null
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    // Conserva el estado de cada pestana (URL, preview) al cambiarse de pestana.
    val stateHolder = rememberSaveableStateHolder()
    val vaultLocked = vaultLockController!!.locked.collectAsStateWithLifecycle()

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
                        onOpenVideoPlayer = onOpenVideoPlayer,
                        onRequestNotifications = requestNotifications,
                        onRequestStorage = requestStorage,
                        externalFallback = settings.externalFallback,
                        onExternalFallbackChange = onExternalFallbackChange
                    )

                    AppTab.DOWNLOADS -> DownloadsScreen(
                        onGoHome = { onTabChange(AppTab.HOME) },
                        onOpenVideoPlayer = onOpenVideoPlayer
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
                        },
                        onExportBackup = onExportBackup,
                        onImportBackup = onImportBackup
                    )

                    AppTab.LIBRARY -> if (vaultLocked.value) {
                        VaultLockedScreen(onUnlock = {
                            vaultHost?.let(vaultLockController!!::authenticate)
                        })
                    } else {
                        MediaLibraryScreen(
                            viewModel = remember { MediaLibraryViewModel(context) },
                            onOpenVideoPlayer = onOpenVideoPlayer
                        )
                    }
                }
            }
        }
    }
}

private fun PackageManager.versionName(packageName: String): String {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        return runCatching { getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0)).versionName }.getOrNull().orEmpty()
    }
    return runCatching { getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()
}
