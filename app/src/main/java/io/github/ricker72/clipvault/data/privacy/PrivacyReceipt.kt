package io.github.ricker72.clipvault.data.privacy

import java.net.URI

internal enum class ResolverMethod { OWN, YT_DLP, EXTERNAL_FALLBACK }

internal data class PrivacyReceipt(
    val itemId: String,
    val method: ResolverMethod,
    val observedAt: Long,
    val domains: List<String>,
    val dataCategories: List<String>,
    val fallbackConsented: Boolean,
    val sha256: String?,
    val trafficObservation: TrafficObservation = TrafficObservation.COMPLETE
)

internal enum class TrafficObservation { COMPLETE, PARTIAL }

internal object PrivacyReceiptSanitizer {
    fun domainFromUrl(value: String): String? = runCatching {
        URI(value).host?.lowercase()?.removePrefix("www.")
    }.getOrNull()?.takeIf { it.isNotBlank() }

    fun domainsFromRedirects(urls: Iterable<String>): List<String> = urls.mapNotNull(::domainFromUrl).distinct()

    fun categories(values: Iterable<String>): List<String> = values
        .map { it.trim().lowercase() }
        .filter { it.matches(Regex("[a-z0-9_-]{1,32}")) }
        .distinct()
}
