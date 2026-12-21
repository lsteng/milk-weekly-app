package com.example.data.inventory

import com.example.data.model.Channel
import com.example.data.model.NearbyStore
import com.example.data.model.OfficialProduct
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONException
import org.json.JSONObject

/**
 * 全家便利商店（地圖趣「鮮乳週報地圖」）庫存查詢實作。
 *
 * 【目前卡點與降級說明】
 * 1. 全家官方未對第三方公開「地圖趣 → 鮮乳週報地圖」的 API 文件與規格。
 * 2. 開源社群常見之 `stamp.family.com.tw/api/maps/MapProductInfo` 搭配 `ProjectCode=202106302`
 *    屬於「友善食光」即期品 7 折庫存介面，回傳的是即期品而非「鮮奶週報」常態可兌換鮮乳／豆奶庫存，
 *    絕不可將即期品數量混充為鮮奶週報庫存（否則會將正常有貨的門市誤判為 0 瓶或缺貨）。
 * 3. 截至目前無法於公開來源驗證「鮮乳週報地圖」專屬且免登入之端點與 `ProjectCode`；
 *    因此預設建構參數 `verifiedEndpointUrl = null` 與 `verifiedProjectCode = null` 時，
 *    不發送未驗證請求，直接誠實降級為「庫存請至通路 App 查詢」。
 *
 * 【預留解析與容錯能力】
 * 本類別同時完整實作 9 秒單次請求逾時（不自動連續重試）、JSON 結構解析與異常降級邏輯；
 * 未來若取得已公開驗證且免登入的鮮乳週報端點與 `ProjectCode`，可透過建構參數注入啟用，
 * 並在單元測試中直接驗證格式解析、部分未知品項不誤判為缺貨、以及解析失敗降級行為。
 */
