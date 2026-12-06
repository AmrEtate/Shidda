package com.shidda.app.service.reminders

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.shidda.app.MainActivity
import com.shidda.app.ShiddaApplication
import com.shidda.app.data.db.PhraseCategory
import com.shidda.app.data.db.ReminderPhrase
import com.shidda.app.data.db.ShiddaDatabase
import com.shidda.app.data.settings.SettingsRepository
import com.shidda.app.domain.ReminderScheduling

/**
 * Phase 7 — notification sending with phrase variety (point 2).
 * The last sent phrase id is kept in SharedPreferences; the next
 * notification picks from the enabled categories excluding that id,
 * so two consecutive notifications never repeat the same phrase
 * (unless only one phrase is enabled at all).
 */
object ReminderNotification {

    private const val PREFS = "reminders"
    private const val KEY_LAST_PHRASE_ID = "last_phrase_id"
    private const val NOTIFICATION_ID = 2001

    suspend fun sendDailyReminder(context: Context) {
        val settings = SettingsRepository(context)
        val categories = settings.reminderCategoriesNow()
        val phrases = enabledPhrases(context, categories) ?: return
        val phrase = pickPhrase(context, phrases) ?: return
        post(context, phrase.textAr, "تذكير شدّة")
    }

    suspend fun sendMissedDaysReminder(context: Context, missedDays: Int) {
        val settings = SettingsRepository(context)
        val phrases = enabledPhrases(context, settings.reminderCategoriesNow(), PhraseCategory.COMEBACK)
            ?: return
        val phrase = pickPhrase(context, phrases) ?: return
        post(
            context,
            phrase.textAr,
            "مضى $missedDays ${if (missedDays == 1) "يوم" else "أيام"} بدون تمرين — ارجع!",
        )
    }

    /** Phrases for the daily reminder: ISLAMIC / MOTIVATIONAL / both. */
    private suspend fun enabledPhrases(
        context: Context,
        categories: ReminderScheduling.ReminderCategories,
        onlyCategory: PhraseCategory? = null,
    ): List<ReminderPhrase>? {
        val db = ShiddaDatabase.getInstance(context)
        val all = db.reminderPhraseDao().getEnabled()
        val filtered = when {
            onlyCategory != null -> all.filter { it.category == onlyCategory }
            categories == ReminderScheduling.ReminderCategories.ISLAMIC ->
                all.filter { it.category == PhraseCategory.ISLAMIC }
            categories == ReminderScheduling.ReminderCategories.MOTIVATIONAL ->
                all.filter { it.category == PhraseCategory.MOTIVATIONAL }
            else -> all.filter {
                it.category == PhraseCategory.ISLAMIC || it.category == PhraseCategory.MOTIVATIONAL
            }
        }
        return filtered.ifEmpty { null }
    }

    private fun pickPhrase(context: Context, phrases: List<ReminderPhrase>): ReminderPhrase? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lastId = prefs.getLong(KEY_LAST_PHRASE_ID, -1L).takeIf { it >= 0 }
        val pickedId = ReminderScheduling.pickPhraseId(phrases.map { it.id }, lastId) ?: return null
        prefs.edit().putLong(KEY_LAST_PHRASE_ID, pickedId).apply()
        return phrases.find { it.id == pickedId }
    }

    private fun post(context: Context, text: String, title: String) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pending = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, ShiddaApplication.REMINDER_CHANNEL_ID)
            .setSmallIcon(com.shidda.app.R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        val manager = context.getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, notification)
    }
}
