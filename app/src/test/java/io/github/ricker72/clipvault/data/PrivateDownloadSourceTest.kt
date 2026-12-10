package io.github.ricker72.clipvault.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PrivateDownloadSourceTest {
    @Test fun `private source has stable record identity`() {
        val source = DownloadSource.Private("item-1", "/private/item-1.cvlt")
        assertEquals("private:item-1", source.recordId())
    }
}
