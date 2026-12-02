package com.example.core.time

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Immutable, API-24-safe local calendar date (ISO-8601 proleptic Gregorian)
 * avoiding java.time API-26 runtime requirements while supporting exact
 * week, month, leap-year, and year-boundary arithmetic.
 */
data class TrainingDate(
    val year: Int,
    val month: Int, // 1..12
    val dayOfMonth: Int, // 1..31
) : Comparable<TrainingDate> {

    init {
        require(month in 1..12) { "Month must be in 1..12, got $month" }
        val maxDay = daysInMonth(year, month)
        require(dayOfMonth in 1..maxDay) {
            "Day $dayOfMonth out of range 1..$maxDay for $year-$month"
        }
    }

    /** ISO-8601 date string YYYY-MM-DD (lexicographically sortable). */
    fun toIsoString(): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month, dayOfMonth)

    /** ISO day of week: 1 = Monday .. 7 = Sunday. */
    fun dayOfWeek(): Int {
        val cal = toUtcCalendar()
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    /** Returns Monday of the ISO calendar week containing this date. */
    fun startOfIsoWeek(): TrainingDate = minusDays(dayOfWeek() - 1)

    /** Returns Sunday of the ISO calendar week containing this date. */
    fun endOfIsoWeek(): TrainingDate = startOfIsoWeek().plusDays(6)

    fun plusDays(days: Int): TrainingDate {
        if (days == 0) return this
        val cal = toUtcCalendar()
        cal.add(Calendar.DAY_OF_YEAR, days)
        return TrainingDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun minusDays(days: Int): TrainingDate = plusDays(-days)

    fun weekDates(): List<TrainingDate> {
        val monday = startOfIsoWeek()
        return List(7) { offset -> monday.plusDays(offset) }
    }

    fun shortDayOfWeekLabel(): String = when (dayOfWeek()) {
        1 -> "MON"
        2 -> "TUE"
        3 -> "WED"
        4 -> "THU"
        5 -> "FRI"
        6 -> "SAT"
        7 -> "SUN"
        else -> "MON"
    }

    fun singleLetterDayLabel(): String = when (dayOfWeek()) {
        1 -> "M"
        2 -> "T"
        3 -> "W"
        4 -> "T"
        5 -> "F"
        6 -> "S"
        7 -> "S"
        else -> "M"
    }

    fun shortMonthLabel(): String = when (month) {
        1 -> "JAN"
        2 -> "FEB"
        3 -> "MAR"
        4 -> "APR"
        5 -> "MAY"
        6 -> "JUN"
        7 -> "JUL"
        8 -> "AUG"
        9 -> "SEP"
        10 -> "OCT"
        11 -> "NOV"
        12 -> "DEC"
        else -> "JAN"
    }

    fun fullMonthLabel(): String = when (month) {
        1 -> "JANUARY"
        2 -> "FEBRUARY"
        3 -> "MARCH"
        4 -> "APRIL"
        5 -> "MAY"
        6 -> "JUNE"
        7 -> "JULY"
        8 -> "AUGUST"
        9 -> "SEPTEMBER"
        10 -> "OCTOBER"
        11 -> "NOVEMBER"
        12 -> "DECEMBER"
        else -> "JANUARY"
    }

    fun monthYearLabel(): String = "${fullMonthLabel()} $year"

    fun firstOfMonth(): TrainingDate = TrainingDate(year, month, 1)

    fun previousMonthFirstDay(): TrainingDate =
        if (month == 1) TrainingDate(year - 1, 12, 1) else TrainingDate(year, month - 1, 1)

    fun nextMonthFirstDay(): TrainingDate =
        if (month == 12) TrainingDate(year + 1, 1, 1) else TrainingDate(year, month + 1, 1)

    fun editorialHeaderDate(): String =
        "${shortDayOfWeekLabel()}, ${shortMonthLabel()} $dayOfMonth"

    fun fullEditorialDate(): String =
        "${shortDayOfWeekLabel()} · ${shortMonthLabel()} $dayOfMonth, $year"

    fun weekRangeLabel(): String {
        val start = startOfIsoWeek()
        val end = endOfIsoWeek()
        return when {
            start.year != end.year ->
                "${start.shortMonthLabel()} ${start.dayOfMonth}, ${start.year} – ${end.shortMonthLabel()} ${end.dayOfMonth}, ${end.year}"
            start.month != end.month ->
                "${start.shortMonthLabel()} ${start.dayOfMonth} – ${end.shortMonthLabel()} ${end.dayOfMonth}"
            else ->
                "${start.shortMonthLabel()} ${start.dayOfMonth} – ${end.dayOfMonth}"
        }
    }

    override fun compareTo(other: TrainingDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return dayOfMonth.compareTo(other.dayOfMonth)
    }

    private fun toUtcCalendar(): Calendar =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, dayOfMonth, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

    companion object {
        fun fromIsoString(iso: String): TrainingDate {
            val parts = iso.trim().split("-")
            require(parts.size == 3) { "Invalid ISO date: $iso" }
            return TrainingDate(
                year = parts[0].toInt(),
                month = parts[1].toInt(),
                dayOfMonth = parts[2].toInt(),
            )
        }

        fun fromIsoStringOrNull(iso: String): TrainingDate? =
            runCatching { fromIsoString(iso) }.getOrNull()

        fun isLeapYear(year: Int): Boolean =
            (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

        fun daysInMonth(year: Int, month: Int): Int = when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(year)) 29 else 28
            else -> throw IllegalArgumentException("Invalid month $month")
        }
    }
}

enum class GreetingPeriod {
    MORNING,
    AFTERNOON,
    EVENING,
}

object GreetingResolver {
    fun resolve(hourOfDay: Int): GreetingPeriod = when (hourOfDay) {
        in 5..11 -> GreetingPeriod.MORNING
        in 12..16 -> GreetingPeriod.AFTERNOON
        else -> GreetingPeriod.EVENING
    }
}

interface ClockProvider {
    fun today(): TrainingDate
    fun currentHourOfDay(): Int
    fun currentTimeMillis(): Long
    fun timeZoneId(): String
}

class SystemClockProvider(
    private val timeZoneProvider: () -> TimeZone = { TimeZone.getDefault() },
) : ClockProvider {
    override fun today(): TrainingDate {
        val cal = Calendar.getInstance(timeZoneProvider())
        return TrainingDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    override fun currentHourOfDay(): Int {
        val cal = Calendar.getInstance(timeZoneProvider())
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    override fun currentTimeMillis(): Long = System.currentTimeMillis()

    override fun timeZoneId(): String = timeZoneProvider().id
}
