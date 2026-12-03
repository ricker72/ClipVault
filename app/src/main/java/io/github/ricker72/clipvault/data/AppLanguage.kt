package io.github.ricker72.clipvault.data

import java.util.Locale

/**
 * Idiomas soportados por la interfaz. El idioma se guarda por nombre para que
 * una futura variante regional no rompa preferencias ya escritas.
 */
internal enum class AppLanguage(
    val localeTag: String?,
    val nativeName: String?,
    val flag: String
) {
    SYSTEM(null, null, "🌐"),
    SPANISH("es", "Español (castellano)", "🇪🇸"),
    ENGLISH("en-GB", "English", "🇬🇧"),
    PORTUGUESE("pt", "Português", "🇵🇹"),
    RUSSIAN("ru", "Русский", "🇷🇺");

    /** Devuelve el idioma elegido. `SYSTEM` se resuelve con la configuración actual. */
    fun toLocale(): Locale? = localeTag?.let { tag ->
        runCatching { Locale.forLanguageTag(tag) }
            .getOrNull()
            ?.takeIf { it.language.isNotBlank() }
    }

    /**
     * Convierte un locale del sistema en una opción soportada. Las variantes
     * regionales usan el idioma base para poder ampliarlas sin duplicar textos.
     */
    fun matches(locale: Locale?): Boolean {
        if (locale == null) return false
        val supported = localeTag?.substringBefore('-') ?: return false
        return locale.language.equals(supported, ignoreCase = true)
    }

    companion object {
        /** Reconstruye la preferencia guardada y tolera datos corruptos. */
        fun fromStored(raw: String?): AppLanguage =
            entries.firstOrNull { it.name == raw } ?: SYSTEM

        /** Resuelve el idioma efectivo usando el orden de preferencia del sistema. */
        fun resolve(locales: List<Locale>): AppLanguage =
            (explicitEntries + SYSTEM).let { ordered ->
                locales.firstNotNullOfOrNull { locale ->
                    ordered.firstOrNull { it != SYSTEM && it.matches(locale) }
                } ?: ENGLISH
            }

        private val explicitEntries: List<AppLanguage>
            get() = listOf(SPANISH, ENGLISH, PORTUGUESE, RUSSIAN)
    }
}
