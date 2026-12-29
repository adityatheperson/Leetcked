package com.leetcked.app.domain

import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.Instant
import org.junit.Test

class CalendarSweepTest {
    @Test
    fun everyLocalDayIn2026UsesCalendarBoundaries() {
        val zones = ZoneId.getAvailableZoneIds()
        for (key in zones) {
            val zone = ZoneId.of(key)
            for (i in 0..364) {
                val day = LocalDate.of(2026, 1, 1).plusDays(i.toLong())
                val start = day.atStartOfDay(zone).toInstant()
                val end = day.plusDays(1).atStartOfDay(zone).toInstant()
                val now = end.minusSeconds(1)
                val engine = DailyVerificationEngine(Clock.fixed(now, zone))
                fun submission(t: Instant) = Submission("1", "Test", "test", t)
                fun verify(t: Instant) = engine.evaluate("u", zone, listOf(submission(t)), emptyList())
                val accepted = verify(start) as VerificationResult.Verified
                check(accepted.completion.expiresAt == end)
                check(!engine.isCurrent(accepted.completion, "u", zone, end))
                check(verify(now) is VerificationResult.Verified)
                check(verify(start.minusSeconds(1)) is VerificationResult.NoQualifyingSubmission)
                check(verify(end) is VerificationResult.NoQualifyingSubmission)
            }
        }
    }
}
