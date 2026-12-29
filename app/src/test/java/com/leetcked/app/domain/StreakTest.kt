package com.leetcked.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class StreakTest {
    private val today = LocalDate.parse("2026-12-28")
    private fun ago(days: Long) = today.minusDays(days)

    @Test fun firstCompletion() {
        assertEquals(Streak(1, 1, 1, today), calculateStreak(listOf(today), today))
    }

    @Test fun consecutiveDays() {
        assertEquals(Streak(3, 3, 3, today), calculateStreak(listOf(ago(2), today, ago(1)), today))
    }

    @Test fun duplicateDaysAreCountedOnce() {
        assertEquals(Streak(2, 2, 2, today), calculateStreak(listOf(today, today, ago(1)), today))
    }

    @Test fun missedDayBreaksTheCurrentStreak() {
        assertEquals(Streak(0, 2, 2, ago(2)), calculateStreak(listOf(ago(3), ago(2)), today))
    }

    @Test fun incompleteCurrentDayPreservesYesterdaysStreak() {
        assertEquals(Streak(2, 2, 2, ago(1)), calculateStreak(listOf(ago(1), ago(2)), today))
    }

    @Test fun longestIncludesHistoricalRuns() {
        assertEquals(Streak(1, 3, 4, today), calculateStreak(listOf(today, ago(2), ago(3), ago(4)), today))
    }

    @Test fun emergencyBypassDoesNotCreateStreakHistory() {
        val bypass = EmergencyBypass(Instant.EPOCH, Instant.ofEpochSecond(300), today)
        val history = LocalHistory(bypasses = listOf(bypass))
        assertEquals(Streak(), calculateStreak(history.completions.map(DailyCompletion::date), today))
    }

    @Test fun historiesAreScopedByUsername() = kotlinx.coroutines.test.runTest {
        val zone = ZoneId.of("UTC")
        val now = today.atStartOfDay(zone).toInstant()
        val local = TestLocalState()
        val engine = DailyVerificationEngine(MutableClock(now))
        val result = engine.evaluate("developer", zone, listOf(accepted(now)), emptyList()) as VerificationResult.Verified
        local.storeVerification("developer", listOf(result.submission), result, now)
        assertEquals(1, calculateStreak(local.readHistory("developer").completions.map(DailyCompletion::date), today).total)
        assertEquals(Streak(), calculateStreak(local.readHistory("another").completions.map(DailyCompletion::date), today))
    }
}
