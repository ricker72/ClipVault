package io.github.ricker72.clipvault.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.ricker72.clipvault.MainActivity
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.AllowedHosts
import io.github.ricker72.clipvault.data.HdDownloadRepository
import io.github.ricker72.clipvault.data.HdJobState
import io.github.ricker72.clipvault.data.HdPhase
import io.github.ricker72.clipvault.data.SafeDownload
import io.github.ricker72.clipvault.data.DownloadLabelSpec
import io.github.ricker72.clipvault.data.localizedException
import io.github.ricker72.clipvault.data.localizedFor
import io.github.ricker72.clipvault.ui.localizedError
import io.github.ricker72.clipvault.media.DashMuxer
import io.github.ricker72.clipvault.media.MediaPublisher
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Datos que viajan al servicio; los adjunta la app desde la pantalla de descarga. */
internal data class HdDownloadRequest(
    val jobId: String,
    val platformName: String,
    val fileName: String,
    val label: String,
    val labelSpec: DownloadLabelSpec = DownloadLabelSpec.Legacy(""),
    val videoUrl: String,
    val audioUrl: String,
    val sizeBytes: Long
)

/**
 * Descarga la pista de vídeo y la de audio de una calidad HD, las une con
 * [DashMuxer] y publica el MP4 final en `Descargas/clipvault/`.
 *
 * Se ejecuta en primer plano para sobrevivir a la navegación y mostrar progreso
 * real; el trabajo se cancela de forma cooperativa desde la notificación o la UI.
 */
