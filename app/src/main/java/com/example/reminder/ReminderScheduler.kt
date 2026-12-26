package com.example.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.catalog.PendingPromotionAlert
import com.example.data.local.ReminderConfig
import com.example.util.TaipeiDateUtil
import java.util.Calendar

/**
 * 透過 Android 內建 AlarmManager 排程：
 * 1. 週五、週六、週日本地兌換提醒通知
 * 2. 每日自動檢查官網優惠活動／加碼週公告並主動通知
 * 使用 setAndAllowWhileIdle，無須申請敏感精確鬧鐘權限。
 */
object ReminderScheduler {
    private const val LEGACY_CHANNEL_ID = "milk_weekly_reminder"
    const val CHANNEL_ID = "milk_weekly_reminder_cow_v2"
    const val NOTIFICATION_ID = 20261221
    const val PROMOTION_NOTIFICATION_ID = 20261222
    private const val REQUEST_CODE = 7701
    private const val PROMOTION_REQUEST_CODE = 7702

    fun getNotificationSoundUri(context: Context): Uri {
        return Uri.parse("android.resource://${context.packageName}/${R.raw.milk_cow_moo}")
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            // 移除舊頻道（Android 8+ 頻道音效建立後不可變更，需以新頻道套用牛叫聲通知音效）
            manager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val channel = NotificationChannel(
                CHANNEL_ID,
                "鮮奶週報每週兌換提醒",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "於週五、週六、週日提醒尚有未兌換額度的孩子（含牛叫聲提醒音效）"
                setSound(getNotificationSoundUri(context), audioAttributes)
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

    fun syncPromotionAutoCheck(context: Context, enabled: Boolean) {
        ensureNotificationChannel(context)
        if (enabled) {
            scheduleNextDailyPromotionCheck(context)
        } else {
            cancelPromotionAutoCheck(context)
        }
    }

    fun scheduleNextDailyPromotionCheck(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtMillis = computeNextDailyPromotionCheckMillis()
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            buildPromotionPendingIntent(context),
        )
    }

    fun cancelPromotionAutoCheck(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(buildPromotionPendingIntent(context))
    }

    /**
     * 排程下一次每日背景檢查（臺北時間隔日 09:30，若今日 09:30 尚未到則排今日 09:30）。
     */
    fun computeNextDailyPromotionCheckMillis(
        now: Calendar = TaipeiDateUtil.nowCalendar(),
    ): Long {
        val candidate = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (candidate.timeInMillis <= now.timeInMillis + 60_000L) {
            candidate.add(Calendar.DAY_OF_MONTH, 1)
        }
        return candidate.timeInMillis
    }

    fun postPromotionAlertNotification(
        context: Context,
        alert: PendingPromotionAlert,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureNotificationChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            1,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_milk_bottle)
            .setContentTitle(alert.title)
            .setContentText(alert.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.body))
            .setSound(getNotificationSoundUri(context))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(PROMOTION_NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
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

    private fun buildPromotionPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, PromotionCheckReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            PROMOTION_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
