package io.github.sammynashed.emran.data

import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoField

/**
 * What Home says during Ramadan, under the countdown. Before Fajr: suhoor ends at Fajr. Between Fajr and Maghrib: iftar at
 * Maghrib. After Maghrib the Hijri day has already turned, so it is the NEXT day's suhoor (the night before 1 Ramadan
 * included, the night before Eid excluded). Uses the user's Hijri adjustment.
 */
object RamadanDay {
    data class Line(val day: Int, val iftar: Boolean, val at: LocalDateTime, val left: Duration)

    fun line(now: LocalDateTime, fajr: LocalDateTime, maghrib: LocalDateTime, tomorrowFajr: LocalDateTime): Line? {
        val today = now.toLocalDate()
        fun ramadanDay(d: java.time.LocalDate): Int? = HijriAdjust.hijri(d).let { if (it.get(ChronoField.MONTH_OF_YEAR) == 9) it.get(ChronoField.DAY_OF_MONTH) else null }
        return when {
            now.isBefore(fajr) -> ramadanDay(today)?.let { Line(it, false, fajr, Duration.between(now, fajr)) }
            now.isBefore(maghrib) -> ramadanDay(today)?.let { Line(it, true, maghrib, Duration.between(now, maghrib)) }
            else -> ramadanDay(today.plusDays(1))?.let { Line(it, false, tomorrowFajr, Duration.between(now, tomorrowFajr)) }
        }
    }

    fun hm(d: Duration): String = d.seconds.coerceAtLeast(0).let { "%d:%02d".format(it / 3600, (it % 3600) / 60) }
}
