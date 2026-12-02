package io.github.ricker72.clipvault.data

/** Contrato común: recibe una URL ya validada y devuelve medios descargables. */
internal interface PlatformResolver {
    suspend fun resolve(url: String): DownloadMedia
}

/** Selecciona el resolvedor de la plataforma activa. */
internal fun Platform.resolver(
    youtube: YouTubeResolver,
    facebook: FacebookResolver
): PlatformResolver = when (this) {
    Platform.TIKTOK -> SsstikRepository
    Platform.YOUTUBE -> youtube
    Platform.FACEBOOK -> facebook
}
