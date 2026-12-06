package com.shidda.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.shidda.app.data.db.ShiddaDatabase
import com.shidda.app.data.db.seedInBackground
import com.shidda.app.service.reminders.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Phase 0/1 application class.
 * Owns the Room database singleton. No network, no login, no account.
 * Notification channels are created here so the rest timer (Phase 5)
 * and reminders (Phase 7) can post from day one.
 */
class ShiddaApplication : Application() {

    val database: ShiddaDatabase by lazy { ShiddaDatabase.getInstance(this) }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        // Phase 1 seed: muscle tree + equipment + 49 phrases, once.
        database.seedInBackground()
        // Phase 7: schedule the daily / missed-days reminders from the
        // saved settings (WorkManager keeps them across restarts; the
        // BootReceiver re-schedules after a reboot as a guarantee).
        CoroutineScope(Dispatchers.IO).launch {
            ReminderScheduler.rescheduleAll(applicationContext)
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val rest = NotificationChannel(
            REST_TIMER_CHANNEL_ID,
            getString(R.string.rest_timer_channel),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = "مؤقت الراحة بين المجموعات" }
        val reminders = NotificationChannel(
            REMINDER_CHANNEL_ID,
            getString(R.string.reminder_channel),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = "تذكيرات التمرين والأذكار" }
        manager.createNotificationChannel(rest)
        manager.createNotificationChannel(reminders)
    }

    companion object {
        const val REST_TIMER_CHANNEL_ID = "rest_timer"
        const val REMINDER_CHANNEL_ID = "reminders"
    }
}
