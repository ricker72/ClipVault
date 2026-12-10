package io.github.ricker72.clipvault.data

import android.app.DownloadManager
import org.json.JSONArray
import org.json.JSONObject

/**
 * Serializacion del historial en JSON.
 *
 * El parseo es deliberadamente defensivo: cualquier entrada corrupta se omite
 * en lugar de romper la pantalla. Tampoco se persisten URLs de video o audio
 * (pueden caducar y la lista no las necesita) ni URIs que no sean `content://`.
 */
internal object DownloadRecordCodec {

    internal const val MAX_RECORDS = 100
    private const val MAX_LABEL = 120
    private const val MAX_TITLE = 300
    private const val MAX_AUTHOR = 120
    private const val MAX_FILE_NAME = 200

    private val VALID_STATUSES = setOf(
        DownloadManager.STATUS_PENDING,
        DownloadManager.STATUS_RUNNING,
        DownloadManager.STATUS_PAUSED,
        DownloadManager.STATUS_SUCCESSFUL,
        DownloadManager.STATUS_FAILED,
        DOWNLOAD_NOT_FOUND
    )

    fun encode(records: List<DownloadRecord>): String {
        val array = JSONArray()
        records.take(MAX_RECORDS).forEach { record ->
            runCatching { array.put(record.toJson()) }
        }
        return array.toString()
    }

    fun decode(raw: String?): List<DownloadRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val entry = array.optJSONObject(index) ?: continue
                    val record = entry.toRecord() ?: continue
                    add(record)
                }
            }
                .distinctBy { it.id }
                .sortedByDescending { it.createdAt }
                .take(MAX_RECORDS)
        }.getOrDefault(emptyList())
    }

    private fun DownloadRecord.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("platform", platform.name)
        put("label", label.take(MAX_LABEL))
        put("createdAt", createdAt)
        put("labelKind", when (labelSpec) {
            is DownloadLabelSpec.VideoQuality -> "video"
            is DownloadLabelSpec.Images -> "images"
            DownloadLabelSpec.Audio -> "audio"
            is DownloadLabelSpec.Legacy -> "legacy"
        })
        when (val spec = labelSpec) {
            is DownloadLabelSpec.VideoQuality -> put("labelQuality", spec.quality.take(MAX_LABEL))
            is DownloadLabelSpec.Images -> put("labelCount", spec.count.coerceAtLeast(0))
            else -> Unit
        }
        when (val origin = source) {
            is DownloadSource.System -> {
                put("kind", "system")
                put("ids", JSONArray(origin.ids))
            }

            is DownloadSource.Hd -> {
                put("kind", "hd")
                put("jobId", origin.jobId)
            }

            is DownloadSource.Private -> {
                put("kind", "private")
                put("itemId", origin.itemId.take(MAX_LABEL))
                put("filePath", origin.filePath.take(MAX_FILE_NAME))
            }
        }
        put("preview", JSONObject().apply {
            put("format", preview.format.name)
            safeHttps(preview.imageUrl)?.let { put("imageUrl", it) }
            preview.title?.take(MAX_TITLE)?.let { put("title", it) }
            preview.author?.take(MAX_AUTHOR)?.let { put("author", it) }
        })
        if (cancelled) put("cancelled", true)
        lastSnapshot?.let { put("snapshot", it.toJson()) }
    }

    private fun DownloadSnapshot.toJson(): JSONObject = JSONObject().apply {
        put("status", status)
        put("progress", progress.coerceIn(0, 100))
        put("bytes", bytes.coerceAtLeast(0L))
        put("total", total.coerceAtLeast(0L))
        fileName?.take(MAX_FILE_NAME)?.let { put("fileName", it) }
        safeContentUri(localUri)?.let { put("localUri", it) }
        put("phase", phase.name)
    }

    private fun JSONObject.toRecord(): DownloadRecord? {
        val source = when (optString("kind")) {
            "system" -> {
                val ids = optJSONArray("ids") ?: return null
                val values = buildList {
                    for (index in 0 until ids.length()) {
                        val id = ids.optLong(index, -1L)
                        if (id > 0L) add(id)
                    }
                }
                if (values.isEmpty()) return null
                DownloadSource.System(values)
            }

            "hd" -> {
                val jobId = optString("jobId").takeIf { it.isNotBlank() } ?: return null
                DownloadSource.Hd(jobId)
            }

            "private" -> {
                val itemId = optString("itemId").takeIf { it.matches(Regex("[A-Za-z0-9._-]+")) }
                    ?: return null
                val filePath = optString("filePath").takeIf { it.isNotBlank() } ?: return null
                DownloadSource.Private(itemId, filePath)
            }

            else -> return null
        }
        val platform = Platform.entries.firstOrNull { it.name == optString("platform") }
            ?: return null
        val createdAt = optLong("createdAt", 0L).takeIf { it > 0L } ?: return null
        val label = optString("label").take(MAX_LABEL)
        val labelSpec = decodeLabelSpec(this, label)
        val previewJson = optJSONObject("preview")
        val format = previewJson?.let { entry ->
            DownloadFormat.entries.firstOrNull { it.name == entry.optString("format") }
        } ?: DownloadFormat.VIDEO
        val preview = DownloadPreview(
            format = format,
            videoUrl = null,
            imageUrl = previewJson?.let { safeHttps(it.optStringOrNull("imageUrl")) },
            title = previewJson?.optStringOrNull("title")?.take(MAX_TITLE),
            author = previewJson?.optStringOrNull("author")?.take(MAX_AUTHOR)
        )
        return DownloadRecord(
            id = source.recordId(),
            source = source,
            platform = platform,
            label = label,
            preview = preview,
            createdAt = createdAt,
            labelSpec = labelSpec,
            lastSnapshot = optJSONObject("snapshot")?.toSnapshot(),
            cancelled = optBoolean("cancelled", false)
        )
    }

    private fun decodeLabelSpec(
        entry: JSONObject,
        rawLabel: String
    ): DownloadLabelSpec {
        val count = entry.optInt("labelCount", 0).coerceAtLeast(0)
        return when (entry.optString("labelKind")) {
            "video" -> DownloadLabelSpec.VideoQuality(
                entry.optString("labelQuality").takeIf { it.isNotBlank() } ?: "SD"
            )

            "images" -> DownloadLabelSpec.Images(count.takeIf { it > 0 } ?: 1)
            "audio" -> DownloadLabelSpec.Audio
            else -> DownloadLabelSpec.fromLegacy(rawLabel)
                ?: DownloadLabelSpec.Legacy(rawLabel)
        }
    }

    private fun JSONObject.toSnapshot(): DownloadSnapshot? {
        val rawStatus = optInt("status", Int.MIN_VALUE)
        if (rawStatus !in VALID_STATUSES) return null
        val phase = DownloadPhase.entries.firstOrNull { it.name == optString("phase") }
            ?: DownloadPhase.DOWNLOADING
        return DownloadSnapshot(
            status = rawStatus,
            progress = optInt("progress", 0).coerceIn(0, 100),
            bytes = optLong("bytes", 0L).coerceAtLeast(0L),
            total = optLong("total", 0L).coerceAtLeast(0L),
            fileName = optStringOrNull("fileName")?.take(MAX_FILE_NAME),
            localUri = safeContentUri(optStringOrNull("localUri")),
            phase = phase
        )
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    private fun safeHttps(url: String?): String? =
        url?.takeIf { it.startsWith("https://", ignoreCase = true) && it.length <= 2048 }

    private fun safeContentUri(uri: String?): String? =
        uri?.takeIf { it.startsWith("content://", ignoreCase = true) && it.length <= 2048 }
}
