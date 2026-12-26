package com.example.data.catalog

import android.content.Context
import android.util.Log
import com.example.util.TaipeiDateUtil
import com.example.util.WeekWindow
import java.io.File
import java.io.IOException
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
 * 單筆臺北市鮮奶週報官方公告（來源：https://milk.tp.edu.tw/api/announcements）。
 */
data class OfficialAnnouncementItem(
    val id: Int,
    val publishDateIso: String,
    val title: String,
    val detailUrl: String,
    val isBonusOrPromotion: Boolean,
)

/**
 * 若未來官網 API 實際提供結構化加碼週欄位（起訖日期與每週瓶數），才建立此物件。
 * 絕不由非結構化標題臆測或編造活動期間與瓶數。
 */
data class StructuredOfficialBonus(
    val title: String,
    val startDateIso: String,
    val endDateIso: String,
    val bottlesPerWeek: Int,
    val sourceUrl: String,
)

/**
 * 官網優惠活動／加碼週檢查結果快照（可來自即時查詢或上次成功快取）。
 */
data class OfficialPromotionSnapshot(
    val checkedAtMillis: Long? = null,
    val checkedDateLabel: String? = null,
    val hasStructuredBonusSchema: Boolean = false,
    val structuredBonus: StructuredOfficialBonus? = null,
    val recentPromotionAnnouncements: List<OfficialAnnouncementItem> = emptyList(),
    val latestAnnouncement: OfficialAnnouncementItem? = null,
    val totalAnnouncementCount: Int = 0,
    val isFromCache: Boolean = false,
) {
    val hasEverChecked: Boolean
        get() = checkedAtMillis != null && !checkedDateLabel.isNullOrBlank()

    /**
     * 僅當官網實際提供有效結構化加碼週欄位且與本週重疊時回傳；否則回傳 null（不編造額度）。
     */
    fun activeStructuredBonusForWeek(weekWindow: WeekWindow): StructuredOfficialBonus? {
        val bonus = structuredBonus ?: return null
        if (!hasStructuredBonusSchema || bonus.bottlesPerWeek <= 1) return null
        return if (
            TaipeiDateUtil.isBonusActiveForWeek(
                weekWindow = weekWindow,
                startIso = bonus.startDateIso,
                endIso = bonus.endDateIso,
            )
        ) {
            bonus
        } else {
            null
        }
    }

    /**
     * 本週每人可兌換瓶數：無結構化官方加碼週資料時一律維持標準 1 瓶，絕不編造。
     */
    fun weeklyQuotaForWeek(weekWindow: WeekWindow): Int {
        return activeStructuredBonusForWeek(weekWindow)?.bottlesPerWeek?.coerceIn(1, 7) ?: 1
    }

    /**
     * 檢查最近 [lookbackDays] 天內官網是否發布過含加碼／抽獎／優惠／活動關鍵字之公開公告，
     * 供首頁與自動提醒使用（無結構化加碼欄位時不更動每週瓶數額度）。
     */
    fun recentPromotionNoticeForWeek(
        weekWindow: WeekWindow,
        lookbackDays: Int = DEFAULT_RECENT_LOOKBACK_DAYS,
    ): OfficialAnnouncementItem? {
        val todayCal = TaipeiDateUtil.parseIsoDate(weekWindow.todayIso) ?: return null
        val todayMs = todayCal.timeInMillis
        val maxAgeMs = lookbackDays.toLong() * 24L * 60L * 60L * 1000L
        return recentPromotionAnnouncements.firstOrNull { item ->
            val pubCal = TaipeiDateUtil.parseIsoDate(item.publishDateIso) ?: return@firstOrNull false
            val diffMs = todayMs - pubCal.timeInMillis
            diffMs in (-3L * 24L * 60L * 60L * 1000L)..maxAgeMs
        }
    }

    /**
     * 判斷本週是否有應自動推播之官網加碼／活動提醒，並以穩定鍵值避免重複提醒同一筆公告。
     */
    fun pendingPromotionAlertForWeek(
        weekWindow: WeekWindow,
        lastNotifiedKey: String,
    ): PendingPromotionAlert? {
        activeStructuredBonusForWeek(weekWindow)?.let { bonus ->
            val key = "structured:${bonus.startDateIso}:${bonus.endDateIso}:${bonus.bottlesPerWeek}"
            if (key == lastNotifiedKey) return null
            return PendingPromotionAlert(
                dedupeKey = key,
                title = "鮮奶週報加碼週提醒",
                body = "官網公告「${bonus.title}」（${bonus.startDateIso}～${bonus.endDateIso}），每人每週可兌換 ${bonus.bottlesPerWeek} 瓶。",
            )
        }

        val recent = recentPromotionNoticeForWeek(weekWindow) ?: return null
        val key = "announcement:${recent.id}:${recent.publishDateIso}"
        if (key == lastNotifiedKey) return null
        val alertTitle = when {
            OfficialPromotionParser.isBonusMilkTitle(recent.title) -> "鮮奶週報加碼活動提醒"
            OfficialPromotionParser.isContinuationTitle(recent.title) -> "鮮奶週報續領公告提醒"
            else -> "鮮奶週報官網活動提醒"
        }
        return PendingPromotionAlert(
            dedupeKey = key,
            title = alertTitle,
            body = "官網於 ${recent.publishDateIso} 發布「${recent.title}」，請開啟 App 查看詳情。",
        )
    }

    companion object {
        const val DEFAULT_RECENT_LOOKBACK_DAYS = 14

        fun empty(): OfficialPromotionSnapshot = OfficialPromotionSnapshot()
    }
}