internal class HdDownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var activeRequest: HdDownloadRequest? = null
    private var finished = false

    override fun attachBaseContext(base: Context) {
        val language = runCatching {
            io.github.ricker72.clipvault.data.SettingsStore(base).read().language
        }.getOrDefault(io.github.ricker72.clipvault.data.AppLanguage.SYSTEM)
        super.attachBaseContext(base.localizedFor(language))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            intent.getStringExtra(EXTRA_JOB_ID)?.let(::cancel)
            return START_NOT_STICKY
        }

        val request = intent?.toHdRequest()
        if (request == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (activeRequest != null) {
            HdDownloadRepository.update(
                HdJobState(
                    jobId = request.jobId,
                    phase = HdPhase.FAILED,
                    fileName = request.fileName,
                    label = request.label,
                    labelSpec = request.labelSpec,
                    error = getString(R.string.error_hd_already_running)
                )
            )
            stopSelf()
            return START_NOT_STICKY
        }

        activeRequest = request
        startForegroundCompat(request)
        HdDownloadRepository.registerCancel(request.jobId) { cancel(request.jobId) }
        job = scope.launch { runJob(request) }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        val request = activeRequest
        if (!finished && request != null) {
            HdDownloadRepository.update(
                HdJobState(
                    jobId = request.jobId,
                    phase = HdPhase.CANCELLED,
                    fileName = request.fileName,
                    label = request.label,
                    labelSpec = request.labelSpec,
                    error = getString(R.string.error_service_stopped)
                )
            )
            HdDownloadRepository.unregisterCancel(request.jobId)
        }
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun runJob(request: HdDownloadRequest) {
        val workDir = File(cacheDir, "hd/${request.jobId}")
        val videoFile = File(workDir, "video.mp4")
        val audioFile = File(workDir, "audio.m4a")
        val outputFile = File(workDir, "output.mp4")
        val context = this@HdDownloadService

        try {
            // La solicitud ya trae la plataforma; usar YouTube para todo permitiría
            // descargar hosts ajenos al origen real del vídeo.
            val allowedHosts = AllowedHosts.allowedHostsFor(request.platformName)

            if (!workDir.exists() && !workDir.mkdirs()) {
                throw localizedException(R.string.error_create_temporary_directory)
            }

            publish(request, HdPhase.DOWNLOADING_VIDEO, 0L, request.sizeBytes)
            SafeDownload.download(request.videoUrl, allowedHosts, videoFile) { done, total ->
                val overall = if (request.sizeBytes > 0L) request.sizeBytes else total
                publish(request, HdPhase.DOWNLOADING_VIDEO, done, overall)
            }

            val videoBytes = videoFile.length()
            publish(
                request,
                HdPhase.DOWNLOADING_AUDIO,
                videoBytes,
                if (request.sizeBytes > 0L) request.sizeBytes else videoBytes
            )
            SafeDownload.download(request.audioUrl, allowedHosts, audioFile) { done, total ->
                val overall = if (request.sizeBytes > 0L) request.sizeBytes else videoBytes + total
                publish(request, HdPhase.DOWNLOADING_AUDIO, videoBytes + done, overall)
            }

            val totalBytes = videoBytes + audioFile.length()
            publish(request, HdPhase.MUXING, totalBytes, totalBytes)
            DashMuxer.mux(videoFile, audioFile, outputFile).getOrThrow()

            publish(request, HdPhase.PUBLISHING, totalBytes, totalBytes)
            val uri = MediaPublisher.publish(this, outputFile, request.fileName)

            finished = true
            HdDownloadRepository.update(
                HdJobState(
                    jobId = request.jobId,
                    phase = HdPhase.DONE,
                    fileName = request.fileName,
                    label = request.label,
                    labelSpec = request.labelSpec,
                    bytes = totalBytes,
                    total = totalBytes,
                    localUri = uri.toString()
                )
            )
            notifyFinal(request, getString(R.string.notification_hd_success_title), request.fileName)
            stopForegroundCompat()
            stopSelf()
        } catch (cancelled: CancellationException) {
            finished = true
            HdDownloadRepository.update(
                HdJobState(
                    jobId = request.jobId,
                    phase = HdPhase.CANCELLED,
                    fileName = request.fileName,
                    label = request.label,
                    labelSpec = request.labelSpec,
                    error = getString(R.string.status_download_cancelled)
                )
            )
            stopForegroundCompat()
            stopSelf()
            throw cancelled
        } catch (error: Throwable) {
            finished = true
            val message = context.localizedError(error)
            HdDownloadRepository.update(
                HdJobState(
                    jobId = request.jobId,
                    phase = HdPhase.FAILED,
                    fileName = request.fileName,
                    label = request.label,
                    labelSpec = request.labelSpec,
                    error = message
                )
            )
            notifyFinal(request, getString(R.string.notification_hd_failed_title), message)
            stopForegroundCompat()
            stopSelf()
        } finally {
            HdDownloadRepository.unregisterCancel(request.jobId)
            activeRequest = null
            runCatching { workDir.deleteRecursively() }
        }
    }

    private fun publish(request: HdDownloadRequest, phase: HdPhase, bytes: Long, total: Long) {
        HdDownloadRepository.update(
            HdJobState(
                jobId = request.jobId,
                phase = phase,
                fileName = request.fileName,
                label = request.label,
                labelSpec = request.labelSpec,
                bytes = bytes,
                total = total
            )
        )
        val progress = if (total > 0L) (bytes * 100 / total).toInt().coerceIn(0, 100) else 0
        notifySafe(
            buildNotification(
                request = request,
                text = getString(phaseText(phase)),
                progress = progress,
                indeterminate = phase == HdPhase.MUXING
            )
        )
    }

    private fun cancel(jobId: String) {
        val request = activeRequest
        if (request == null || request.jobId != jobId) {
            HdDownloadRepository.update(
                HdJobState(
                    jobId = jobId,
                    phase = HdPhase.CANCELLED,
                    fileName = "",
                    label = "",
                    labelSpec = DownloadLabelSpec.Legacy(""),
                    error = getString(R.string.status_download_cancelled)
                )
            )
            return
        }
        job?.cancel(CancellationException(getString(R.string.toast_download_cancelled).toString()))
    }

    private fun startForegroundCompat(request: HdDownloadRequest) {
        val notification = buildNotification(request, getString(phaseText(HdPhase.DOWNLOADING_VIDEO)), 0, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_DETACH)
    }

    private fun notifyFinal(request: HdDownloadRequest, title: String, text: String) {
        val notification = buildNotification(request, text, 0, false, ongoing = false, title = title)
        notifySafe(notification)
    }

    private fun notifySafe(notification: Notification) {
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        if (!canNotify) return
        runCatching { NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification) }
    }

    private fun buildNotification(
        request: HdDownloadRequest,
        text: String,
        progress: Int,
        indeterminate: Boolean,
        ongoing: Boolean = true,
        title: String? = null
    ): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cancel = PendingIntent.getService(
            this,
            1,
            Intent(this, HdDownloadService::class.java)
                .setAction(ACTION_CANCEL)
                .putExtra(EXTRA_JOB_ID, request.jobId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(
                title ?: getString(R.string.notification_title, getString(R.string.app_name), request.label)
            )
            .setContentText(text)
            .setContentIntent(openApp)
            .setOnlyAlertOnce(true)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
            .setProgress(100, progress, indeterminate)
            .addAction(0, getString(R.string.action_cancel), cancel)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_hd),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_hd_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun phaseText(phase: HdPhase): Int = when (phase) {
        HdPhase.DOWNLOADING_VIDEO -> R.string.phase_downloading_video
        HdPhase.DOWNLOADING_AUDIO -> R.string.phase_downloading_audio
        HdPhase.MUXING -> R.string.phase_muxing
        HdPhase.PUBLISHING -> R.string.phase_publishing
        HdPhase.DONE -> R.string.phase_done
        HdPhase.FAILED -> R.string.phase_failed
        HdPhase.CANCELLED -> R.string.phase_cancelled
    }

    companion object {
        private const val CHANNEL_ID = "hd_downloads"
        private const val NOTIFICATION_ID = 7401

        /** Registra el estado inicial y arranca el servicio en primer plano. */
        internal fun start(context: Context, request: HdDownloadRequest) {
            HdDownloadRepository.update(
                HdJobState(
                    jobId = request.jobId,
                    phase = HdPhase.DOWNLOADING_VIDEO,
                    fileName = request.fileName,
                    label = request.label,
                    labelSpec = request.labelSpec,
                    total = request.sizeBytes
                )
            )
            ContextCompat.startForegroundService(context, request.toIntent(context))
        }
    }
}

