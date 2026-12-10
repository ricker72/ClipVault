package io.github.ricker72.clipvault.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

@Entity(tableName = "library_items", indices = [Index("createdAt"), Index("sha256")])
internal data class LibraryItemEntity(
    @PrimaryKey val id: String,
    val source: String,
    val platform: String,
    val format: String,
    val mimeType: String?,
    val fileReference: String?,
    val createdAt: Long,
    val title: String,
    val author: String?,
    val sizeBytes: Long?,
    val favorite: Boolean = false,
    val sha256: String? = null,
    val missing: Boolean = false
)

@Entity(tableName = "collections")
internal data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String? = null,
    val createdAt: Long,
    val sortOrder: Int = 0
)

@Entity(tableName = "tags", indices = [Index(value = ["label"], unique = true)])
internal data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val color: Long? = null
)

@Entity(primaryKeys = ["itemId", "collectionId"], tableName = "library_item_collections")
internal data class LibraryItemCollectionCrossRef(val itemId: String, val collectionId: Long)

@Entity(primaryKeys = ["itemId", "tagId"], tableName = "library_item_tags")
internal data class LibraryItemTagCrossRef(val itemId: String, val tagId: Long)

@Entity(tableName = "export_events", indices = [Index("itemId"), Index("createdAt")])
internal data class ExportEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: String,
    val createdAt: Long,
    val kind: String,
    val result: String
)

@Entity(tableName = "privacy_receipts", indices = [Index("itemId"), Index("observedAt")])
internal data class PrivacyReceiptEntity(
    @PrimaryKey val itemId: String,
    val method: String,
    val observedAt: Long,
    val domains: String,
    val dataCategories: String,
    val fallbackConsented: Boolean,
    val sha256: String?,
    val trafficObservation: String
)

internal class LibraryConverters {
    @TypeConverter fun encodeList(values: List<String>): String = values.joinToString("\n")
    @TypeConverter fun decodeList(value: String): List<String> = value.split('\n').filter(String::isNotBlank)
}
