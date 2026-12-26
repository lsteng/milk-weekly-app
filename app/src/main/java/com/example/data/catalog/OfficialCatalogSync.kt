package com.example.data.catalog

import android.content.Context
import android.util.Log
import com.example.data.model.Channel
import com.example.data.model.OfficialProduct
import com.example.data.model.ProductType
import com.example.data.nearby.ChannelMatcher
import com.example.util.TaipeiDateUtil
import java.io.File
import java.io.IOException
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * 單一版本的官方通路與商品清冊快照（可來自內建核對資料或官網同步快取）。
 */
data class CatalogSnapshot(
    val productsByChannel: Map<Channel, List<OfficialProduct>>,
    val allUniqueProducts: List<OfficialProduct>,
    val isSyncedFromOfficial: Boolean,
    val updatedDateLabel: String,
    val syncedAtMillis: Long? = null,
    val channelIconUrls: Map<Channel, String> = OfficialCatalog.defaultChannelIconUrls,
) {
    val channelCount: Int
        get() = productsByChannel.size

    val uniqueProductCount: Int
        get() = allUniqueProducts.size

    val totalChannelProductCount: Int
        get() = productsByChannel.values.sumOf { it.size }

    val dataSourceText: String
        get() = if (isSyncedFromOfficial) {
            "資料來源：臺北市鮮奶週報官方網站，更新於 $updatedDateLabel"
        } else {
            OfficialCatalog.DATA_SOURCE_TEXT
        }

    fun getProductsForChannel(channel: Channel): List<OfficialProduct> =
        productsByChannel[channel].orEmpty()

    fun getChannelsForProduct(productId: String): List<Channel> =
        productsByChannel.filterValues { list -> list.any { it.id == productId } }.keys.toList()

    fun getChannelIconUrl(channel: Channel): String? =
        channelIconUrls[channel]?.takeIf { it.isNotBlank() }

    /**
     * 依門市或通路原始名稱（支援 7-ELEVEN/統一超商、全家、萊爾富、OK、全聯、美廉社、樂家康等寫法）
     * 正規化對應至官方通路 icon URL；對應不到或無圖時回傳 null 供 UI 降級顯示文字徽章。
     */
    fun getChannelIconUrlByName(rawChannelName: String?): String? {
        val matched = OfficialCatalogParser.matchOfficialChannel(rawChannelName.orEmpty()) ?: return null
        return getChannelIconUrl(matched)
    }
}

sealed interface CatalogSyncOutcome {
    data class Updated(val snapshot: CatalogSnapshot) : CatalogSyncOutcome
    data class FallbackRetained(
        val snapshot: CatalogSnapshot,
        val userMessage: String,
        val debugReason: String,
    ) : CatalogSyncOutcome
}

/**
 * 解析官方 `page3.html` 所載入之 `/api/channel-data` JSON，並執行資料合理性驗證：
 * - 通路數、品項數、通路-商品對應總數不可異常驟減或為 0
 * - 每個通路至少需有 1 項有效商品
 * - 官方圖片 URL 依官網 `fixMediaUrl` 規則正規化；無圖片者保持 null（UI 顯示預設奶瓶占位）
 */
object OfficialCatalogParser {
    const val OFFICIAL_ORIGIN = "https://milk.tp.edu.tw"
    const val MIN_VALID_CHANNELS = 5
    const val MIN_VALID_UNIQUE_PRODUCTS = 24
    const val MIN_VALID_CHANNEL_PRODUCT_PAIRS = 50

    private val EXCHANGE_COUNT_REGEX = Regex("""[（(]?\s*可兌換\s*(\d+)\s*瓶\s*[）)]?""")

    fun builtInSnapshot(): CatalogSnapshot = CatalogSnapshot(
        productsByChannel = OfficialCatalog.productsByChannel,
        allUniqueProducts = OfficialCatalog.allUniqueProducts,
        isSyncedFromOfficial = false,
        updatedDateLabel = OfficialCatalog.DATA_UPDATE_DATE,
        syncedAtMillis = null,
        channelIconUrls = OfficialCatalog.defaultChannelIconUrls,
    )

    fun parseAndValidateChannelDataJson(
        rawJson: String,
        updatedDateLabel: String,
        syncedAtMillis: Long,
        minChannels: Int = MIN_VALID_CHANNELS,
        minUniqueProducts: Int = MIN_VALID_UNIQUE_PRODUCTS,
        minChannelProductPairs: Int = MIN_VALID_CHANNEL_PRODUCT_PAIRS,
    ): Result<CatalogSnapshot> {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("[")) {
            return Result.failure(IllegalArgumentException("官方回應非 JSON 陣列格式"))
        }

