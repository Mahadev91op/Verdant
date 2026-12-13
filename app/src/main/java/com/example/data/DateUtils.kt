package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Timezone-safe date utilities standardized on Asia/Kolkata (IST, UTC+05:30)
 * for consistent midnight boundaries and 365 Active-Day progression across devices.
 */
object DateUtils {
    const val DEPLOYMENT_TIMEZONE_ID: String = "Asia/Kolkata"

    @Volatile
    private var activeTimeZone: TimeZone = TimeZone.getTimeZone(DEPLOYMENT_TIMEZONE_ID)

    fun deploymentTimeZone(): TimeZone = activeTimeZone

    /**
     * Allows deterministic testing across timezone changes while defaulting to Asia/Kolkata.
     */
    internal fun setTimeZoneForTest(zoneId: String = DEPLOYMENT_TIMEZONE_ID) {
        activeTimeZone = TimeZone.getTimeZone(zoneId)
    }

    private fun localCalendar(epochMs: Long? = null, tz: TimeZone = activeTimeZone): Calendar =
        Calendar.getInstance(tz).apply {
            if (epochMs != null) timeInMillis = epochMs
        }

    fun todayDateKey(): String = formatDateKey(localCalendar())

    /**
     * Converts any UTC epoch timestamp into a canonical YYYY-MM-DD date key in Asia/Kolkata (or specified TZ).
     * Guarantees consistent midnight boundaries even when a user travels or alters device timezone.
     */
    fun dateKeyForEpochMs(epochMs: Long, tz: TimeZone = activeTimeZone): String =
        formatDateKey(localCalendar(epochMs = epochMs, tz = tz))

    fun formatDateKey(cal: Calendar): String {
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    fun dateKeyOffset(daysOffset: Int, baseEpochMs: Long? = null): String {
        val cal = localCalendar(epochMs = baseEpochMs)
        cal.add(Calendar.DAY_OF_YEAR, daysOffset)
        return formatDateKey(cal)
    }

    fun parseDateKey(dateKey: String, tz: TimeZone = activeTimeZone): Calendar {
        val cal = localCalendar(tz = tz)
        val parts = dateKey.split("-")
        if (parts.size == 3) {
            val y = parts[0].toIntOrNull() ?: cal.get(Calendar.YEAR)
            val m = (parts[1].toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
            val d = parts[2].toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
            cal.set(y, m, d, 12, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
        }
        return cal
    }

    fun greetingForCurrentHour(): String {
        val hour = localCalendar().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 4..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            else -> "Good Evening"
        }
    }

    fun formatShortDateHeader(dateKey: String = todayDateKey()): String {
        val cal = parseDateKey(dateKey)
        val sdf = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
        sdf.timeZone = activeTimeZone
        return sdf.format(cal.time)
    }

    fun formatMonthYear(year: Int, monthZeroBased: Int): String {
        val cal = localCalendar()
        cal.set(year, monthZeroBased, 1)
        val sdf = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        sdf.timeZone = activeTimeZone
        return sdf.format(cal.time)
    }

    fun currentIsoDayOfWeek(dateKey: String = todayDateKey()): Int {
        val cal = parseDateKey(dateKey)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
    }

    fun currentMinutesOfDay(epochMs: Long? = null): Int {
        val cal = localCalendar(epochMs = epochMs)
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun currentHourOfDay(epochMs: Long? = null): Int =
        localCalendar(epochMs = epochMs).get(Calendar.HOUR_OF_DAY)

    /**
     * Checks whether current Asia/Kolkata time falls within quiet hours (supports overnight ranges like 22:00..07:00).
     */
    fun isWithinQuietHours(
        startHHmm: String,
        endHHmm: String,
        nowMinutes: Int = currentMinutesOfDay()
    ): Boolean {
        val start = parseHHmmToMinutes(startHHmm) ?: return false
        val end = parseHHmmToMinutes(endHHmm) ?: return false
        return if (start <= end) {
            nowMinutes in start..end
        } else {
            nowMinutes >= start || nowMinutes <= end
        }
    }

    fun parseHHmmToMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun formatMinutesToTimeLabel(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 1439)
        val h24 = clamped / 60
        val m = clamped % 60
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%02d:%02d %s", h12, m, amPm)
    }

    fun formatMinutesTo24h(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 1439)
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
    }

    fun formatTimeRange(startMinutes: Int, endMinutes: Int): String {
        return "${formatMinutesToTimeLabel(startMinutes)} – ${formatMinutesToTimeLabel(endMinutes)}"
    }

    fun formatDurationHoursMinutes(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h 0m"
            else -> "${m}m"
        }
    }

    fun currentWeekStrip(): List<WeekDayItem> {
        val today = localCalendar()
        val todayKey = formatDateKey(today)
        val isoDow = currentIsoDayOfWeek(todayKey)
        val monday = localCalendar()
        monday.add(Calendar.DAY_OF_YEAR, -(isoDow - 1))
        val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        return (0 until 7).map { i ->
            val c = (monday.clone() as Calendar)
            c.add(Calendar.DAY_OF_YEAR, i)
            val key = formatDateKey(c)
            WeekDayItem(
                label = labels[i],
                dayNumber = c.get(Calendar.DAY_OF_MONTH),
                dateKey = key,
                isToday = key == todayKey
            )
        }
    }

    fun lastNDaysKeys(n: Int): List<String> {
        return (n - 1 downTo 0).map { offset -> dateKeyOffset(-offset) }
    }

    fun daysBetween(olderKey: String, newerKey: String): Int {
        if (olderKey.isBlank() || newerKey.isBlank()) return 999
        val c1 = parseDateKey(olderKey)
        val c2 = parseDateKey(newerKey)
        val diffMs = c2.timeInMillis - c1.timeInMillis
        return (diffMs / (24L * 60L * 60L * 1000L)).toInt()
    }

    fun monthGridDays(year: Int, monthZeroBased: Int): List<CalendarDayCell> {
        val firstDay = localCalendar().apply {
            set(year, monthZeroBased, 1, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val firstIsoDow = when (firstDay.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
        val leadingEmpty = firstIsoDow - 1
        val gridStart = (firstDay.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -leadingEmpty)
        }
        val todayKey = todayDateKey()
        return (0 until 42).map { i ->
            val c = (gridStart.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, i) }
            val key = formatDateKey(c)
            CalendarDayCell(
                dateKey = key,
                dayOfMonth = c.get(Calendar.DAY_OF_MONTH),
                inCurrentMonth = c.get(Calendar.MONTH) == monthZeroBased,
                isToday = key == todayKey
            )
        }
    }

    fun formatSessionRangeFromNow(durationMinutes: Int): String {
        val nowMs = System.currentTimeMillis()
        val startMs = nowMs - durationMinutes * 60_000L
        val sdf = SimpleDateFormat("hh:mm", Locale.getDefault())
        val sdfEnd = SimpleDateFormat("hh:mm a", Locale.getDefault())
        sdf.timeZone = activeTimeZone
        sdfEnd.timeZone = activeTimeZone
        return "${sdf.format(Date(startMs))} – ${sdfEnd.format(Date(nowMs))}"
    }
}

data class WeekDayItem(
    val label: String,
    val dayNumber: Int,
    val dateKey: String,
    val isToday: Boolean
)

data class CalendarDayCell(
    val dateKey: String,
    val dayOfMonth: Int,
    val inCurrentMonth: Boolean,
    val isToday: Boolean
)