data class PendingPromotionAlert(
    val dedupeKey: String,
    val title: String,
    val body: String,
)

sealed interface PromotionSyncOutcome {
    data class Updated(val snapshot: OfficialPromotionSnapshot) : PromotionSyncOutcome
    data class FallbackRetained(
        val snapshot: OfficialPromotionSnapshot,
        val userMessage: String,
        val debugReason: String,
    ) : PromotionSyncOutcome
}

/**
 * 解析臺北市鮮奶週報官網公開公告 API（https://milk.tp.edu.tw/api/announcements）：
 * - 實測確認 `/api/channel-data` 僅含通路與商品資料，無活動／加碼欄位；
 * - `/api/announcements` 僅含 id、publish_date、title、file_url、original_filename、is_active 等欄位，
 *   目前無結構化加碼週起訖日與每週瓶數欄位。
 * - 解析器同時相容未來若官網新增結構化欄位（start_date / end_date / bottles_per_week）時自動辨識；
 *   未提供時誠實標記 `hasStructuredBonusSchema = false`，保留真實公告標題與官網連結，不編造活動。
 */
object OfficialPromotionParser {
    // 參考臺北市鮮奶週報常見活動類型作為公告標題關鍵字過濾依據（僅用於辨識近期官網新公告，不將歷史紀錄視為現行活動）
    private val BONUS_MILK_KEYWORDS = listOf(
        "加碼",
        "加發",
        "加贈",
        "2瓶",
        "兩瓶",
        "世界乳品日",
        "學校乳品日",
        "乳品日",
    )

    private val CONTINUATION_KEYWORDS = listOf(
        "續領",
        "寒暑假",
        "全年無休",
        "畢業生",
    )

    private val CAMPAIGN_AND_LOTTERY_KEYWORDS = listOf(
        "抽獎",
        "月月抽",
        "週週喝",
        "三重奏",
        "達標",
        "百萬人次",
        "全勤",
        "酷AI",
        "自主學習",
        "優惠",
        "贈送",
        "活動",
    )

    private val PROMO_KEYWORDS = BONUS_MILK_KEYWORDS + CONTINUATION_KEYWORDS + CAMPAIGN_AND_LOTTERY_KEYWORDS

    private val WHITESPACE_REGEX = Regex("""\s+""")

    fun parseAnnouncementsJson(
        rawJson: String,
        checkedDateLabel: String,
        checkedAtMillis: Long,
        isFromCache: Boolean = false,
    ): Result<OfficialPromotionSnapshot> {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("[")) {
            return Result.failure(IllegalArgumentException("官網公告回應非 JSON 陣列格式"))
        }

        return try {
            val array = JSONArray(trimmed)
            val activeItems = mutableListOf<OfficialAnnouncementItem>()
            var parsedStructuredBonus: StructuredOfficialBonus? = null

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                if (obj.has("is_active") && obj.optInt("is_active", 1) == 0) {
                    continue
                }

                val id = obj.optInt("id", i + 1)
                val publishDate = obj.optString("publish_date", "").trim()
                val rawTitle = obj.optString("title", "").trim()
                val cleanTitle = WHITESPACE_REGEX.replace(rawTitle, " ").trim()
                if (cleanTitle.isEmpty()) continue

                val fileUrl = if (obj.isNull("file_url")) "" else obj.optString("file_url", "").trim()
                val detailUrl = if (fileUrl.isNotEmpty() && id > 0) {
                    "${OfficialCatalogParser.OFFICIAL_ORIGIN}/api/announcements/$id/download"
                } else {
                    OfficialCatalog.OFFICIAL_ANNOUNCEMENTS_URL
                }

                val isPromo = isPromotionOrBonusTitle(cleanTitle)
                activeItems += OfficialAnnouncementItem(
                    id = id,
                    publishDateIso = publishDate,
                    title = cleanTitle,
                    detailUrl = detailUrl,
                    isBonusOrPromotion = isPromo,
                )

                // 若官網未來新增明確結構化加碼週欄位，於此驗證讀取（不臆測、不硬湊）
                if (parsedStructuredBonus == null) {
                    parsedStructuredBonus = extractStructuredBonusIfPresent(obj, cleanTitle, detailUrl)
                }
            }