        return try {
            val channelArray = JSONArray(trimmed)
            val productsByChannel = linkedMapOf<Channel, MutableList<OfficialProduct>>()
            val parsedChannelIconUrls = linkedMapOf<Channel, String>()
            val uniqueById = linkedMapOf<String, OfficialProduct>()

            for (i in 0 until channelArray.length()) {
                val chObj = channelArray.optJSONObject(i) ?: continue
                val chName = chObj.optString("name", "").trim()
                val channel = matchOfficialChannel(chName) ?: continue
                val rawChannelImg = if (chObj.isNull("image")) null else chObj.optString("image", "")
                resolveOfficialMediaUrl(rawChannelImg)?.let { resolvedChannelImg ->
                    parsedChannelIconUrls.putIfAbsent(channel, resolvedChannelImg)
                }
                val prodArray = chObj.optJSONArray("products") ?: continue

                val channelList = productsByChannel.getOrPut(channel) { mutableListOf() }
                val seenInChannel = hashSetOf<String>()

                for (j in 0 until prodArray.length()) {
                    val pObj = prodArray.optJSONObject(j) ?: continue
                    val rawName = pObj.optString("name", "").trim()
                    if (rawName.isEmpty()) continue
                    val rawVol = pObj.optString("volume", "").trim()

                    val parsedCount = extractExchangeCount(rawVol) ?: extractExchangeCount(rawName) ?: 1
                    val cleanName = EXCHANGE_COUNT_REGEX.replace(rawName, "").trim()
                    val cleanVol = EXCHANGE_COUNT_REGEX.replace(rawVol, "").trim()
                    if (cleanName.isEmpty()) continue

                    val productType = inferProductType(cleanName)
                    val resolvedImg = resolveOfficialMediaUrl(pObj.optString("image", ""))
                    val stableId = resolveStableProductId(
                        officialId = pObj.optInt("id", -1).takeIf { it > 0 },
                        name = cleanName,
                        volume = cleanVol,
                    )

                    val existing = uniqueById[stableId]
                    val product = if (existing != null) {
                        val mergedImg = existing.imageUrl ?: resolvedImg
                        if (mergedImg != existing.imageUrl) {
                            existing.copy(imageUrl = mergedImg).also { uniqueById[stableId] = it }
                        } else {
                            existing
                        }
                    } else {
                        OfficialProduct(
                            id = stableId,
                            name = cleanName,
                            volume = cleanVol,
                            type = productType,
                            exchangeCountPerQuota = parsedCount,
                            imageUrl = resolvedImg,
                        ).also { uniqueById[stableId] = it }
                    }

                    if (seenInChannel.add(product.id)) {
                        channelList += product
                    }
                }
            }

            // 更新各通路清單中物件指向最新合併後的 uniqueById（確保多通路同名品項都拿到最佳圖片 URL）
            val finalizedByChannel = linkedMapOf<Channel, List<OfficialProduct>>()
            Channel.entries.forEach { ch ->
                val list = productsByChannel[ch]
                if (!list.isNullOrEmpty()) {
                    finalizedByChannel[ch] = list.map { uniqueById[it.id] ?: it }
                }
            }

            val snapshot = CatalogSnapshot(
                productsByChannel = finalizedByChannel,
                allUniqueProducts = uniqueById.values.toList(),
                isSyncedFromOfficial = true,
                updatedDateLabel = updatedDateLabel,
                syncedAtMillis = syncedAtMillis,
                channelIconUrls = parsedChannelIconUrls,
            )

            validateSnapshotSanity(
                snapshot = snapshot,
                minChannels = minChannels,
                minUniqueProducts = minUniqueProducts,
                minChannelProductPairs = minChannelProductPairs,
            )
        } catch (e: JSONException) {
            Result.failure(IllegalArgumentException("官方 JSON 解析失敗：${e.message}", e))
        }
    }

    internal fun validateSnapshotSanity(
        snapshot: CatalogSnapshot,
        minChannels: Int = MIN_VALID_CHANNELS,
        minUniqueProducts: Int = MIN_VALID_UNIQUE_PRODUCTS,
        minChannelProductPairs: Int = MIN_VALID_CHANNEL_PRODUCT_PAIRS,
    ): Result<CatalogSnapshot> {
        if (snapshot.channelCount < minChannels) {
            return Result.failure(
                IllegalStateException("通路數異常過低（${snapshot.channelCount} < $minChannels）"),
            )
        }
        if (snapshot.uniqueProductCount < minUniqueProducts) {
            return Result.failure(
                IllegalStateException("品項數異常過低（${snapshot.uniqueProductCount} < $minUniqueProducts）"),
            )
        }
        if (snapshot.totalChannelProductCount < minChannelProductPairs) {
            return Result.failure(
                IllegalStateException("通路-商品對應筆數異常過低（${snapshot.totalChannelProductCount} < $minChannelProductPairs）"),
            )
        }
        if (snapshot.productsByChannel.values.any { it.isEmpty() }) {
            return Result.failure(IllegalStateException("存在無商品之空白通路"))
        }
        return Result.success(snapshot)
    }

    internal fun matchOfficialChannel(rawName: String): Channel? {
        return ChannelMatcher.matchName(rawName)
    }

    /**
     * 比對官網 `tools.js` 之 `fixMediaUrl` 邏輯，僅接受官方 HTTPS 網址或相對路徑。
     */
    internal fun resolveOfficialMediaUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) return null

        if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            return try {
                val uri = URI(trimmed)
                val host = uri.host?.lowercase().orEmpty()
                val path = uri.rawPath.orEmpty()
                when {
                    host == "localhost" || host == "127.0.0.1" ->
                        if (path.isNotBlank()) "$OFFICIAL_ORIGIN$path" else null
                    host == "milk.tp.edu.tw" ->
                        "https://milk.tp.edu.tw$path"
                    trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                    else -> null
                }
            } catch (_: Exception) {
                null
            }
        }

        val cleaned = trimmed.trimStart('/')
        return if (cleaned.isNotEmpty()) "$OFFICIAL_ORIGIN/$cleaned" else null
    }

    private fun extractExchangeCount(text: String): Int? {
        val match = EXCHANGE_COUNT_REGEX.find(text) ?: return null
        val count = match.groupValues.getOrNull(1)?.toIntOrNull() ?: return null
        return count.takeIf { it in 1..10 }
    }

    private fun inferProductType(name: String): ProductType {
        return if (name.contains("豆漿") || name.contains("豆奶")) {
            ProductType.SOY_MILK
        } else {
            ProductType.MILK
        }
    }

    private fun normalizeKey(name: String, volume: String): String {
        val normName = name.trim().replace("－", "-").replace(" ", "").lowercase()
        val normVol = volume.trim().replace(" ", "").lowercase()
        return "$normName|$normVol"
    }

    private val builtInKeyToId: Map<String, String> by lazy {
        OfficialCatalog.allUniqueProducts.associate { prod ->
            normalizeKey(prod.name, prod.volume) to prod.id
        }
    }

    private fun resolveStableProductId(
        officialId: Int?,
        name: String,
        volume: String,
    ): String {
        builtInKeyToId[normalizeKey(name, volume)]?.let { return it }
        return if (officialId != null) {
            "official_$officialId"
        } else {
            "official_${normalizeKey(name, volume).hashCode().toUInt()}"
        }
    }
}

