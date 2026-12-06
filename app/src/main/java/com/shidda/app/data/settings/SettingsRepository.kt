package com.shidda.app.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.shidda.app.domain.ReminderScheduling
import com.shidda.app.domain.RestTimer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "shidda_settings")

/**
 * Phase 5 — timer settings (Phase 7 adds reminder settings here).
 * Stored in DataStore, so they survive app restarts and are read
 * synchronously where the session needs the default rest duration.
 */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_REST_SECONDS = intPreferencesKey("default_rest_seconds")
        val AUTO_START_TIMER = booleanPreferencesKey("auto_start_timer")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        // Phase 7 — reminders + week start.
        val WEEK_START = androidx.datastore.preferences.core.stringPreferencesKey("week_start")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val REMINDER_CATEGORIES = androidx.datastore.preferences.core.stringPreferencesKey("reminder_categories")
        val MISSED_DAYS_THRESHOLD = intPreferencesKey("missed_days_threshold")
    }

    val defaultRestSeconds: Flow<Int> = context.dataStore.data.map {
        RestTimer.clampDuration(it[Keys.DEFAULT_REST_SECONDS] ?: RestTimer.DEFAULT_REST_SECONDS)
    }

    val autoStartTimer: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.AUTO_START_TIMER] ?: true
    }

    val darkMode: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.DARK_MODE] ?: true
    }

    suspend fun defaultRestSecondsNow(): Int = defaultRestSeconds.first()
    suspend fun autoStartTimerNow(): Boolean = autoStartTimer.first()

    suspend fun setDefaultRestSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_REST_SECONDS] = RestTimer.clampDuration(seconds) }
    }

    suspend fun setAutoStartTimer(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_START_TIMER] = enabled }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    // --- Phase 7: week start + reminders ---------------------------------

    val weekStart: Flow<ReminderScheduling.WeekStart> = context.dataStore.data.map {
        runCatching { ReminderScheduling.WeekStart.valueOf(it[Keys.WEEK_START] ?: "SATURDAY") }
            .getOrDefault(ReminderScheduling.WeekStart.SATURDAY)
    }

    val remindersEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.REMINDERS_ENABLED] ?: true
    }

    val reminderHour: Flow<Int> = context.dataStore.data.map {
        (it[Keys.REMINDER_HOUR] ?: ReminderScheduling.DEFAULT_REMINDER_HOUR).coerceIn(0, 23)
    }

    val reminderMinute: Flow<Int> = context.dataStore.data.map {
        (it[Keys.REMINDER_MINUTE] ?: ReminderScheduling.DEFAULT_REMINDER_MINUTE).coerceIn(0, 59)
    }

    val reminderCategories: Flow<ReminderScheduling.ReminderCategories> = context.dataStore.data.map {
        runCatching {
            ReminderScheduling.ReminderCategories.valueOf(it[Keys.REMINDER_CATEGORIES] ?: "BOTH")
        }.getOrDefault(ReminderScheduling.ReminderCategories.BOTH)
    }

    val missedDaysThreshold: Flow<Int> = context.dataStore.data.map {
        (it[Keys.MISSED_DAYS_THRESHOLD] ?: ReminderScheduling.DEFAULT_MISSED_DAYS).coerceIn(1, 14)
    }

    suspend fun weekStartNow(): ReminderScheduling.WeekStart = weekStart.first()
    suspend fun remindersEnabledNow(): Boolean = remindersEnabled.first()
    suspend fun reminderHourNow(): Int = reminderHour.first()
    suspend fun reminderMinuteNow(): Int = reminderMinute.first()
    suspend fun reminderCategoriesNow(): ReminderScheduling.ReminderCategories = reminderCategories.first()
    suspend fun missedDaysThresholdNow(): Int = missedDaysThreshold.first()

    suspend fun setWeekStart(weekStart: ReminderScheduling.WeekStart) {
        context.dataStore.edit { it[Keys.WEEK_START] = weekStart.name }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REMINDERS_ENABLED] = enabled }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setReminderCategories(categories: ReminderScheduling.ReminderCategories) {
        context.dataStore.edit { it[Keys.REMINDER_CATEGORIES] = categories.name }
    }

    suspend fun setMissedDaysThreshold(days: Int) {
        context.dataStore.edit { it[Keys.MISSED_DAYS_THRESHOLD] = days.coerceIn(1, 14) }
    }
}
