package io.github.ricker72.clipvault.data.storage

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import io.github.ricker72.clipvault.data.crypto.VaultCrypto
import java.io.InputStream
import java.io.OutputStream
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal enum class SaveDestination { PRIVATE_VAULT, DOWNLOADS_EXPORT }

internal interface MediaStorageRepository {
    fun save(input: InputStream, itemId: String, destination: SaveDestination): String
    fun export(itemId: String, destination: Uri): Boolean
    fun cleanup(itemId: String)
}

internal class LocalMediaStorageRepository(
    private val context: Context,
    private val crypto: VaultCrypto = VaultCrypto()
) : MediaStorageRepository {
    private val storage = VaultStorage(context)
    private val masterKey: SecretKey by lazy {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "clipvault.master.v3"
        
        // Clean up old aliases that may have incompatible key configurations
        store.aliases().asSequence()
            .filter { it.startsWith("clipvault.master") && it != alias }
            .forEach { oldAlias -> runCatching { store.deleteEntry(oldAlias) } }
        
        // Get or generate the keystore key (used only to encrypt/decrypt our random master key)
        val keystoreKey: SecretKey = (store.getKey(alias, null) as? SecretKey) ?: KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        ).apply {
            init(
                KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
        }.generateKey()

        // Generate or retrieve our random master key (encrypted with keystore key)
        val prefs = context.getSharedPreferences("clipvault_crypto", Context.MODE_PRIVATE)
        val encryptedMasterKeyB64 = prefs.getString("encrypted_master_key", null)
        
        if (encryptedMasterKeyB64 != null) {
            // Decrypt existing master key
            val encryptedMasterKey = android.util.Base64.decode(encryptedMasterKeyB64, android.util.Base64.DEFAULT)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val iv = encryptedMasterKey.copyOf(12)
            val ciphertext = encryptedMasterKey.copyOfRange(12, encryptedMasterKey.size)
            cipher.init(Cipher.DECRYPT_MODE, keystoreKey, GCMParameterSpec(128, iv))
            val masterKeyBytes = cipher.doFinal(ciphertext)
            SecretKeySpec(masterKeyBytes, "AES")
        } else {
            // Generate new random master key and encrypt it with keystore key
            val masterKeyBytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
            val masterKey = SecretKeySpec(masterKeyBytes, "AES")
            
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, keystoreKey)
            val encrypted = cipher.doFinal(masterKeyBytes)
            val iv = cipher.iv
            val stored = iv + encrypted
            prefs.edit().putString("encrypted_master_key", android.util.Base64.encodeToString(stored, android.util.Base64.DEFAULT)).apply()
            
            masterKey
        }
    }

    override fun save(input: InputStream, itemId: String, destination: SaveDestination): String {
        require(destination == SaveDestination.PRIVATE_VAULT) {
            "Public export requires a user-selected destination URI"
        }
        val staging = storage.stagingFile(itemId)
        try {
            staging.outputStream().use { output -> crypto.encrypt(input, output, itemId, masterKey) }
            storage.commit(itemId)
            return storage.finalFile(itemId).absolutePath
        } catch (error: Throwable) {
            storage.cleanup(itemId)
            throw error
        }
    }

    override fun export(itemId: String, destination: Uri): Boolean {
        val source = storage.finalFile(itemId)
        if (!source.isFile) return false
        return runCatching {
            context.contentResolver.openOutputStream(destination, "w").use { output ->
                requireNotNull(output)
                source.inputStream().use { input -> crypto.decrypt(input, output, masterKey) }
            }
        }.isSuccess
    }

    override fun cleanup(itemId: String) = storage.cleanup(itemId)

    fun finalFile(itemId: String): File = storage.finalFile(itemId)

    fun materializeForShare(itemId: String, requestedName: String): File? {
        val safeName = requestedName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)
        val target = File(context.cacheDir, "vault-share-$itemId-$safeName")
        val source = storage.finalFile(itemId)
        if (!source.isFile) return null
        return runCatching {
            source.inputStream().use { input ->
                target.outputStream().use { output -> crypto.decrypt(input, output, masterKey) }
            }
            target
        }.getOrElse {
            target.delete()
            null
        }
    }
}

internal fun cleanupExpiredShareCopies(context: Context, maxAgeMs: Long = 15 * 60 * 1000L) {
    val cutoff = System.currentTimeMillis() - maxAgeMs
    context.cacheDir.listFiles { file -> file.name.startsWith("vault-share-") }
        ?.forEach { file -> if (file.lastModified() < cutoff) file.delete() }
}
