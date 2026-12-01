package com.example.domain

import com.example.data.preferences.AppLanguage
import java.util.Calendar
import java.util.TimeZone

data class CivilDate(
    val year: Int,
    val month: Int,      // 1..12
    val dayOfMonth: Int  // 1..31
)

object DateHelper {

    fun todayEpochDay(): Long {
        val cal = Calendar.getInstance()
        return fromYmd(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    /**
     * Converts year, month (1..12), dayOfMonth (1..31) to civil days since 1970-01-01.
     */
    fun fromYmd(year: Int, month: Int, dayOfMonth: Int): Long {
        val y = year - if (month <= 2) 1 else 0
        val era = if (y >= 0) y / 400 else (y - 399) / 400
        val yoe = y - era * 400
        val mPrime = month + if (month > 2) -3 else 9
        val doy = (153 * mPrime + 2) / 5 + dayOfMonth - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return (era * 146097L + doe - 719468L)
    }

    fun toYmd(epochDay: Long): CivilDate {
        val z = epochDay + 719468L
        val era = if (z >= 0) z / 146097L else (z - 146096L) / 146097L
        val doe = z - era * 146097L
        val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
        val y = yoe + era * 400L
        val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
        val mp = (5L * doy + 2L) / 153L
        val d = doy - (153L * mp + 2L) / 5L + 1L
        val m = mp + if (mp < 10L) 3L else -9L
        val finalYear = y + if (m <= 2L) 1L else 0L
        return CivilDate(finalYear.toInt(), m.toInt(), d.toInt())
    }

    /**
     * ISO day of week: 1 = Monday .. 7 = Sunday.
     */
    fun dayOfWeek(epochDay: Long): Int {
        // 1970-01-01 (epochDay 0) was Thursday (4)
        return (((epochDay + 3L) % 7L + 7L) % 7L + 1L).toInt()
    }

    fun epochDayToUtcMillis(epochDay: Long): Long = epochDay * 86_400_000L

    fun utcMillisToEpochDay(utcMillis: Long): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        return fromYmd(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun daysInMonth(year: Int, month: Int): Int {
        return when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(year)) 29 else 28
            else -> 30
        }
    }

    fun isLeapYear(year: Int): Boolean {
        return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
    }

    fun startOfMonth(year: Int, month: Int): Long = fromYmd(year, month, 1)

    fun endOfMonth(year: Int, month: Int): Long = fromYmd(year, month, daysInMonth(year, month))

    fun quarterOfMonth(month: Int): Int = ((month - 1) / 3) + 1

    fun startOfQuarter(year: Int, quarter: Int): Long {
        val startMonth = (quarter.coerceIn(1, 4) - 1) * 3 + 1
        return startOfMonth(year, startMonth)
    }

    fun endOfQuarter(year: Int, quarter: Int): Long {
        val endMonth = quarter.coerceIn(1, 4) * 3
        return endOfMonth(year, endMonth)
    }

    fun startOfYear(year: Int): Long = fromYmd(year, 1, 1)

    fun endOfYear(year: Int): Long = fromYmd(year, 12, 31)

    fun dayName(dayOfWeek: Int, language: AppLanguage): String {
        return if (language == AppLanguage.UR) {
            when (dayOfWeek) {
                1 -> "پیر"
                2 -> "منگل"
                3 -> "بدھ"
                4 -> "جمعرات"
                5 -> "جمعہ"
                6 -> "ہفتہ"
                7 -> "اتوار"
                else -> ""
            }
        } else {
            when (dayOfWeek) {
                1 -> "Monday"
                2 -> "Tuesday"
                3 -> "Wednesday"
                4 -> "Thursday"
                5 -> "Friday"
                6 -> "Saturday"
                7 -> "Sunday"
                else -> ""
            }
        }
    }

    fun shortDayName(dayOfWeek: Int, language: AppLanguage): String {
        return if (language == AppLanguage.UR) {
            dayName(dayOfWeek, language)
        } else {
            dayName(dayOfWeek, language).take(3)
        }
    }

    fun monthName(month: Int, language: AppLanguage, short: Boolean = false): String {
        return if (language == AppLanguage.UR) {
            when (month) {
                1 -> "جنوری"
                2 -> "فروری"
                3 -> "مارچ"
                4 -> "اپریل"
                5 -> "مئی"
                6 -> "جون"
                7 -> "جولائی"
                8 -> "اگست"
                9 -> "ستمبر"
                10 -> "اکتوبر"
                11 -> "نومبر"
                12 -> "دسمبر"
                else -> ""
            }
        } else {
            val full = when (month) {
                1 -> "January"
                2 -> "February"
                3 -> "March"
                4 -> "April"
                5 -> "May"
                6 -> "June"
                7 -> "July"
                8 -> "August"
                9 -> "September"
                10 -> "October"
                11 -> "November"
                12 -> "December"
                else -> ""
            }
            if (short) full.take(3) else full
        }
    }

    fun quarterLabel(quarter: Int, language: AppLanguage): String {
        return if (language == AppLanguage.UR) {
            when (quarter) {
                1 -> "سہ ماہی 1 (جنوری–مارچ)"
                2 -> "سہ ماہی 2 (اپریل–جون)"
                3 -> "سہ ماہی 3 (جولائی–ستمبر)"
                4 -> "سہ ماہی 4 (اکتوبر–دسمبر)"
                else -> ""
            }
        } else {
            when (quarter) {
                1 -> "Q1 (Jan–Mar)"
                2 -> "Q2 (Apr–Jun)"
                3 -> "Q3 (Jul–Sep)"
                4 -> "Q4 (Oct–Dec)"
                else -> ""
            }
        }
    }

    fun formatDateWithDay(epochDay: Long, language: AppLanguage): String {
        val d = toYmd(epochDay)
        val day = dayName(dayOfWeek(epochDay), language)
        val month = monthName(d.month, language, short = language == AppLanguage.EN)
        return if (language == AppLanguage.UR) {
            "$day، ${d.dayOfMonth} $month ${d.year}"
        } else {
            "$day, $month ${d.dayOfMonth}, ${d.year}"
        }
    }

    fun formatShortDate(epochDay: Long, language: AppLanguage): String {
        val d = toYmd(epochDay)
        val month = monthName(d.month, language, short = true)
        return "${d.dayOfMonth} $month ${d.year}"
    }

    fun formatIsoDate(epochDay: Long): String {
        val d = toYmd(epochDay)
        return "%04d-%02d-%02d".format(d.year, d.month, d.dayOfMonth)
    }

    fun shiftMonth(year: Int, month: Int, deltaMonths: Int): Pair<Int, Int> {
        val totalMonths = year * 12 + (month - 1) + deltaMonths
        val newYear = Math.floorDiv(totalMonths, 12)
        val newMonth = Math.floorMod(totalMonths, 12) + 1
        return newYear to newMonth
    }
}
