package com.leetcked.app.domain

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class AllowanceTest {
    private val today = LocalDate.of(2026, 12, 29)
    private val settings = Settings(username = "demo", enabled = true, allowanceMinutes = 1)
    private val active = RestrictionState(ready = true, accessibilityEnabled = true, today = today, settings = settings)

    @Test fun sessionsShareOneBudgetAndBlockAtTheBoundary() {
        val partial = settings.charge(today, 20_000).charge(today, 39_999)
        assertFalse(active.copy(settings = partial).locked)
        assertTrue(active.copy(settings = partial.charge(today, 1)).locked)
    }

    @Test fun changingTheLimitPreservesUsageAndMidnightResetsIt() {
        val spent = settings.charge(today, 60_000)
        assertEquals(60_000L, spent.copy(allowanceMinutes = 2).remainingOn(today))
        assertEquals(60_000L, spent.remainingOn(today.plusDays(1)))
        assertEquals(0L, spent.remainingOn(today))
    }

    @Test fun zeroBlocksImmediatelyAndDisabledNeverCounts() {
        assertTrue(active.copy(settings = settings.copy(allowanceMinutes = 0)).locked)
        assertFalse(active.copy(settings = settings.copy(enabled = false)).pending)
    }

    @Test fun appLimitsAreIndependentAndEditsKeepElapsedTime() {
        val timed = settings.withLimit("a", 1).withLimit("b", 1439).withLimit("c", 0)
            .chargeFor("a", today, 60_000)
        assertEquals(0L, timed.remainingFor("a", today))
        assertEquals(1439 * 60_000L, timed.remainingFor("b", today))
        assertEquals(0L, timed.remainingFor("c", today))
        assertEquals(60_000L, timed.withLimit("a", 2).remainingFor("a", today))
        assertEquals(60_000L, timed.remainingFor("a", today.plusDays(1)))
        assertThrows(IllegalArgumentException::class.java) { timed.withLimit("b", 1440) }
        assertThrows(IllegalArgumentException::class.java) { timed.withLimit("b", -1) }
    }

    @Test fun legacySharedUsageCarriesOverWhenEdited() {
        val timed = settings.charge(today, 30_000).withLimit("a", 2, inheritShared = true)
        assertEquals(90_000L, timed.remainingFor("a", today))
        assertEquals(30_000L, timed.remainingFor("b", today))
    }
}
