package com.example.data.inventory

import com.example.data.model.Channel
import com.example.data.model.NearbyStore
import com.example.data.model.OfficialProduct

/**
 * 單一品項於特定門市的即時庫存查詢結果模型。
 *
 * 設計原則：
 * - 未知（[Unknown]）與失敗（[Error]）絕對不可被視為「0 瓶」或「缺貨（[Unavailable]）」。
 * - [Unknown.debugReason] 與 [Error.reason] 僅供內部除錯／單元測試檢驗，UI 不直接輸出錯誤堆疊。
 */
sealed interface InventoryResult {
    data class Unknown(
        val message: String = DEFAULT_FALLBACK_MESSAGE,
        val debugReason: String? = null,
    ) : InventoryResult

    data class Available(
        val quantity: Int? = null,
        val updatedAtMillis: Long? = null,
        val note: String? = null,
    ) : InventoryResult

    data class Unavailable(
        val updatedAtMillis: Long? = null,
        val note: String? = null,
    ) : InventoryResult

    data class Error(
        val reason: String,
    ) : InventoryResult

    companion object {
        const val DEFAULT_FALLBACK_MESSAGE = "庫存請至通路 App 查詢"
    }
}

/**
 * 門市詳情中單一官方品項與其庫存查詢結果的配對。
 */
data class ProductInventoryItem(
    val product: OfficialProduct,
    val result: InventoryResult,
)

/**
 * 門市卡片顯示用之精簡狀態摘要：絕不把「未知」混為「缺貨」。
 */
enum class StoreStockSummary {
    IN_STOCK,
    OUT_OF_STOCK,
    UNKNOWN,
}

/**
 * 單一門市的整體鮮奶週報庫存查詢狀態。
 */
sealed interface StoreInventoryStatus {
    data object Idle : StoreInventoryStatus
    data object Loading : StoreInventoryStatus

    data class Loaded(
        val items: List<ProductInventoryItem>,
        val fetchedAtMillis: Long,
        val sourceLabel: String,
    ) : StoreInventoryStatus {
        val inStockCount: Int
            get() = items.count { it.result is InventoryResult.Available }

        val outOfStockCount: Int
            get() = items.count { it.result is InventoryResult.Unavailable }

        val unknownCount: Int
            get() = items.count { it.result is InventoryResult.Unknown || it.result is InventoryResult.Error }

        /**
         * 只有在有明確有貨品項時顯示「有貨」；
         * 只有在沒有有貨品項、且至少有一項明確為 Unavailable、且無未知品項（或全數皆明確為無貨）時才標示「缺貨」；
         * 若全部皆為 Unknown / Error，一律回傳 [StoreStockSummary.UNKNOWN]，絕不誤判為 0 或缺貨。
         */
        val summary: StoreStockSummary
            get() = when {
                inStockCount > 0 -> StoreStockSummary.IN_STOCK
                outOfStockCount > 0 && unknownCount == 0 -> StoreStockSummary.OUT_OF_STOCK
                else -> StoreStockSummary.UNKNOWN
            }
    }

    /**
     * 降級狀態：當通路不支援公開免登入介面、需要憑證／登入、逾時、格式變動、或使用者關閉實驗性開關時使用。
     * UI 僅呈現 [userMessage] 與開啟通路 App／官網按鈕，絕不顯示 [debugReason] 或錯誤堆疊。
     */
    data class Degraded(
        val userMessage: String = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
        val debugReason: String,
        val checkedAtMillis: Long,
    ) : StoreInventoryStatus
}

/**
 * 通路門市庫存查詢介面。
 * 保留單品查詢 [getInventory] 相容性，並提供整店批次查詢 [getStoreInventory] 避免逐項重複發送請求。
 */
interface InventoryProvider {
    val supportedChannel: Channel? get() = null

    suspend fun getInventory(
        store: NearbyStore,
        product: OfficialProduct,
    ): InventoryResult

    suspend fun getStoreInventory(
        store: NearbyStore,
        products: List<OfficialProduct>,
    ): StoreInventoryStatus {
        val now = System.currentTimeMillis()
        val first = products.firstOrNull()
        val firstResult = if (first != null) getInventory(store, first) else InventoryResult.Unknown()
        return when (firstResult) {
            is InventoryResult.Unknown -> StoreInventoryStatus.Degraded(
                userMessage = firstResult.message,
                debugReason = firstResult.debugReason ?: "PROVIDER_UNKNOWN",
                checkedAtMillis = now,
            )

            is InventoryResult.Error -> StoreInventoryStatus.Degraded(
                userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                debugReason = firstResult.reason,
                checkedAtMillis = now,
            )

            is InventoryResult.Available, is InventoryResult.Unavailable -> {
                val items = products.mapIndexed { idx, prod ->
                    val res = if (idx == 0) firstResult else getInventory(store, prod)
                    ProductInventoryItem(prod, res)
                }
                StoreInventoryStatus.Loaded(
                    items = items,
                    fetchedAtMillis = now,
                    sourceLabel = store.channel.displayName,
                )
            }
        }
    }
}

/**
 * 預設庫存提供者：適用於未提供即時庫存查詢之通路（如 OK、全聯福利中心、美廉社Simple Mart、樂家康超市），
 * 一律誠實回傳未知／降級狀態，絕不顯示推估或編造庫存數量。
 */
class NoVerifiedInventoryProvider : InventoryProvider {
    override suspend fun getInventory(
        store: NearbyStore,
        product: OfficialProduct,
    ): InventoryResult = InventoryResult.Unknown(
        message = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
        debugReason = "NO_VERIFIED_PUBLIC_API_${store.channel.id}",
    )

    override suspend fun getStoreInventory(
        store: NearbyStore,
        products: List<OfficialProduct>,
    ): StoreInventoryStatus = StoreInventoryStatus.Degraded(
        userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
        debugReason = "NO_VERIFIED_PUBLIC_API_${store.channel.id}",
        checkedAtMillis = System.currentTimeMillis(),
    )
}