/**
 * 負責官方通路與商品清冊之 24 小時自動同步、手動重新整理與本機持久化快取。
 * 解析失敗或未通過合理性檢查時，絕不覆蓋既有快取，保留內建／上次成功資料。
 */
class OfficialCatalogSyncRepository(
    context: Context,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    companion object {
        private const val TAG = "OfficialCatalogSync"
        private const val CACHE_FILE_NAME = "official_catalog_cache.json"
        private const val USER_AGENT =
            "MilkWeeklyApp/1.4 (Android; com.milkweekly.app; https://github.com/lsteng/milk-weekly-app)"
        const val AUTO_SYNC_INTERVAL_MILLIS = 24L * 60L * 60L * 1000L
    }

    private val cacheFile = File(context.filesDir, CACHE_FILE_NAME)

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun loadCachedOrBuiltIn(): CatalogSnapshot {
        if (!cacheFile.exists()) return OfficialCatalogParser.builtInSnapshot()
        return try {
            val wrapper = JSONObject(cacheFile.readText(Charsets.UTF_8))
            val syncedAt = wrapper.optLong("syncedAtMillis", 0L)
            val updatedDate = wrapper.optString("updatedDateLabel", "").trim()
            val rawChannelJson = wrapper.optString("rawChannelDataJson", "")
            if (syncedAt <= 0L || updatedDate.isEmpty() || rawChannelJson.isBlank()) {
                return OfficialCatalogParser.builtInSnapshot()
            }
            OfficialCatalogParser.parseAndValidateChannelDataJson(
                rawJson = rawChannelJson,
                updatedDateLabel = updatedDate,
                syncedAtMillis = syncedAt,
            ).getOrElse { err ->
                logWarn("Cached catalog invalid, using built-in: ${err.message}")
                OfficialCatalogParser.builtInSnapshot()
            }
        } catch (e: Exception) {
            logWarn("Failed to read catalog cache: ${e.message}")
            OfficialCatalogParser.builtInSnapshot()
        }
    }

    fun shouldAutoSync(snapshot: CatalogSnapshot, nowMillis: Long = clock()): Boolean {
        val syncedAt = snapshot.syncedAtMillis ?: return true
        // 舊快取若尚未含通路 icon URL，主動觸發下次同步補齊（期間不崩潰、以文字徽章顯示）
        val missingChannelIcons = snapshot.productsByChannel.keys.any { ch ->
            snapshot.getChannelIconUrl(ch).isNullOrBlank()
        }
        if (missingChannelIcons) return true
        return (nowMillis - syncedAt) >= AUTO_SYNC_INTERVAL_MILLIS
    }

    suspend fun syncFromOfficialSite(
        currentSnapshot: CatalogSnapshot,
    ): CatalogSyncOutcome = withContext(Dispatchers.IO) {
        val nowMillis = clock()
        val updatedDate = formatTaipeiIsoDate(nowMillis)

        val request = Request.Builder()
            .url(OfficialCatalog.OFFICIAL_CHANNEL_DATA_API_URL)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Referer", OfficialCatalog.OFFICIAL_PRODUCTS_URL)
            .get()
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val code = response.code
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    logWarn("Official catalog HTTP $code")
                    return@withContext CatalogSyncOutcome.FallbackRetained(
                        snapshot = currentSnapshot,
                        userMessage = "暫無法連線官方網站，目前持續顯示既有資料。",
                        debugReason = "HTTP $code",
                    )
                }

                val parsed = OfficialCatalogParser.parseAndValidateChannelDataJson(
                    rawJson = body,
                    updatedDateLabel = updatedDate,
                    syncedAtMillis = nowMillis,
                )

                parsed.fold(
                    onSuccess = { validSnapshot ->
                        persistCacheSafely(
                            syncedAtMillis = nowMillis,
                            updatedDateLabel = updatedDate,
                            rawChannelDataJson = body,
                        )
                        CatalogSyncOutcome.Updated(validSnapshot)
                    },
                    onFailure = { err ->
                        logWarn("Official catalog sanity check failed: ${err.message}")
                        CatalogSyncOutcome.FallbackRetained(
                            snapshot = currentSnapshot,
                            userMessage = "官方資料格式異常，已保留既有資料避免顯示錯誤。",
                            debugReason = err.message ?: "Validation failed",
                        )
                    },
                )
            }
        } catch (e: IOException) {
            logWarn("Official catalog network error: ${e.javaClass.simpleName}: ${e.message}")
            CatalogSyncOutcome.FallbackRetained(
                snapshot = currentSnapshot,
                userMessage = "暫無法連線官方網站，目前持續顯示既有資料。",
                debugReason = "${e.javaClass.simpleName}: ${e.message}",
            )
        } catch (e: Exception) {
            logWarn("Official catalog unexpected error: ${e.javaClass.simpleName}: ${e.message}")
            CatalogSyncOutcome.FallbackRetained(
                snapshot = currentSnapshot,
                userMessage = "官方資料更新未完成，已保留既有資料。",
                debugReason = "${e.javaClass.simpleName}: ${e.message}",
            )
        }
    }

    private fun persistCacheSafely(
        syncedAtMillis: Long,
        updatedDateLabel: String,
        rawChannelDataJson: String,
    ) {
        try {
            val wrapper = JSONObject().apply {
                put("syncedAtMillis", syncedAtMillis)
                put("updatedDateLabel", updatedDateLabel)
                put("rawChannelDataJson", rawChannelDataJson)
            }
            val tmpFile = File(cacheFile.parentFile, "$CACHE_FILE_NAME.tmp")
            tmpFile.writeText(wrapper.toString(), Charsets.UTF_8)
            if (!tmpFile.renameTo(cacheFile)) {
                cacheFile.writeText(wrapper.toString(), Charsets.UTF_8)
                tmpFile.delete()
            }
        } catch (e: Exception) {
            logWarn("Failed to persist catalog cache: ${e.message}")
        }
    }

    private fun formatTaipeiIsoDate(millis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TaipeiDateUtil.taipeiTimeZone
        }
        return fmt.format(Date(millis))
    }

    private fun logWarn(message: String) {
        try {
            Log.w(TAG, message)
        } catch (_: RuntimeException) {
            // Ignore in plain JVM tests
        }
    }
}
