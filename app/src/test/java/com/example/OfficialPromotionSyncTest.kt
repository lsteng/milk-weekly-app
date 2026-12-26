package com.example

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.catalog.OfficialPromotionParser
import com.example.data.catalog.OfficialPromotionSyncRepository
import com.example.util.WeekWindow
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfficialPromotionSyncTest {

    private val sampleWeek = WeekWindow(
        weekStartIso = "2026-12-21",
        weekEndIso = "2026-12-27",
        displayRange = "12/21 (一) ～ 12/27 (日)",
        shortRange = "2026/12/21 - 12/27",
        todayIso = "2026-12-25",
        remainingDaysInclusive = 3,
        daysAfterToday = 2,
        dayOfWeekLabel = "週五",
    )

    @Test
    fun `parseAnnouncementsJson handles real official schema without fabricating bonus quota`() {
        val officialFixture = """
            [
              {
                "id": 29,
                "publish_date": "2026-12-24",
                "title": "「全勤月月抽」11月全勤獎得獎公告",
                "file_url": "announcements/sample1.pdf",
                "original_filename": "winner.pdf",
                "sort_order": 0,
                "is_active": 1
              },
              {
                "id": 22,
                "publish_date": "2026-05-29",
                "title": "世界乳品日加碼領！\r\n當週加發1瓶 學童可領2瓶鮮奶補充營養",
                "file_url": "announcements/sample2.pdf",
                "original_filename": "bonus.pdf",
                "sort_order": 0,
                "is_active": 1
              },
              {
                "id": 24,
                "publish_date": "2026-07-31",
                "title": "實施計畫_",
                "file_url": "announcements/plan.pdf",
                "original_filename": "plan.pdf",
                "sort_order": 0,
                "is_active": 1
              },
              {
                "id": 99,
                "publish_date": "2026-12-25",
                "title": "已下架加碼測試",
                "file_url": null,
                "is_active": 0
              }
            ]
        """.trimIndent()

        val result = OfficialPromotionParser.parseAnnouncementsJson(
            rawJson = officialFixture,
            checkedDateLabel = "2026-12-25",
            checkedAtMillis = 1_798_200_000_000L,
        )

        assertTrue(result.isSuccess)
        val snapshot = result.getOrThrow()
        assertFalse(snapshot.hasStructuredBonusSchema)
        assertNull(snapshot.structuredBonus)
        assertNull(snapshot.activeStructuredBonusForWeek(sampleWeek))
        assertEquals(1, snapshot.weeklyQuotaForWeek(sampleWeek))
        assertEquals(3, snapshot.totalAnnouncementCount)
        assertEquals("2026-12-24", snapshot.latestAnnouncement?.publishDateIso)

        val recentNotice = snapshot.recentPromotionNoticeForWeek(sampleWeek)
        assertNotNull(recentNotice)
        assertEquals(29, recentNotice?.id)
        assertTrue(recentNotice?.title.orEmpty().contains("全勤月月抽"))
    }

    @Test
    fun `parseAnnouncementsJson activates structured bonus only when official fields exist and overlap week`() {
        val structuredFixture = """
            [
              {
                "id": 50,
                "publish_date": "2026-12-20",
                "title": "世界乳品日加碼週",
                "start_date": "2026-12-21",
                "end_date": "2026-12-27",
                "bottles_per_week": 2,
                "file_url": "announcements/world_milk_day.pdf",
                "is_active": 1
              }
            ]
        """.trimIndent()

        val snapshot = OfficialPromotionParser.parseAnnouncementsJson(
            rawJson = structuredFixture,
            checkedDateLabel = "2026-12-25",
            checkedAtMillis = 1_798_200_000_000L,
        ).getOrThrow()

        assertTrue(snapshot.hasStructuredBonusSchema)
        assertNotNull(snapshot.activeStructuredBonusForWeek(sampleWeek))
        assertEquals(2, snapshot.weeklyQuotaForWeek(sampleWeek))

        val otherWeek = sampleWeek.copy(
            weekStartIso = "2026-12-28",
            weekEndIso = "2027-01-03",
            todayIso = "2026-12-29",
        )
        assertNull(snapshot.activeStructuredBonusForWeek(otherWeek))
        assertEquals(1, snapshot.weeklyQuotaForWeek(otherWeek))
    }

    @Test
    fun `parseAnnouncementsJson rejects non-json html and empty list`() {
        val htmlResult = OfficialPromotionParser.parseAnnouncementsJson(
            rawJson = "<html><body>Maintenance</body></html>",
            checkedDateLabel = "2026-12-25",
            checkedAtMillis = 1_798_200_000_000L,
        )
        assertTrue(htmlResult.isFailure)

        val emptyResult = OfficialPromotionParser.parseAnnouncementsJson(
            rawJson = "[]",
            checkedDateLabel = "2026-12-25",
            checkedAtMillis = 1_798_200_000_000L,
        )
        assertTrue(emptyResult.isFailure)
    }

    @Test
    fun `promotion repository persists and reloads cached check snapshot safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cacheFile = File(context.filesDir, "official_promotion_cache.json")
        cacheFile.delete()

        val repo = OfficialPromotionSyncRepository(context, clock = { 1_798_200_000_000L })
        assertFalse(repo.loadCachedOrEmpty().hasEverChecked)
        assertTrue(repo.shouldAutoSync(repo.loadCachedOrEmpty()))

        val rawJson = """
            [
              {
                "id": 29,
                "publish_date": "2026-12-24",
                "title": "「全勤月月抽」11月全勤獎得獎公告",
                "file_url": "announcements/sample.pdf",
                "is_active": 1
              }
            ]
        """.trimIndent()
        repo.persistCacheSafely(
            checkedAtMillis = 1_798_200_000_000L,
            checkedDateLabel = "2026-12-25",
            rawAnnouncementsJson = rawJson,
        )

        val loaded = repo.loadCachedOrEmpty()
        assertTrue(loaded.hasEverChecked)
        assertTrue(loaded.isFromCache)
        assertEquals("2026-12-25", loaded.checkedDateLabel)
        assertEquals(1, loaded.totalAnnouncementCount)
        assertFalse(repo.shouldAutoSync(loaded, nowMillis = 1_798_200_000_000L + 60_000L))
        assertTrue(
            repo.shouldAutoSync(
                loaded,
                nowMillis = 1_798_200_000_000L + OfficialPromotionSyncRepository.AUTO_SYNC_INTERVAL_MILLIS,
            ),
        )
    }

    @Test
    fun `monochrome milk bottle notification icon and cow moo sound channel load cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val drawable = ContextCompat.getDrawable(context, R.drawable.ic_stat_milk_bottle)
        assertNotNull(drawable)

        val rawBytes = context.resources.openRawResource(R.raw.milk_cow_moo).use { it.readBytes() }
        assertEquals(33008, rawBytes.size)

        com.example.reminder.ReminderScheduler.ensureNotificationChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val channel = manager.getNotificationChannel(com.example.reminder.ReminderScheduler.CHANNEL_ID)
        assertNotNull(channel)
        assertEquals(
            com.example.reminder.ReminderScheduler.getNotificationSoundUri(context),
            channel?.sound,
        )
    }

    @Test
    fun `pendingPromotionAlertForWeek detects structured bonus and deduplicates once notified`() {
        val structuredFixture = """
            [
              {
                "id": 50,
                "publish_date": "2026-12-20",
                "title": "世界乳品日加碼週",
                "start_date": "2026-12-21",
                "end_date": "2026-12-27",
                "bottles_per_week": 2,
                "file_url": "announcements/world_milk_day.pdf",
                "is_active": 1
              }
            ]
        """.trimIndent()

        val snapshot = OfficialPromotionParser.parseAnnouncementsJson(
            rawJson = structuredFixture,
            checkedDateLabel = "2026-12-25",
            checkedAtMillis = 1_798_200_000_000L,
        ).getOrThrow()

        val firstAlert = snapshot.pendingPromotionAlertForWeek(sampleWeek, lastNotifiedKey = "")
        assertNotNull(firstAlert)
        assertTrue(firstAlert!!.title.contains("加碼週"))
        assertTrue(firstAlert.body.contains("2 瓶"))

        // Same announcement key should not notify again
        val duplicateAlert = snapshot.pendingPromotionAlertForWeek(
            sampleWeek,
            lastNotifiedKey = firstAlert.dedupeKey,
        )
        assertNull(duplicateAlert)
    }

    @Test
    fun `pendingPromotionAlertForWeek detects recent promotion announcement and deduplicates`() {
        val officialFixture = """
            [
              {
                "id": 29,
                "publish_date": "2026-12-24",
                "title": "「全勤月月抽」11月全勤獎得獎公告",
                "file_url": "announcements/sample1.pdf",
                "is_active": 1
              }
            ]
        """.trimIndent()

        val snapshot = OfficialPromotionParser.parseAnnouncementsJson(
            rawJson = officialFixture,
            checkedDateLabel = "2026-12-25",
            checkedAtMillis = 1_798_200_000_000L,
        ).getOrThrow()

        val alert = snapshot.pendingPromotionAlertForWeek(sampleWeek, lastNotifiedKey = "")
        assertNotNull(alert)
        assertTrue(alert!!.body.contains("全勤月月抽"))
        assertNull(snapshot.pendingPromotionAlertForWeek(sampleWeek, lastNotifiedKey = alert.dedupeKey))
    }

    @Test
    fun `computeNextDailyPromotionCheckMillis schedules 0930 today or tomorrow in Taipei time`() {
        val morning = com.example.util.TaipeiDateUtil.nowCalendar().apply {
            set(2026, java.util.Calendar.DECEMBER, 25, 8, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val morningTrigger = com.example.reminder.ReminderScheduler.computeNextDailyPromotionCheckMillis(morning)
        val morningResult = com.example.util.TaipeiDateUtil.nowCalendar().apply {
            timeInMillis = morningTrigger
        }
        assertEquals(25, morningResult.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(9, morningResult.get(java.util.Calendar.HOUR_OF_DAY))
        assertEquals(30, morningResult.get(java.util.Calendar.MINUTE))

        val afternoon = com.example.util.TaipeiDateUtil.nowCalendar().apply {
            set(2026, java.util.Calendar.DECEMBER, 25, 14, 15, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val afternoonTrigger = com.example.reminder.ReminderScheduler.computeNextDailyPromotionCheckMillis(afternoon)
        val afternoonResult = com.example.util.TaipeiDateUtil.nowCalendar().apply {
            timeInMillis = afternoonTrigger
        }
        assertEquals(26, afternoonResult.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(9, afternoonResult.get(java.util.Calendar.HOUR_OF_DAY))
        assertEquals(30, afternoonResult.get(java.util.Calendar.MINUTE))
    }

    @Test
    fun `promotion keywords recognize milk day, continuation, lottery trio, and CooC AI tasks without treating old history as active`() {
        val recentAndHistoricalFixture = """
            [
              {
                "id": 101,
                "publish_date": "2026-12-23",
                "title": "臺北市鮮奶週報2.0 酷AI課程包自主學習暨百萬人次達標抽獎三重奏",
                "file_url": "announcements/cooc_ai.pdf",
                "is_active": 1
              },
              {
                "id": 102,
                "publish_date": "2026-09-28",
                "title": "9/30 世界學校乳品日加碼領！當週可領2瓶",
                "file_url": "announcements/school_milk_day.pdf",
                "is_active": 1
              },
              {
                "id": 103,
                "publish_date": "2026-06-15",
                "title": "寒暑假全年無休，6月畢業生持原卡續領至8/30",
                "file_url": "announcements/summer_grad.pdf",
                "is_active": 1
              }
            ]
        """.trimIndent()

        val snapshot = OfficialPromotionParser.parseAnnouncementsJson(
            rawJson = recentAndHistoricalFixture,
            checkedDateLabel = "2026-12-25",
            checkedAtMillis = 1_798_200_000_000L,
        ).getOrThrow()

        // All 3 titles are classified as promotion/activity announcements
        assertEquals(3, snapshot.recentPromotionAnnouncements.size)
        assertTrue(OfficialPromotionParser.isBonusMilkTitle("9/30 世界學校乳品日加碼領"))
        assertTrue(OfficialPromotionParser.isContinuationTitle("寒暑假全年無休，畢業生持原卡續領至8/30"))
        assertTrue(OfficialPromotionParser.isPromotionOrBonusTitle("週週喝、月月抽 抽獎三重奏 酷AI 自主學習"))

        // Only the recent announcement triggers an alert; old May/June/Sept history never alters current quota
        assertEquals(1, snapshot.weeklyQuotaForWeek(sampleWeek))
        val alert = snapshot.pendingPromotionAlertForWeek(sampleWeek, lastNotifiedKey = "")
        assertNotNull(alert)
        assertEquals("announcement:101:2026-12-23", alert?.dedupeKey)

        // When only historical announcements exist, no alert is triggered and quota stays 1
        val historyOnlyFixture = """
            [
              {
                "id": 102,
                "publish_date": "2026-09-28",
                "title": "9/30 世界學校乳品日加碼領！當週可領2瓶",
                "file_url": "announcements/school_milk_day.pdf",
                "is_active": 1
              },
              {
                "id": 103,
                "publish_date": "2026-06-15",
                "title": "寒暑假全年無休，6月畢業生持原卡續領至8/30",
                "file_url": "announcements/summer_grad.pdf",
                "is_active": 1
              }
            ]
        """.trimIndent()

        val historyOnly = OfficialPromotionParser.parseAnnouncementsJson(
            rawJson = historyOnlyFixture,
            checkedDateLabel = "2026-12-25",
            checkedAtMillis = 1_798_200_000_000L,
        ).getOrThrow()

        assertNull(historyOnly.recentPromotionNoticeForWeek(sampleWeek))
        assertNull(historyOnly.pendingPromotionAlertForWeek(sampleWeek, lastNotifiedKey = ""))
        assertEquals(1, historyOnly.weeklyQuotaForWeek(sampleWeek))
    }
}