private const val ACTION_CANCEL = "io.github.ricker72.clipvault.action.CANCEL_HD"
private const val EXTRA_JOB_ID = "job_id"
private const val EXTRA_FILE_NAME = "file_name"
private const val EXTRA_LABEL = "label"
private const val EXTRA_PLATFORM = "platform"
private const val EXTRA_VIDEO_URL = "video_url"
private const val EXTRA_AUDIO_URL = "audio_url"
private const val EXTRA_SIZE = "size"

private fun HdDownloadRequest.toIntent(context: Context): Intent =
    Intent(context, HdDownloadService::class.java).apply {
        putExtra(EXTRA_JOB_ID, jobId)
        putExtra(EXTRA_FILE_NAME, fileName)
        putExtra(EXTRA_LABEL, label)
        putExtra(EXTRA_PLATFORM, platformName)
        putExtra(EXTRA_VIDEO_URL, videoUrl)
        putExtra(EXTRA_AUDIO_URL, audioUrl)
        putExtra(EXTRA_SIZE, sizeBytes)
    }

private fun Intent.toHdRequest(): HdDownloadRequest? {
    val jobId = getStringExtra(EXTRA_JOB_ID) ?: return null
    val fileName = getStringExtra(EXTRA_FILE_NAME) ?: return null
    val videoUrl = getStringExtra(EXTRA_VIDEO_URL) ?: return null
    val audioUrl = getStringExtra(EXTRA_AUDIO_URL) ?: return null
    return HdDownloadRequest(
        jobId = jobId,
        platformName = getStringExtra(EXTRA_PLATFORM).orEmpty(),
        fileName = fileName,
        label = getStringExtra(EXTRA_LABEL).orEmpty(),
        videoUrl = videoUrl,
        audioUrl = audioUrl,
        sizeBytes = getLongExtra(EXTRA_SIZE, 0L)
    )
}
