package io.github.ricker72.clipvault.data.crypto

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.crypto.KeyGenerator
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class VaultCryptoTest {
    @Test fun `encrypt and decrypt preserve content`() {
        val source = ByteArray(2_000_000) { (it % 251).toByte() }
        val master = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val encrypted = ByteArrayOutputStream()
        val crypto = VaultCrypto()
        val hash = crypto.encrypt(ByteArrayInputStream(source), encrypted, "item-1", master)
        val plain = ByteArrayOutputStream()
        val restoredHash = crypto.decrypt(ByteArrayInputStream(encrypted.toByteArray()), plain, master)
        assertArrayEquals(source, plain.toByteArray())
        assertEquals(hash, restoredHash)
    }

    @Test(expected = Exception::class)
    fun `tampered ciphertext is rejected`() {
        val master = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val encrypted = ByteArrayOutputStream()
        VaultCrypto().encrypt(ByteArrayInputStream("secret".toByteArray()), encrypted, "item-1", master)
        val bytes = encrypted.toByteArray()
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        VaultCrypto().decrypt(ByteArrayInputStream(bytes), ByteArrayOutputStream(), master)
    }
}
