package io.github.ricker72.clipvault.data

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/**
 * Aplica un idioma manual sobre una copia de la configuración del sistema.
 *
 * `SYSTEM` devuelve el contexto sin alterar para que Android use directamente
 * el idioma del dispositivo y, en API 33+, la preferencia por aplicación.
 */
internal fun Context.localizedFor(language: AppLanguage): Context {
    val locale = language.toLocale() ?: return this
    val configuration = Configuration(resources.configuration)
    configuration.setLocales(LocaleList(locale))
    return createConfigurationContext(configuration)
}

/** Idioma efectivo que verá el usuario según la configuración ya resuelta. */
internal fun Context.effectiveAppLanguage(preference: AppLanguage): AppLanguage {
    if (preference != AppLanguage.SYSTEM) return preference
    val locales = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
        resources.configuration.locales.toList()
    } else {
        @Suppress("DEPRECATION")
        listOf(resources.configuration.locale)
    }
    return AppLanguage.resolve(locales)
}

private fun LocaleList.toList(): List<Locale> =
    (0 until size()).map(::get)
