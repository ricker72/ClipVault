package io.github.ricker72.clipvault.data

import java.io.File

internal object MediaScanner {

    private val VIDEO_EXT = setOf("mp4", "webm", "mkv", "mov")
    private val IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp")
    private val SUBTITLE_EXT = "srt"

    fun scanVault(vaultDir: File): List<MediaFile> {
        if (!vaultDir.exists() || !vaultDir.isDirectory) {
            return emptyList()
        }

        val mediaFiles = mutableListOf<MediaFile>()

        vaultDir.listFiles()
            ?.filter { it.isFile }
            ?.forEach { file ->
                val ext = file.extension.lowercase()
                if (ext in VIDEO_EXT || ext in IMAGE_EXT) {
                    val itemId = file.nameWithoutExtension
                    val subtitleFile = File(file.parentFile, "$itemId.$SUBTITLE_EXT")
                        .takeIf { it.exists() }
                    mediaFiles.add(MediaFile(
                        videoFile = file,
                        subtitleFile = subtitleFile,
                        itemId = itemId
                    ))
                }
            }

        mediaFiles.sortByDescending { it.videoFile.lastModified() }
        return mediaFiles
    }
}