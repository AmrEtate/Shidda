package com.shidda.app.service.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Phase 7 (point 3) — reminder continuity after a reboot.
 * WorkManager's periodic work survives a reboot on its own in most
 * cases, but this receiver guarantees it: on BOOT_COMPLETED the
 * reminders are re-scheduled from the saved settings, so a restarted
 * phone never silently loses the daily / missed-days reminders.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderScheduler.rescheduleAll(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}
