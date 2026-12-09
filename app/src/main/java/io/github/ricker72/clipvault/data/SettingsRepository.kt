package io.github.ricker72.clipvault.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/**
 * Fuente de verdad de las preferencias visuales.
 *
 * Se carga antes del primer frame para que el tema guardado se aplique desde
 * la intro y se mantenga tras reiniciar la app.
 */
internal object SettingsRepository {

    private val lock = Any()
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private var store: SettingsStore? = null

    fun ensureLoaded(context: Context, prefsName: String = SettingsStore.PREFS_NAME) {
        synchronized(lock) {
            if (store != null) return
            val settingsStore = SettingsStore(context, prefsName)
            store = settingsStore
            _settings.value = settingsStore.read()
        }
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        ensureLoaded(context)
        mutate { current -> current.copy(themeMode = mode) }
    }

    fun setAmoled(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        mutate { current -> current.copy(amoled = enabled) }
    }

    fun setExternalFallback(context: Context, policy: ExternalFallbackPolicy) {
        ensureLoaded(context)
        mutate { current -> current.copy(externalFallback = policy) }
    }

    fun setLanguage(context: Context, language: AppLanguage) {
        ensureLoaded(context)
        mutate { current -> current.copy(language = language) }
    }

    fun setShareSheetDefaultFormat(context: Context, format: String) {
        ensureLoaded(context)
        mutate { current -> current.copy(shareSheetDefaultFormat = format) }
    }

    fun setShareSheetAutoDownload(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        mutate { current -> current.copy(shareSheetAutoDownload = enabled) }
    }

    val shareSheetAutoCompressDefault: Flow<Boolean>
        get() = _settings.map { it.shareSheetAutoCompressDefault }

    fun setShareSheetAutoCompressDefault(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        mutate { current -> current.copy(shareSheetAutoCompressDefault = enabled) }
    }

    /** Reinicia el singleton para aislar pruebas instrumentadas. Solo uso interno. */
    internal fun resetForTests() {
        synchronized(lock) {
            store = null
            _settings.value = AppSettings()
        }
    }

    private fun mutate(transform: (AppSettings) -> AppSettings) {
        synchronized(lock) {
            val next = transform(_settings.value)
            if (next == _settings.value) return
            _settings.value = next
            store?.write(next)
        }
    }
}
