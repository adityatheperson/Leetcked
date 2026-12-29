package com.leetcked.app.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyVerificationEngineTest {
    private val zone = ZoneId.of("America/Los_Angeles")
    private val now = Instant.parse("2026-12-28T15:00:00Z")
    private val midnight = Instant.parse("2026-12-28T08:00:00Z")
    private val clock = MutableClock(now)
    private val engine = DailyVerificationEngine(clock)

    @Test fun acceptsSubmissionToday() {
        val result = verify(listOf(accepted(now.minusSeconds(40)))) as VerificationResult.Verified
        assertEquals("41", result.completion.submissionId)
        assertEquals(LocalDate.parse("2026-12-28"), result.completion.date)
        assertEquals(Instant.parse("2026-12-29T08:00:00Z"), result.completion.expiresAt)
        assertEquals(now, result.completion.verifiedAt)
    }

    @Test fun rejectsYesterday() {
        assertEquals(VerificationResult.NoQualifyingSubmission, verify(listOf(accepted(now.minusSeconds(86_400)))))
    }

    @Test fun includesMidnight() {
        val result = verify(listOf(accepted(midnight))) as VerificationResult.Verified
        assertEquals(midnight, result.submission.submittedAt)
    }

    @Test fun excludesOneSecondBeforeMidnight() {
        assertEquals(VerificationResult.NoQualifyingSubmission, verify(listOf(accepted(midnight.minusSeconds(1)))))
    }

    @Test fun emptyListDoesNotQualify() {
        assertEquals(VerificationResult.NoQualifyingSubmission, verify(emptyList()))
    }

    @Test fun onlyOneSubmissionQualifies() {
        val result = verify(listOf(accepted(now, "new"), accepted(midnight, "old"))) as VerificationResult.Verified
        assertEquals("new", result.submission.id)
    }

    @Test fun removesDuplicateIdsAfterFilteringAndSorting() {
        val older = accepted(midnight)
        val mostRecent = accepted(now)
        val future = accepted(now.plusSeconds(10))
        assertEquals(listOf(mostRecent), engine.validSubmissions(listOf(older, future, mostRecent), now))
    }

    @Test fun choosesMostRecentFromUnsortedList() {
        val newest = accepted(now, "three")
        val submissions = listOf(accepted(midnight, "one"), newest, accepted(now.minusSeconds(60), "two"))
        assertEquals(newest, (verify(submissions) as VerificationResult.Verified).submission)
    }

    @Test fun rejectsInvalidRecordsAndOutOfRangeTimestamp() {
        val invalid = listOf(accepted(Instant.MIN), accepted(now).copy(titleSlug = "../bad"), accepted(now, ""))
        assertEquals(VerificationResult.NoQualifyingSubmission, verify(invalid))
    }

    @Test fun rejectsTimestampAfterClockEvenOnSameDate() {
        assertEquals(VerificationResult.NoQualifyingSubmission, verify(listOf(accepted(now.plusSeconds(1)))))
    }

    @Test fun returnsExistingCompletionWithoutRemoteSubmissions() {
        val completion = completion()
        assertEquals(VerificationResult.AlreadyVerified(completion), verify(emptyList(), listOf(completion)))
    }

    @Test fun changingUsernameInvalidatesOtherAccountCompletion() {
        assertEquals(
            VerificationResult.NoQualifyingSubmission,
            engine.evaluate("someone-else", zone, emptyList(), listOf(completion())),
        )
    }

    @Test fun timezoneChangeCanInvalidateWhenSubmissionFallsYesterday() {
        val completion = (verify(listOf(accepted(midnight))) as VerificationResult.Verified).completion
        val hawaii = ZoneId.of("Pacific/Honolulu")
        assertFalse(engine.isCurrent(completion, "developer", hawaii))
    }

    @Test fun timezoneChangeCannotCreditTheSameIdOnAnotherDate() {
        clock.now = Instant.parse("2026-12-29T04:00:00Z")
        val submission = accepted(clock.now.minusSeconds(120))
        val original = (verify(listOf(submission)) as VerificationResult.Verified).completion
        assertEquals(
            VerificationResult.NoQualifyingSubmission,
            engine.evaluate("developer", ZoneId.of("UTC"), listOf(submission), listOf(original)),
        )
    }

    @Test fun springDayIs23HoursLong() {
        verifyDay("2026-03-08T08:00:00Z", "2026-03-09T07:00:00Z", 23)
    }

    @Test fun fallDayIs25HoursLong() {
        verifyDay("2026-11-01T07:00:00Z", "2026-11-02T08:00:00Z", 25)
    }

    @Test fun expiresAtExclusiveEnd() {
        val completion = completion()
        clock.now = completion.expiresAt.minusMillis(1)
        assertTrue(engine.isCurrent(completion, "developer", zone))
        clock.now = completion.expiresAt
        assertFalse(engine.isCurrent(completion, "developer", zone))
    }

    @Test fun distinctMidnightResubmissionQualifiesTheNextDay() {
        val previous = completion()
        clock.now = previous.expiresAt
        val result = verify(listOf(accepted(clock.now, "42")), listOf(previous)) as VerificationResult.Verified
        assertEquals(previous.date.plusDays(1), result.completion.date)
        assertEquals("42", result.completion.submissionId)
    }

    private fun verify(submissions: List<Submission>, completions: List<DailyCompletion> = emptyList()) =
        engine.evaluate("developer", zone, submissions, completions)

    private fun completion(): DailyCompletion =
        (verify(listOf(accepted(now))) as VerificationResult.Verified).completion

    private fun verifyDay(first: String, last: String, hours: Long) {
        val start = Instant.parse(first)
        val end = Instant.parse(last)
        clock.now = end.minusSeconds(1)
        val result = verify(listOf(accepted(start))) as VerificationResult.Verified
        assertEquals(end, result.completion.expiresAt)
        assertEquals(hours, Duration.between(start, result.completion.expiresAt).toHours())
    }
}
