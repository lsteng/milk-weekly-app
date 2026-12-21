package com.example.data.inventory

import com.example.data.model.Channel
import com.example.data.model.NearbyStore
import com.example.data.model.OfficialProduct

/**
 * 7-ELEVEN（OPENPOINT i地圖）鮮奶週報庫存查詢實作。
 *
 * 【目前卡點與降級說明】
 * 7-ELEVEN OPENPOINT App「i地圖」底層（如 `lovefood.openpoint.com.tw` 等內部端點）於查詢附近門市
 * 與商品庫存前，必須先以會員／裝置簽發之 `MID_V` 憑證換取短期 `AccessToken`，且該憑證會定期過期
 * 並綁定登入裝置身分。
 *
 * 本專案嚴格遵守：
 * 1. 不要求使用者登入通路會員帳號；
 * 2. 不寫死、不共用亦不竊取他人 `MID_V` / Token / Secret；
 * 3. 不繞過身分驗證，亦不偽造庫存數量。
 *
 * 因此在 7-ELEVEN 提供無須登入與個人憑證之公開官方介面之前，本 Provider 一律安全降級並回傳未知狀態，
 * 引導使用者直接透過 OPENPOINT App／公開官網查詢。
 */
class SevenElevenInventoryProvider(
    private val clock: () -> Long = { System.currentTimeMillis() },
) : InventoryProvider {

    companion object {
        const val DEGRADE_REASON =
            "SEVEN_ELEVEN_MID_V_REQUIRED: 7-ELEVEN OPENPOINT i地圖介面需要會員／裝置 MID_V 憑證換取短期 AccessToken，無免登入公開介面"
    }

    override val supportedChannel: Channel = Channel.SEVEN_ELEVEN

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
