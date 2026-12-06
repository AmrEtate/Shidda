package com.shidda.app.service.timer

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Phase 5 (point 2) — the UI's entry point to the rest timer.
 * The foreground service posts a notification, and on Android 13+
 * (target SDK 34) that needs POST_NOTIFICATIONS. The session screen
 * requests it on first timer use; this controller reports whether the
 * service could actually be started, so the UI can still run the
 * in-app countdown and tell the user the background notification
 * will not appear until the permission is granted.
 */
class RestTimerController(private val context: Context) {

    fun hasNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    /** Start the timer. Returns false when the service could not start. */
    fun start(durationSeconds: Int): Boolean {
        if (!hasNotificationPermission()) return false
        return try {
            ContextCompat.startForegroundService(
                context,
                Intent(context, RestTimerService::class.java)
                    .setAction(RestTimerService.ACTION_START)
                    .putExtra(RestTimerService.EXTRA_DURATION_SECONDS, durationSeconds),
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    fun addSeconds(seconds: Int) {
        context.startService(
            Intent(context, RestTimerService::class.java)
                .setAction(if (seconds == 15) RestTimerService.ACTION_ADD_15 else RestTimerService.ACTION_ADD_30),
        )
    }

    fun skip() {
        context.startService(
            Intent(context, RestTimerService::class.java)
                .setAction(RestTimerService.ACTION_SKIP),
        )
    }

    fun stop() {
        context.startService(
            Intent(context, RestTimerService::class.java)
                .setAction(RestTimerService.ACTION_STOP),
        )
    }
}
