package io.github.sammynashed.emran.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/**
 * Which voluntary (Sunnah) fast a date is, if any. Same Hijri calendar as the rest of the app (HijrahDate, Umm al-Qura).
 * Never a fast day: Ramadan (it is obligatory, not a reminder), Eid al-Fitr (1 Shawwal), Eid al-Adha and the days of
 * Tashreeq (10-13 Dhul-Hijjah), where fasting is forbidden. Strongest reason wins: Arafah, then Tasu'a/Ashura,
 * then the white days (13-15), then Monday/Thursday.
 */
object FastingDays {
    enum class Reason { ARAFAH, TASUA, ASHURA, WHITE_DAY, MONDAY, THURSDAY }

    fun reasonFor(date: LocalDate): Reason? {
        val h = runCatching { HijriAdjust.hijri(date) }.getOrNull() ?: return null
        val m = h.get(ChronoField.MONTH_OF_YEAR)
        val d = h.get(ChronoField.DAY_OF_MONTH)
        if (m == 9) return null
        if (m == 10 && d == 1) return null
        if (m == 12 && d in 10..13) return null
        if (m == 12 && d == 9) return Reason.ARAFAH
        if (m == 1 && d == 9) return Reason.TASUA
        if (m == 1 && d == 10) return Reason.ASHURA
        if (d in 13..15) return Reason.WHITE_DAY
        return when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> Reason.MONDAY
            DayOfWeek.THURSDAY -> Reason.THURSDAY
            else -> null
        }
    }

    fun title(r: Reason, ar: Boolean): String = when (r) {
        Reason.ARAFAH -> if (ar) "غدًا يوم عرفة" else "Tomorrow is the Day of Arafah"
        Reason.TASUA -> if (ar) "غدًا تاسوعاء" else "Tomorrow is Tasu'a (9 Muharram)"
        Reason.ASHURA -> if (ar) "غدًا يوم عاشوراء" else "Tomorrow is Ashura"
        Reason.WHITE_DAY -> if (ar) "غدًا من الأيام البيض" else "Tomorrow is one of the white days"
        Reason.MONDAY -> if (ar) "غدًا الاثنين" else "Tomorrow is Monday"
        Reason.THURSDAY -> if (ar) "غدًا الخميس" else "Tomorrow is Thursday"
    }

    /** The hadith behind the fast, with where it is narrated. */
    fun hadith(r: Reason, ar: Boolean): String = when (r) {
        Reason.ARAFAH -> if (ar) "قال النبي ﷺ: «صيامُ يومِ عرفةَ أحتسبُ على اللهِ أن يُكفِّرَ السنةَ التي قبلَه والسنةَ التي بعدَه» (رواه مسلم 1162)"
            else "The Prophet Muhammad ﷺ said: “Fasting the Day of Arafah, I hope from Allah, expiates the year before it and the year after it.” (Muslim 1162)"
        Reason.ASHURA -> if (ar) "قال النبي ﷺ: «وصيامُ يومِ عاشوراءَ أحتسبُ على اللهِ أن يُكفِّرَ السنةَ التي قبلَه» (رواه مسلم 1162)"
            else "The Prophet Muhammad ﷺ said: “Fasting the day of Ashura, I hope from Allah, expiates the year before it.” (Muslim 1162)"
        Reason.TASUA -> if (ar) "قال النبي ﷺ: «لئن بقيتُ إلى قابلٍ لأصومنَّ التاسعَ» (رواه مسلم 1134)"
            else "The Prophet Muhammad ﷺ said: “If I live until next year, I will fast the ninth.” (Muslim 1134)"
        Reason.WHITE_DAY -> if (ar) "قال النبي ﷺ: «إذا صمتَ من الشهرِ ثلاثةَ أيامٍ فصُمْ ثلاثَ عشرةَ وأربعَ عشرةَ وخمسَ عشرةَ» (رواه الترمذي 761)"
            else "The Prophet Muhammad ﷺ said: “If you fast three days of the month, fast the thirteenth, fourteenth and fifteenth.” (al-Tirmidhi 761)"
        Reason.MONDAY, Reason.THURSDAY -> if (ar) "قال النبي ﷺ: «تُعرَضُ الأعمالُ يومَ الاثنينِ والخميسِ، فأُحبُّ أن يُعرَضَ عملي وأنا صائم» (رواه الترمذي 747)"
            else "The Prophet Muhammad ﷺ said: “Deeds are presented on Monday and Thursday, and I love that my deeds are presented while I am fasting.” (al-Tirmidhi 747)"
    }
}
