package com.shidda.app.service.timer

import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import com.shidda.app.ShiddaApplication
import com.shidda.app.domain.RestTimer
import com.shidda.app.service.audio.AudioDuckingManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Phase 5 — rest-timer foreground service.
 *
 * Accuracy (point 1): the ONLY time source is a single end instant on
 * [SystemClock.elapsedRealtime]. The ticker recomputes the remaining
 * time from that instant every 250 ms, so Doze / screen-off can delay
 * a tick but never accumulate drift. As a backstop, an exact alarm
 * (when the system allows it) fires at the end instant even if the
 * process is dozing, so the finish is never missed.
 *
 * Alarm (Audio Ducking): when the timer finishes, ducking is requested
 * first (other audio is lowered, never stopped), the alarm tone plays
 * for ~5 s with vibration, then ducking is abandoned and other audio
 * returns to full volume by itself.
 */
class RestTimerService : Service() {

    companion object {
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.shidda.app.rest.START"
        const val ACTION_SKIP = "com.shidda.app.rest.SKIP"
        const val ACTION_ADD_15 = "com.shidda.app.rest.ADD_15"
        const val ACTION_ADD_30 = "com.shidda.app.rest.ADD_30"
        const val ACTION_FINISH = "com.shidda.app.rest.FINISH"
        const val ACTION_STOP = "com.shidda.app.rest.STOP"
        const val EXTRA_END_ELAPSED = "end_elapsed_ms"
        const val EXTRA_DURATION_SECONDS = "duration_seconds"

        /** Broadcasts to the session UI. */
        const val BROADCAST_REST_UPDATED = "com.shidda.app.rest.UPDATED"
        const val BROADCAST_REST_FINISHED = "com.shidda.app.rest.FINISHED"
        const val BROADCAST_REST_STOPPED = "com.shidda.app.rest.STOPPED"

        private const val PREFS = "rest_timer"
        private const val KEY_END_ELAPSED = "end_elapsed_ms"
    }

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var tickerJob: Job? = null
    private var endElapsedMs: Long = 0L
    private var alarmJob: Job? = null
    private val ducking by lazy { AudioDuckingManager(this) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val duration = intent.getIntExtra(EXTRA_DURATION_SECONDS, RestTimer.DEFAULT_REST_SECONDS)
                endElapsedMs = RestTimer.endElapsedFromNow(
                    SystemClock.elapsedRealtime(), RestTimer.clampDuration(duration),
                )
                persistEnd()
                startForeground(NOTIFICATION_ID, buildNotification())
                scheduleExactFinish()
                startTicker()
            }
            ACTION_ADD_15 -> addSeconds(RestTimer.ADD_15_SECONDS)
            ACTION_ADD_30 -> addSeconds(RestTimer.ADD_30_SECONDS)
            ACTION_SKIP, ACTION_STOP -> stopTimer(broadcastStopped = true)
            ACTION_FINISH -> finishTimer()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        alarmJob?.cancel()
        super.onDestroy()
    }

    private fun persistEnd() {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(KEY_END_ELAPSED, endElapsedMs).apply()
    }

    private fun clearPersistedEnd() {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(KEY_END_ELAPSED).apply()
    }

    /** Exact alarm backstop: fires at the end instant even in Doze. */
    private fun scheduleExactFinish() {
        val alarmManager = getSystemService(AlarmManager::class.java) ?: return
        val pending = PendingIntent.getService(
            this, 0,
            Intent(this, RestTimerService::class.java).setAction(ACTION_FINISH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                // No exact-alarm permission: the foreground ticker is the
                // only trigger. Remaining time is still computed from the
                // end instant, so it stays accurate.
                return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP, endElapsedMs, pending,
                )
            } else {
                @Suppress("DEPRECATION")
                alarmManager.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP, endElapsedMs, pending)
            }
        } catch (e: SecurityException) {
            // Exact alarms denied at runtime — ticker remains the trigger.
        }
    }

    private fun cancelExactFinish() {
        val alarmManager = getSystemService(AlarmManager::class.java) ?: return
        val pending = PendingIntent.getService(
            this, 0,
            Intent(this, RestTimerService::class.java).setAction(ACTION_FINISH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.cancel(pending)
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                val remaining = RestTimer.remainingSeconds(endElapsedMs, SystemClock.elapsedRealtime())
                if (remaining <= 0) {
                    finishTimer()
                    return@launch
                }
                updateNotification()
                delay(250)
            }
        }
    }

    private fun addSeconds(seconds: Int) {
        if (endElapsedMs == 0L) return
        endElapsedMs += seconds * 1000L
        persistEnd()
        scheduleExactFinish()
        updateNotification()
        broadcastUpdated()
    }

    private fun finishTimer() {
        tickerJob?.cancel()
        cancelExactFinish()
        clearPersistedEnd()
        updateNotification(finished = true)
        broadcastFinished()
        ringAlarm()
    }

    private fun stopTimer(broadcastStopped: Boolean) {
        tickerJob?.cancel()
        alarmJob?.cancel()
        cancelExactFinish()
        clearPersistedEnd()
        if (broadcastStopped) sendBroadcast(Intent(BROADCAST_REST_STOPPED))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun broadcastUpdated() {
        sendBroadcast(
            Intent(BROADCAST_REST_UPDATED).putExtra(EXTRA_END_ELAPSED, endElapsedMs),
        )
    }

    private fun broadcastFinished() {
        sendBroadcast(Intent(BROADCAST_REST_FINISHED))
    }

    /** Ducking + tone + vibration for ~5 s, then restore other audio. */
    private fun ringAlarm() {
        alarmJob?.cancel()
        alarmJob = scope.launch {
            ducking.requestDucking()
            val toneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(this@RestTimerService, toneUri)
            ringtone?.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val vibrator = getSystemService(Vibrator::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400, 200, 800), -1),
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(longArrayOf(0, 400, 200, 400, 200, 800), -1)
            }
            try {
                ringtone?.play()
                delay(5000)
            } finally {
                try { ringtone?.stop() } catch (_: Exception) { }
                ducking.abandonDucking()
            }
            // Give the user a moment to see the finished notification,
            // then stop the service.
            delay(2000)
            stopTimer(broadcastStopped = false)
        }
    }

    private fun updateNotification(finished: Boolean = false) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(finished))
    }

    private fun actionIntent(action: String): PendingIntent =
        PendingIntent.getService(
            this, action.hashCode(),
            Intent(this, RestTimerService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun buildNotification(finished: Boolean = false): Notification {
        val remaining = RestTimer.remainingSeconds(endElapsedMs, SystemClock.elapsedRealtime())
        val builder = NotificationCompat.Builder(this, ShiddaApplication.REST_TIMER_CHANNEL_ID)
            .setSmallIcon(com.shidda.app.R.mipmap.ic_launcher)
            .setContentTitle(if (finished) "انتهت الراحة — ابدأ المجموعة التالية!" else "مؤقت الراحة")
            .setContentText(if (finished) "وقت المجموعة التالية" else "المتبقي ${RestTimer.format(remaining)}")
            .setOnlyAlertOnce(true)
            .setOngoing(!finished)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        if (!finished) {
            builder
                .addAction(0, "تخطي", actionIntent(ACTION_SKIP))
                .addAction(0, "+15 ث", actionIntent(ACTION_ADD_15))
                .addAction(0, "+30 ث", actionIntent(ACTION_ADD_30))
        }
        return builder.build()
    }
}
