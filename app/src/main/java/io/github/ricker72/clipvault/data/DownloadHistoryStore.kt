package io.github.ricker72.clipvault.data

import android.content.Context

/** Persistencia del historial en `SharedPreferences`, sin dependencias externas. */
internal class DownloadHistoryStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(): List<DownloadRecord> =
        DownloadRecordCodec.decode(prefs.getString(KEY_RECORDS, null))

    fun write(records: List<DownloadRecord>) {
        prefs.edit()
            .putString(KEY_RECORDS, DownloadRecordCodec.encode(records))
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "download_history"
        const val KEY_RECORDS = "records_v1"
    }
}
