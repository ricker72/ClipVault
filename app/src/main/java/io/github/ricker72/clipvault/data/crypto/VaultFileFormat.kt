package io.github.ricker72.clipvault.data.crypto

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Versioned header for private vault files. Blocks are authenticated separately. */
internal data class VaultHeader(
    val itemId: String,
    val blockSize: Int,
    val wrappedDek: ByteArray,
    val salt: ByteArray
)

internal object VaultFileFormat {
    private val magic = byteArrayOf('C'.code.toByte(), 'V'.code.toByte(), 'L'.code.toByte(), 'T'.code.toByte())
    const val VERSION: Byte = 1
    const val DEFAULT_BLOCK_SIZE = 1024 * 1024

    fun writeHeader(header: VaultHeader): ByteArray {
        val id = header.itemId.toByteArray(Charsets.UTF_8)
        require(id.size <= Short.MAX_VALUE) { "Vault item id is too long" }
        require(header.salt.size == 16) { "Vault salt must be 16 bytes" }
        require(header.wrappedDek.size <= Short.MAX_VALUE) { "Wrapped DEK is too long" }
        return ByteBuffer.allocate(4 + 1 + 4 + 2 + id.size + 1 + header.salt.size + 2 + header.wrappedDek.size)
            .order(ByteOrder.BIG_ENDIAN)
            .put(magic).put(VERSION).putInt(header.blockSize).putShort(id.size.toShort()).put(id)
            .put(header.salt.size.toByte()).put(header.salt).putShort(header.wrappedDek.size.toShort()).put(header.wrappedDek)
            .array()
    }
}
