package io.github.ricker72.clipvault.data.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class PortableBackupTest {
    @Test fun `portable backup round trips`() {
        val plain = ByteArray(100_000) { (it % 127).toByte() }
        val backup = PortableBackup.encrypt(plain, "correct horse".toCharArray())
        assertArrayEquals(plain, PortableBackup.decrypt(backup, "correct horse".toCharArray()))
    }

    @Test(expected = Exception::class)
    fun `wrong password is rejected`() {
        val backup = PortableBackup.encrypt("private".toByteArray(), "one".toCharArray())
        PortableBackup.decrypt(backup, "two".toCharArray())
    }
}
