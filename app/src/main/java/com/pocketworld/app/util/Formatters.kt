package com.pocketworld.app.util

import android.content.Context
import com.pocketworld.app.R
import com.pocketworld.app.data.model.PlaceEntity
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object Formatters {

    private val TURKISH = Locale.forLanguageTag("tr")

    /** Turkish for every language except English, same as the string resources */
    fun locale(context: Context): Locale =
        context.resources.configuration.locales.takeIf { !it.isEmpty }?.get(0)?.takeIf { it.language == "en" } ?: TURKISH

    /** 510 -> "08:30" */
    fun minuteToClock(minute: Int): String {
        val m = ((minute % (24 * 60)) + 24 * 60) % (24 * 60)
        return String.format(Locale.ROOT, "%02d:%02d", m / 60, m % 60)
    }

    /** "08:00 – 23:00" or "Open 24/7" */
    fun hoursText(context: Context, place: PlaceEntity): String =
        hoursText(place, context.getString(R.string.hours_all_day))

    /** For unit tests, without Context */
    fun hoursText(place: PlaceEntity, allDayLabel: String = "24/7"): String =
        if (isAllDay(place)) allDayLabel
        else "${minuteToClock(place.openMinute)} – ${minuteToClock(place.closeMinute)}"

    fun isAllDay(place: PlaceEntity) = place.openMinute == 0 && place.closeMinute >= 24 * 60

    /** Closing time can be after midnight (02:00 = 26*60), so 01:00 is also checked as 25:00. */
    fun isOpenNow(place: PlaceEntity, now: Calendar = Calendar.getInstance()): Boolean {
        // Short events only use the event time, long ones (exhibitions) also have opening hours
        val start = place.eventStart
        if (start != null) {
            if (eventState(place, now.timeInMillis) != EventState.LIVE) return false
            if ((place.eventEnd ?: start) - start <= TimeUnit.HOURS.toMillis(24)) return true
        }
        if (isAllDay(place)) return true
        val minuteOfDay = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val open = place.openMinute
        val close = place.closeMinute
        return (minuteOfDay in open until close) || (minuteOfDay + 24 * 60 in open until close)
    }

    /** "3 min ago", "5 days ago", "12 Nov 2026" */
    fun relativeTime(context: Context, time: Long, now: Long = System.currentTimeMillis()): String {
        val res = context.resources
        val diff = (now - time).coerceAtLeast(0)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diff).toInt()
        val hours = TimeUnit.MILLISECONDS.toHours(diff).toInt()
        val days = TimeUnit.MILLISECONDS.toDays(diff).toInt()
        return when {
            minutes < 1 -> res.getString(R.string.time_just_now)
            minutes < 60 -> res.getQuantityString(R.plurals.time_minutes_ago, minutes, minutes)
            hours < 24 -> res.getQuantityString(R.plurals.time_hours_ago, hours, hours)
            days < 7 -> res.getQuantityString(R.plurals.time_days_ago, days, days)
            days < 30 -> res.getQuantityString(R.plurals.time_weeks_ago, days / 7, days / 7)
            else -> SimpleDateFormat("d MMM yyyy", locale(context)).format(Date(time))
        }
    }

    /** "Saturday, 6 December · 20:30" */
    fun eventDate(context: Context, time: Long): String =
        SimpleDateFormat("EEEE, d MMMM · HH:mm", locale(context)).format(Date(time))

    /** "6 Dec" */
    fun shortDate(context: Context, time: Long): String = SimpleDateFormat("d MMM", locale(context)).format(Date(time))

    /** "November 2026" */
    fun monthYear(context: Context, time: Long): String = SimpleDateFormat("MMMM yyyy", locale(context)).format(Date(time))

    data class Countdown(val days: Long, val hours: Long, val minutes: Long, val seconds: Long)

    fun countdown(target: Long, now: Long = System.currentTimeMillis()): Countdown {
        val diff = (target - now).coerceAtLeast(0)
        val days = TimeUnit.MILLISECONDS.toDays(diff)
        val hours = TimeUnit.MILLISECONDS.toHours(diff) % 24
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diff) % 60
        val seconds = TimeUnit.MILLISECONDS.toSeconds(diff) % 60
        return Countdown(days, hours, minutes, seconds)
    }

    enum class EventState { UPCOMING, LIVE, ENDED }

    fun eventState(place: PlaceEntity, now: Long = System.currentTimeMillis()): EventState? {
        val start = place.eventStart ?: return null
        val end = place.eventEnd ?: start
        return when {
            now < start -> EventState.UPCOMING
            now <= end -> EventState.LIVE
            else -> EventState.ENDED
        }
    }

    /** "in 3 days", "Today 20:30", "Happening now" */
    fun eventShortText(context: Context, place: PlaceEntity, now: Long = System.currentTimeMillis()): String? {
        val start = place.eventStart ?: return null
        return when (eventState(place, now)) {
            EventState.LIVE -> context.getString(R.string.event_live_short)
            EventState.ENDED -> context.getString(R.string.event_ended_short)
            else -> {
                // Calendar days, so tomorrow evening is "tomorrow" and not "in 2 days"
                val zone = ZoneId.systemDefault()
                val days = ChronoUnit.DAYS.between(
                    Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),
                    Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
                ).toInt()
                val clock = SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(start))
                when {
                    days <= 0 -> context.getString(R.string.event_today, clock)
                    days == 1 -> context.getString(R.string.event_tomorrow, clock)
                    else -> context.resources.getQuantityString(R.plurals.event_in_days, days, days)
                }
            }
        }
    }

    /** "4,6" in Turkish, "4.6" in English */
    fun rating(context: Context, value: Double): String = String.format(locale(context), "%.1f", value)

    /** "Mert Akyıldız" -> "MA" */
    fun initials(name: String): String =
        name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
            .joinToString("") { it.first().uppercase(Locale.forLanguageTag("tr")) }
            .ifEmpty { "?" }
}
