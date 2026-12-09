package io.github.ricker72.clipvault.data

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDL.UpdateChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Gestor de actualización en caliente del binario de yt-dlp.
 *
 * Permite actualizar el extractor de Python sin republicar el APK, evitando
 * caídas cuando YouTube u otras plataformas rotan sus algoritmos.
 */
internal class YtDlpUpdater(private val context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        const val PREFS_NAME = "app_settings"
        const val KEY_LAST_YTDL_UPDATE = "last_ytdl_update"
        const val UPDATE_INTERVAL_MS: Long = 12 * 60 * 60 * 1000
    }

    /**
     * Intenta actualizar yt-dlp al canal NIGHTLY con fallback a STABLE.
     * Respeta el intervalo mínimo para evitar consultas redundantes.
     *
     * @param force si es `true`, ignora el intervalo y fuerza la actualización inmediata.
     * @return `true` si se actualizó (o ya estaba actualizado), `false` si falló.
     */
    suspend fun updateIfNeeded(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val lastUpdate = prefs.getLong(KEY_LAST_YTDL_UPDATE, 0L)

        if (!force && now - lastUpdate < UPDATE_INTERVAL_MS) {
            return@withContext true // Ya actualizado recientemente
        }

        val updated = tryUpdateChannel(UpdateChannel.NIGHTLY)
            .let { if (it) true else tryUpdateChannel(UpdateChannel.STABLE) }

        if (updated) {
            prefs.edit().putLong(KEY_LAST_YTDL_UPDATE, now).apply()
        }
        updated
    }

    /** Fuerza una actualización inmediata ignorando el intervalo. */
    suspend fun forceUpdateIfNeeded(): Boolean = updateIfNeeded(force = true)

    private suspend fun tryUpdateChannel(channel: UpdateChannel): Boolean = try {
        YoutubeDL.getInstance().updateYoutubeDL(context, channel)
        true
    } catch (e: Exception) {
        false
    }
}
