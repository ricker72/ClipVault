package io.github.ricker72.clipvault

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ricker72.clipvault.data.AppSettings
import io.github.ricker72.clipvault.data.ExternalFallbackPolicy
import io.github.ricker72.clipvault.data.SettingsStore
import io.github.ricker72.clipvault.data.ThemeMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Persistencia real en SharedPreferences con nombres aislados por prueba. */
@RunWith(AndroidJUnit4::class)
class SettingsStoreTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val created = mutableListOf<String>()

    private fun freshStore(): SettingsStore {
        val name = "settings_test_${System.nanoTime()}"
        created += name
        return SettingsStore(context, name)
    }

    private fun prefs(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    @After
    fun tearDown() {
        created.forEach { prefs(it).edit().clear().commit() }
    }

    @Test
    fun escribeYLeeLaConfiguracionCompleta() {
        val store = freshStore()
        store.write(AppSettings(themeMode = ThemeMode.DARK, amoled = true, externalFallback = ExternalFallbackPolicy.DENY))

        assertEquals(
            AppSettings(themeMode = ThemeMode.DARK, amoled = true, externalFallback = ExternalFallbackPolicy.DENY),
            store.read()
        )
    }

    @Test
    fun sinDatosDevuelveLosValoresPorDefecto() {
        val store = freshStore()

        assertEquals(AppSettings(themeMode = ThemeMode.SYSTEM, amoled = false), store.read())
    }

    @Test
    fun unModoCorruptoNoRompeLaLectura() {
        val name = "settings_test_${System.nanoTime()}"
        created += name
        prefs(name)
            .edit()
            .putString(SettingsStore.KEY_THEME_MODE, "NOCTURNO")
            .putBoolean(SettingsStore.KEY_AMOLED, true)
            .commit()

        assertEquals(AppSettings(themeMode = ThemeMode.SYSTEM, amoled = true), SettingsStore(context, name).read())
    }

    @Test
    fun unTipoCorruptoEnAmoledCaeAlValorPorDefecto() {
        val name = "settings_test_${System.nanoTime()}"
        created += name
        prefs(name)
            .edit()
            .putString(SettingsStore.KEY_THEME_MODE, "DARK")
            .putString(SettingsStore.KEY_AMOLED, "true")
            .commit()

        assertEquals(AppSettings(themeMode = ThemeMode.DARK, amoled = false), SettingsStore(context, name).read())
    }

    @Test
    fun unaSolaClavePresenteConservaLaOtraPorDefecto() {
        val name = "settings_test_${System.nanoTime()}"
        created += name
        prefs(name).edit().putBoolean(SettingsStore.KEY_AMOLED, true).commit()

        assertEquals(AppSettings(themeMode = ThemeMode.SYSTEM, amoled = true), SettingsStore(context, name).read())
    }

    @Test
    fun cambiarSoloElModoConservaAmoled() {
        val store = freshStore()
        store.write(AppSettings(themeMode = ThemeMode.SYSTEM, amoled = true))

        store.write(store.read().copy(themeMode = ThemeMode.LIGHT))

        assertEquals(AppSettings(themeMode = ThemeMode.LIGHT, amoled = true), store.read())
    }

    @Test
    fun escribeYLeeLaPoliticaDeRespaldo() {
        val store = freshStore()
        store.write(AppSettings(externalFallback = ExternalFallbackPolicy.DENY))

        assertEquals(ExternalFallbackPolicy.DENY, store.read().externalFallback)
    }

    @Test
    fun unaPoliticaCorruptaCaeEnPreguntarSiempre() {
        val name = "settings_test_${System.nanoTime()}"
        created += name
        prefs(name).edit().putString(SettingsStore.KEY_NATIVE_FALLBACK, "SIEMPRE").commit()

        assertEquals(ExternalFallbackPolicy.ASK, SettingsStore(context, name).read().externalFallback)
    }

    @Test
    fun cambiarSoloLaPoliticaConservaTemaYAmoled() {
        val store = freshStore()
        store.write(AppSettings(themeMode = ThemeMode.DARK, amoled = true))

        store.write(store.read().copy(externalFallback = ExternalFallbackPolicy.ALLOW))

        assertEquals(
            AppSettings(
                themeMode = ThemeMode.DARK,
                amoled = true,
                externalFallback = ExternalFallbackPolicy.ALLOW
            ),
            store.read()
        )
    }

    @Test
    fun lasPreferenciasDePruebaNoTocanLasDeProduccion() {
        val productionBefore = SettingsStore(context).read()
        val store = freshStore()
        store.write(AppSettings(themeMode = ThemeMode.DARK, amoled = true))

        assertEquals(productionBefore, SettingsStore(context).read())
    }
}