            if (activeItems.isEmpty()) {
                return Result.failure(IllegalStateException("官網公告清單為空"))
            }

            // 依公告日期新到舊排序（日期相同時依 id 新到舊）
            val sorted = activeItems.sortedWith(
                compareByDescending<OfficialAnnouncementItem> { it.publishDateIso }
                    .thenByDescending { it.id },
            )

            val promoItems = sorted.filter { it.isBonusOrPromotion }.take(5)

            Result.success(
                OfficialPromotionSnapshot(
                    checkedAtMillis = checkedAtMillis,
                    checkedDateLabel = checkedDateLabel,
                    hasStructuredBonusSchema = parsedStructuredBonus != null,
                    structuredBonus = parsedStructuredBonus,
                    recentPromotionAnnouncements = promoItems,
                    latestAnnouncement = sorted.firstOrNull(),
                    totalAnnouncementCount = sorted.size,
                    isFromCache = isFromCache,
                ),
            )
        } catch (e: JSONException) {
            Result.failure(IllegalArgumentException("官網公告 JSON 解析失敗：${e.message}", e))
        }
    }

    internal fun isPromotionOrBonusTitle(title: String): Boolean {
        return PROMO_KEYWORDS.any { kw -> title.contains(kw, ignoreCase = true) }
    }

    internal fun isBonusMilkTitle(title: String): Boolean {
        return BONUS_MILK_KEYWORDS.any { kw -> title.contains(kw, ignoreCase = true) }
    }

    internal fun isContinuationTitle(title: String): Boolean {
        return CONTINUATION_KEYWORDS.any { kw -> title.contains(kw, ignoreCase = true) }
    }

    private fun extractStructuredBonusIfPresent(
        obj: JSONObject,
        fallbackTitle: String,
        sourceUrl: String,
    ): StructuredOfficialBonus? {
        val startIso = listOf("bonus_start_date", "start_date", "event_start_date")
            .firstNotNullOfOrNull { key -> obj.optString(key, "").trim().takeIf { it.isNotEmpty() } }
            ?: return null
        val endIso = listOf("bonus_end_date", "end_date", "event_end_date")
            .firstNotNullOfOrNull { key -> obj.optString(key, "").trim().takeIf { it.isNotEmpty() } }
            ?: return null
        val bottles = listOf("bottles_per_week", "bonus_bottles", "weekly_quota")
            .firstNotNullOfOrNull { key -> if (obj.has(key)) obj.optInt(key, -1).takeIf { it in 2..7 } else null }
            ?: return null

        val startCal = TaipeiDateUtil.parseIsoDate(startIso) ?: return null
        val endCal = TaipeiDateUtil.parseIsoDate(endIso) ?: return null
        if (endCal.before(startCal)) return null

        val title = obj.optString("bonus_title", "").trim().ifEmpty { fallbackTitle }
        return StructuredOfficialBonus(
            title = title,
            startDateIso = startIso,
            endDateIso = endIso,
            bottlesPerWeek = bottles,
            sourceUrl = sourceUrl,
        )
    }
}

/**
 * 負責自動檢查官網公開活動／公告並持久化上次成功結果：
 * - 啟動超過 24 小時或使用者手動點選「重新檢查官網」時發送單次唯讀請求
 * - 失敗或格式異常時保留上次快取結果並降級顯示官網連結，不編造任何活動或瓶數
 */
