package io.github.ricker72.clipvault.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LibraryItemEntity::class,
        CollectionEntity::class,
        TagEntity::class,
        LibraryItemCollectionCrossRef::class,
        LibraryItemTagCrossRef::class,
        ExportEventEntity::class,
        PrivacyReceiptEntity::class
    ],
    version = 2,
    autoMigrations = [],
    exportSchema = true
)
@androidx.room.TypeConverters(LibraryConverters::class)
internal abstract class ClipVaultDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao

    companion object {
        @Volatile private var instance: ClipVaultDatabase? = null

        fun get(context: Context): ClipVaultDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                ClipVaultDatabase::class.java,
                "clipvault.db"
            ).addMigrations(MIGRATION_1_2).build().also { instance = it }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS privacy_receipts (itemId TEXT NOT NULL, method TEXT NOT NULL, observedAt INTEGER NOT NULL, domains TEXT NOT NULL, dataCategories TEXT NOT NULL, fallbackConsented INTEGER NOT NULL, sha256 TEXT, trafficObservation TEXT NOT NULL, PRIMARY KEY(itemId))")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_privacy_receipts_itemId ON privacy_receipts(itemId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_privacy_receipts_observedAt ON privacy_receipts(observedAt)")
            }
        }
    }
}
