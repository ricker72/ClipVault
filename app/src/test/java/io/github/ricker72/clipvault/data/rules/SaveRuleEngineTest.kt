package io.github.ricker72.clipvault.data.rules

import org.junit.Assert.assertEquals
import org.junit.Test

class SaveRuleEngineTest {
    @Test fun `preview returns deterministic matching priority`() {
        val result = SaveRuleEngine().preview(
            RuleInput("YouTube"),
            listOf(
                SaveRule("low", "youtube", action = RuleAction.ASK_FORMAT, priority = 1),
                SaveRule("high", "youtube", action = RuleAction.SELECT_MAX_QUALITY, priority = 2),
                SaveRule("off", "youtube", action = RuleAction.OPEN_QUICK_DOWNLOAD, enabled = false)
            )
        )
        assertEquals(listOf("high", "low"), result.map { it.id })
    }
}
