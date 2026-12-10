package io.github.ricker72.clipvault

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.work.Configuration
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import io.github.ricker72.clipvault.data.YtDlpUpdater
import io.github.ricker72.clipvault.data.storage.cleanupExpiredShareCopies
import io.github.ricker72.clipvault.service.ResolverSyncWorker

class App : Application(), Configuration.Provider {

    private val ytDlpUpdaterLazy = lazy { YtDlpUpdater(this) }

    /** Devuelve el actualizador de yt-dlp para inyectar en PlatformResolverRegistry. */
    internal fun getYtDlpUpdater(): YtDlpUpdater = ytDlpUpdaterLazy.value

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(Log.DEBUG)
            .build()

    override fun onCreate() {
        super.onCreate()
        runCatching { cleanupExpiredShareCopies(this) }

        // Cada subsistema se inicia de forma independiente: que uno falle no
        // impide que el resto quede disponible.
        runCatching { YoutubeDL.getInstance().init(this) }
            .onFailure { Log.e("ClipVault", "yt-dlp init failed", it) }
        runCatching { FFmpeg.getInstance().init(this) }
            .onFailure { Log.e("ClipVault", "FFmpeg init failed", it) }
        runCatching { ResolverSyncWorker.register(this) }
            .onFailure { Log.e("ClipVault", "ResolverSyncWorker registration failed", it) }
    }
}
