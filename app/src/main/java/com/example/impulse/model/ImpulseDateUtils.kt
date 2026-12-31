package com.example.impulse.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object ImpulseDateUtils {

    private val DATE_KEY_REGEX = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$")

    private val MONTH_NAMES_ES = listOf(
        "Enero",
        "Febrero",
        "Marzo",
        "Abril",
        "Mayo",
        "Junio",
        "Julio",
        "Agosto",
        "Septiembre",
        "Octubre",
        "Noviembre",
        "Diciembre"
    )

    fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMillis
        return formatDateKey(
            year = cal.get(Calendar.YEAR),
            month1Based = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatDateKey(year: Int, month1Based: Int, day: Int): String {
        return String.format(Locale.US, "%04d-%02d-%02d", year, month1Based, day)
    }

    fun parseDateKey(key: String): Triple<Int, Int, Int>? {
        val match = DATE_KEY_REGEX.matchEntire(key.trim()) ?: return null
        val year = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val day = match.groupValues[3].toIntOrNull() ?: return null
        if (month !in 1..12) return null
        val maxDay = daysInMonth(year, month)
        if (day !in 1..maxDay) return null
        return Triple(year, month, day)
    }

    private fun calendarForDateKey(dateKey: String): Calendar {
        val (year, month, day) = parseDateKey(dateKey)
            ?: throw IllegalArgumentException("Clave de fecha inválida: $dateKey")
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    fun previousDateKey(dateKey: String): String {
        val cal = calendarForDateKey(dateKey)
        cal.add(Calendar.DAY_OF_MONTH, -1)
        return formatDateKey(
            year = cal.get(Calendar.YEAR),
            month1Based = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun nextDateKey(dateKey: String): String {
        val cal = calendarForDateKey(dateKey)
        cal.add(Calendar.DAY_OF_MONTH, 1)
        return formatDateKey(
            year = cal.get(Calendar.YEAR),
            month1Based = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun shiftMonth(year: Int, month1Based: Int, deltaMonths: Int): Pair<Int, Int> {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 12)
        }
        cal.add(Calendar.MONTH, deltaMonths)
        return Pair(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun daysInMonth(year: Int, month1Based: Int): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month1Based - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 12)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /**
     * Returns 0 for Monday through 6 for Sunday.
     */
    fun firstWeekdayMondayBased(year: Int, month1Based: Int): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month1Based - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 12)
        }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }
    }

    fun monthTitleEs(year: Int, month1Based: Int): String {
        val name = MONTH_NAMES_ES.getOrElse(month1Based - 1) { "Mes" }
        return "$name $year"
    }

    fun formatCurrentMomentEs(nowMillis: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("d MMM · HH:mm", Locale.forLanguageTag("es"))
        return formatter.format(Date(nowMillis))
    }

    fun formatShortDateEs(dateKey: String): String {
        val parsed = parseDateKey(dateKey) ?: return dateKey
        val cal = calendarForDateKey(dateKey)
        val formatter = SimpleDateFormat("d 'de' MMM yyyy", Locale.forLanguageTag("es"))
        return if (parsed.first > 0) formatter.format(cal.time) else dateKey
    }

    /**
     * Returns Pair(currentStreak, bestStreak).
     * If today is RELAPSE, current streak is 0.
     * If today is unmarked, continues counting from yesterday so streak doesn't drop at midnight.
     */
    fun calculateStreaks(
        dayStatuses: Map<String, SobrietyDayStatus>,
        todayKey: String
    ): Pair<Int, Int> {
        val todayStatus = dayStatuses[todayKey]
        val currentStreak = if (todayStatus == SobrietyDayStatus.RELAPSE) {
            0
        } else {
            val anchor = when {
                todayStatus == SobrietyDayStatus.SOBER -> todayKey
                parseDateKey(todayKey) != null -> previousDateKey(todayKey).takeIf {
                    dayStatuses[it] == SobrietyDayStatus.SOBER
                }
                else -> null
            }
            if (anchor == null) {
                0
            } else {
                var count = 0
                var cursor: String = anchor
                while (dayStatuses[cursor] == SobrietyDayStatus.SOBER) {
                    count++
                    cursor = previousDateKey(cursor)
                }
                count
            }
        }

        val sortedSoberDates = dayStatuses
            .filter { (key, status) -> status == SobrietyDayStatus.SOBER && parseDateKey(key) != null }
            .keys
            .sorted()

        var bestStreak = 0
        var run = 0
        var prevKey: String? = null
        for (dateKey in sortedSoberDates) {
            run = if (prevKey != null && nextDateKey(prevKey) == dateKey) {
                run + 1
            } else {
                1
            }
            if (run > bestStreak) bestStreak = run
            prevKey = dateKey
        }

        return Pair(currentStreak, maxOf(bestStreak, currentStreak))
    }
}
