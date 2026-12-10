package io.github.ricker72.clipvault.data.rules

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal class SaveRuleStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("save_rules", Context.MODE_PRIVATE)

    fun read(): List<SaveRule> = runCatching {
        val array = JSONArray(prefs.getString(KEY, "[]"))
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val action = runCatching { RuleAction.valueOf(item.optString("action")) }.getOrNull()
                ?: return@mapNotNull null
            SaveRule(
                id = item.optString("id"),
                platform = item.optString("platform").takeIf(String::isNotBlank),
                sharedFromApp = item.optString("sharedFromApp").takeIf(String::isNotBlank),
                action = action,
                enabled = item.optBoolean("enabled", true),
                priority = item.optInt("priority", 0)
            )
        }.filter { it.id.isNotBlank() }
    }.getOrDefault(emptyList())

    fun write(rules: List<SaveRule>) {
        val array = JSONArray()
        rules.distinctBy { it.id }.forEach { rule ->
            array.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("platform", rule.platform ?: "")
                    put("sharedFromApp", rule.sharedFromApp ?: "")
                    put("action", rule.action.name)
                    put("enabled", rule.enabled)
                    put("priority", rule.priority)
                }
            )
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    private companion object { const val KEY = "rules_v1" }
}
