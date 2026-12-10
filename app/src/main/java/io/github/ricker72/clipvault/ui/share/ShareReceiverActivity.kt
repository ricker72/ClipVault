package io.github.ricker72.clipvault.ui.share

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ricker72.clipvault.App
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.AppSettings
import io.github.ricker72.clipvault.data.PlatformResolverRegistry
import io.github.ricker72.clipvault.data.SettingsRepository
import io.github.ricker72.clipvault.ui.theme.ClipVaultTheme

internal class ShareReceiverActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rawText = intent.getStringExtra(Intent.EXTRA_TEXT)
            ?: intent.dataString
            ?: ""

        if (rawText.isBlank()) {
            Toast.makeText(this, R.string.share_invalid_url, Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        SettingsRepository.ensureLoaded(applicationContext)
        val updater = (application as? App)?.getYtDlpUpdater()
        val registry = PlatformResolverRegistry(updater = updater)

        setContent {
            val settingsState = SettingsRepository.settings.collectAsStateWithLifecycle()
            val settings = settingsState.value
            ClipVaultTheme(
                darkTheme = settings.themeMode.isDark(false),
                amoled = settings.usesAmoled(false)
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ShareReceiverContent(
                        rawText = rawText,
                        settings = settings,
                        registry = registry,
                        onFinish = { finish() }
                    )
                }
            }
        }
    }

    @Composable
    private fun ShareReceiverContent(
        rawText: String,
        settings: AppSettings,
        registry: PlatformResolverRegistry,
        onFinish: () -> Unit
    ) {
        val context = LocalContext.current
        val viewModel = remember {
            ShareDownloadViewModel(context = context, registry = registry, settings = settings)
        }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

        // Resolver el texto compartido tras la composición (no durante `remember`,
        // que se repetiría en cada recomposición).
        LaunchedEffect(rawText, viewModel) {
            viewModel.onRawText(rawText)
        }

        QuickDownloadSheet(
            viewModel = viewModel,
            onDismiss = {
                Toast.makeText(context, R.string.share_cancelled_toast, Toast.LENGTH_SHORT).show()
                onFinish()
            }
        )

        LaunchedEffect(uiState) {
            when (val state = uiState) {
                is ShareSheetUiState.Enqueued -> {
                    Toast.makeText(context, state.message, Toast.LENGTH_SHORT).show()
                    onFinish()
                }
                is ShareSheetUiState.Error -> {
                    Toast.makeText(context, state.message, Toast.LENGTH_SHORT).show()
                    onFinish()
                }
                else -> {}
            }
        }
    }
}
