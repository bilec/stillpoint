package com.dtsykunov.pause

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class PrefsTest {
    private val c: Context = RuntimeEnvironment.getApplication()

    @Test
    fun recordAttemptCountsOnlyTheLast24Hours() {
        val now = System.currentTimeMillis()
        val hour = 60 * 60 * 1000L
        c.getSharedPreferences("pause_prefs", Context.MODE_PRIVATE).edit()
            .putString("attempts_app", "${now - 25 * hour},${now - hour}")
            .commit()

        assertEquals(2, Prefs.recordAttempt(c, "app"))
    }

    @Test
    fun randomPauseLengthReachesBothEndsOfTheRange() {
        Prefs.setDurationMode(c, Prefs.MODE_RANDOM)
        Prefs.setDurationRange(c, 5, 7)

        assertEquals(setOf(5, 6, 7), List(300) { Prefs.resolvePauseSeconds(c) }.toSet())
    }

    @Test
    fun resetStatsKeepsPausedAppsAndAllowWindows() {
        Prefs.setBlockedPackages(c, setOf("app"))
        Prefs.setAllowedUntil(c, "app", 123L)
        Prefs.recordAttempt(c, "app")
        Prefs.incInterruptions(c, "app")
        Prefs.incOpens(c, "app")
        Prefs.addBreathingMs(c, "app", 5_000L)

        Prefs.resetStats(c)

        assertEquals(setOf("app"), Prefs.blockedPackages(c))
        assertEquals(123L, Prefs.allowedUntil(c, "app"))
        assertTrue(Prefs.allStats(c).isEmpty())
        assertEquals(0L, Prefs.totalBreathingMs(c))
        assertNull(Prefs.lastOpenedAt(c, "app"))
        assertEquals(1, Prefs.recordAttempt(c, "app"))
    }
}
