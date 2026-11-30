package com.tiktokdownloader.app.data

/** Formato devuelto por la resolución del sitio para un vídeo de YouTube. */
internal data class YouTubeFormatOption(
    val id: String,
    val kind: String,
    val label: String,
    val ext: String,
    val size: String,
    val provider: String,
    val vkey: String,
    val title: String,
    /** `url` del formato: cuando existe, el sitio lo sirve sin consultar el estado. */
    val url: String,
    /** `dl` del formato: enlace de descarga del propio sitio. */
    val dl: String
)

/** Resultado de la resolución inicial del sitio. */
internal data class YouTubeResolveResult(
    val ok: Boolean,
    val error: String,
    val title: String,
    val duration: String,
    val thumbnail: String,
    val provider: String,
    val vkey: String,
    val formats: List<YouTubeFormatOption>
)

/** Estado devuelto mientras el sitio prepara el enlace final. */
internal data class YouTubeStatusResult(
    val ok: Boolean,
    val error: String,
    val state: String,
    val percent: Int,
    val downloadUrl: String,
    val directUrl: String
)
