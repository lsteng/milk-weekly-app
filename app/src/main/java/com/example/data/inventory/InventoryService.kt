package com.example.data.inventory

import com.example.data.catalog.OfficialCatalog
import com.example.data.model.Channel
import com.example.data.model.NearbyStore
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException

/**
 * 統一協調各通路 [InventoryProvider] 查詢、10 分鐘結果快取、單一通路故障隔離與「實驗性即時庫存開關」。
 *
 * 設計規範：
 * - 僅在使用者開啟門市詳情或手動重新整理（以及主動搜尋附近門市後）才觸發，不做背景輪詢或大量抓取。
 * - 快取以「通路 + 門市 ID + 座標」為 key，TTL 至少 10 分鐘；未過期時直接回傳快取不重複請求。
 * - 任一通路查詢失敗／拋出例外僅降級該通路，絕不影響其他通路查詢。
 * - 當實驗性開關關閉時，完全不呼叫任何通路 Provider（零請求）並直接回傳降級狀態。
 */
class InventoryService(
    private val providersByChannel: Map<Channel, InventoryProvider> = defaultProviders(),
    private val fallbackProvider: InventoryProvider = NoVerifiedInventoryProvider(),
    private val cacheTtlMillis: Long = DEFAULT_CACHE_TTL_MILLIS,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    companion object {
        const val DEFAULT_CACHE_TTL_MILLIS: Long = 10 * 60 * 1000L // 10 分鐘
        const val EXPERIMENTAL_DISABLED_REASON = "EXPERIMENTAL_INVENTORY_DISABLED"

        fun defaultProviders(clock: () -> Long = { System.currentTimeMillis() }): Map<Channel, InventoryProvider> =
            mapOf(
                Channel.SEVEN_ELEVEN to SevenElevenInventoryProvider(clock = clock),
                Channel.FAMILY_MART to FamilyMartInventoryProvider(clock = clock),
                Channel.HI_LIFE to HiLifeInventoryProvider(clock = clock),
            )

        val experimentalSupportedChannels: Set<Channel> = setOf(
            Channel.SEVEN_ELEVEN,
            Channel.FAMILY_MART,
            Channel.HI_LIFE,
        )
    }

    private data class CacheEntry(
        val status: StoreInventoryStatus,
        val cachedAtMillis: Long,
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    internal fun buildCacheKey(store: NearbyStore): String {
        val latKey = String.format(Locale.US, "%.4f", store.latitude)
        val lonKey = String.format(Locale.US, "%.4f", store.longitude)
        return "${store.channel.id}|${store.id}|$latKey,$lonKey"
    }

    fun getCachedStatus(store: NearbyStore): StoreInventoryStatus? {
        val key = buildCacheKey(store)
        val entry = cache[key] ?: return null
        return if (clock() - entry.cachedAtMillis < cacheTtlMillis) {
            entry.status
        } else {
            cache.remove(key)
            null
        }
    }

    fun clearCache() {
        cache.clear()
    }

    suspend fun queryStoreInventory(
        store: NearbyStore,
        experimentalEnabled: Boolean,
        forceRefresh: Boolean = false,
    ): StoreInventoryStatus {
        val now = clock()

        // 實驗性開關關閉時，一律降級且完全不呼叫任何 Provider / 不發送網路請求
        if (!experimentalEnabled) {
            return StoreInventoryStatus.Degraded(
                userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                debugReason = EXPERIMENTAL_DISABLED_REASON,
                checkedAtMillis = now,
            )
        }

        val cacheKey = buildCacheKey(store)
        if (!forceRefresh) {
            val cached = cache[cacheKey]
            if (cached != null && now - cached.cachedAtMillis < cacheTtlMillis) {
                return cached.status
            }
        }

        val provider = providersByChannel[store.channel] ?: fallbackProvider
        val products = OfficialCatalog.getProductsForChannel(store.channel)

        val status = try {
            provider.getStoreInventory(store, products)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            // 單一通路發生例外時只降級該通路，不中斷其他通路，亦不把堆疊暴露至 UI
            StoreInventoryStatus.Degraded(
                userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                debugReason = "PROVIDER_EXCEPTION_${store.channel.id}: ${t.javaClass.simpleName}",
                checkedAtMillis = now,
            )
        }

        cache[cacheKey] = CacheEntry(status = status, cachedAtMillis = clock())
        return status
    }
}
