package io.github.ricker72.clipvault.data.crypto

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Password-protected portable backup container. The password is never stored. */
internal object PortableBackup {
    private val magic = byteArrayOf('C'.code.toByte(), 'V'.code.toByte(), 'B'.code.toByte(), 'K'.code.toByte())
    private const val version: Byte = 1
    private const val iterations = 210_000
    private const val keyBits = 256

    fun encrypt(plain: ByteArray, password: CharArray, random: SecureRandom = SecureRandom()): ByteArray {
        require(password.isNotEmpty()) { "Backup password must not be empty" }
        val salt = ByteArray(16).also(random::nextBytes)
        val nonce = ByteArray(12).also(random::nextBytes)
        val key = derive(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, nonce))
        cipher.updateAAD(header(salt, nonce))
        val encrypted = cipher.doFinal(plain)
        return header(salt, nonce) + encrypted
    }

    fun decrypt(container: ByteArray, password: CharArray): ByteArray {
        require(container.size > 4 + 1 + 4 + 16 + 12 + 16) { "Backup is truncated" }
        require(container.copyOfRange(0, 4).contentEquals(magic)) { "Invalid backup magic" }
        require(container[4] == version) { "Unsupported backup version" }
        val storedIterations = ByteBuffer.wrap(container, 5, 4).order(ByteOrder.BIG_ENDIAN).int
        require(storedIterations in 100_000..1_000_000) { "Invalid backup KDF parameters" }
        val saltStart = 9
        val salt = container.copyOfRange(saltStart, saltStart + 16)
        val nonce = container.copyOfRange(saltStart + 16, saltStart + 28)
        val encrypted = container.copyOfRange(saltStart + 28, container.size)
        val key = derive(password, salt, storedIterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, nonce))
        cipher.updateAAD(container.copyOfRange(0, 37))
        return cipher.doFinal(encrypted)
    }

    private fun header(salt: ByteArray, nonce: ByteArray): ByteArray =
        ByteBuffer.allocate(37).order(ByteOrder.BIG_ENDIAN)
            .put(magic).put(version).putInt(iterations).put(salt).put(nonce).array()

    private fun derive(password: CharArray, salt: ByteArray, rounds: Int = iterations): SecretKey {
        val spec = PBEKeySpec(password, salt, rounds, keyBits)
        return try {
            SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
