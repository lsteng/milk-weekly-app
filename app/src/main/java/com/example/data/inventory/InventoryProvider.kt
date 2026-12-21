package com.example.data.inventory

import com.example.data.model.NearbyStore
import com.example.data.model.OfficialProduct

/**
 * 門市即時庫存查詢結果抽象模型。
 */
sealed interface InventoryResult {
    data class Unknown(
        val message: String = "庫存請至通路 App 查詢",
    ) : InventoryResult

    data class Available(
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
}

/**
 * 通路門市庫存查詢介面。
 * 預留給未來各通路若有官方公開且經授權驗證之即時庫存 API 時實作串接。
 */
interface InventoryProvider {
    suspend fun getInventory(
        store: NearbyStore,
        product: OfficialProduct,
    ): InventoryResult
}

/**
 * 預設庫存提供者：目前臺北市鮮奶週報七大合作通路均未提供開放給第三方開源 App 串接之
 * 已驗證即時庫存 API，因此一律誠實回傳 [InventoryResult.Unknown]，絕不顯示推估或編造庫存數量。
 *
 * 未來若取得各通路官方授權且可驗證的庫存查詢介面，可實作 [InventoryProvider] 並替換此預設實作。
 */
class NoVerifiedInventoryProvider : InventoryProvider {
    override suspend fun getInventory(
        store: NearbyStore,
        product: OfficialProduct,
    ): InventoryResult = InventoryResult.Unknown("庫存請至通路 App 查詢")
}
