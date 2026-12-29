package com.leetcked.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class Settings(
    val username: String? = null,
    val enabled: Boolean = false,
    val onboardingComplete: Boolean = false,
    val lastSync: Instant? = null,
    val accountRevision: Long = 0,
    val allowanceMinutes: Int = 0,
    val usageDay: Long = Long.MIN_VALUE,
    val usedMillis: Long = 0,
) {
    fun usedOn(day: LocalDate) = if (usageDay == day.toEpochDay()) usedMillis else 0L
    fun remainingOn(day: LocalDate) = (allowanceMinutes * 60_000L - usedOn(day)).coerceAtLeast(0)
    fun charge(day: LocalDate, elapsed: Long) = copy(
        usageDay = day.toEpochDay(), usedMillis = usedOn(day) + elapsed.coerceAtLeast(0),
    )
}

enum class Difficulty { EASY, MEDIUM, HARD }

data class Submission(
    val id: String,
    val title: String,
    val titleSlug: String,
    val submittedAt: Instant,
    val difficulty: Difficulty? = null,
    val simulated: Boolean = false,
)

data class DailyCompletion(
    val username: String,
    val date: LocalDate,
    val submissionId: String,
    val submittedAt: Instant,
    val verifiedAt: Instant,
    val zone: ZoneId,
    val expiresAt: Instant,
)

data class EmergencyBypass(
    val startedAt: Instant,
    val expiresAt: Instant,
    val date: LocalDate,
)

data class Streak(
    val current: Int = 0,
    val longest: Int = 0,
    val total: Int = 0,
    val lastDate: LocalDate? = null,
)

data class LeetCodeProfile(
    val username: String,
    val total: Int? = null,
    val easy: Int? = null,
    val medium: Int? = null,
    val hard: Int? = null,
    val simulated: Boolean = false,
)

enum class LeetCodeErrorKind {
    INVALID_INPUT, INVALID_USERNAME, PROFILE_UNAVAILABLE, OFFLINE, TIMEOUT, RATE_LIMITED, SERVER, GRAPHQL, UNEXPECTED,
}

data class LeetCodeError(val kind: LeetCodeErrorKind, val retryAt: Instant? = null) {
    val message: String
        get() = when (kind) {
            LeetCodeErrorKind.INVALID_INPUT -> "Enter a LeetCode username using letters, numbers, underscores or hyphens."
            LeetCodeErrorKind.INVALID_USERNAME -> "No public LeetCode profile was found for that username."
            LeetCodeErrorKind.PROFILE_UNAVAILABLE -> "This LeetCode profile or its activity is unavailable."
            LeetCodeErrorKind.OFFLINE -> "Unable to reach LeetCode. Check your connection and try again."
            LeetCodeErrorKind.TIMEOUT -> "LeetCode took too long to respond. Try again in a moment."
            LeetCodeErrorKind.RATE_LIMITED -> "LeetCode is limiting requests. Try again after the cooldown."
            LeetCodeErrorKind.SERVER -> "LeetCode is temporarily unavailable. Try again later."
            LeetCodeErrorKind.GRAPHQL -> "LeetCode returned an error. Try again later."
            LeetCodeErrorKind.UNEXPECTED -> "The request could not be completed. Try again in a moment."
        }
}

sealed interface ProfileResult {
    data class Success(val profile: LeetCodeProfile) : ProfileResult
    data class Failure(val error: LeetCodeError) : ProfileResult
}

sealed interface SubmissionResult {
    data class Success(val submissions: List<Submission>) : SubmissionResult
    data class Failure(val error: LeetCodeError) : SubmissionResult
}

sealed interface VerificationResult {
    data class Verified(val completion: DailyCompletion, val submission: Submission) : VerificationResult
    data class AlreadyVerified(val completion: DailyCompletion) : VerificationResult
    data object NoQualifyingSubmission : VerificationResult
    data class Failed(val error: LeetCodeError) : VerificationResult
    data object UsernameChanged : VerificationResult
}

data class VerificationUiState(
    val inProgress: Boolean = false,
    val result: VerificationResult? = null,
    val cooldownUntil: Instant? = null,
)

data class RestrictionState(
    val ready: Boolean = false,
    val settings: Settings = Settings(),
    val selectedPackages: Set<String> = emptySet(),
    val accessibilityEnabled: Boolean = false,
    val serviceConnected: Boolean = false,
    val today: LocalDate = LocalDate.ofEpochDay(0),
    val zone: ZoneId = ZoneId.of("UTC"),
    val now: Instant = Instant.EPOCH,
    val completion: DailyCompletion? = null,
    val activeBypass: EmergencyBypass? = null,
    val bypassUsedToday: Boolean = false,
    val streak: Streak = Streak(),
    val history: List<DailyCompletion> = emptyList(),
    val submissions: List<Submission> = emptyList(),
) {
    val remainingMillis get() = settings.remainingOn(today)
    val locked get() = pending && remainingMillis == 0L
    val pending: Boolean
        get() = ready && settings.enabled && settings.username != null &&
            accessibilityEnabled && completion == null && activeBypass == null
}

enum class DebugScenario { LIVE, EASY, MEDIUM, HARD, NONE, YESTERDAY, OFFLINE, RATE_LIMITED }