class FamilyMartInventoryProvider(
    private val verifiedEndpointUrl: String? = null,
    private val verifiedProjectCode: String? = null,
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val clock: () -> Long = { System.currentTimeMillis() },
) : InventoryProvider {

    companion object {
        const val UNVERIFIED_REASON =
            "FAMILY_MART_UNVERIFIED_MILK_ENDPOINT: 全家地圖趣「鮮乳週報地圖」無已驗證公開免登入端點與專屬 ProjectCode（不可混用友善食光即期品 202106302）"

        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val USER_AGENT = "MilkWeeklyApp/1.0 (Android; com.milkweekly.app)"

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(9, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    override val supportedChannel: Channel = Channel.FAMILY_MART

    override suspend fun getInventory(
        store: NearbyStore,
        product: OfficialProduct,
    ): InventoryResult {
        val status = getStoreInventory(store, listOf(product))
        return when (status) {
            is StoreInventoryStatus.Loaded -> status.items.firstOrNull()?.result
                ?: InventoryResult.Unknown(debugReason = "EMPTY_LOADED_LIST")

            is StoreInventoryStatus.Degraded -> InventoryResult.Unknown(
                message = status.userMessage,
                debugReason = status.debugReason,
            )

            else -> InventoryResult.Unknown(debugReason = "UNEXPECTED_STATUS")
        }
    }

    override suspend fun getStoreInventory(
        store: NearbyStore,
        products: List<OfficialProduct>,
    ): StoreInventoryStatus {
        val endpoint = verifiedEndpointUrl?.trim().orEmpty()
        val projectCode = verifiedProjectCode?.trim().orEmpty()
        if (endpoint.isEmpty() || projectCode.isEmpty()) {
            return StoreInventoryStatus.Degraded(
                userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                debugReason = UNVERIFIED_REASON,
                checkedAtMillis = clock(),
            )
        }

        return withContext(Dispatchers.IO) {
            val now = clock()
            try {
                val payload = JSONObject().apply {
                    put("ProjectCode", projectCode)
                    put("Latitude", store.latitude)
                    put("Longitude", store.longitude)
                }.toString()

                val request = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val code = response.code
                    val raw = response.body?.string().orEmpty().trim()
                    if (!response.isSuccessful) {
                        return@withContext StoreInventoryStatus.Degraded(
                            userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                            debugReason = "FAMILY_MART_HTTP_$code",
                            checkedAtMillis = now,
                        )
                    }
                    if (!raw.startsWith("{")) {
                        return@withContext StoreInventoryStatus.Degraded(
                            userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                            debugReason = "FAMILY_MART_NON_JSON_BODY",
                            checkedAtMillis = now,
                        )
                    }
                    parseMapInventoryJson(raw, store, products, now)
                }
            } catch (e: SocketTimeoutException) {
                StoreInventoryStatus.Degraded(
                    userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                    debugReason = "FAMILY_MART_TIMEOUT: ${e.message}",
                    checkedAtMillis = now,
                )
            } catch (e: IOException) {
                StoreInventoryStatus.Degraded(
                    userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                    debugReason = "FAMILY_MART_IO_ERROR: ${e.message}",
                    checkedAtMillis = now,
                )
            } catch (e: Exception) {
                StoreInventoryStatus.Degraded(
                    userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                    debugReason = "FAMILY_MART_UNEXPECTED: ${e.javaClass.simpleName}",
                    checkedAtMillis = now,
                )
            }
        }
    }

    /**
     * 解析全家地圖趣回傳的 JSON 格式（支援 `data` 門市陣列內 `info` -> `categories` -> `products` 或扁平 `products`）。
     * 若格式變更、缺少必要欄位或找不到對應門市，一律安全降級；
     * 若某官方品項未出現在回傳中，保持 [InventoryResult.Unknown]，絕不補 0 或誤判為缺貨。
     */
    internal fun parseMapInventoryJson(
        rawJson: String,
        store: NearbyStore,
        officialProducts: List<OfficialProduct>,
        fetchedAtMillis: Long,
    ): StoreInventoryStatus {
        return try {
            val root = JSONObject(rawJson)
            val code = root.optString("code", "")
            if (code.isNotEmpty() && code != "1" && code != "0000" && !code.equals("ok", ignoreCase = true)) {
                return StoreInventoryStatus.Degraded(
                    userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                    debugReason = "FAMILY_MART_API_CODE_$code",
                    checkedAtMillis = fetchedAtMillis,
                )
            }

            val dataArray = root.optJSONArray("data")
                ?: return StoreInventoryStatus.Degraded(
                    userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                    debugReason = "FAMILY_MART_MISSING_DATA_ARRAY",
                    checkedAtMillis = fetchedAtMillis,
                )

            if (dataArray.length() == 0) {
                return StoreInventoryStatus.Degraded(
                    userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                    debugReason = "FAMILY_MART_NO_MATCHING_STORE",
                    checkedAtMillis = fetchedAtMillis,
                )
            }

            // 以店名或最近座標比對目標門市
            val matchedStoreObj = selectBestMatchingStore(dataArray, store)
                ?: return StoreInventoryStatus.Degraded(
                    userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                    debugReason = "FAMILY_MART_STORE_MATCH_FAILED",
                    checkedAtMillis = fetchedAtMillis,
                )

            val rawQtyByNormalizedName = extractProductQuantities(matchedStoreObj)
            if (rawQtyByNormalizedName.isEmpty()) {
                return StoreInventoryStatus.Degraded(
                    userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                    debugReason = "FAMILY_MART_EMPTY_PRODUCT_PAYLOAD",
                    checkedAtMillis = fetchedAtMillis,
                )
            }

            val mappedItems = officialProducts.map { product ->
                val matchedQty = matchOfficialProductQty(product, rawQtyByNormalizedName)
                val result = when {
                    matchedQty == null -> InventoryResult.Unknown(
                        message = "未知",
                        debugReason = "PRODUCT_NOT_IN_PAYLOAD",
                    )

                    matchedQty > 0 -> InventoryResult.Available(
                        quantity = matchedQty,
                        updatedAtMillis = fetchedAtMillis,
                    )

                    else -> InventoryResult.Unavailable(
                        updatedAtMillis = fetchedAtMillis,
                        note = "門市系統回報 0 瓶",
                    )
                }
                ProductInventoryItem(product = product, result = result)
            }

            StoreInventoryStatus.Loaded(
                items = mappedItems,
                fetchedAtMillis = fetchedAtMillis,
                sourceLabel = Channel.FAMILY_MART.displayName,
            )
        } catch (e: JSONException) {
            StoreInventoryStatus.Degraded(
                userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                debugReason = "FAMILY_MART_JSON_PARSE_ERROR: ${e.message}",
                checkedAtMillis = fetchedAtMillis,
            )
        }
    }

    private fun selectBestMatchingStore(
        dataArray: org.json.JSONArray,
        target: NearbyStore,
    ): JSONObject? {
        val targetNormName = normalizeText(target.name)
        var bestObj: JSONObject? = null
        var bestDistSq = Double.MAX_VALUE

        for (i in 0 until dataArray.length()) {
            val obj = dataArray.optJSONObject(i) ?: continue
            val apiName = normalizeText(obj.optString("name", obj.optString("storeName", "")))
            if (apiName.isNotEmpty() && (targetNormName.contains(apiName) || apiName.contains(targetNormName))) {
                return obj
            }
            val lat = obj.optDouble("latitude", Double.NaN)
            val lon = obj.optDouble("longitude", Double.NaN)
            if (!lat.isNaN() && !lon.isNaN()) {
                val dLat = lat - target.latitude
                val dLon = lon - target.longitude
                val distSq = dLat * dLat + dLon * dLon
                if (distSq < bestDistSq) {
                    bestDistSq = distSq
                    bestObj = obj
                }
            }
        }
        // 約 300 公尺內才視為同一門市，避免配錯鄰近分店
        return if (bestDistSq <= 0.003 * 0.003) bestObj else null
    }

    private fun extractProductQuantities(storeObj: JSONObject): Map<String, Int> {
        val qtyMap = linkedMapOf<String, Int>()
        val directProducts = storeObj.optJSONArray("products")
        if (directProducts != null) {
            collectProductsArray(directProducts, qtyMap)
        }
        val infoArray = storeObj.optJSONArray("info")
        if (infoArray != null) {
            for (i in 0 until infoArray.length()) {
                val categoryGroup = infoArray.optJSONObject(i) ?: continue
                val categories = categoryGroup.optJSONArray("categories") ?: continue
                for (j in 0 until categories.length()) {
                    val cat = categories.optJSONObject(j) ?: continue
                    val products = cat.optJSONArray("products") ?: continue
                    collectProductsArray(products, qtyMap)
                }
            }
        }
        return qtyMap
    }

    private fun collectProductsArray(
        products: org.json.JSONArray,
        target: MutableMap<String, Int>,
    ) {
        for (i in 0 until products.length()) {
            val p = products.optJSONObject(i) ?: continue
            val name = p.optString("name", p.optString("productName", "")).trim()
            if (name.isEmpty()) continue
            if (!p.has("qty") && !p.has("quantity") && !p.has("stock")) continue
            val qty = when {
                p.has("qty") -> p.optInt("qty", -1)
                p.has("quantity") -> p.optInt("quantity", -1)
                else -> p.optInt("stock", -1)
            }
            if (qty >= 0) {
                target[normalizeText(name)] = qty
            }
        }
    }

    private fun matchOfficialProductQty(
        product: OfficialProduct,
        qtyByNormName: Map<String, Int>,
    ): Int? {
        val fullNorm = normalizeText("${product.name}${product.volume}")
        val nameNorm = normalizeText(product.name)
        val volNorm = normalizeText(product.volume)
        qtyByNormName[fullNorm]?.let { return it }
        return qtyByNormName.entries.firstOrNull { (k, _) ->
            k.contains(nameNorm) && k.contains(volNorm)
        }?.value
    }

    private fun normalizeText(input: String): String =
        input.lowercase()
            .replace(" ", "")
            .replace("　", "")
            .replace("全家便利商店", "")
            .replace("全家", "")
            .replace("－", "-")
}
