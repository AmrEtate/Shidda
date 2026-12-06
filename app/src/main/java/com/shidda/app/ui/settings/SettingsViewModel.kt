package com.shidda.app.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shidda.app.data.settings.SettingsRepository
import com.shidda.app.domain.ReminderScheduling
import com.shidda.app.domain.RestTimer
import com.shidda.app.service.reminders.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val defaultRestSeconds: Int = RestTimer.DEFAULT_REST_SECONDS,
    val autoStartTimer: Boolean = true,
    val darkMode: Boolean = true,
    val weekStart: ReminderScheduling.WeekStart = ReminderScheduling.WeekStart.SATURDAY,
    val remindersEnabled: Boolean = true,
    val reminderHour: Int = ReminderScheduling.DEFAULT_REMINDER_HOUR,
    val reminderMinute: Int = ReminderScheduling.DEFAULT_REMINDER_MINUTE,
    val reminderCategories: ReminderScheduling.ReminderCategories = ReminderScheduling.ReminderCategories.BOTH,
    val missedDaysThreshold: Int = ReminderScheduling.DEFAULT_MISSED_DAYS,
    val isLoading: Boolean = true,
)

/** Phase 5 — timer settings (Phase 7 adds reminder settings here). */
class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val settings = SettingsRepository(application.applicationContext)

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                settings.defaultRestSeconds,
                settings.autoStartTimer,
                settings.darkMode,
                settings.weekStart,
                settings.remindersEnabled,
                settings.reminderHour,
                settings.reminderMinute,
                settings.reminderCategories,
                settings.missedDaysThreshold,
            ) { rest: Int, auto: Boolean, dark: Boolean,
                weekStart: ReminderScheduling.WeekStart, remindersOn: Boolean,
                hour: Int, minute: Int,
                categories: ReminderScheduling.ReminderCategories, missedDays: Int ->
                SettingsUiState(
                    defaultRestSeconds = rest,
                    autoStartTimer = auto,
                    darkMode = dark,
                    weekStart = weekStart,
                    remindersEnabled = remindersOn,
                    reminderHour = hour,
                    reminderMinute = minute,
                    reminderCategories = categories,
                    missedDaysThreshold = missedDays,
                    isLoading = false,
                )
            }.collect { _state.value = it }
        }
    }

    fun setDefaultRestSeconds(seconds: Int) {
        viewModelScope.launch { settings.setDefaultRestSeconds(seconds) }
    }

    fun setAutoStartTimer(enabled: Boolean) {
        viewModelScope.launch { settings.setAutoStartTimer(enabled) }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { settings.setDarkMode(enabled) }
    }

    // --- Phase 7 ---------------------------------------------------------

    fun setWeekStart(weekStart: ReminderScheduling.WeekStart) {
        viewModelScope.launch { settings.setWeekStart(weekStart) }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settings.setRemindersEnabled(enabled)
            ReminderScheduler.rescheduleAll(getApplication())
        }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            settings.setReminderTime(hour, minute)
            ReminderScheduler.rescheduleAll(getApplication())
        }
    }

    fun setReminderCategories(categories: ReminderScheduling.ReminderCategories) {
        viewModelScope.launch { settings.setReminderCategories(categories) }
    }

    fun setMissedDaysThreshold(days: Int) {
        viewModelScope.launch { settings.setMissedDaysThreshold(days) }
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(application) as T
    }
}
