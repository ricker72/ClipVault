package io.github.ricker72.clipvault.data

import java.io.File

internal data class MediaFile(
    val videoFile: File,
    val subtitleFile: File?,
    val itemId: String
)