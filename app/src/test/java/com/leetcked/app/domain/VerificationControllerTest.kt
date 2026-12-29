package com.leetcked.app.domain

import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VerificationControllerTest {
    private val initial = Instant.parse("2026-12-28T12:34:00Z")
    private val clock = MutableClock(initial)
    private val local = TestLocalState()
    private val source = TestSource()
    private val mutation = Mutex()

    @Test fun cooldownSuppressesRepeatedVerificationForTenSeconds() = runTest {
        val controller = create()
        controller.verifyNow()
        clock.now = initial.plusSeconds(9)
        controller.verifyNow()
        assertEquals(1, source.calls)
        assertEquals(initial.plusSeconds(10), controller.state.value.cooldownUntil)
        clock.now = initial.plusSeconds(10)
        controller.verifyNow()
        assertEquals(2, source.calls)
    }

    @Test fun duplicateRequestsShareOneActiveAttempt() = runTest {
        val controller = create()
        val response = CompletableDeferred<SubmissionResult>()
        source.response = { response.await() }
        val active = launch { controller.verifyNow() }
        runCurrent()
        assertTrue(controller.state.value.inProgress)
        controller.verifyNow()
        assertEquals(1, source.calls)
        response.complete(SubmissionResult.Success(emptyList()))
        active.join()
    }

    @Test fun usernameChangeDuringActiveRequestDiscardsOldResultEvenWhenChangedBack() = runTest {
        val controller = create()
        val response = CompletableDeferred<SubmissionResult>()
        source.response = { response.await() }
        val active = launch { controller.verifyNow() }
        runCurrent()
        local.updateSettings { it.copy(username = "other", accountRevision = 1) }
        local.updateSettings { it.copy(username = "developer", accountRevision = 2) }
        response.complete(SubmissionResult.Success(listOf(accepted(initial))))
        active.join()
        assertEquals(VerificationResult.UsernameChanged, controller.state.value.result)
        assertTrue(local.readHistory("developer").completions.isEmpty())
        assertTrue(local.readHistory("other").completions.isEmpty())
    }

    @Test fun rateLimitExtendsCooldownUntilRetryAfter() = runTest {
        val controller = create()
        val retryAt = initial.plusSeconds(45)
        source.response = { SubmissionResult.Failure(LeetCodeError(LeetCodeErrorKind.RATE_LIMITED, retryAt)) }
        controller.verifyNow()
        clock.now = initial.plusSeconds(44)
        controller.verifyNow()
        assertEquals(1, source.calls)
        assertEquals(retryAt, controller.state.value.cooldownUntil)
        clock.now = retryAt
        controller.verifyNow()
        assertEquals(2, source.calls)
    }

    @Test fun existingUnlockDoesNotDependOnAnotherNetworkRequest() = runTest {
        val controller = create()
        source.response = { SubmissionResult.Success(listOf(accepted(initial))) }
        controller.verifyNow()
        assertTrue(controller.state.value.result is VerificationResult.Verified)
        clock.now = initial.plusSeconds(15)
        source.response = { SubmissionResult.Failure(LeetCodeError(LeetCodeErrorKind.OFFLINE)) }
        controller.verifyNow()
        assertTrue(controller.state.value.result is VerificationResult.AlreadyVerified)
        assertEquals(1, source.calls)
        assertEquals(1, local.readHistory("developer").completions.size)
    }

    @Test fun offlineFailureNeverCreatesAnUnlock() = runTest {
        val controller = create()
        source.response = { SubmissionResult.Failure(LeetCodeError(LeetCodeErrorKind.OFFLINE)) }
        controller.verifyNow()
        assertEquals(VerificationResult.Failed(LeetCodeError(LeetCodeErrorKind.OFFLINE)), controller.state.value.result)
        assertTrue(local.readHistory("developer").completions.isEmpty())
    }

    private fun TestScope.create() = VerificationController(local, source, clock, { clock.zone }, mutation, backgroundScope)

    private class TestSource : LeetCodeSource {
        var calls = 0
        var response: suspend () -> SubmissionResult = { SubmissionResult.Success(emptyList()) }

        override suspend fun lookupProfile(username: String) = ProfileResult.Success(LeetCodeProfile(username))

        override suspend fun recentSubmissions(username: String): SubmissionResult {
            calls++
            return response()
        }
    }
}
