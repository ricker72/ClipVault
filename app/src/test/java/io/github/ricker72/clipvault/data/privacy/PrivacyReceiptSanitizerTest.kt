package io.github.ricker72.clipvault.data.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PrivacyReceiptSanitizerTest {
    @Test fun `only host is retained from urls`() {
        assertEquals("example.com", PrivacyReceiptSanitizer.domainFromUrl("https://www.example.com/path?token=secret"))
    }

    @Test fun `invalid and non network urls are ignored`() {
        assertNull(PrivacyReceiptSanitizer.domainFromUrl("not a url"))
        assertNull(PrivacyReceiptSanitizer.domainFromUrl("file:///private/token"))
    }

    @Test fun `domains and categories are deduplicated`() {
        assertEquals(listOf("example.com"), PrivacyReceiptSanitizer.domainsFromRedirects(listOf("https://example.com/a", "https://example.com/b")))
        assertEquals(listOf("format", "quality"), PrivacyReceiptSanitizer.categories(listOf("format", "QUALITY", "bad value")))
    }
}
