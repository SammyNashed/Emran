package io.github.sammynashed.emran.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoField

class RamadanDayTest {
    @Before fun noAdjust() = HijriAdjust.setForTest(0)
    private fun hm(d: LocalDate) = HijriAdjust.hijri(d).let { it.get(ChronoField.MONTH_OF_YEAR) to it.get(ChronoField.DAY_OF_MONTH) }
    private val days = generateSequence(LocalDate.of(2027, 1, 1)) { it.plusDays(1) }.take(120).toList()
    private val first = days.first { hm(it) == (9 to 1) }
    private val last = days.last { hm(it).first == 9 }
    private fun at(d: LocalDate, h: Int, m: Int = 0) = d.atTime(LocalTime.of(h, m))
    private fun line(now: java.time.LocalDateTime) =
        RamadanDay.line(now, at(now.toLocalDate(), 5), at(now.toLocalDate(), 17, 40), at(now.toLocalDate().plusDays(1), 5))

    @Test fun `before fajr it is the suhoor of that day`() {
        val d = first.plusDays(11)
        val l = line(at(d, 3, 30))!!
        assertEquals(12, l.day); assertEquals(false, l.iftar); assertEquals("1:30", RamadanDay.hm(l.left))
    }

    @Test fun `in the day it counts to iftar`() {
        val l = line(at(first.plusDays(11), 15, 9))!!
        assertTrue(l.iftar); assertEquals(12, l.day); assertEquals("2:31", RamadanDay.hm(l.left))
    }

    @Test fun `after maghrib it is the next day's suhoor, including the first night`() {
        assertEquals(13, line(at(first.plusDays(11), 19))!!.day)
        val eve = line(at(first.minusDays(1), 20))!!
        assertEquals(1, eve.day); assertEquals(false, eve.iftar)
    }

    @Test fun `nothing outside Ramadan or on the night before Eid`() {
        assertNull(line(at(first.minusDays(1), 12)))
        assertNull(line(at(last, 20)))
        assertNull(line(at(last.plusDays(1), 12)))
    }
}
