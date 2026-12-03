package io.github.ricker72.clipvault.ui

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.AppLanguage
import io.github.ricker72.clipvault.data.DownloadLabelSpec
import io.github.ricker72.clipvault.data.LocalizedException
import io.github.ricker72.clipvault.data.effectiveAppLanguage

/** Resuelve errores controlados sin exponer nunca el mensaje técnico crudo. */
@Composable
internal fun localizedError(error: Throwable?): String =
    LocalContext.current.localizedError(error)

/** Versión usable desde Toasts, corutinas y servicios, fuera de la composición. */
internal fun Context.localizedError(error: Throwable?): String =
    if (error is LocalizedException) {
        val operation = if (error.operationRes != LocalizedException.NO_OPERATION) {
            getString(error.operationRes)
        } else {
            null
        }
        getString(error.messageRes, *(error.args + listOfNotNull(operation)).toTypedArray())
    } else {
        getString(R.string.error_generic)
    }

/** Texto visible de una descarga, incluida la migración de registros antiguos. */
@Composable
internal fun localizedDownloadLabel(spec: DownloadLabelSpec, fallback: String? = null): String =
    when (spec) {
        is DownloadLabelSpec.VideoQuality ->
            stringResource(R.string.download_label_video, spec.quality)

        is DownloadLabelSpec.Images ->
            pluralStringResource(R.plurals.download_label_images, spec.count, spec.count)

        DownloadLabelSpec.Audio -> stringResource(R.string.download_label_audio)
        is DownloadLabelSpec.Legacy ->
            fallback?.takeIf { it.isNotBlank() } ?: stringResource(R.string.download_label_generic)
    }

internal fun Context.localizedDownloadLabel(
    spec: DownloadLabelSpec,
    fallback: String? = null
): String = when (spec) {
    is DownloadLabelSpec.VideoQuality ->
        getString(R.string.download_label_video, spec.quality)

    is DownloadLabelSpec.Images -> resources.getQuantityString(
        R.plurals.download_label_images,
        spec.count,
        spec.count
    )

    DownloadLabelSpec.Audio -> getString(R.string.download_label_audio)
    is DownloadLabelSpec.Legacy ->
        fallback?.takeIf { it.isNotBlank() } ?: getString(R.string.download_label_generic)
}

/**
 * Etiqueta técnica estable para el historial y el DownloadManager. Nunca es
 * texto visible; sirve como respaldo para registros antiguos.
 */
internal fun DownloadLabelSpec.technicalLabel(): String = when (this) {
    is DownloadLabelSpec.VideoQuality -> "Video $quality"
    is DownloadLabelSpec.Images -> "Images $count"
    DownloadLabelSpec.Audio -> "Audio MP3"
    is DownloadLabelSpec.Legacy -> value
}

/** Traduce el nombre nativo de la preferencia o el idioma efectivamente detectado. */
@Composable
internal fun localizedLanguageName(language: AppLanguage): String {
    val context = LocalContext.current
    val effective = context.effectiveAppLanguage(language)
    return when (effective) {
        AppLanguage.SYSTEM -> stringResource(R.string.settings_language_system)
        AppLanguage.SPANISH -> stringResource(R.string.language_spanish)
        AppLanguage.ENGLISH -> stringResource(R.string.language_english)
        AppLanguage.PORTUGUESE -> stringResource(R.string.language_portuguese)
        AppLanguage.RUSSIAN -> stringResource(R.string.language_russian)
    }
}

internal fun Context.localizedLanguageName(language: AppLanguage): String =
    when (effectiveAppLanguage(language)) {
        AppLanguage.SYSTEM -> getString(R.string.settings_language_system)
        AppLanguage.SPANISH -> getString(R.string.language_spanish)
        AppLanguage.ENGLISH -> getString(R.string.language_english)
        AppLanguage.PORTUGUESE -> getString(R.string.language_portuguese)
        AppLanguage.RUSSIAN -> getString(R.string.language_russian)
    }

@Composable
internal fun localizedFormatBadge(
    format: io.github.ricker72.clipvault.data.DownloadFormat
): String = when (format) {
    io.github.ricker72.clipvault.data.DownloadFormat.VIDEO -> stringResource(R.string.format_video)
    io.github.ricker72.clipvault.data.DownloadFormat.IMAGE -> stringResource(R.string.format_image)
    io.github.ricker72.clipvault.data.DownloadFormat.AUDIO -> stringResource(R.string.format_audio)
}

@Composable
internal fun localizedPlural(
    @PluralsRes id: Int,
    count: Int,
    vararg formatArgs: Any
): String = pluralStringResource(id, count, *formatArgs)

@Composable
internal fun localizedString(@StringRes id: Int, vararg formatArgs: Any): String =
    stringResource(id, *formatArgs)
