package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R

/** Operación HTTP presentada en errores; evita concatenar texto en la capa de red. */
internal enum class HttpOperation(@StringRes val labelRes: Int) {
    GENERIC(R.string.operation_generic),
    PAGE(R.string.operation_page),
    FACEBOOK_PAGE(R.string.operation_facebook_page),
    TIKTOK_PAGE(R.string.operation_tiktok_page),
    CONFIG(R.string.operation_config),
    VERIFY(R.string.operation_verify),
    SEARCH(R.string.operation_search),
    PLAYER(R.string.operation_player),
    TOKEN(R.string.operation_token),
    SIZE_PROBE(R.string.operation_size_probe),
    RANGE(R.string.operation_range),
    FILE(R.string.operation_file)
}
