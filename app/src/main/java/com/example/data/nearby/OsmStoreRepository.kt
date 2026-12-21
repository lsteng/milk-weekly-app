package com.example.data.nearby

import android.util.Log
import com.example.data.model.NearbyStore
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class GeocodedLocation(
    val latitude: Double,
    val longitude: Double,
    val displayName: String,
)

/**
 * 透過 OpenStreetMap 公開免金鑰服務查詢真實附近七大通路門市：
 * 1. 地點地理編碼：Nominatim（備援 Photon）
 * 2. 附近門市查詢：
 *    - 主查詢：精簡 Overpass node 查詢（半徑 1200 公尺、單節點 13 秒逾時）
 *    - 備援 1：Komoot Photon OSM 公開搜尋（依七大通路關鍵字＋座標權重篩選）
 *    - 備援 2：Nominatim viewbox 邊界搜尋（遵守 1 req/sec 節流規範）
 *
 * 所有查詢均帶明確 User-Agent、結果快取 10 分鐘，不編造假門市或假地址；
 * 技術錯誤細節僅記錄於 Logcat，回傳給 UI 的訊息保持簡潔易讀。
 */
class OsmStoreRepository(
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    companion object {
        private const val TAG = "OsmStoreRepository"
        private const val USER_AGENT = "MilkWeeklyApp/1.0 (Android; com.milkweekly.app; https://github.com/lsteng/milk-weekly-app)"
        private const val NOMINATIM_BASE = "https://nominatim.openstreetmap.org/search"
        private const val PHOTON_BASE = "https://photon.komoot.io/api/"

        private val OVERPASS_ENDPOINTS = listOf(
            OverpassEndpoint("overpass-api.de", "https://overpass-api.de/api/interpreter"),
            OverpassEndpoint("overpass.private.coffee", "https://overpass.private.coffee/api/interpreter"),
        )

        const val DEFAULT_SEARCH_RADIUS_METERS = 1200
        const val FALLBACK_MAX_DISTANCE_METERS = 2500
        const val STORE_CACHE_TTL_MILLIS = 10 * 60 * 1000L

        private val CHAIN_SEARCH_KEYWORDS = listOf(
            "7-ELEVEN",
            "全家",
            "萊爾富",
            "全聯福利中心",
            "美廉社",
            "OK超商",
            "樂家康",
        )
    }

    private data class OverpassEndpoint(
        val label: String,
        val url: String,
    )

    private data class StoreCacheEntry(
        val stores: List<NearbyStore>,
        val cachedAtMillis: Long,
    )

    private val storeCache = ConcurrentHashMap<String, StoreCacheEntry>()

    // 單節點 12–13 秒逾時，避免多個 Overpass 節點拖長等待時間
    private val overpassClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .callTimeout(13, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    // Nominatim / Photon 輕量搜尋用戶端（10–12 秒逾時）
    private val searchClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun geocodeAddress(query: String): Result<GeocodedLocation> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("請輸入欲查詢的地點或地址。"))
        }

        val nominatimResult = geocodeViaNominatim(trimmed)
        if (nominatimResult.isSuccess) return@withContext nominatimResult

        val photonResult = geocodeViaPhoton(trimmed)
        if (photonResult.isSuccess) return@withContext photonResult

        val err = nominatimResult.exceptionOrNull()
        val userMessage = when (err) {
            is NoSuchElementException -> err.message ?: "找不到「$trimmed」對應的地點，請嘗試其他關鍵字或完整地址。"
            else -> "地點查詢暫時無法連線，請確認網路狀態後點選重試。"
        }
        Result.failure(IOException(userMessage, err))
    }

    private fun geocodeViaNominatim(trimmed: String): Result<GeocodedLocation> {
        val url = NOMINATIM_BASE.toHttpUrl().newBuilder()
            .addQueryParameter("q", trimmed)
            .addQueryParameter("format", "jsonv2")
            .addQueryParameter("limit", "5")
            .addQueryParameter("countrycodes", "tw")
            .addQueryParameter("addressdetails", "1")
            .build()

        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .header("Accept-Language", "zh-TW,zh;q=0.9,en;q=0.8")
                .get()
                .build()

            searchClient.newCall(request).execute().use { response ->
                val code = response.code
                val body = response.body?.string().orEmpty().trim()
                if (!response.isSuccessful || !body.startsWith("[")) {
                    logWarn("Nominatim geocode failed: HTTP $code, nonJson=${!body.startsWith("[")}")
                    return Result.failure(IOException("Nominatim HTTP $code"))
                }
                val arr = JSONArray(body)
                if (arr.length() == 0) {
                    return Result.failure(
                        NoSuchElementException("找不到「$trimmed」對應的臺灣地點，請改輸入完整地名或地址（例如：台北車站、Taipei、信義區市府路）。"),
                    )
                }
                val best = selectBestNominatimResult(arr)
                val lat = best.optString("lat").toDoubleOrNull()
                val lon = best.optString("lon").toDoubleOrNull()
                val displayName = best.optString("display_name").ifBlank { trimmed }
                if (lat == null || lon == null) {
                    return Result.failure(IOException("Invalid Nominatim coordinates"))
                }
                Result.success(GeocodedLocation(lat, lon, displayName))
            }
        } catch (e: Exception) {
            logWarn("Nominatim geocode exception: ${e.javaClass.simpleName}: ${e.message}")
            Result.failure(e)
        }
    }

    private fun geocodeViaPhoton(trimmed: String): Result<GeocodedLocation> {
        val url = PHOTON_BASE.toHttpUrl().newBuilder()
            .addQueryParameter("q", trimmed)
            .addQueryParameter("limit", "5")
            // 偏向台灣中心點以提高中文/英文地名精準度
            .addQueryParameter("lat", "25.0330")
            .addQueryParameter("lon", "121.5654")
            .build()

        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .get()
                .build()

            searchClient.newCall(request).execute().use { response ->
                val code = response.code
                val body = response.body?.string().orEmpty().trim()
                if (!response.isSuccessful || !body.startsWith("{")) {
                    logWarn("Photon geocode failed: HTTP $code")
                    return Result.failure(IOException("Photon HTTP $code"))
                }
                val root = JSONObject(body)
                val features = root.optJSONArray("features") ?: return Result.failure(NoSuchElementException("無結果"))
                for (i in 0 until features.length()) {
                    val feat = features.optJSONObject(i) ?: continue
                    val coords = feat.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
                    if (coords.length() < 2) continue
                    val lon = coords.optDouble(0, Double.NaN)
                    val lat = coords.optDouble(1, Double.NaN)
                    if (lat.isNaN() || lon.isNaN()) continue
                    val props = feat.optJSONObject("properties")
                    val name = listOfNotNull(
                        props?.optString("name")?.takeIf { it.isNotBlank() },
                        props?.optString("city")?.takeIf { it.isNotBlank() },
                        props?.optString("state")?.takeIf { it.isNotBlank() },
                    ).distinct().joinToString(" ").ifBlank { trimmed }
                    return Result.success(GeocodedLocation(lat, lon, name))
                }
                Result.failure(NoSuchElementException("找不到「$trimmed」對應地點"))
            }
        } catch (e: Exception) {
            logWarn("Photon geocode exception: ${e.javaClass.simpleName}: ${e.message}")
            Result.failure(e)
        }
    }

    private fun selectBestNominatimResult(arr: JSONArray): JSONObject {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val lat = obj.optString("lat").toDoubleOrNull()
            val lon = obj.optString("lon").toDoubleOrNull()
            if (lat != null && lon != null) return obj
        }
        return arr.getJSONObject(0)
    }

    internal fun buildStoreCacheKey(latitude: Double, longitude: Double): String =
        String.format(Locale.US, "%.3f,%.3f", latitude, longitude)

    suspend fun findNearbyOfficialStores(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int = DEFAULT_SEARCH_RADIUS_METERS,
        forceRefresh: Boolean = false,
    ): Result<List<NearbyStore>> = withContext(Dispatchers.IO) {
        val cacheKey = buildStoreCacheKey(latitude, longitude)
        val now = clock()
        if (!forceRefresh) {
            val cached = storeCache[cacheKey]
            if (cached != null && now - cached.cachedAtMillis < STORE_CACHE_TTL_MILLIS) {
                return@withContext Result.success(cached.stores)
            }
        }

        // 1. 主查詢：精簡 Overpass node 查詢（每節點最多 13 秒，最多 2 節點）
        val overpassResult = queryOverpassNodes(latitude, longitude, radiusMeters)
        if (overpassResult.isSuccess) {
            val stores = overpassResult.getOrDefault(emptyList())
            if (stores.isNotEmpty()) {
                storeCache[cacheKey] = StoreCacheEntry(stores, clock())
                return@withContext Result.success(stores)
            }
        }

        // 2. 公開免金鑰備援 1：Komoot Photon OSM POI 搜尋（快速，不需登入）
        val photonResult = queryStoresViaPhoton(latitude, longitude, maxDistanceMeters = FALLBACK_MAX_DISTANCE_METERS)
        if (photonResult.isSuccess) {
            val stores = photonResult.getOrDefault(emptyList())
            if (stores.isNotEmpty()) {
                storeCache[cacheKey] = StoreCacheEntry(stores, clock())
                return@withContext Result.success(stores)
            }
        }

        // 3. 公開免金鑰備援 2：Nominatim viewbox 邊界搜尋（遵守 1 req/sec 節流）
        val nominatimResult = queryStoresViaNominatimViewbox(latitude, longitude, maxDistanceMeters = FALLBACK_MAX_DISTANCE_METERS)
        if (nominatimResult.isSuccess) {
            val stores = nominatimResult.getOrDefault(emptyList())
            storeCache[cacheKey] = StoreCacheEntry(stores, clock())
            return@withContext Result.success(stores)
        }

        // 若主查詢或備援明確成功但結果為 0 間，回傳空清單而非錯誤
        if (overpassResult.isSuccess || photonResult.isSuccess) {
            return@withContext Result.success(emptyList())
        }

        // 對使用者保持簡潔友善訊息，技術細節已寫入 Log
        Result.failure(
            IOException("目前無法取得附近門市資料，可能是網路不穩或開放地圖服務暫時忙碌，請稍後點選重試。"),
        )
    }

    private fun queryOverpassNodes(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
    ): Result<List<NearbyStore>> {
        val query = buildOverpassQuery(latitude, longitude, radiusMeters)
        var lastError: Throwable? = null

        for (endpoint in OVERPASS_ENDPOINTS) {
            try {
                val body = FormBody.Builder()
                    .add("data", query)
                    .build()
                val request = Request.Builder()
                    .url(endpoint.url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .post(body)
                    .build()

                overpassClient.newCall(request).execute().use { response ->
                    val code = response.code
                    val raw = response.body?.string().orEmpty().trim()
                    if (!response.isSuccessful) {
                        logWarn("Overpass [${endpoint.label}] HTTP $code")
                        lastError = IOException("HTTP $code")
                        return@use
                    }
                    if (!raw.startsWith("{")) {
                        logWarn("Overpass [${endpoint.label}] non-JSON HTTP $code: ${raw.take(120)}")
                        lastError = IOException("Non-JSON response")
                        return@use
                    }
                    val parsed = parseOverpassJsonStrict(raw, latitude, longitude)
                    if (parsed.isSuccess) {
                        return parsed
                    }
                    val parseErr = parsed.exceptionOrNull()
                    logWarn("Overpass [${endpoint.label}] parse error: ${parseErr?.message}")
                    lastError = parseErr
                }
            } catch (e: SocketTimeoutException) {
                logWarn("Overpass [${endpoint.label}] timeout (>12s)")
                lastError = e
            } catch (e: UnknownHostException) {
                logWarn("Overpass [${endpoint.label}] DNS error")
                lastError = e
            } catch (e: Exception) {
                logWarn("Overpass [${endpoint.label}] error: ${e.javaClass.simpleName}: ${e.message}")
                lastError = e
            }
        }

        return Result.failure(lastError ?: IOException("Overpass failed"))
    }

    /**
     * 精簡 Overpass QL：僅查詢半徑內之便利商店與超市 node，避免 way/relation 計算逾時。
     */
    internal fun buildOverpassQuery(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
    ): String = """
        [out:json][timeout:10];
        (
          node["shop"="convenience"](around:$radiusMeters,$latitude,$longitude);
          node["shop"="supermarket"](around:$radiusMeters,$latitude,$longitude);
        );
        out body;
    """.trimIndent()

    /**
     * 公開 OSM 備援 1：透過 Komoot Photon 依七大通路關鍵字查詢座標周邊真實 OSM 門市。
     */
    private suspend fun queryStoresViaPhoton(
        latitude: Double,
        longitude: Double,
        maxDistanceMeters: Int,
    ): Result<List<NearbyStore>> = coroutineScope {
        val outcomes = mutableListOf<Result<List<NearbyStore>>>()
        // 分批送出請求（每批最多 3 個關鍵字），兼顧速度並避免觸發公開伺服器短時間頻率限制
        val batches = CHAIN_SEARCH_KEYWORDS.chunked(3)
        for ((batchIndex, batch) in batches.withIndex()) {
            if (batchIndex > 0) delay(200L)
            val batchDeferred = batch.map { keyword ->
                async(Dispatchers.IO) {
                    fetchPhotonKeyword(keyword, latitude, longitude, maxDistanceMeters)
                }
            }
            outcomes += batchDeferred.awaitAll()
        }
        val anySuccess = outcomes.any { it.isSuccess }
        if (!anySuccess) {
            return@coroutineScope Result.failure(IOException("Photon search failed"))
        }
        val merged = deduplicateAndSortStores(outcomes.flatMap { it.getOrDefault(emptyList()) })
        Result.success(merged)
    }

    private fun fetchPhotonKeyword(
        keyword: String,
        originLat: Double,
        originLon: Double,
        maxDistanceMeters: Int,
    ): Result<List<NearbyStore>> {
        val url = PHOTON_BASE.toHttpUrl().newBuilder()
            .addQueryParameter("q", keyword)
            .addQueryParameter("lat", String.format(Locale.US, "%.6f", originLat))
            .addQueryParameter("lon", String.format(Locale.US, "%.6f", originLon))
            .addQueryParameter("limit", "10")
            .build()

        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .get()
                .build()

            searchClient.newCall(request).execute().use { response ->
                val code = response.code
                val raw = response.body?.string().orEmpty().trim()
                if (!response.isSuccessful || !raw.startsWith("{")) {
                    logWarn("Photon [$keyword] failed: HTTP $code")
                    return Result.failure(IOException("Photon HTTP $code"))
                }
                parsePhotonGeoJson(raw, originLat, originLon, maxDistanceMeters)
            }
        } catch (e: Exception) {
            logWarn("Photon [$keyword] error: ${e.javaClass.simpleName}: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * 公開 OSM 備援 2：透過 Nominatim viewbox+bounded=1 查詢座標周邊真實門市。
     * 嚴格遵守 Nominatim 使用政策：序列請求並間隔 1.1 秒，且外層有 10 分鐘快取不重複抓取。
     */
    private suspend fun queryStoresViaNominatimViewbox(
        latitude: Double,
        longitude: Double,
        maxDistanceMeters: Int,
    ): Result<List<NearbyStore>> {
        // 約 ±2 公里邊界框（1 度緯度約 111 km）
        val latDelta = maxDistanceMeters / 111_000.0
        val lonDelta = maxDistanceMeters / (111_000.0 * cos(Math.toRadians(latitude)).coerceAtLeast(0.2))
        val west = longitude - lonDelta
        val east = longitude + lonDelta
        val north = latitude + latDelta
        val south = latitude - latDelta
        val viewbox = String.format(Locale.US, "%.6f,%.6f,%.6f,%.6f", west, north, east, south)

        val collected = mutableListOf<NearbyStore>()
        var anySuccess = false

        for ((index, keyword) in CHAIN_SEARCH_KEYWORDS.withIndex()) {
            if (index > 0) delay(1100L)
            val url = NOMINATIM_BASE.toHttpUrl().newBuilder()
                .addQueryParameter("q", keyword)
                .addQueryParameter("format", "jsonv2")
                .addQueryParameter("countrycodes", "tw")
                .addQueryParameter("viewbox", viewbox)
                .addQueryParameter("bounded", "1")
                .addQueryParameter("addressdetails", "1")
                .addQueryParameter("limit", "10")
                .build()

            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .header("Accept-Language", "zh-TW,zh;q=0.9,en;q=0.8")
                    .get()
                    .build()

                searchClient.newCall(request).execute().use { response ->
                    val code = response.code
                    val raw = response.body?.string().orEmpty().trim()
                    if (!response.isSuccessful || !raw.startsWith("[")) {
                        logWarn("Nominatim viewbox [$keyword] failed: HTTP $code")
                        return@use
                    }
                    val parsed = parseNominatimStoresJson(raw, latitude, longitude, maxDistanceMeters)
                    if (parsed.isSuccess) {
                        anySuccess = true
                        collected += parsed.getOrDefault(emptyList())
                    }
                }
            } catch (e: Exception) {
                logWarn("Nominatim viewbox [$keyword] error: ${e.javaClass.simpleName}: ${e.message}")
            }
        }

        return if (anySuccess) {
            Result.success(deduplicateAndSortStores(collected))
        } else {
            Result.failure(IOException("Nominatim viewbox fallback failed"))
        }
    }

    internal fun parseOverpassJsonStrict(
        rawJson: String,
        originLat: Double,
        originLon: Double,
    ): Result<List<NearbyStore>> {
        return try {
            val root = JSONObject(rawJson)
            val elements = root.optJSONArray("elements")
            val remark = root.optString("remark").trim()

            if (elements == null) {
                val msg = if (remark.isNotEmpty()) "Overpass remark: $remark" else "Missing elements"
                return Result.failure(IOException(msg))
            }
            if (elements.length() == 0 && remark.isNotEmpty()) {
                return Result.failure(IOException("Overpass timeout/remark: $remark"))
            }

            val results = mutableListOf<NearbyStore>()
            for (i in 0 until elements.length()) {
                val item = elements.optJSONObject(i) ?: continue
                val tagsObj = item.optJSONObject("tags") ?: continue
                val tags = buildMap {
                    val keys = tagsObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val value = tagsObj.optString(key)
                        if (value.isNotBlank()) put(key, value)
                    }
                }

                val channel = ChannelMatcher.match(tags) ?: continue

                val lat: Double
                val lon: Double
                if (item.has("lat") && item.has("lon")) {
                    lat = item.optDouble("lat", Double.NaN)
                    lon = item.optDouble("lon", Double.NaN)
                } else {
                    val center = item.optJSONObject("center") ?: continue
                    lat = center.optDouble("lat", Double.NaN)
                    lon = center.optDouble("lon", Double.NaN)
                }
                if (lat.isNaN() || lon.isNaN()) continue

                val osmType = item.optString("type", "node")
                val osmId = item.optLong("id", i.toLong())
                val uniqueId = "${osmType}_$osmId"

                val rawName = tags["name:zh-Hant"]
                    ?: tags["name:zh"]
                    ?: tags["name"]
                    ?: tags["brand:zh-Hant"]
                    ?: tags["brand:zh"]
                    ?: tags["brand"]
                    ?: channel.displayName
                val branch = tags["branch"]?.trim().orEmpty()
                val storeName = if (branch.isNotEmpty() && !rawName.contains(branch)) {
                    "$rawName $branch"
                } else {
                    rawName
                }

                val address = extractRealAddressOrNull(tags)
                val distance = haversineMeters(originLat, originLon, lat, lon)

                results += NearbyStore(
                    id = uniqueId,
                    channel = channel,
                    name = storeName,
                    distanceMeters = distance,
                    address = address,
                    latitude = lat,
                    longitude = lon,
                )
            }

            Result.success(deduplicateAndSortStores(results))
        } catch (e: JSONException) {
            Result.failure(IOException("Overpass JSON error: ${e.message}", e))
        }
    }

    internal fun parsePhotonGeoJson(
        rawJson: String,
        originLat: Double,
        originLon: Double,
        maxDistanceMeters: Int,
    ): Result<List<NearbyStore>> {
        return try {
            val root = JSONObject(rawJson)
            val features = root.optJSONArray("features") ?: return Result.success(emptyList())
            val results = mutableListOf<NearbyStore>()

            for (i in 0 until features.length()) {
                val feature = features.optJSONObject(i) ?: continue
                val coords = feature.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
                if (coords.length() < 2) continue
                val lon = coords.optDouble(0, Double.NaN)
                val lat = coords.optDouble(1, Double.NaN)
                if (lat.isNaN() || lon.isNaN()) continue

                val distance = haversineMeters(originLat, originLon, lat, lon)
                if (distance > maxDistanceMeters) continue

                val props = feature.optJSONObject("properties") ?: continue
                val osmKey = props.optString("osm_key", "").lowercase()
                val osmValue = props.optString("osm_value", "").lowercase()
                // 僅接受商店節點（若 osm_key 存在且明顯不是商店，如公車站 highway/public_transport，則排除）
                if (osmKey.isNotEmpty() && osmKey != "shop" && osmKey != "amenity" && osmKey != "building") {
                    continue
                }
                if (osmValue == "bus_stop" || osmValue == "station") continue

                val name = props.optString("name", "").trim()
                if (name.isEmpty()) continue
                val channel = ChannelMatcher.match(mapOf("name" to name)) ?: continue

                val osmType = props.optString("osm_type", "N").lowercase()
                val osmId = props.optLong("osm_id", i.toLong())
                val uniqueId = "photon_${osmType}_$osmId"

                val addressParts = listOfNotNull(
                    props.optString("city").trim().takeIf { it.isNotEmpty() },
                    props.optString("district").trim().takeIf { it.isNotEmpty() },
                    props.optString("street").trim().takeIf { it.isNotEmpty() },
                    props.optString("housenumber").trim().takeIf { it.isNotEmpty() }?.let { num ->
                        if (num.endsWith("號")) num else "${num}號"
                    },
                )
                val address = addressParts.takeIf { it.isNotEmpty() }?.joinToString("")

                results += NearbyStore(
                    id = uniqueId,
                    channel = channel,
                    name = name,
                    distanceMeters = distance,
                    address = address,
                    latitude = lat,
                    longitude = lon,
                )
            }

            Result.success(deduplicateAndSortStores(results))
        } catch (e: JSONException) {
            Result.failure(IOException("Photon JSON error: ${e.message}", e))
        }
    }

    internal fun parseNominatimStoresJson(
        rawJson: String,
        originLat: Double,
        originLon: Double,
        maxDistanceMeters: Int,
    ): Result<List<NearbyStore>> {
        return try {
            val arr = JSONArray(rawJson)
            val results = mutableListOf<NearbyStore>()

            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val category = item.optString("category", "")
                    .ifBlank { item.optString("class", "") }
                    .lowercase()
                val type = item.optString("type", "").lowercase()
                if (category.isNotEmpty() && category != "shop" && category != "amenity" && category != "building") {
                    continue
                }
                if (type == "bus_stop" || type == "station") continue

                val lat = item.optString("lat").toDoubleOrNull() ?: continue
                val lon = item.optString("lon").toDoubleOrNull() ?: continue
                val distance = haversineMeters(originLat, originLon, lat, lon)
                if (distance > maxDistanceMeters) continue

                val name = item.optString("name", "").trim()
                    .ifBlank { item.optString("display_name", "").substringBefore(",").trim() }
                if (name.isEmpty()) continue

                val channel = ChannelMatcher.match(mapOf("name" to name)) ?: continue

                val osmType = item.optString("osm_type", "node")
                val osmId = item.optLong("osm_id", item.optLong("place_id", i.toLong()))
                val uniqueId = "nom_${osmType}_$osmId"

                val addrObj = item.optJSONObject("address")
                val address = if (addrObj != null) {
                    val parts = listOfNotNull(
                        addrObj.optString("city").trim().takeIf { it.isNotEmpty() }
                            ?: addrObj.optString("county").trim().takeIf { it.isNotEmpty() },
                        addrObj.optString("suburb").trim().takeIf { it.isNotEmpty() }
                            ?: addrObj.optString("city_district").trim().takeIf { it.isNotEmpty() },
                        addrObj.optString("road").trim().takeIf { it.isNotEmpty() },
                        addrObj.optString("house_number").trim().takeIf { it.isNotEmpty() }?.let { num ->
                            if (num.endsWith("號")) num else "${num}號"
                        },
                    )
                    parts.takeIf { it.isNotEmpty() }?.joinToString("")
                } else {
                    null
                }

                results += NearbyStore(
                    id = uniqueId,
                    channel = channel,
                    name = name,
                    distanceMeters = distance,
                    address = address,
                    latitude = lat,
                    longitude = lon,
                )
            }

            Result.success(deduplicateAndSortStores(results))
        } catch (e: JSONException) {
            Result.failure(IOException("Nominatim JSON error: ${e.message}", e))
        }
    }

    private fun deduplicateAndSortStores(stores: List<NearbyStore>): List<NearbyStore> {
        val sorted = stores.sortedBy { it.distanceMeters }
        val unique = mutableListOf<NearbyStore>()
        val seenIds = hashSetOf<String>()

        for (candidate in sorted) {
            if (!seenIds.add(candidate.id)) continue
            // 去除同一通路、座標相距 30 公尺內的重複節點
            val isNearDuplicate = unique.any { existing ->
                existing.channel == candidate.channel &&
                    haversineMeters(
                        existing.latitude,
                        existing.longitude,
                        candidate.latitude,
                        candidate.longitude,
                    ) < 30
            }
            if (!isNearDuplicate) {
                unique += candidate
            }
        }
        return unique
    }

    private fun extractRealAddressOrNull(tags: Map<String, String>): String? {
        val full = tags["addr:full"]?.trim()
        if (!full.isNullOrEmpty()) return full

        val parts = listOfNotNull(
            tags["addr:city"]?.trim()?.takeIf { it.isNotEmpty() },
            tags["addr:district"]?.trim()?.takeIf { it.isNotEmpty() }
                ?: tags["addr:suburb"]?.trim()?.takeIf { it.isNotEmpty() },
            tags["addr:street"]?.trim()?.takeIf { it.isNotEmpty() },
            tags["addr:housenumber"]?.trim()?.takeIf { it.isNotEmpty() }?.let { num ->
                if (num.endsWith("號")) num else "${num}號"
            },
        )
        return parts.takeIf { it.isNotEmpty() }?.joinToString("")
    }

    private fun haversineMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Int {
        val earthRadiusMeters = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (earthRadiusMeters * c).toInt()
    }

    private fun logWarn(message: String) {
        try {
            Log.w(TAG, message)
        } catch (_: RuntimeException) {
            // Ignore in plain JVM tests where android.util.Log is unmocked
        }
    }
}
