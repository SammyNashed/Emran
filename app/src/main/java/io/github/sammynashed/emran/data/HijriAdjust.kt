package io.github.sammynashed.emran.data

import android.content.Context
import java.time.LocalDate
import java.time.chrono.ChronoLocalDate
import java.time.chrono.HijrahDate

/**
 * The Hijri date the user's country actually follows. The app computes Umm al-Qura; local moon sighting (Syria, and many
 * others) is often a day apart, so the user can shift it by -1, 0 or +1 day (Settings > App > Hijri date).
 * Every Gregorian <-> Hijri conversion in the app goes through here: Calendar, Home badge, widgets, fasting reminders.
 */
object HijriAdjust {
    @Volatile var days: Int = 0
        private set
    @Volatile private var loaded = false

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("emran_settings", Context.MODE_PRIVATE)

    fun ensure(c: Context) { if (!loaded) { days = prefs(c).getInt("hijri_adjust", 0).coerceIn(-1, 1); loaded = true } }

    fun set(c: Context, d: Int) {
        days = d.coerceIn(-1, 1); loaded = true
        prefs(c).edit().putInt("hijri_adjust", days).apply()
    }

    /** Tests only: no Context needed. */
    internal fun setForTest(d: Int) { days = d; loaded = true }

    fun hijri(date: LocalDate): HijrahDate = HijrahDate.from(date.plusDays(days.toLong()))
    fun gregorian(h: ChronoLocalDate): LocalDate = LocalDate.from(h).minusDays(days.toLong())
}
