package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class WeekWindow(
    val weekStartIso: String, // 週一 yyyy-MM-dd
    val weekEndIso: String,   // 週日 yyyy-MM-dd
    val displayRange: String, // e.g., 12/21 (一) ～ 12/27 (日)
    val shortRange: String,   // e.g., 2026/12/21 - 12/27
    val todayIso: String,
    val remainingDaysInclusive: Int, // 含今日起至週日剩餘天數 (1..7)
    val daysAfterToday: Int,         // 今日之後尚有幾天 (0..6)
    val dayOfWeekLabel: String,      // 週一..週日
)

/**
 * 以臺北時區 (Asia/Taipei) 計算每週一 00:00 至週日 23:59 的兌換週期。
 * 採用 Calendar 以確保完全相容 minSdk 24 以上所有 Android 裝置。
 */
object TaipeiDateUtil {
    val taipeiTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Taipei")

    private fun isoFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = taipeiTimeZone
            isLenient = false
        }

    private fun slashDateFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy/MM/dd", Locale.US).apply {
            timeZone = taipeiTimeZone
        }

    private fun mdFormat(): SimpleDateFormat =
        SimpleDateFormat("M/d", Locale.TAIWAN).apply {
            timeZone = taipeiTimeZone
        }

    fun nowCalendar(): Calendar = Calendar.getInstance(taipeiTimeZone)

    fun todayIso(): String = isoFormat().format(nowCalendar().time)

    fun currentWeekWindow(reference: Calendar = nowCalendar()): WeekWindow {
        val cal = (reference.clone() as Calendar).apply {
            timeZone = taipeiTimeZone
        }
        val todayStr = isoFormat().format(cal.time)
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2, ..., Sat=7
        val daysFromMonday = if (dayOfWeek == Calendar.SUNDAY) 6 else dayOfWeek - Calendar.MONDAY
        val daysAfterToday = 6 - daysFromMonday
        val remainingInclusive = daysAfterToday + 1

        val mondayCal = (cal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, -daysFromMonday)
        }
        val sundayCal = (mondayCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, 6)
        }

        val monIso = isoFormat().format(mondayCal.time)
        val sunIso = isoFormat().format(sundayCal.time)
        val displayRange = "${mdFormat().format(mondayCal.time)} (一) ～ ${mdFormat().format(sundayCal.time)} (日)"
        val shortRange = "${slashDateFormat().format(mondayCal.time)} – ${mdFormat().format(sundayCal.time)}"

        val dayLabel = when (dayOfWeek) {
            Calendar.MONDAY -> "週一"
            Calendar.TUESDAY -> "週二"
            Calendar.WEDNESDAY -> "週三"
            Calendar.THURSDAY -> "週四"
            Calendar.FRIDAY -> "週五"
            Calendar.SATURDAY -> "週六"
            else -> "週日"
        }

        return WeekWindow(
            weekStartIso = monIso,
            weekEndIso = sunIso,
            displayRange = displayRange,
            shortRange = shortRange,
            todayIso = todayStr,
            remainingDaysInclusive = remainingInclusive,
            daysAfterToday = daysAfterToday,
            dayOfWeekLabel = dayLabel,
        )
    }

    fun formatWeekLabelFromMondayIso(weekStartIso: String): String {
        val parsed = parseIsoDate(weekStartIso) ?: return weekStartIso
        val end = (parsed.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 6) }
        return "${slashDateFormat().format(parsed.time)} ～ ${mdFormat().format(end.time)}"
    }

    fun formatDisplayDate(isoDate: String): String {
        val parsed = parseIsoDate(isoDate) ?: return isoDate
        return slashDateFormat().format(parsed.time)
    }

    fun parseIsoDate(isoDate: String): Calendar? {
        if (isoDate.length != 10) return null
        return try {
            val date = isoFormat().parse(isoDate) ?: return null
            Calendar.getInstance(taipeiTimeZone).apply {
                time = date
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun isValidIsoDate(isoDate: String): Boolean = parseIsoDate(isoDate) != null

    /**
     * 判斷某個加碼週活動期間 [startIso, endIso] 是否涵蓋本週（與本週一～日有重疊）。
     */
    fun isBonusActiveForWeek(
        weekWindow: WeekWindow,
        startIso: String,
        endIso: String,
    ): Boolean {
        val start = parseIsoDate(startIso) ?: return false
        val end = parseIsoDate(endIso) ?: return false
        if (end.before(start)) return false
        val weekStart = parseIsoDate(weekWindow.weekStartIso) ?: return false
        val weekEnd = parseIsoDate(weekWindow.weekEndIso) ?: return false
        return !end.before(weekStart) && !start.after(weekEnd)
    }
}
