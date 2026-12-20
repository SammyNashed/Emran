package io.github.sammynashed.emran.data

import java.time.Duration

/** A length of time the way a person says it: "24 minutes", "1 hour 12 minutes", "ساعة و12 دقيقة". */
object HumanTime {
    private fun unit(n: Long, one: String, two: String, few: String, many: String) = when {
        n == 1L -> one
        n == 2L -> two
        n % 100 in 3..10 -> "$n $few"
        else -> "$n $many"
    }

    /** Rounded UP to the minute, so "in 1 minute" is true until the last second; under a minute it is said in seconds. */
    fun say(d: Duration, ar: Boolean): String {
        val s = d.seconds.coerceAtLeast(0)
        if (s < 60) return if (ar) unit(s, "ثانية", "ثانيتين", "ثوانٍ", "ثانية") else if (s == 1L) "1 second" else "$s seconds"
        val total = (s + 59) / 60
        val h = total / 60
        val m = total % 60
        val hours = if (ar) unit(h, "ساعة", "ساعتين", "ساعات", "ساعة") else if (h == 1L) "1 hour" else "$h hours"
        val mins = if (ar) unit(m, "دقيقة", "دقيقتين", "دقائق", "دقيقة") else if (m == 1L) "1 minute" else "$m minutes"
        return when {
            h == 0L -> mins
            m == 0L -> hours
            ar -> "$hours و$mins"
            else -> "$hours $mins"
        }
    }
}
