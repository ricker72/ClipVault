package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import java.io.IOException

/** Excepción cuyo texto visible se resuelve después con recursos Android. */
internal open class LocalizedException(
    @StringRes val messageRes: Int,
    val args: List<Any> = emptyList(),
    @StringRes val operationRes: Int = NO_OPERATION,
    technicalMessage: String? = null
) : IOException(technicalMessage ?: "Localized error #$messageRes") {
    internal companion object {
        const val NO_OPERATION = 0
    }
}

/** Crea una excepción traducible evitando repetir `listOf(...)` en cada llamada. */
internal fun localizedException(
    @StringRes messageRes: Int,
    vararg args: Any,
    @StringRes operationRes: Int = LocalizedException.NO_OPERATION,
    technicalMessage: String? = null
): LocalizedException = LocalizedException(
    messageRes = messageRes,
    args = args.toList(),
    operationRes = operationRes,
    technicalMessage = technicalMessage
)
