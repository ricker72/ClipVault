package io.github.ricker72.clipvault.data.backup

import android.content.Context
import android.net.Uri
import io.github.ricker72.clipvault.data.crypto.PortableBackup
import io.github.ricker72.clipvault.data.storage.VaultStorage
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal class PortableBackupService(private val context: Context) {
    private val vault = VaultStorage(context)

    fun export(payload: ByteArray, destination: Uri, password: CharArray): Boolean = runCatching {
        val encrypted = PortableBackup.encrypt(payload, password)
        context.contentResolver.openOutputStream(destination, "w").use { output ->
            requireNotNull(output).write(encrypted)
        }
    }.isSuccess

    fun import(source: Uri, password: CharArray): ByteArray? = runCatching {
        context.contentResolver.openInputStream(source).use { input ->
            requireNotNull(input)
            PortableBackup.decrypt(input.readBytes(), password)
        }
    }.getOrNull()

    fun exportVault(destination: Uri, password: CharArray): Boolean = runCatching {
        val payload = ByteArrayOutputStream()
        ZipOutputStream(payload).use { zip ->
            vault.committedFiles().forEach { file ->
                zip.putNextEntry(ZipEntry(file.name))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        context.contentResolver.openOutputStream(destination, "w").use { output ->
            requireNotNull(output).write(PortableBackup.encrypt(payload.toByteArray(), password))
        }
    }.isSuccess

    fun importVault(source: Uri, password: CharArray): Int = runCatching {
        val encrypted = context.contentResolver.openInputStream(source).use { requireNotNull(it).readBytes() }
        val restored = PortableBackup.decrypt(encrypted, password)
        val staged = mutableListOf<Pair<java.io.File, java.io.File>>()
        var imported = 0
        try {
            ZipInputStream(restored.inputStream()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    require(!entry.isDirectory) { "Invalid vault backup directory entry" }
                    val target = vault.restoreTarget(entry.name)
                    require(!target.exists()) { "Refusing to overwrite existing vault item" }
                    val temporary = vault.restoreStaging(entry.name)
                    temporary.outputStream().use { zip.copyTo(it) }
                    staged += temporary to target
                    imported++
                }
            }
            staged.forEach { (temporary, target) ->
                require(temporary.renameTo(target)) { "Unable to commit imported vault item" }
            }
            imported
        } catch (error: Throwable) {
            staged.forEach { (temporary, _) -> temporary.delete() }
            throw error
        }
    }.getOrDefault(0)
}
