package com.example.data.nearby

import com.example.data.model.NearbyStore
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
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
 * 透過 OpenStreetMap Nominatim（地址地理編碼）與 Overpass API（附近便利商店與超市查詢）
 * 查詢真實門市資料，不需 API Key，依 OSM 使用規範帶入明確 User-Agent。
 */
class OsmStoreRepository {
    companion object {
        private const val USER_AGENT = "MilkWeeklyApp/1.0 (Android; com.milkweekly.app; Taiwan Milk Weekly Helper)"
        private const val NOMINATIM_BASE = "https://nominatim.openstreetmap.org/search"
        private val OVERPASS_ENDPOINTS = listOf(
            OverpassEndpoint("overpass-api.de", "https://overpass-api.de/api/interpreter"),
            OverpassEndpoint("overpass.private.coffee", "https://overpass.private.coffee/api/interpreter"),
            OverpassEndpoint("lz4.overpass-api.de", "https://lz4.overpass-api.de/api/interpreter"),
            OverpassEndpoint("overpass.kumi.systems", "https://overpass.kumi.systems/api/interpreter"),
        )
        const val DEFAULT_SEARCH_RADIUS_METERS = 1500
        const val EXPANDED_SEARCH_RADIUS_METERS = 3000
    }

    private data class OverpassEndpoint(
        val label: String,
        val url: String,
    )

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun geocodeAddress(query: String): Result<GeocodedLocation> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("請輸入地點或地址"))
        }

        val url = NOMINATIM_BASE.toHttpUrl().newBuilder()
            .addQueryParameter("q", trimmed)
            .addQueryParameter("format", "jsonv2")
            .addQueryParameter("limit", "5")
            .addQueryParameter("countrycodes", "tw")
            .addQueryParameter("addressdetails", "1")
            .build()

        var lastError: Throwable? = null
        repeat(2) { attempt ->
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .header("Accept-Language", "zh-TW,zh;q=0.9,en;q=0.8")
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    val code = response.code
                    val body = response.body?.string().orEmpty().trim()
                    if (!response.isSuccessful) {
                        val reason = when (code) {
                            429 -> "Nominatim 請求過於頻繁（HTTP 429），請稍候數秒再重試"
                            503, 504 -> "Nominatim 服務暫時忙碌或逾時（HTTP $code），請稍後重試"
                            else -> "Nominatim 地點查詢失敗（HTTP $code）"
                        }
                        lastError = IOException(reason)
                        if (attempt == 0 && (code == 429 || code >= 500)) {
                            delay(1000)
                            return@repeat
                        }
                        return@withContext Result.failure(lastError!!)
                    }

                    if (!body.startsWith("[")) {
                        return@withContext Result.failure(
                            IOException("Nominatim 回傳格式異常（HTTP $code，非 JSON 陣列），請稍後重試"),
                        )
                    }

                    val arr = JSONArray(body)
                    if (arr.length() == 0) {
                        return@withContext Result.failure(
                            NoSuchElementException("無結果：在臺灣找不到「$trimmed」對應地點，請改輸入完整地名或地址（例如：台北車站、Taipei、信義區市府路）"),
                        )
                    }

                    val best = selectBestNominatimResult(arr)
                    val lat = best.optString("lat").toDoubleOrNull()
                    val lon = best.optString("lon").toDoubleOrNull()
                    val displayName = best.optString("display_name").ifBlank { trimmed }
                    if (lat == null || lon == null) {
                        return@withContext Result.failure(IOException("Nominatim 座標解析失敗，請重試"))
                    }
                    return@withContext Result.success(GeocodedLocation(lat, lon, displayName))
                }
            } catch (e: SocketTimeoutException) {
                lastError = IOException("Nominatim 地點查詢逾時（超過 30 秒），請檢查網路後重試", e)
                if (attempt == 0) delay(800)
            } catch (e: UnknownHostException) {
                return@withContext Result.failure(
                    IOException("無法解析 Nominatim 網域，請確認裝置網路連線正常後重試", e),
                )
            } catch (e: IOException) {
                lastError = IOException("Nominatim 網路連線失敗（${e.message ?: "IOException"}），請重試", e)
                if (attempt == 0) delay(800)
            } catch (e: JSONException) {
                return@withContext Result.failure(
                    IOException("Nominatim JSON 解析失敗（${e.message ?: "格式錯誤"}），請稍後重試", e),
                )
            } catch (e: Exception) {
                lastError = IOException("地點查詢發生未預期錯誤（${e.javaClass.simpleName}: ${e.message ?: "無詳細訊息"}）", e)
            }
        }

        Result.failure(lastError ?: IOException("Nominatim 地點查詢失敗，請重試"))
    }

    /**
     * 優先選擇城市/行政區/車站/地標結果，避免同名小道路排在前面。
     */
    private fun selectBestNominatimResult(arr: JSONArray): JSONObject {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val lat = obj.optString("lat").toDoubleOrNull()
            val lon = obj.optString("lon").toDoubleOrNull()
            if (lat != null && lon != null) return obj
        }
        return arr.getJSONObject(0)
    }

    suspend fun findNearbyOfficialStores(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int = DEFAULT_SEARCH_RADIUS_METERS,
    ): Result<List<NearbyStore>> = withContext(Dispatchers.IO) {
        val firstAttempt = queryOverpassAcrossEndpoints(latitude, longitude, radiusMeters)
        if (firstAttempt.isSuccess) {
            val stores = firstAttempt.getOrDefault(emptyList())
            if (stores.isNotEmpty() || radiusMeters >= EXPANDED_SEARCH_RADIUS_METERS) {
                return@withContext firstAttempt
            }
            // 若 1.5 公里內無七大通路門市，自動擴大至 3 公里重查一次
            val expanded = queryOverpassAcrossEndpoints(latitude, longitude, EXPANDED_SEARCH_RADIUS_METERS)
            return@withContext if (expanded.isSuccess) expanded else firstAttempt
        }
        firstAttempt
    }

    private suspend fun queryOverpassAcrossEndpoints(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
    ): Result<List<NearbyStore>> {
        val query = buildOverpassQuery(latitude, longitude, radiusMeters)
        val failureDetails = mutableListOf<String>()

        for (endpoint in OVERPASS_ENDPOINTS) {
            // 每個節點最多嘗試 2 次（遇到 429/504/逾時會先短暫重試再切換備援）
            var shouldRetryCurrent = false
            for (attempt in 0..1) {
                if (attempt == 1 && !shouldRetryCurrent) break
                if (attempt == 1) delay(900)
                shouldRetryCurrent = false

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

                    client.newCall(request).execute().use { response ->
                        val code = response.code
                        val raw = response.body?.string().orEmpty().trim()
                        if (!response.isSuccessful) {
                            val detail = "${endpoint.label}: HTTP $code"
                            if (attempt == 0 && (code == 429 || code == 503 || code == 504)) {
                                shouldRetryCurrent = true
                            } else {
                                failureDetails += detail
                            }
                            return@use
                        }

                        if (!raw.startsWith("{")) {
                            failureDetails += "${endpoint.label}: 回傳非 JSON 內容（HTTP $code）"
                            return@use
                        }

                        val parseResult = parseOverpassJsonStrict(raw, latitude, longitude)
                        parseResult.fold(
                            onSuccess = { stores ->
                                return Result.success(stores)
                            },
                            onFailure = { parseErr ->
                                failureDetails += "${endpoint.label}: ${parseErr.message ?: "解析失敗"}"
                            },
                        )
                    }
                } catch (e: SocketTimeoutException) {
                    if (attempt == 0) {
                        shouldRetryCurrent = true
                    } else {
                        failureDetails += "${endpoint.label}: 連線逾時（超過 30 秒）"
                    }
                } catch (e: UnknownHostException) {
                    failureDetails += "${endpoint.label}: 無法解析網域"
                } catch (e: IOException) {
                    failureDetails += "${endpoint.label}: 網路錯誤（${e.message ?: "IOException"}）"
                } catch (e: Exception) {
                    failureDetails += "${endpoint.label}: ${e.javaClass.simpleName}（${e.message ?: "未知錯誤"}）"
                }
            }
        }

        val detailSummary = failureDetails.distinct().joinToString("；")
        val finalMessage = if (detailSummary.isNotBlank()) {
            "所有 OpenStreetMap Overpass 查詢節點均未成功（$detailSummary）。請確認網路連線正常後點選重試。"
        } else {
            "OpenStreetMap Overpass 查詢失敗，請確認網路連線後重試。"
        }
        return Result.failure(IOException(finalMessage))
    }

    internal fun buildOverpassQuery(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
    ): String = """
        [out:json][timeout:30];
        (
          node["shop"="convenience"](around:$radiusMeters,$latitude,$longitude);
          way["shop"="convenience"](around:$radiusMeters,$latitude,$longitude);
          node["shop"="supermarket"](around:$radiusMeters,$latitude,$longitude);
          way["shop"="supermarket"](around:$radiusMeters,$latitude,$longitude);
        );
        out center tags;
    """.trimIndent()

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
                val msg = if (remark.isNotEmpty()) "Overpass 回應錯誤：$remark" else "Overpass 回應缺少 elements 欄位"
                return Result.failure(IOException(msg))
            }
            if (elements.length() == 0 && remark.isNotEmpty()) {
                return Result.failure(IOException("Overpass 查詢逾時或受限：$remark"))
            }

            val results = mutableListOf<NearbyStore>()
            val seenIds = hashSetOf<String>()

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
                if (!seenIds.add(uniqueId)) continue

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

            Result.success(results.sortedBy { it.distanceMeters })
        } catch (e: JSONException) {
            Result.failure(IOException("JSON 解析失敗（${e.message ?: "格式錯誤"}）", e))
        }
    }

    /**
     * 僅從 OSM 真實 addr:* 欄位組合地址；若無資料回傳 null，絕不編造地址。
     */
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
}
