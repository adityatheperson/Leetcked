package com.leetcked.app.di

import com.leetcked.app.data.LeetCodeGraphQl
import com.leetcked.app.data.RoomLocalState
import com.leetcked.app.domain.DebugControls
import com.leetcked.app.domain.DebugScenario
import com.leetcked.app.domain.Difficulty
import com.leetcked.app.domain.LeetCodeError
import com.leetcked.app.domain.LeetCodeErrorKind
import com.leetcked.app.domain.LeetCodeProfile
import com.leetcked.app.domain.LeetCodeSource
import com.leetcked.app.domain.ProfileResult
import com.leetcked.app.domain.Submission
import com.leetcked.app.domain.SubmissionResult
import com.leetcked.app.domain.localDate
import com.leetcked.app.domain.nextMidnight
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal fun createBuildVariant(
    local: RoomLocalState,
    stateMutation: Mutex,
    refresh: () -> Unit,
): BuildVariant {
    val clock = DebugClock(Clock.systemUTC())
    val simulator = Simulator(local, stateMutation, clock, LeetCodeGraphQl(clock), refresh)
    return BuildVariant(clock, simulator, simulator)
}

private class DebugClock(
    private val base: Clock,
    private val offset: AtomicReference<Duration> = AtomicReference(Duration.ZERO),
) : Clock() {
    override fun instant(): Instant = base.instant().plus(offset.get())
    override fun getZone(): ZoneId = base.zone
    override fun withZone(zone: ZoneId): Clock = DebugClock(base.withZone(zone), offset)

    fun advanceTo(target: Instant) {
        offset.set(Duration.between(base.instant(), target))
    }
}

private class Simulator(
    private val local: RoomLocalState,
    private val stateMutation: Mutex,
    private val clock: DebugClock,
    private val live: LeetCodeSource,
    private val refresh: () -> Unit,
) : DebugControls, LeetCodeSource {
    private val mutableScenario = MutableStateFlow(DebugScenario.NONE)
    override val scenario = mutableScenario.asStateFlow()

    override fun setScenario(scenario: DebugScenario) {
        mutableScenario.value = scenario
        refresh()
    }

    override suspend fun resetToday() {
        stateMutation.withLock {
            val username = local.readSettings().username ?: return@withLock
            local.resetCompletion(username, localDate(clock.instant(), ZoneId.systemDefault()))
        }
        refresh()
    }

    override fun simulateExpiration() {
        val zone = ZoneId.systemDefault()
        clock.advanceTo(nextMidnight(localDate(clock.instant(), zone), zone).plusSeconds(1))
        refresh()
    }

    override suspend fun resetBypass() {
        stateMutation.withLock { local.resetBypass() }
        refresh()
    }

    override suspend fun lookupProfile(username: String): ProfileResult {
        if (scenario.value == DebugScenario.LIVE) return live.lookupProfile(username)
        return ProfileResult.Success(LeetCodeProfile(username, 12, 4, 6, 2, simulated = true))
    }

    override suspend fun recentSubmissions(username: String): SubmissionResult {
        val now = clock.instant()
        return when (val mode = scenario.value) {
            DebugScenario.LIVE -> live.recentSubmissions(username)
            DebugScenario.NONE -> SubmissionResult.Success(emptyList())
            DebugScenario.OFFLINE -> SubmissionResult.Failure(LeetCodeError(LeetCodeErrorKind.OFFLINE))
            DebugScenario.RATE_LIMITED -> SubmissionResult.Failure(
                LeetCodeError(LeetCodeErrorKind.RATE_LIMITED, retryAt = now.plusSeconds(30)),
            )
            DebugScenario.YESTERDAY -> {
                val zone = ZoneId.systemDefault()
                val yesterday = localDate(now, zone).atStartOfDay(zone).toInstant().minusSeconds(1)
                SubmissionResult.Success(listOf(submission(yesterday, Difficulty.EASY)))
            }
            DebugScenario.EASY, DebugScenario.MEDIUM, DebugScenario.HARD ->
                SubmissionResult.Success(listOf(submission(now, Difficulty.valueOf(mode.name))))
        }
    }

    private fun submission(at: Instant, difficulty: Difficulty): Submission {
        val (title, slug) = when (difficulty) {
            Difficulty.EASY -> "Two Sum" to "two-sum"
            Difficulty.MEDIUM -> "Container With Most Water" to "container-with-most-water"
            Difficulty.HARD -> "Median of Two Sorted Arrays" to "median-of-two-sorted-arrays"
        }
        return Submission(
            id = "simulation-${difficulty.name}-${at.epochSecond}",
            title = title,
            titleSlug = slug,
            submittedAt = at,
            difficulty = difficulty,
            simulated = true,
        )
    }
}
