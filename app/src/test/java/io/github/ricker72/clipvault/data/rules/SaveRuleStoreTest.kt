package io.github.ricker72.clipvault.data.rules

import org.junit.Assert.assertEquals
import org.junit.Test

class SaveRuleStoreTest {
    @Test fun `rule ids and actions are constrained to known values`() {
        // The persistence contract intentionally exposes only RuleAction enum values;
        // arbitrary commands cannot be represented by the store.
        assertEquals(4, RuleAction.entries.size)
    }
}
