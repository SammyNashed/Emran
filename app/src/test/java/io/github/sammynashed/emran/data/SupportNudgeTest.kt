package io.github.sammynashed.emran.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SupportNudgeTest {
    private val day = 24L * 3600 * 1000
    private val ctx get() = ApplicationProvider.getApplicationContext<Context>()
    private fun fresh() = ctx.getSharedPreferences("support_nudge", Context.MODE_PRIVATE).edit().clear().commit()

    @Test fun `first call only starts the clock, nothing shows for three weeks`() {
        fresh(); val t0 = 1_000_000_000_000L
        assertFalse(SupportNudge.due(ctx, t0))
        assertFalse(SupportNudge.due(ctx, t0 + 20 * day))
        assertTrue(SupportNudge.due(ctx, t0 + 21 * day))
    }

    @Test fun `shows at most twice ever, the second 60 days after the first`() {
        fresh(); val t0 = 1_000_000_000_000L
        SupportNudge.due(ctx, t0)
        val first = t0 + 22 * day
        assertTrue(SupportNudge.due(ctx, first)); SupportNudge.markShown(ctx, first)
        assertFalse(SupportNudge.due(ctx, first + 59 * day))
        val second = first + 60 * day
        assertTrue(SupportNudge.due(ctx, second)); SupportNudge.markShown(ctx, second)
        assertFalse(SupportNudge.due(ctx, second + 400 * day))
    }

    @Test fun `switched off means never, even when it would be due`() {
        fresh(); val t0 = 1_000_000_000_000L
        SupportNudge.due(ctx, t0)
        SupportNudge.setEnabled(ctx, false)
        assertFalse(SupportNudge.due(ctx, t0 + 100 * day))
        SupportNudge.setEnabled(ctx, true)
        assertTrue(SupportNudge.due(ctx, t0 + 100 * day))
    }

    @Test fun `addresses are the website ones`() {
        assertEquals("https://ko-fi.com/sammynashed", SupportNudge.KOFI)
        assertEquals(32, SupportNudge.SHAM.length)
    }
}
