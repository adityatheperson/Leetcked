package com.leetcked.app.domain

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class VerificationController(
    private val local: LocalState,
    private val source: LeetCodeSource,
    private val clock: Clock,
    private val zone: () -> ZoneId,
    private val stateMutation: Mutex,
    private val scope: CoroutineScope,
) {
    private val engine = DailyVerificationEngine(clock)
    private val requestInProgress = Mutex()
    private val mutableState = MutableStateFlow(VerificationUiState())
    val state = mutableState.asStateFlow()

    fun verify() {
        scope.launch { verifyNow() }
    }

    internal suspend fun verifyNow() {
        if (!requestInProgress.tryLock()) return
        try {
            val account = stateMutation.withLock {
                val settings = local.readSettings()
                val username = settings.username ?: return@withLock null
                val history = local.readHistory(username)
                settings to history.completions
            }
            if (account == null) {
                publish(VerificationResult.Failed(LeetCodeError(LeetCodeErrorKind.INVALID_INPUT)))
                return
            }

            val (settings, completions) = account
            val username = requireNotNull(settings.username)
            val now = clock.instant()
            val current = engine.evaluate(username, zone(), emptyList(), completions, now)
            if (current is VerificationResult.AlreadyVerified) {
                stateMutation.withLock {
                    publish(if (settings.sameAccount(local.readSettings())) current else VerificationResult.UsernameChanged)
                }
                return
            }

            val blockedUntil = state.value.cooldownUntil
            if (blockedUntil != null && now < blockedUntil) return
            mutableState.value = VerificationUiState(inProgress = true, cooldownUntil = now.plusSeconds(10))
            val remote = source.recentSubmissions(username)

            stateMutation.withLock {
                if (!settings.sameAccount(local.readSettings())) {
                    publish(VerificationResult.UsernameChanged)
                    return@withLock
                }

                when (remote) {
                    is SubmissionResult.Failure -> publish(VerificationResult.Failed(remote.error))
                    is SubmissionResult.Success -> {
                        val verifiedAt = clock.instant()
                        val accepted = engine.validSubmissions(remote.submissions, verifiedAt)
                        val currentCompletions = local.readHistory(username).completions
                        val result = engine.evaluate(username, zone(), accepted, currentCompletions, verifiedAt)
                        local.storeVerification(username, accepted, result as? VerificationResult.Verified, verifiedAt)
                        try {
                            local.updateSettings { it.copy(lastSync = verifiedAt) }
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            // The Room transaction owns eligibility. The sync indicator is supplemental.
                        }
                        publish(result)
                    }
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            publish(VerificationResult.Failed(LeetCodeError(LeetCodeErrorKind.UNEXPECTED)))
        } finally {
            mutableState.update { it.copy(inProgress = false) }
            requestInProgress.unlock()
        }
    }

    internal fun clearFeedback(resetCooldown: Boolean = false) {
        mutableState.update {
            it.copy(result = null, cooldownUntil = if (resetCooldown) null else it.cooldownUntil)
        }
    }

    private fun publish(result: VerificationResult) {
        val retryAt = (result as? VerificationResult.Failed)?.error?.retryAt
        mutableState.update {
            it.copy(
                inProgress = false,
                result = result,
                cooldownUntil = listOfNotNull(it.cooldownUntil, retryAt).maxOrNull(),
            )
        }
    }
}

private fun Settings.sameAccount(other: Settings): Boolean =
    username == other.username && accountRevision == other.accountRevision
