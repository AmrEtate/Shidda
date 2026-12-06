package com.shidda.app.domain

import java.util.Calendar

/**
 * Phase 7 — reminder scheduling math, pure and unit-testable.
 *
 * Week start (point 1): the user picks Saturday / Sunday / Monday in
 * Settings; the default is Saturday, matching the Egyptian week.
 *
 * Suitable hours (point 2): a missed-days reminder is only ever sent
 * between 09:00 and 21:00. The worker runs at a daytime target (10:00)
 * and, if the device was off then and WorkManager delivers late, it
 * still checks the hour and skips silently outside the window instead
 * of waking the user at midnight.
 *
 * Phrase variety (point 2): the picker excludes the last sent phrase
 * id, so two consecutive notifications never repeat the same phrase
 * (unless only one phrase is enabled at all).
 */
object ReminderScheduling {
    const val SUITABLE_START_HOUR = 9
    const val SUITABLE_END_HOUR = 21 // exclusive
    const val MISSED_REMINDER_HOUR = 10
    const val DEFAULT_REMINDER_HOUR = 18
    const val DEFAULT_REMINDER_MINUTE = 0
    const val DEFAULT_MISSED_DAYS = 3

    enum class WeekStart(val calendarDay: Int, val labelAr: String) {
        SATURDAY(Calendar.SATURDAY, "السبت"),
        SUNDAY(Calendar.SUNDAY, "الأحد"),
        MONDAY(Calendar.MONDAY, "الاثنين"),
    }

    enum class ReminderCategories(val labelAr: String) {
        BOTH("إسلامية وتحفيزية"),
        ISLAMIC("إسلامية فقط"),
        MOTIVATIONAL("تحفيزية فقط"),
    }

    fun isSuitableHour(hourOfDay: Int): Boolean =
        hourOfDay in SUITABLE_START_HOUR until SUITABLE_END_HOUR

    /**
     * Delay in millis from [nowMillis] until the next [targetHour]:[targetMinute].
     * If that time already passed today, it is tomorrow's.
     */
    fun delayUntilNext(nowMillis: Long, targetHour: Int, targetMinute: Int): Long {
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val target = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, targetHour)
            set(Calendar.MINUTE, targetMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= now.timeInMillis) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return target.timeInMillis - now.timeInMillis
    }

    /** Start of the week containing [nowMillis], at 00:00 on [weekStart]. */
    fun weekStartMillis(nowMillis: Long, weekStart: WeekStart): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            firstDayOfWeek = weekStart.calendarDay
            set(Calendar.DAY_OF_WEEK, weekStart.calendarDay)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // If today is before the week's start day (e.g. Sunday when the
        // week starts Saturday is fine; but a Friday with a Saturday
        // start belongs to the week that started last Saturday).
        if (cal.timeInMillis > nowMillis) {
            cal.add(Calendar.DAY_OF_YEAR, -7)
        }
        return cal.timeInMillis
    }

    /** Pick a phrase id, excluding [lastSentId] when possible. */
    fun pickPhraseId(availableIds: List<Long>, lastSentId: Long?): Long? {
        if (availableIds.isEmpty()) return null
        if (availableIds.size == 1) return availableIds[0]
        val candidates = availableIds.filter { it != lastSentId }
        return candidates.randomOrNull() ?: availableIds[0]
    }
}
