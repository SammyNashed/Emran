package io.github.sammynashed.emran.data

import io.github.sammynashed.emran.data.FastingDays.Reason
import io.github.sammynashed.emran.service.AdhkarReminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

class FastingDaysTest {
    private val days = generateSequence(LocalDate.of(2026, 1, 1)) { it.plusDays(1) }.takeWhile { it.year <= 2028 }.toList()
    private fun h(d: LocalDate) = HijrahDate.from(d).let { it.get(ChronoField.MONTH_OF_YEAR) to it.get(ChronoField.DAY_OF_MONTH) }

    @Test fun `never in Ramadan, on Eid al-Fitr, Eid al-Adha or the days of Tashreeq`() {
        for (d in days) {
            val (m, day) = h(d)
            if (m == 9 || (m == 10 && day == 1) || (m == 12 && day in 10..13)) assertNull("$d $m/$day", FastingDays.reasonFor(d))
        }
    }

    @Test fun `the special days are named by the Hijri date`() {
        for (d in days) {
            val (m, day) = h(d)
            val r = FastingDays.reasonFor(d)
            when {
                m == 12 && day == 9 -> assertEquals(Reason.ARAFAH, r)
                m == 1 && day == 9 -> assertEquals(Reason.TASUA, r)
                m == 1 && day == 10 -> assertEquals(Reason.ASHURA, r)
                m != 9 && !(m == 12 && day == 13) && day in 13..15 -> assertEquals("$d", Reason.WHITE_DAY, r)
            }
        }
        val arafahs = days.filter { FastingDays.reasonFor(it) == Reason.ARAFAH }
        assertTrue("one Arafah a year, got $arafahs", arafahs.size in 2..3)
    }

    @Test fun `ordinary Mondays and Thursdays`() {
        for (d in days) {
            val (m, day) = h(d)
            val special = m == 9 || (m == 10 && day == 1) || (m == 12 && day in 9..15) || (m == 1 && day in 9..10) || day in 13..15
            if (special) continue
            val r = FastingDays.reasonFor(d)
            when (d.dayOfWeek) {
                DayOfWeek.MONDAY -> assertEquals(Reason.MONDAY, r)
                DayOfWeek.THURSDAY -> assertEquals(Reason.THURSDAY, r)
                else -> assertNull("$d", r)
            }
        }
    }

    @Test fun `the reminder rings the evening before a fast day, never before an ordinary one`() {
        val zone = ZoneId.of("Asia/Damascus")
        var now = LocalDate.of(2026, 3, 1).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        repeat(60) {
            val at = AdhkarReminders.nextTrigger(20 * 60 + 30, now, zone, dayOk = { d -> FastingDays.reasonFor(d.plusDays(1)) != null })
            val eve = java.time.Instant.ofEpochMilli(at).atZone(zone)
            assertEquals(20, eve.hour); assertEquals(30, eve.minute)
            assertTrue("$eve", FastingDays.reasonFor(eve.toLocalDate().plusDays(1)) != null)
            now = at + 60_000
        }
    }
}
