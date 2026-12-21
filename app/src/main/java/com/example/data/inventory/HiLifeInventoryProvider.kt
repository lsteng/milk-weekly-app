package com.example.data.inventory

import com.example.data.model.Channel
import com.example.data.model.NearbyStore
import com.example.data.model.OfficialProduct

/**
 * 萊爾富（Hi-Life VIP 門市據點→商品庫存查詢）鮮奶週報庫存查詢實作。
 *
 * 【目前卡點與降級說明】
 * 萊爾富「Hi-Life VIP」App 內之門市商品庫存查詢屬於封閉式會員 App 內部介面，
 * 官方未提供公開第三方查詢 API，公開網路與開源社群亦無可合法驗證的免登入端點規格。
 *
 * 本專案嚴格遵守不逆向繞過會員驗證、不寫死內部金鑰或憑證、不編造庫存數量之原則，
 * 因此本 Provider 一律誠實回傳降級未知狀態，並於 UI 引導使用者直接開啟 Hi-Life VIP App 或官網查詢。
 */
class HiLifeInventoryProvider(
    private val clock: () -> Long = { System.currentTimeMillis() },
) : InventoryProvider {

    companion object {
        const val DEGRADE_REASON =
            "HI_LIFE_CLOSED_APP_API: 萊爾富 Hi-Life VIP 門市商品庫存查詢屬封閉式內部 App 介面，無已驗證之公開免登入端點"
    }

    override val supportedChannel: Channel = Channel.HI_LIFE

    override suspend fun getInventory(
        store: NearbyStore,
        product: OfficialProduct,
    ): InventoryResult = InventoryResult.Unknown(
        message = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
        debugReason = DEGRADE_REASON,
    )

    override suspend fun getStoreInventory(
        store: NearbyStore,
        products: List<OfficialProduct>,
    ): StoreInventoryStatus = StoreInventoryStatus.Degraded(
        userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
        debugReason = DEGRADE_REASON,
        checkedAtMillis = clock(),
    )
}
