package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

data class YearMonthKey(
    val year: Int,
    val month: Int // 1..12
) : Comparable<YearMonthKey> {

    fun toStorageString(): String = String.format(Locale.US, "%04d-%02d", year, month)

    fun previous(): YearMonthKey =
        if (month <= 1) YearMonthKey(year - 1, 12) else YearMonthKey(year, month - 1)

    fun next(): YearMonthKey =
        if (month >= 12) YearMonthKey(year + 1, 1) else YearMonthKey(year, month + 1)

    fun formatGermanLabel(): String {
        val monthName = GERMAN_MONTHS.getOrElse(month - 1) { "" }
        return "$monthName $year"
    }

    override fun compareTo(other: YearMonthKey): Int {
        return if (year != other.year) year.compareTo(other.year) else month.compareTo(other.month)
    }

    companion object {
        private val GERMAN_MONTHS = listOf(
            "Januar", "Februar", "März", "April", "Mai", "Juni",
            "Juli", "August", "September", "Oktober", "November", "Dezember"
        )

        fun current(): YearMonthKey {
            val cal = Calendar.getInstance()
            return YearMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        }

        fun parse(raw: String): YearMonthKey? {
            val parts = raw.split("-")
            if (parts.size != 2) return null
            val year = parts[0].toIntOrNull() ?: return null
            val month = parts[1].toIntOrNull() ?: return null
            if (month !in 1..12) return null
            return YearMonthKey(year, month)
        }
    }
}

object DateTimeUtils {
    private const val MILLIS_PER_DAY = 86_400_000L

    fun todayEpochDay(): Long {
        val cal = Calendar.getInstance()
        return ymdToEpochDay(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun millisToEpochDayLocal(millis: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return ymdToEpochDay(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun millisToMinutesOfDayLocal(millis: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun ymdToEpochDay(year: Int, month: Int, day: Int): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
        }
        return utc.timeInMillis / MILLIS_PER_DAY
    }

    fun epochDayToUtcMillis(epochDay: Long): Long = epochDay * MILLIS_PER_DAY

    fun utcMillisToEpochDay(utcMillis: Long): Long = utcMillis / MILLIS_PER_DAY

    fun epochDayToYearMonth(epochDay: Long): YearMonthKey {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * MILLIS_PER_DAY
        }
        return YearMonthKey(
            year = utc.get(Calendar.YEAR),
            month = utc.get(Calendar.MONTH) + 1
        )
    }

    fun endOfMonthEpochDay(yearMonth: YearMonthKey): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(yearMonth.year, yearMonth.month - 1, 1, 0, 0, 0)
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
        }
        return utc.timeInMillis / MILLIS_PER_DAY
    }

    fun endOfYearEpochDay(year: Int): Long = ymdToEpochDay(year, 12, 31)

    fun formatEpochDayGermanShort(epochDay: Long): String {
        val sdf = SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(epochDay * MILLIS_PER_DAY))
    }

    fun formatEpochDayGermanWithWeekday(epochDay: Long): String {
        val sdf = SimpleDateFormat("EE, dd.MM.yyyy", Locale.GERMANY).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(epochDay * MILLIS_PER_DAY))
    }

    fun formatClockTimeMillis(millis: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.GERMANY)
        return sdf.format(Date(millis))
    }

    fun formatDateTimeGerman(millis: Long): String {
        val sdf = SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.GERMANY)
        return sdf.format(Date(millis))
    }

    fun formatFileTimestamp(millis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatFileDate(millis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatMinutesOfDay(minutesOfDay: Int): String {
        val clamped = minutesOfDay.coerceIn(0, 1439)
        val hours = clamped / 60
        val minutes = clamped % 60
        return String.format(Locale.GERMANY, "%02d:%02d", hours, minutes)
    }

    fun formatElapsedSeconds(elapsedMillis: Long): String {
        val totalSeconds = (elapsedMillis.coerceAtLeast(0L)) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatSignedHoursMinutes(signedMinutes: Int, suffix: String = " Std."): String {
        val sign = when {
            signedMinutes > 0 -> "+"
            signedMinutes < 0 -> "−"
            else -> ""
        }
        val absMinutes = abs(signedMinutes)
        val hours = absMinutes / 60
        val mins = absMinutes % 60
        return String.format(Locale.GERMANY, "%s%d:%02d%s", sign, hours, mins, suffix)
    }

    fun formatUnsignedHoursMinutes(minutes: Int, suffix: String = " Std."): String {
        val absMinutes = abs(minutes)
        val hours = absMinutes / 60
        val mins = absMinutes % 60
        return String.format(Locale.GERMANY, "%d:%02d%s", hours, mins, suffix)
    }

    fun formatDecimalHoursGerman(minutes: Int, includeSign: Boolean = false): String {
        val sign = when {
            !includeSign -> ""
            minutes > 0 -> "+"
            minutes < 0 -> "-"
            else -> ""
        }
        val hoursDecimal = abs(minutes) / 60.0
        return String.format(Locale.GERMANY, "%s%.2f h", sign, hoursDecimal)
    }

    fun formatCompactHoursGerman(minutes: Int): String {
        val absMinutes = abs(minutes)
        return if (absMinutes % 60 == 0) {
            "${absMinutes / 60} h"
        } else if (absMinutes % 30 == 0) {
            String.format(Locale.GERMANY, "%.1f h", absMinutes / 60.0)
        } else {
            String.format(Locale.GERMANY, "%.2f h", absMinutes / 60.0)
        }
    }

    /**
     * Calculates full workdays equivalent to the configured SD day length (e.g. 7.5 h SD: 6 h -> 0, 9 h -> 1).
     */
    fun fullSdWorkDays(balanceMinutes: Int, sdDayMinutes: Int): Int {
        if (balanceMinutes <= 0 || sdDayMinutes <= 0) return 0
        return balanceMinutes / sdDayMinutes
    }

    fun formatFullWorkDaysGerman(days: Int): String {
        val safe = days.coerceAtLeast(0)
        return if (safe == 1) "1 Tag" else "$safe Tage"
    }

    fun balanceAfterSdBooking(
        currentTotalBalanceMinutes: Int,
        sdDurationMinutes: Int,
        existingEntrySignedMinutes: Int = 0
    ): Int = currentTotalBalanceMinutes - existingEntrySignedMinutes - sdDurationMinutes

    fun willSdBookingCauseNegativeBalance(
        currentTotalBalanceMinutes: Int,
        sdDurationMinutes: Int,
        existingEntrySignedMinutes: Int = 0
    ): Boolean = balanceAfterSdBooking(
        currentTotalBalanceMinutes = currentTotalBalanceMinutes,
        sdDurationMinutes = sdDurationMinutes,
        existingEntrySignedMinutes = existingEntrySignedMinutes
    ) < 0
}
