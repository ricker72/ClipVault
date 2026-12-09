package io.github.ricker72.clipvault

import android.app.Application
import android.util.Log
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import io.github.ricker72.clipvault.data.PlatformResolverRegistry
import io.github.ricker72.clipvault.data.YtDlpUpdater
import io.github.ricker72.clipvault.service.ResolverSyncWorker

class App : Application() {

    private lateinit var ytDlpUpdater: YtDlpUpdater

    override fun onCreate() {
        super.onCreate()
        try {
            YoutubeDL.getInstance().init(this)
            FFmpeg.getInstance().init(this)
            Log.i("ClipVault", "yt-dlp y FFmpeg inicializados correctamente")

            ytDlpUpdater = YtDlpUpdater(this)

            // Registrar worker periódico de actualización de yt-dlp
            ResolverSyncWorker.init(this)
        } catch (e: Exception) {
            Log.e("ClipVault", "Error inicializando binarios de yt-dlp/FFmpeg", e)
        }
    }

    /** Devuelve el actualizador de yt-dlp para inyectar en PlatformResolverRegistry. */
    internal fun getYtDlpUpdater(): YtDlpUpdater = ytDlpUpdater
}
