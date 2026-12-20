package io.github.sammynashed.emran.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class HijriAdjustTest {
    @After fun reset() = HijriAdjust.setForTest(0)

    @Test fun `round trip is exact for every offset`() {
        for (off in -1..1) {
            HijriAdjust.setForTest(off)
            var d = LocalDate.of(2026, 1, 1)
            repeat(800) { assertEquals(d, HijriAdjust.gregorian(HijriAdjust.hijri(d))); d = d.plusDays(1) }
        }
    }

    @Test fun `plus one day moves every Hijri event one Gregorian day earlier`() {
        val days = generateSequence(LocalDate.of(2026, 1, 1)) { it.plusDays(1) }.takeWhile { it.year <= 2027 }.toList()
        HijriAdjust.setForTest(0); val arafah0 = days.filter { FastingDays.reasonFor(it) == FastingDays.Reason.ARAFAH }
        HijriAdjust.setForTest(1); val arafah1 = days.filter { FastingDays.reasonFor(it) == FastingDays.Reason.ARAFAH }
        assertEquals(arafah0.map { it.minusDays(1) }, arafah1)
    }
}
