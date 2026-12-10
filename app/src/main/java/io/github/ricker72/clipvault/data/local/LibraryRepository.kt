package io.github.ricker72.clipvault.data.local

import android.content.Context
import io.github.ricker72.clipvault.data.DownloadHistoryStore
import io.github.ricker72.clipvault.data.DownloadRecord
import kotlinx.coroutines.flow.Flow

/** Room-backed library boundary. Legacy preferences remain available for recovery. */
internal class LibraryRepository(context: Context) {
    private val database = ClipVaultDatabase.get(context)
    private val dao = database.libraryDao()

    fun observe(): Flow<List<LibraryItemEntity>> = dao.observeItems()

    suspend fun migrateLegacy(records: List<DownloadRecord>): MigrationResult {
        val distinctRecords = records.distinctBy { it.id }
        val existing = distinctRecords.map { record ->
            LibraryItemEntity(
                id = record.id,
                source = record.source::class.simpleName.orEmpty(),
                platform = record.platform.toString(),
                format = record.preview.format.name,
                mimeType = null,
                fileReference = record.lastSnapshot?.localUri,
                createdAt = record.createdAt,
                title = record.preview.title ?: record.label,
                author = record.preview.author,
                sizeBytes = null,
                missing = record.lastSnapshot?.localUri == null
            )
        }
        dao.upsertAll(existing)
        return MigrationResult(imported = existing.size, duplicates = records.size - distinctRecords.size)
    }

    suspend fun search(query: String): List<LibraryItemEntity> = dao.search(query.trim())
}

internal data class MigrationResult(val imported: Int, val duplicates: Int)
