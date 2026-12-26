package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.milkWeeklyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "milk_weekly_preferences",
)

data class BonusWeekConfig(
    val enabled: Boolean = false,
    val title: String = "",
    val startDateIso: String = "",
    val endDateIso: String = "",
    val bottlesPerWeek: Int = 2,
)

data class ReminderConfig(
    val enabled: Boolean = false,
    val hour: Int = 18,
    val minute: Int = 0,
)

data class AppPreferences(
    val bonusWeek: BonusWeekConfig = BonusWeekConfig(),
    val reminder: ReminderConfig = ReminderConfig(),
    val promotionAutoReminderEnabled: Boolean = false,
    val lastNotifiedPromotionKey: String = "",
    val experimentalInventoryEnabled: Boolean = true,
)

class AppPreferencesRepository(private val context: Context) {

    private object Keys {
        val BONUS_ENABLED = booleanPreferencesKey("bonus_enabled")
        val BONUS_TITLE = stringPreferencesKey("bonus_title")
        val BONUS_START_DATE = stringPreferencesKey("bonus_start_date")
        val BONUS_END_DATE = stringPreferencesKey("bonus_end_date")
        val BONUS_BOTTLES_PER_WEEK = intPreferencesKey("bonus_bottles_per_week")

        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")

        val PROMOTION_AUTO_REMINDER_ENABLED = booleanPreferencesKey("promotion_auto_reminder_enabled")
        val LAST_NOTIFIED_PROMOTION_KEY = stringPreferencesKey("last_notified_promotion_key")

        val EXPERIMENTAL_INVENTORY_ENABLED = booleanPreferencesKey("experimental_inventory_enabled")
    }

    val preferencesFlow: Flow<AppPreferences> = context.milkWeeklyDataStore.data.map { prefs ->
        AppPreferences(
            bonusWeek = BonusWeekConfig(
                enabled = prefs[Keys.BONUS_ENABLED] ?: false,
                title = prefs[Keys.BONUS_TITLE] ?: "",
                startDateIso = prefs[Keys.BONUS_START_DATE] ?: "",
                endDateIso = prefs[Keys.BONUS_END_DATE] ?: "",
                bottlesPerWeek = (prefs[Keys.BONUS_BOTTLES_PER_WEEK] ?: 2).coerceIn(1, 7),
            ),
            reminder = ReminderConfig(
                enabled = prefs[Keys.REMINDER_ENABLED] ?: false,
                hour = (prefs[Keys.REMINDER_HOUR] ?: 18).coerceIn(0, 23),
                minute = (prefs[Keys.REMINDER_MINUTE] ?: 0).coerceIn(0, 59),
            ),
            promotionAutoReminderEnabled = prefs[Keys.PROMOTION_AUTO_REMINDER_ENABLED] ?: false,
            lastNotifiedPromotionKey = prefs[Keys.LAST_NOTIFIED_PROMOTION_KEY] ?: "",
            experimentalInventoryEnabled = prefs[Keys.EXPERIMENTAL_INVENTORY_ENABLED] ?: true,
        )
    }

    suspend fun getPreferencesOnce(): AppPreferences = preferencesFlow.first()

    suspend fun updateBonusWeek(config: BonusWeekConfig) {
        context.milkWeeklyDataStore.edit { prefs ->
            prefs[Keys.BONUS_ENABLED] = config.enabled
            prefs[Keys.BONUS_TITLE] = config.title.trim()
            prefs[Keys.BONUS_START_DATE] = config.startDateIso.trim()
            prefs[Keys.BONUS_END_DATE] = config.endDateIso.trim()
            prefs[Keys.BONUS_BOTTLES_PER_WEEK] = config.bottlesPerWeek.coerceIn(1, 7)
        }
    }

    suspend fun updateReminder(config: ReminderConfig) {
        context.milkWeeklyDataStore.edit { prefs ->
            prefs[Keys.REMINDER_ENABLED] = config.enabled
            prefs[Keys.REMINDER_HOUR] = config.hour.coerceIn(0, 23)
            prefs[Keys.REMINDER_MINUTE] = config.minute.coerceIn(0, 59)
        }
    }

    suspend fun updatePromotionAutoReminderEnabled(enabled: Boolean) {
        context.milkWeeklyDataStore.edit { prefs ->
            prefs[Keys.PROMOTION_AUTO_REMINDER_ENABLED] = enabled
        }
    }

    suspend fun updateLastNotifiedPromotionKey(key: String) {
        context.milkWeeklyDataStore.edit { prefs ->
            prefs[Keys.LAST_NOTIFIED_PROMOTION_KEY] = key
        }
    }

    suspend fun updateExperimentalInventoryEnabled(enabled: Boolean) {
        context.milkWeeklyDataStore.edit { prefs ->
            prefs[Keys.EXPERIMENTAL_INVENTORY_ENABLED] = enabled
        }
    }
}
