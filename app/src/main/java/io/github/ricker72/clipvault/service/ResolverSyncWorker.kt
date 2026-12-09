package io.github.ricker72.clipvault.service

import android.content.Context
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import io.github.ricker72.clipvault.data.YtDlpUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Worker periódico que mantiene actualizado el binario de yt-dlp en segundo plano.
 *
 * Se ejecuta con restricción de red no medida (UNMETERED) para evitar consumir
 * datos móviles en actualizaciones del extractor.
 */
internal class ResolverSyncWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result {
        return withContext(Dispatchers.IO) {
            val updater = YtDlpUpdater(applicationContext)
            val updated = updater.updateIfNeeded(force = false)
            if (updated) {
                ListenableWorker.Result.success()
            } else {
                ListenableWorker.Result.failure()
            }
        }
    }

    companion object {
        const val WORK_NAME = "ResolverSyncWorker"

        /** Registra el worker periódico (cada 12 horas, red no medida). */
        fun register(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .build()

            val request = PeriodicWorkRequest.Builder(
                ResolverSyncWorker::class.java,
                12,
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        /** Inicializa WorkManager con configuración personalizada. */
        fun init(context: Context) {
            WorkManager.initialize(
                context,
                Configuration.Builder()
                    .setMinimumLoggingLevel(android.util.Log.DEBUG)
                    .build()
            )
            register(context)
        }
    }
}
