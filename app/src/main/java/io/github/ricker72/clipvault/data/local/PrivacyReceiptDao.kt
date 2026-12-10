package io.github.ricker72.clipvault.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.ricker72.clipvault.data.privacy.PrivacyReceipt
import io.github.ricker72.clipvault.data.privacy.PrivacyReceiptSanitizer
import io.github.ricker72.clipvault.data.privacy.ResolverMethod
import io.github.ricker72.clipvault.data.privacy.TrafficObservation

@Dao
internal abstract class PrivacyReceiptDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun put(entity: PrivacyReceiptEntity)

    @Query("SELECT * FROM privacy_receipts WHERE itemId = :itemId LIMIT 1")
    protected abstract suspend fun get(itemId: String): PrivacyReceiptEntity?

    suspend fun save(receipt: PrivacyReceipt) {
        put(
            PrivacyReceiptEntity(
                itemId = receipt.itemId,
                method = receipt.method.name,
                observedAt = receipt.observedAt,
                domains = PrivacyReceiptSanitizer.domainsFromRedirects(receipt.domains).joinToString("\n"),
                dataCategories = PrivacyReceiptSanitizer.categories(receipt.dataCategories).joinToString("\n"),
                fallbackConsented = receipt.fallbackConsented,
                sha256 = receipt.sha256,
                trafficObservation = receipt.trafficObservation.name
            )
        )
    }

    suspend fun load(itemId: String): PrivacyReceipt? = get(itemId)?.let {
        PrivacyReceipt(
            itemId = it.itemId,
            method = runCatching { ResolverMethod.valueOf(it.method) }.getOrDefault(ResolverMethod.OWN),
            observedAt = it.observedAt,
            domains = it.domains.split('\n').filter(String::isNotBlank),
            dataCategories = it.dataCategories.split('\n').filter(String::isNotBlank),
            fallbackConsented = it.fallbackConsented,
            sha256 = it.sha256,
            trafficObservation = runCatching { TrafficObservation.valueOf(it.trafficObservation) }
                .getOrDefault(TrafficObservation.PARTIAL)
        )
    }
}
