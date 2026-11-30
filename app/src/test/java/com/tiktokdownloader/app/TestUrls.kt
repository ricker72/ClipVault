package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.HTTPS_PREFIX
import com.tiktokdownloader.app.data.decodeObfuscated

/** URLs de prueba construidas desde valores ofuscados: ningún host queda en claro. */
internal object TestUrls {

    private val scheme = HTTPS_PREFIX

    private val tikCdn = decodeObfuscated("dGlrY2RuLmlv")
    private val servicePath = decodeObfuscated("L3Nzc3Rpay8=")
    private val mediaHost = decodeObfuscated("bWVkaWEuc3N5b3V0dWJlLmNvbQ==")
    private val converterHost = decodeObfuscated("ZHUuc2YtY29udmVydGVyLmNvbQ==")
    private val scontentHost = decodeObfuscated("c2NvbnRlbnQuZmJjZG4ubmV0")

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
    fun youtube(suffix: String): String = "$scheme$converterHost/$suffix"
    fun forbidden(suffix: String): String = "$scheme$forbiddenHost/$suffix"
    fun cdn(suffix: String, host: String = cdnP16): String = "$scheme$host/$suffix"

    /** Codifica las barras como \u002F, tal como aparecen en el JSON de TikTok. */
    fun jsonEscaped(url: String): String = url.replace("/", "\\u002F")

    fun hostOf(url: String): String =
        url.substringAfter("://").substringBefore("/").substringBefore(":")

    val youtubePoster: String = "$scheme$mediaHost/poster.jpg"
    val youtubeWatch: String = "$scheme$wwwYoutubeHost/watch?v=abc"
    val youtubeRoot: String = "$scheme$youtubeHost/watch?v=abc"
    val youtubeShort: String = "$scheme$youtuBeHost/abc"
    val facebookWatch: String = "$scheme$mFacebookHost/watch/?v=1"
    val facebookWwwWatch: String = "$scheme$wwwFacebookHost/watch/?v=1"
    val facebookRoot: String = "$scheme$facebookHost/watch/?v=1"
    val fbWatch: String = "$scheme$fbWatchHost/abc/"
    /** Token con la misma forma que el atributo `data-token` del formulario. */
    val sessionToken: String = "1796014755." + "a".repeat(64)

    val tiktokPost: String = "$scheme$wwwTiktokHost/@user/video/123"
    val tiktokShort: String = "$scheme$vmTiktokHost/ZMabc123/"
    val tiktokLookalike: String = "$scheme$wwwTiktokHost.$forbiddenHost/video/123"
}
