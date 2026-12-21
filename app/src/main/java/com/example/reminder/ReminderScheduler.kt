package com.example.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.local.ReminderConfig
import com.example.util.TaipeiDateUtil
import java.util.Calendar

/**
 * 透過 Android 內建 AlarmManager 排程週五、週六、週日本地提醒通知。
 * 使用 setAndAllowWhileIdle，無須申請敏感精確鬧鐘權限。
 */
object ReminderScheduler {
    const val CHANNEL_ID = "milk_weekly_reminder"
    const val NOTIFICATION_ID = 20261221
    private const val REQUEST_CODE = 7701

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "鮮奶週報每週兌換提醒",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "於週五、週六、週日提醒尚有未兌換額度的孩子"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun syncSchedule(context: Context, config: ReminderConfig) {
        ensureNotificationChannel(context)
        if (config.enabled) {
            scheduleNextWeekendReminder(context, config.hour, config.minute)
        } else {
            cancelReminder(context)
        }
    }

    fun scheduleNextWeekendReminder(context: Context, hour: Int, minute: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtMillis = computeNextFriSatSunTriggerMillis(hour, minute)
        val pendingIntent = buildPendingIntent(context)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent,
        )
    }

    fun cancelReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(buildPendingIntent(context))
    }

    fun computeNextFriSatSunTriggerMillis(
        hour: Int,
        minute: Int,
        now: Calendar = TaipeiDateUtil.nowCalendar(),
    ): Long {
        val targetDays = setOf(Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY)
        val candidate = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // 若今天不符合週五/六/日，或設定時間已過，往後找下一個週五/六/日
        for (offset in 0..7) {
            val check = (candidate.clone() as Calendar).apply {
                if (offset > 0) add(Calendar.DAY_OF_MONTH, offset)
            }
            val dow = check.get(Calendar.DAY_OF_WEEK)
            if (dow in targetDays && check.timeInMillis > now.timeInMillis + 30_000L) {
                return check.timeInMillis
            }
        }
        candidate.add(Calendar.DAY_OF_MONTH, 7)
        return candidate.timeInMillis
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
