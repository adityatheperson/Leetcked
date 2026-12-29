package com.leetcked.app.domain

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class DailyVerificationEngine(private val clock: Clock) {
    fun evaluate(
        username: String,
        zone: ZoneId,
        submissions: List<Submission>,
        completions: List<DailyCompletion>,
        now: Instant = clock.instant(),
    ): VerificationResult {
        val today = localDate(now, zone)
        val existing = completions.firstOrNull { isCurrent(it, username, zone, now) }
        if (existing != null) return VerificationResult.AlreadyVerified(existing)

        val start = today.atStartOfDay(zone).toInstant()
        val end = nextMidnight(today, zone)
        val credited = completions.asSequence().filter { it.username == username && it.date != today }
            .map(DailyCompletion::submissionId).toSet()
        val qualifying = validSubmissions(submissions, now)
            .firstOrNull { it.submittedAt >= start && it.submittedAt < end && it.id !in credited }
            ?: return VerificationResult.NoQualifyingSubmission

        return VerificationResult.Verified(
            completion = DailyCompletion(
                username = username,
                date = today,
                submissionId = qualifying.id,
                submittedAt = qualifying.submittedAt,
                verifiedAt = now,
                zone = zone,
                expiresAt = end,
            ),
            submission = qualifying,
        )
    }

    fun isCurrent(
        completion: DailyCompletion,
        username: String,
        zone: ZoneId,
        now: Instant = clock.instant(),
    ): Boolean {
        val today = localDate(now, zone)
        return completion.username == username && completion.date == today &&
            completion.verifiedAt <= now && completion.submittedAt <= now &&
            now < completion.expiresAt && localDate(completion.submittedAt, zone) == today
    }

    fun validSubmissions(submissions: List<Submission>, now: Instant): List<Submission> =
        submissions.asSequence()
            .filter { it.id.isNotBlank() && it.title.isNotBlank() && isProblemSlug(it.titleSlug) }
            .filter { it.submittedAt >= Instant.EPOCH && it.submittedAt <= now }
            .sortedByDescending(Submission::submittedAt)
            .distinctBy(Submission::id)
            .toList()
}

internal fun localDate(time: Instant, zone: ZoneId): LocalDate = time.atZone(zone).toLocalDate()

internal fun nextMidnight(date: LocalDate, zone: ZoneId): Instant =
    date.plusDays(1).atStartOfDay(zone).toInstant()

private val ProblemSlug = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")

internal fun isProblemSlug(slug: String): Boolean = ProblemSlug.matches(slug)

fun calculateStreak(dates: Iterable<LocalDate>, today: LocalDate): Streak {
    val ordered = dates.filterNot { it.isAfter(today) }.distinct().sorted()
    var previous: LocalDate? = null
    var run = 0
    var longest = 0
    for (date in ordered) {
        run = if (previous?.plusDays(1) == date) run + 1 else 1
        longest = maxOf(longest, run)
        previous = date
    }
    val current = if (previous == today || previous == today.minusDays(1)) run else 0
    return Streak(current, longest, ordered.size, previous)
}
