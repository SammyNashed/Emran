package io.github.sammynashed.emran.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration

class HumanTimeTest {
    private fun en(s: Long) = HumanTime.say(Duration.ofSeconds(s), false)
    private fun ar(s: Long) = HumanTime.say(Duration.ofSeconds(s), true).replace("\u200F", "")

    @Test fun english() {
        assertEquals("42 seconds", en(42))
        assertEquals("1 minute", en(60))
        assertEquals("2 minutes", en(61))
        assertEquals("1 hour", en(3600))
        assertEquals("1 hour 12 minutes", en(72 * 60))
        assertEquals("11 hours 1 minute", en(661 * 60))
    }

    @Test fun arabicPlurals() {
        assertEquals("دقيقة", ar(60))
        assertEquals("دقيقتين", ar(120))
        assertEquals("5 دقائق", ar(300))
        assertEquals("24 دقيقة", ar(24 * 60))
        assertEquals("ساعة و12 دقيقة", ar(72 * 60))
        assertEquals("ساعتين", ar(7200))
        assertEquals("3 ساعات ودقيقتين", ar(182 * 60))
    }
}
