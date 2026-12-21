package io.github.ricker72.clipvault.data.storage

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.ricker72.clipvault.MainActivity
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.MAX_DOWNLOAD_BYTES
import io.github.ricker72.clipvault.data.SafeDownload
import io.github.ricker72.clipvault.data.mediaRequestHeaders
import io.github.ricker72.clipvault.data.openTrustedDownload
import io.github.ricker72.clipvault.media.DashMuxer
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URI

internal class PrivateDownloadCoordinator(private val context: Context) {
    private val storage = LocalMediaStorageRepository(context)

    // Notification channel for private downloads
    private val CHANNEL_ID = "private_downloads"
    private val NOTIFICATION_ID_BASE = 2000

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_private),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_private_description)
                enableVibration(false)
                // sound = null  // default is no sound
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        itemId: String,
        title: String,
        progress: Int,
        total: Long = -1,
        ongoing: Boolean = true,
        error: Boolean = false
    ): Notification {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.notifications)
            .setContentTitle(title)
            .setContentText(if (total > 0) {
                context.getString(R.string.notification_downloading_progress, progress, (total / 1024 / 1024))
            } else {
                context.getString(R.string.notification_downloading, progress)
            })
            .setProgress(if (total > 0) 100 else 0, progress, total <= 0)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
            .setContentIntent(pendingIntent)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)

        if (error) {
            builder.setSmallIcon(android.R.drawable.stat_notify_error)
                .setProgress(0, 0, false)
                .setOngoing(false)
        } else {
            builder.setSmallIcon(R.drawable.notifications)
        }

        return builder.build()
    }

    private fun notify(itemId: String, notification: Notification) {
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        if (!canNotify) return
        NotificationManagerCompat.from(context).notify(itemId.hashCode() + NOTIFICATION_ID_BASE, notification)
    }

    /** Downloads directly into encrypted app-private storage; no public staging path is used. */
    fun downloadHttps(url: String, itemId: String, allowedHosts: Set<String>): String {
        requireHttpsUrl(url)
        val connection = openTrustedDownload(
            url = url,
            allowedHosts = allowedHosts,
            headers = mediaRequestHeaders(url),
            requireHttps = true,
            operation = "descarga privada"
        )
        
        createNotificationChannel()
        
        val title = context.getString(R.string.notification_downloading_title)
        var notification = buildNotification(itemId, title, 0, -1, ongoing = true)
        notify(itemId, notification)

        return try {
            val declared = connection.contentLengthLong
            if (declared > MAX_DOWNLOAD_BYTES) {
                throw IOException("Archivo demasiado grande")
            }
            
            val destination = File(context.cacheDir, "private_download_$itemId.tmp")
            if (destination.exists()) destination.delete()
            
            // Download with progress tracking
            val downloadResult = kotlinx.coroutines.runBlocking {
                SafeDownload.download(
                    url = url,
                    allowedHosts = allowedHosts,
                    destination = destination,
                    requireHttps = true,
                    headers = mediaRequestHeaders(url),
                    onProgress = { bytes, total ->
                        if (total > 0) {
                            val progress = (bytes * 100 / total).toInt()
                            val n = buildNotification(itemId, title, progress, total)
                            notify(itemId, n)
                        }
                    }
                )
            }
            
            if (downloadResult > MAX_DOWNLOAD_BYTES) {
                throw IOException("Archivo demasiado grande")
            }
            
            LimitedInputStream(destination.inputStream(), MAX_DOWNLOAD_BYTES).use { input ->
                storage.save(input, itemId, SaveDestination.PRIVATE_VAULT)
            }
            
            // Show completion notification
            val doneTitle = context.getString(R.string.notification_download_complete)
            val doneNotification = buildNotification(
                itemId, doneTitle, 100, ongoing = false, error = false
            )
            notify(itemId, doneNotification)
            
            destination.delete()
            
            storage.finalFile(itemId).absolutePath
        } catch (e: Exception) {
            // Show error notification
            val errorTitle = context.getString(R.string.notification_download_failed)
            val errorNotification = buildNotification(
                itemId, errorTitle, 0, ongoing = false, error = true
            )
            notify(itemId, errorNotification)
            throw e
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Downloads separate video+audio streams to app-private temp files, muxes them,
     * then encrypts the muxed MP4 into the private vault. Temp plaintext is kept
     * only inside app-private cache and removed in finally.
     */
    suspend fun downloadMuxedToVault(
        videoUrl: String,
        audioUrl: String,
        itemId: String,
        allowedHosts: Set<String>
    ): String {
        requireHttpsUrl(videoUrl)
        requireHttpsUrl(audioUrl)
        val workDir = File(context.cacheDir, "vault-mux/" + itemId).apply {
            if (!exists() && !mkdirs()) throw IOException("No se pudo crear directorio temporal")
        }
        val videoFile = File(workDir, "video.mp4")
        val audioFile = File(workDir, "audio.m4a")
        val outputFile = File(workDir, "output.mp4")
        
        createNotificationChannel()
        
        val title = context.getString(R.string.notification_downloading_mux_title)
        var notification = buildNotification(itemId, title, 0, -1, ongoing = true)
        notify(itemId, notification)

        return try {
            // Download video
            notification = buildNotification(itemId, title, 20, -1, ongoing = true)
            notify(itemId, notification)
            SafeDownload.download(videoUrl, allowedHosts, videoFile, requireHttps = true) { bytes, total ->
                if (total > 0) {
                    val progress = (bytes * 40 / total).toInt() // Video = 40% of total
                    notification = buildNotification(itemId, title, progress, -1, ongoing = true)
                    notify(itemId, notification)
                }
            }
            
            // Download audio
            notification = buildNotification(itemId, title, 40, -1, ongoing = true)
            notify(itemId, notification)
            SafeDownload.download(audioUrl, allowedHosts, audioFile, requireHttps = true) { bytes, total ->
                if (total > 0) {
                    val progress = 40 + (bytes * 40 / total).toInt() // Audio = 40% of total
                    notification = buildNotification(itemId, title, progress, -1, ongoing = true)
                    notify(itemId, notification)
                }
            }
            
            // Mux
            notification = buildNotification(itemId, title, 80, -1, ongoing = true)
            notify(itemId, notification)
            DashMuxer.mux(videoFile, audioFile, outputFile).getOrThrow()
            
            notification = buildNotification(itemId, title, 90, -1, ongoing = true)
            notify(itemId, notification)
            
            if (outputFile.length() > MAX_DOWNLOAD_BYTES) {
                throw IOException("Archivo demasiado grande")
            }
            outputFile.inputStream().use { input ->
                storage.save(input, itemId, SaveDestination.PRIVATE_VAULT)
            }
            
            // Show completion notification
            val doneTitle = context.getString(R.string.notification_download_complete)
            val doneNotification = buildNotification(
                itemId, doneTitle, 100, ongoing = false, error = false
            )
            notify(itemId, doneNotification)
            
            storage.finalFile(itemId).absolutePath
        } catch (e: Exception) {
            val errorTitle = context.getString(R.string.notification_download_failed)
            val errorNotification = buildNotification(
                itemId, errorTitle, 0, ongoing = false, error = true
            )
            notify(itemId, errorNotification)
            throw e
        } finally {
            runCatching { workDir.deleteRecursively() }
        }
    }

    internal companion object {
        fun requireHttpsUrl(url: String): URI {
            val parsed = URI(url)
            require(parsed.scheme.equals("https", ignoreCase = true)) { "Private downloads require HTTPS" }
            return parsed
        }
    }
}

private class LimitedInputStream(
    private val delegate: InputStream,
    private val maxBytes: Long
) : InputStream() {
    private var total: Long = 0L

    override fun read(): Int {
        val value = delegate.read()
        if (value >= 0) {
            total += 1
            ensureLimit()
        }
        return value
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val count = delegate.read(buffer, offset, length)
        if (count > 0) {
            total += count.toLong()
            ensureLimit()
        }
        return count
    }

    override fun close() {
        delegate.close()
    }

    private fun ensureLimit() {
        if (total > maxBytes) {
            throw IOException("Archivo demasiado grande")
        }
    }
}
