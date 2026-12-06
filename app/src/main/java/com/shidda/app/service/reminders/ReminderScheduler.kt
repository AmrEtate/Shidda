package com.shidda.app.service.reminders

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.shidda.app.data.settings.SettingsRepository
import com.shidda.app.domain.ReminderScheduling
import java.util.concurrent.TimeUnit

/**
 * Phase 7 — WorkManager scheduling for reminders.
 * Both jobs are periodic (24 h) with an initial delay computed to the
 * next target time, so the daily reminder lands at the user's chosen
 * time and the missed-days check lands at 10:00. Called from Settings
 * whenever the time/enabled state changes, from the app on first
 * launch, and from [BootReceiver] after a reboot (point 3).
 */
object ReminderScheduler {
    const val DAILY_WORK_NAME = "daily_reminder"
    const val MISSED_WORK_NAME = "missed_days_check"

    suspend fun rescheduleAll(context: Context) {
        val settings = SettingsRepository(context)
        val enabled = settings.remindersEnabledNow()
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(DAILY_WORK_NAME)
            workManager.cancelUniqueWork(MISSED_WORK_NAME)
            return
        }
        val hour = settings.reminderHourNow()
        val minute = settings.reminderMinuteNow()
        val dailyDelay = ReminderScheduling.delayUntilNext(System.currentTimeMillis(), hour, minute)
        val daily = PeriodicWorkRequestBuilder<DailyReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(dailyDelay, TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            DAILY_WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, daily,
        )

        val missedDelay = ReminderScheduling.delayUntilNext(
            System.currentTimeMillis(),
            ReminderScheduling.MISSED_REMINDER_HOUR, 0,
        )
        val missed = PeriodicWorkRequestBuilder<MissedDaysWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(missedDelay, TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            MISSED_WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, missed,
        )
    }

    suspend fun cancelAll(context: Context) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(DAILY_WORK_NAME)
        workManager.cancelUniqueWork(MISSED_WORK_NAME)
    }
}
