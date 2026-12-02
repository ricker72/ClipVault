package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.HTTPS_PREFIX
import io.github.ricker72.clipvault.data.decodeObfuscated

/** URLs de prueba construidas desde valores ofuscados: ningún host queda en claro. */
internal object TestUrls {

    private val scheme = HTTPS_PREFIX

    private val tikCdn = decodeObfuscated("dGlrY2RuLmlv")
    private val servicePath = decodeObfuscated("L3Nzc3Rpay8=")
    private val scontentHost = decodeObfuscated("c2NvbnRlbnQuZmJjZG4ubmV0")
    private val googleVideoSubdomain = decodeObfuscated("cjE=")
    private val googleVideoHost = decodeObfuscated("Lmdvb2dsZXZpZGVvLmNvbQ==")

    val snapHost = decodeObfuscated("ZGwuc25hcGNkbi5hcHA=")
    val fbCdnHost = decodeObfuscated("ZmJjZG4ubmV0")
    val forbiddenHost = decodeObfuscated("ZXZpbC50ZXN0")
    val linkLocalIp = decodeObfuscated("MTY5LjI1NC4xNjkuMjU0")
    val cdnP16 = decodeObfuscated("cDE2LnRpa3Rva2Nkbi5jb20=")
    val cdnP19 = decodeObfuscated("cDE5LnRpa3Rva2Nkbi5jb20=")

    private val youtubeHost = decodeObfuscated("eW91dHViZS5jb20=")
    private val wwwYoutubeHost = decodeObfuscated("d3d3LnlvdXR1YmUuY29t")
    private val youtuBeHost = decodeObfuscated("eW91dHUuYmU=")
    private val facebookHost = decodeObfuscated("ZmFjZWJvb2suY29t")
    private val wwwFacebookHost = decodeObfuscated("d3d3LmZhY2Vib29rLmNvbQ==")
    private val mFacebookHost = decodeObfuscated("bS5mYWNlYm9vay5jb20=")
    private val fbWatchHost = decodeObfuscated("ZmIud2F0Y2g=")
    private val wwwTiktokHost = decodeObfuscated("d3d3LnRpa3Rvay5jb20=")
    private val vmTiktokHost = decodeObfuscated("dm0udGlrdG9rLmNvbQ==")

    fun tiktok(suffix: String): String = "$scheme$tikCdn$servicePath$suffix"
    fun snap(suffix: String): String = "$scheme$snapHost/$suffix"
    fun fbImage(suffix: String): String = "$scheme$scontentHost/$suffix"
    fun googleVideo(suffix: String): String = "$scheme$googleVideoSubdomain$googleVideoHost/$suffix"
    fun googleVideoSpoofed(suffix: String): String =
        "$scheme$googleVideoSubdomain$googleVideoHost.$forbiddenHost/$suffix"
    fun forbidden(suffix: String): String = "$scheme$forbiddenHost/$suffix"
    fun cdn(suffix: String, host: String = cdnP16): String = "$scheme$host/$suffix"

    /** Codifica las barras como \u002F, tal como aparecen en el JSON de TikTok. */
    fun jsonEscaped(url: String): String = url.replace("/", "\\u002F")

    fun hostOf(url: String): String =
        url.substringAfter("://").substringBefore("/").substringBefore(":")

    val youtubeId: String = "aBcDeFgHiJk"
    val youtubeWatch: String = "$scheme$wwwYoutubeHost/watch?v=$youtubeId"
    val youtubeRoot: String = "$scheme$youtubeHost/watch?v=$youtubeId"
    val youtubeShort: String = "$scheme$youtuBeHost/$youtubeId"
    val youtubeShorts: String = "$scheme$wwwYoutubeHost/shorts/$youtubeId"
    val facebookWatch: String = "$scheme$mFacebookHost/watch/?v=1"
    val facebookWwwWatch: String = "$scheme$wwwFacebookHost/watch/?v=1"
    val facebookRoot: String = "$scheme$facebookHost/watch/?v=1"
    val fbWatch: String = "$scheme$fbWatchHost/abc/"

    val tiktokPost: String = "$scheme$wwwTiktokHost/@user/video/123"
    val tiktokShort: String = "$scheme$vmTiktokHost/ZMabc123/"
    val tiktokLookalike: String = "$scheme$wwwTiktokHost.$forbiddenHost/video/123"
}
