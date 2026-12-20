package io.github.sammynashed.emran.data

import android.content.Context

/**
 * Emran is free. This keeps the one quiet reminder that says so, and the two ways to support it.
 * Rules (Sammy's): never during the first 3 weeks, at most TWICE ever (3 weeks in, then 60 days after), never again after
 * "don't remind me", and a switch in Settings > Help & about > Support Emran. Nothing leaves the phone: these are local prefs.
 * The Ko-fi page and the ShamCash address are the same ones the website shows.
 */
object SupportNudge {
    const val KOFI = "https://ko-fi.com/sammynashed"
    const val SHAM = "aba56daf61774cd800ce194dbdd265a5"

    private const val FIRST_AFTER_MS = 21L * 24 * 3600 * 1000
    private const val SECOND_AFTER_MS = 60L * 24 * 3600 * 1000
    private const val MAX_SHOWS = 2

    private fun p(c: Context) = c.applicationContext.getSharedPreferences("support_nudge", Context.MODE_PRIVATE)

    fun enabled(c: Context): Boolean = p(c).getBoolean("on", true)
    fun setEnabled(c: Context, on: Boolean) = p(c).edit().putBoolean("on", on).apply()

    /** True when the reminder should be shown now. The first call ever only starts the 3-week clock. */
    fun due(c: Context, now: Long = System.currentTimeMillis()): Boolean {
        val pr = p(c)
        val first = pr.getLong("first", 0L)
        if (first == 0L) { pr.edit().putLong("first", now).apply(); return false }
        if (!enabled(c)) return false
        val shown = pr.getInt("shown", 0)
        if (shown >= MAX_SHOWS) return false
        return if (shown == 0) now - first >= FIRST_AFTER_MS else now - pr.getLong("last", 0L) >= SECOND_AFTER_MS
    }

    fun markShown(c: Context, now: Long = System.currentTimeMillis()) {
        val pr = p(c)
        pr.edit().putInt("shown", pr.getInt("shown", 0) + 1).putLong("last", now).apply()
    }
}
