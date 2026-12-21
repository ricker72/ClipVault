package io.github.ricker72.clipvault.data.crypto

import java.io.InputStream
import java.io.OutputStream
import java.io.EOFException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

internal class VaultCrypto(private val random: SecureRandom = SecureRandom()) {
    private val blockSize = VaultFileFormat.DEFAULT_BLOCK_SIZE

    fun encrypt(input: InputStream, output: OutputStream, itemId: String, masterKey: SecretKey): String {
        val dek = randomKey()
        val salt = ByteArray(16).also(random::nextBytes)
        val wrapped = wrap(dek, masterKey, salt)
        output.write(VaultFileFormat.writeHeader(VaultHeader(itemId, blockSize, wrapped, salt)))
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(blockSize)
        var index = 0
        while (true) {
            val count = input.read(buffer)
            if (count <= 0) break
            digest.update(buffer, 0, count)
            val nonce = ByteArray(12).also(random::nextBytes)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, dek, GCMParameterSpec(128, nonce))
            cipher.updateAAD(aad(itemId, index, count))
            val encrypted = cipher.doFinal(buffer, 0, count)
            output.write(ByteBuffer4(count).bytes())
            output.write(nonce)
            output.write(encrypted)
            index++
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun decrypt(input: InputStream, output: OutputStream, masterKey: SecretKey): String {
        val header = readHeader(input)
        val dek = unwrap(header.wrappedDek, masterKey, header.salt)
        val digest = MessageDigest.getInstance("SHA-256")
        var index = 0
        while (true) {
            val firstLengthByte = input.read()
            if (firstLengthByte < 0) break
            val sizeBytes = byteArrayOf(firstLengthByte.toByte()) + input.readExactly(3)
            val size = ByteBuffer.wrap(sizeBytes).order(ByteOrder.BIG_ENDIAN).int
            require(size in 1..header.blockSize) { "Invalid vault block size" }
            val nonce = input.readExactly(12)
            val encrypted = input.readExactly(size + 16)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, dek, GCMParameterSpec(128, nonce))
            cipher.updateAAD(aad(header.itemId, index, size))
            val plain = cipher.doFinal(encrypted)
            require(plain.size == size) { "Invalid vault plaintext length" }
            output.write(plain)
            digest.update(plain)
            index++
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun randomKey(): SecretKey = KeyGenerator.getInstance("AES").apply { init(256, random) }.generateKey()

    /**
     * Wraps a data encryption key (DEK) using the master key.
     * Uses AES/CBC/PKCS5Padding which supports caller-provided IV with Android Keystore.
     * The IV is derived from the salt (first 16 bytes) and stored with the wrapped key.
     */
    private fun wrap(dek: SecretKey, master: SecretKey, salt: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        // Use first 16 bytes of salt as IV
        val iv = salt.copyOf(16)
        cipher.init(Cipher.ENCRYPT_MODE, master, IvParameterSpec(iv))
        val encrypted = cipher.doFinal(dek.encoded)
        // Prepend IV to the wrapped key for storage
        return iv + encrypted
    }

    /**
     * Unwraps a data encryption key (DEK) using the master key.
     * Expects the wrapped key to have IV prepended (16 bytes + encrypted key).
     */
    private fun unwrap(wrapped: ByteArray, master: SecretKey, salt: ByteArray): SecretKey {
        // Extract IV from first 16 bytes of wrapped data
        require(wrapped.size >= 16) { "Invalid wrapped key: too short" }
        val iv = wrapped.copyOf(16)
        val encrypted = wrapped.copyOfRange(16, wrapped.size)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, master, IvParameterSpec(iv))
        val dekBytes = cipher.doFinal(encrypted)
        return SecretKeySpec(dekBytes, "AES")
    }

    private fun readHeader(input: InputStream): VaultHeader {
        require(input.readExactly(4).contentEquals(byteArrayOf(67, 86, 76, 84))) { "Invalid vault magic" }
        require(input.readExactly(1)[0] == VaultFileFormat.VERSION) { "Unsupported vault version" }
        val blockSize = ByteBuffer.wrap(input.readExactly(4)).order(ByteOrder.BIG_ENDIAN).int
        require(blockSize in 4096..16 * 1024 * 1024) { "Invalid vault block size" }
        val idLength = ByteBuffer.wrap(input.readExactly(2)).order(ByteOrder.BIG_ENDIAN).short.toInt()
        require(idLength in 1..Short.MAX_VALUE) { "Invalid vault item id length" }
        val itemId = input.readExactly(idLength).toString(Charsets.UTF_8)
        val saltLength = input.readExactly(1)[0].toInt()
        require(saltLength == 16) { "Invalid vault salt" }
        val salt = input.readExactly(saltLength)
        val wrappedLength = ByteBuffer.wrap(input.readExactly(2)).order(ByteOrder.BIG_ENDIAN).short.toInt()
        require(wrappedLength > 0) { "Invalid wrapped key" }
        return VaultHeader(itemId, blockSize, input.readExactly(wrappedLength), salt)
    }

    private fun InputStream.readExactly(size: Int): ByteArray {
        val result = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val read = read(result, offset, size - offset)
            if (read < 0) throw EOFException("Truncated vault file")
            offset += read
        }
        return result
    }

    private fun aad(itemId: String, index: Int, length: Int) = "$itemId:$index:$length".toByteArray()

    private class ByteBuffer4(private val value: Int) {
        fun bytes() = byteArrayOf((value ushr 24).toByte(), (value ushr 16).toByte(), (value ushr 8).toByte(), value.toByte())
    }
}
