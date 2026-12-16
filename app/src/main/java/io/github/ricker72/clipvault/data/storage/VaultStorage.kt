package io.github.ricker72.clipvault.data.storage

import android.content.Context
import java.io.File
import java.util.UUID

internal class VaultStorage(context: Context) {
    private val root = File(context.applicationContext.noBackupFilesDir, "vault").apply { mkdirs() }

    fun getRoot(): File = root

    fun finalFile(itemId: String): File {
        require(itemId.matches(Regex("[A-Za-z0-9._-]+"))) { "Invalid vault item id" }
        return File(root, "$itemId.cvlt")
    }

    fun stagingFile(itemId: String): File = File(root, "$itemId.part")

    fun commit(itemId: String) {
        val staging = stagingFile(itemId)
        require(staging.isFile) { "Vault staging file is missing" }
        val target = finalFile(itemId)
        require(staging.renameTo(target)) { "Unable to atomically commit vault file" }
    }

    fun cleanup(itemId: String) {
        stagingFile(itemId).delete()
    }

    fun committedFiles(): List<File> = root.listFiles { file -> file.isFile && file.extension == "cvlt" }
        ?.toList().orEmpty()

    fun restoreTarget(name: String): File {
        require(name.matches(Regex("[A-Za-z0-9._-]+\\.cvlt"))) { "Invalid vault backup entry" }
        return File(root, name)
    }

    fun restoreStaging(name: String): File {
        require(name.matches(Regex("[A-Za-z0-9._-]+\\.cvlt"))) { "Invalid vault backup entry" }
        return File(root, ".import-${UUID.randomUUID()}-$name.part")
    }
}
