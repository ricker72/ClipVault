package io.github.ricker72.clipvault

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ricker72.clipvault.data.AppSettings
import io.github.ricker72.clipvault.data.ExternalFallbackPolicy
import io.github.ricker72.clipvault.data.SettingsRepository
import io.github.ricker72.clipvault.data.SettingsStore
import io.github.ricker72.clipvault.data.ThemeMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Une UI y disco: el flujo debe reflejar y persistir cada cambio, y cargar una
 * sola vez para que el tema no parpadee al recomponer.
 */
@RunWith(AndroidJUnit4::class)
class SettingsRepositoryTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefsName = "settings_repo_${System.nanoTime()}"

    private fun prefs() = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    @Before
    fun setUp() {
        SettingsRepository.resetForTests()
    }

    @After
    fun tearDown() {
        SettingsRepository.resetForTests()
        prefs().edit().clear().commit()
    }

    @Test
    fun cargaLaConfiguracionGuardadaAlIniciar() {
        SettingsStore(context, prefsName).write(AppSettings(themeMode = ThemeMode.DARK, amoled = true))

        SettingsRepository.ensureLoaded(context, prefsName)

        assertEquals(AppSettings(themeMode = ThemeMode.DARK, amoled = true), SettingsRepository.settings.value)
    }

    @Test
    fun cambiarElModoActualizaElFlujoYPersiste() {
        SettingsRepository.ensureLoaded(context, prefsName)

        SettingsRepository.setThemeMode(context, ThemeMode.LIGHT)

        assertEquals(ThemeMode.LIGHT, SettingsRepository.settings.value.themeMode)
        assertEquals(ThemeMode.LIGHT, SettingsStore(context, prefsName).read().themeMode)
    }

    @Test
    fun cambiarAmoledActualizaElFlujoYPersiste() {
        SettingsRepository.ensureLoaded(context, prefsName)

        SettingsRepository.setAmoled(context, true)

        assertTrue(SettingsRepository.settings.value.amoled)
        assertTrue(SettingsStore(context, prefsName).read().amoled)
    }

    @Test
    fun cambiarLaPoliticaDeRespaldoActualizaElFlujoYPersiste() {
        SettingsRepository.ensureLoaded(context, prefsName)

        SettingsRepository.setExternalFallback(context, ExternalFallbackPolicy.ALLOW)

        assertEquals(ExternalFallbackPolicy.ALLOW, SettingsRepository.settings.value.externalFallback)
        assertEquals(
            ExternalFallbackPolicy.ALLOW,
            SettingsStore(context, prefsName).read().externalFallback
        )
    }

    @Test
    fun cargarDosVecesNoReleeElDisco() {
        SettingsRepository.ensureLoaded(context, prefsName)
        SettingsStore(context, prefsName).write(AppSettings(themeMode = ThemeMode.DARK))

        SettingsRepository.ensureLoaded(context, prefsName)

        assertEquals(ThemeMode.SYSTEM, SettingsRepository.settings.value.themeMode)
    }

    @Test
    fun losCambiosSeAcumulanEntreSi() {
        SettingsRepository.ensureLoaded(context, prefsName)

        SettingsRepository.setThemeMode(context, ThemeMode.DARK)
        SettingsRepository.setAmoled(context, true)

        assertEquals(AppSettings(themeMode = ThemeMode.DARK, amoled = true), SettingsStore(context, prefsName).read())
    }
}
