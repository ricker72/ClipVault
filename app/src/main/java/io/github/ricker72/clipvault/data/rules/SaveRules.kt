package io.github.ricker72.clipvault.data.rules

internal enum class RuleAction { ASK_FORMAT, SELECT_MAX_QUALITY, SUGGEST_COMPRESSION, OPEN_QUICK_DOWNLOAD }

internal data class SaveRule(
    val id: String,
    val platform: String? = null,
    val sharedFromApp: String? = null,
    val action: RuleAction,
    val enabled: Boolean = true,
    val priority: Int = 0
)

internal data class RuleInput(val platform: String, val sharedFromApp: String? = null)

internal class SaveRuleEngine {
    fun preview(input: RuleInput, rules: List<SaveRule>): List<SaveRule> = rules
        .filter { it.enabled && (it.platform == null || it.platform.equals(input.platform, true)) &&
            (it.sharedFromApp == null || it.sharedFromApp == input.sharedFromApp) }
        .sortedWith(compareByDescending<SaveRule> { it.priority }.thenBy { it.id })
}
