package com.shidda.app.service.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.shidda.app.data.db.ShiddaDatabase
import com.shidda.app.data.settings.SettingsRepository
import com.shidda.app.domain.ReminderScheduling
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Phase 7 — daily reminder at the user's chosen time. */
class DailyReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = SettingsRepository(applicationContext)
        if (!settings.remindersEnabledNow()) return Result.success()
        ReminderNotification.sendDailyReminder(applicationContext)
        return Result.success()
    }
}

/**
 * Phase 7 — missed-days reminder.
 * Runs daily at 10:00 (a suitable daytime hour). If the last completed
 * session is [threshold] days ago or more, a comeback phrase is sent —
 * but only between 09:00 and 21:00 (point 2): if WorkManager delivers
 * late (phone was off at 10:00) and it is now night, the worker skips
 * silently and waits for tomorrow's run.
 */
class MissedDaysWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = SettingsRepository(applicationContext)
        if (!settings.remindersEnabledNow()) return Result.success()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (!ReminderScheduling.isSuitableHour(hour)) return Result.success()

        val db = ShiddaDatabase.getInstance(applicationContext)
        val lastCompleted = db.sessionDao().getRecentSessions(20).firstOrNull { it.isCompleted }
        val threshold = settings.missedDaysThresholdNow()
        val missedDays = if (lastCompleted == null) {
            // Never trained: remind once a day, gently.
            Int.MAX_VALUE
        } else {
            TimeUnit.MILLISECONDS.toDays(
                System.currentTimeMillis() - (lastCompleted.endedAt ?: lastCompleted.startedAt),
            ).toInt()
        }
        if (missedDays >= threshold) {
            ReminderNotification.sendMissedDaysReminder(
                applicationContext,
                if (missedDays == Int.MAX_VALUE) threshold else missedDays,
            )
        }
        return Result.success()
    }
}