class OfficialPromotionSyncRepository(
    context: Context,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    companion object {
        private const val TAG = "OfficialPromoSync"
        private const val CACHE_FILE_NAME = "official_promotion_cache.json"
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

    fun loadCachedOrEmpty(): OfficialPromotionSnapshot {
        if (!cacheFile.exists()) return OfficialPromotionSnapshot.empty()
        return try {
            val wrapper = JSONObject(cacheFile.readText(Charsets.UTF_8))
            val checkedAt = wrapper.optLong("checkedAtMillis", 0L)
            val checkedDate = wrapper.optString("checkedDateLabel", "").trim()
            val rawJson = wrapper.optString("rawAnnouncementsJson", "")
            if (checkedAt <= 0L || checkedDate.isEmpty() || rawJson.isBlank()) {
                return OfficialPromotionSnapshot.empty()
            }
            OfficialPromotionParser.parseAnnouncementsJson(
                rawJson = rawJson,
                checkedDateLabel = checkedDate,
                checkedAtMillis = checkedAt,
                isFromCache = true,
            ).getOrElse { err ->
                logWarn("Cached promotion invalid: ${err.message}")
                OfficialPromotionSnapshot.empty()
            }
        } catch (e: Exception) {
            logWarn("Failed to read promotion cache: ${e.message}")
            OfficialPromotionSnapshot.empty()
        }
    }

    fun shouldAutoSync(snapshot: OfficialPromotionSnapshot, nowMillis: Long = clock()): Boolean {
        val checkedAt = snapshot.checkedAtMillis ?: return true
        return (nowMillis - checkedAt) >= AUTO_SYNC_INTERVAL_MILLIS
    }

    suspend fun syncFromOfficialSite(
        currentSnapshot: OfficialPromotionSnapshot,
    ): PromotionSyncOutcome = withContext(Dispatchers.IO) {
        val nowMillis = clock()
        val checkedDate = formatTaipeiIsoDate(nowMillis)

        val request = Request.Builder()
            .url(OfficialCatalog.OFFICIAL_ANNOUNCEMENTS_API_URL)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Referer", OfficialCatalog.OFFICIAL_ANNOUNCEMENTS_URL)
            .get()
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val code = response.code
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    logWarn("Official announcements HTTP $code")
                    return@withContext PromotionSyncOutcome.FallbackRetained(
                        snapshot = currentSnapshot,
                        userMessage = "暫無法連線官網公告，已保留上次查詢結果；請直接前往官網確認最新活動。",
                        debugReason = "HTTP $code",
                    )
                }

                val parsed = OfficialPromotionParser.parseAnnouncementsJson(
                    rawJson = body,
                    checkedDateLabel = checkedDate,
                    checkedAtMillis = nowMillis,
                    isFromCache = false,
                )

                parsed.fold(
                    onSuccess = { validSnapshot ->
                        persistCacheSafely(
                            checkedAtMillis = nowMillis,
                            checkedDateLabel = checkedDate,
                            rawAnnouncementsJson = body,
                        )
                        PromotionSyncOutcome.Updated(validSnapshot)
                    },
                    onFailure = { err ->
                        logWarn("Official announcements parse failed: ${err.message}")
                        PromotionSyncOutcome.FallbackRetained(
                            snapshot = currentSnapshot,
                            userMessage = "官網公告格式異常，已保留上次查詢結果；請直接前往官網確認。",
                            debugReason = err.message ?: "Parse failed",
                        )
                    },
                )
            }
        } catch (e: IOException) {
            logWarn("Official announcements network error: ${e.javaClass.simpleName}: ${e.message}")
            PromotionSyncOutcome.FallbackRetained(
                snapshot = currentSnapshot,
                userMessage = "暫無法連線官網公告，已保留上次查詢結果；請直接前往官網確認最新活動。",
                debugReason = "${e.javaClass.simpleName}: ${e.message}",
            )
        } catch (e: Exception) {
            logWarn("Official announcements unexpected error: ${e.javaClass.simpleName}: ${e.message}")
            PromotionSyncOutcome.FallbackRetained(
                snapshot = currentSnapshot,
                userMessage = "官網活動檢查未完成，已保留上次查詢結果。",
                debugReason = "${e.javaClass.simpleName}: ${e.message}",
            )
        }
    }

    internal fun persistCacheSafely(
        checkedAtMillis: Long,
        checkedDateLabel: String,
        rawAnnouncementsJson: String,
    ) {
        try {
            val wrapper = JSONObject().apply {
                put("checkedAtMillis", checkedAtMillis)
                put("checkedDateLabel", checkedDateLabel)
                put("rawAnnouncementsJson", rawAnnouncementsJson)
            }
            val tmpFile = File(cacheFile.parentFile, "$CACHE_FILE_NAME.tmp")
            tmpFile.writeText(wrapper.toString(), Charsets.UTF_8)
            if (!tmpFile.renameTo(cacheFile)) {
                cacheFile.writeText(wrapper.toString(), Charsets.UTF_8)
                tmpFile.delete()
            }
        } catch (e: Exception) {
            logWarn("Failed to persist promotion cache: ${e.message}")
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
