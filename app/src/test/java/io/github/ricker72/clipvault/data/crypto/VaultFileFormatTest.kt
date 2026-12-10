package io.github.ricker72.clipvault.data.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultFileFormatTest {
    @Test fun `header has CVLT magic and version`() {
        val bytes = VaultFileFormat.writeHeader(VaultHeader("item-1", 1024, ByteArray(32), ByteArray(16)))
        assertEquals("CVLT", bytes.copyOfRange(0, 4).toString(Charsets.US_ASCII))
        assertEquals(VaultFileFormat.VERSION, bytes[4])
        assertTrue(bytes.size > 50)
    }
}
