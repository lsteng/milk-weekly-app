package com.example.reminder

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.catalog.OfficialPromotionSyncRepository
import com.example.data.local.AppPreferencesRepository
import com.example.data.local.MilkWeeklyDatabase
import com.example.util.TaipeiDateUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val prefsRepo = AppPreferencesRepository(appContext)
                val prefs = prefsRepo.getPreferencesOnce()
                if (!prefs.reminder.enabled) return@launch

                val weekWindow = TaipeiDateUtil.currentWeekWindow()
                val promotionSnapshot = OfficialPromotionSyncRepository(appContext).loadCachedOrEmpty()
                val weeklyQuota = promotionSnapshot.weeklyQuotaForWeek(weekWindow)

                val db = MilkWeeklyDatabase.getInstance(appContext)
                val children = db.childDao().getAllChildrenOnce()
                val weekRedemptions = db.redemptionDao().getRedemptionsForWeekOnce(weekWindow.weekStartIso)

                val unredeemedNames = children.mapNotNull { child ->
                    val count = weekRedemptions.count { it.childId == child.id }
                    if (count < weeklyQuota) child.name else null
                }

                if (unredeemedNames.isNotEmpty() && ReminderScheduler.hasNotificationPermission(appContext)) {
                    ReminderScheduler.ensureNotificationChannel(appContext)
                    val openIntent = Intent(appContext, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val contentPendingIntent = PendingIntent.getActivity(
                        appContext,
                        0,
                        openIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )

                    val namesText = unredeemedNames.joinToString("、")
                    val contentText = "本週（${weekWindow.displayRange}）尚有 $namesText 尚未完成兌換，請於週日 23:59 前持數位卡證至七大通路兌換。"

                    val notification = NotificationCompat.Builder(appContext, ReminderScheduler.CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_stat_milk_bottle)
                        .setContentTitle("鮮奶週報兌換提醒")
                        .setContentText(contentText)
                        .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
                        .setSound(ReminderScheduler.getNotificationSoundUri(appContext))
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                        .setAutoCancel(true)
                        .setContentIntent(contentPendingIntent)
                        .build()

                    try {
                        NotificationManagerCompat.from(appContext)
                            .notify(ReminderScheduler.NOTIFICATION_ID, notification)
                    } catch (_: SecurityException) {
                        // Notification permission revoked at runtime
                    }
                }

                // 排程下一次週五/六/日提醒
                ReminderScheduler.scheduleNextWeekendReminder(
                    appContext,
                    prefs.reminder.hour,
                    prefs.reminder.minute,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class PromotionCheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val prefsRepo = AppPreferencesRepository(appContext)
                val prefs = prefsRepo.getPreferencesOnce()
                if (!prefs.promotionAutoReminderEnabled) return@launch

                val promoRepo = OfficialPromotionSyncRepository(appContext)
                val currentSnapshot = promoRepo.loadCachedOrEmpty()
                val outcome = promoRepo.syncFromOfficialSite(currentSnapshot)
                val latestSnapshot = when (outcome) {
                    is com.example.data.catalog.PromotionSyncOutcome.Updated -> outcome.snapshot
                    is com.example.data.catalog.PromotionSyncOutcome.FallbackRetained -> outcome.snapshot
                }

                val weekWindow = TaipeiDateUtil.currentWeekWindow()
                val alert = latestSnapshot.pendingPromotionAlertForWeek(
                    weekWindow = weekWindow,
                    lastNotifiedKey = prefs.lastNotifiedPromotionKey,
                )
                if (alert != null) {
                    val posted = ReminderScheduler.postPromotionAlertNotification(appContext, alert)
                    if (posted) {
                        prefsRepo.updateLastNotifiedPromotionKey(alert.dedupeKey)
                    }
                }

                ReminderScheduler.scheduleNextDailyPromotionCheck(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val prefs = AppPreferencesRepository(appContext).getPreferencesOnce()
                ReminderScheduler.syncSchedule(appContext, prefs.reminder)
                ReminderScheduler.syncPromotionAutoCheck(appContext, prefs.promotionAutoReminderEnabled)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
