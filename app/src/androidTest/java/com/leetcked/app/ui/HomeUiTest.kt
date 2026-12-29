package com.leetcked.app.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.leetcked.app.domain.DailyCompletion
import com.leetcked.app.domain.Difficulty
import com.leetcked.app.domain.LeetCodeError
import com.leetcked.app.domain.LeetCodeErrorKind
import com.leetcked.app.domain.RestrictionState
import com.leetcked.app.domain.Settings
import com.leetcked.app.domain.Submission
import com.leetcked.app.domain.VerificationResult
import com.leetcked.app.domain.VerificationUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class HomeUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun offlineFeedbackRetainsLockAndSuccessShowsAcceptedSolution() {
        val now = Instant.parse("2026-12-28T16:00:00Z")
        val zone = ZoneId.of("America/Los_Angeles")
        val today = now.atZone(zone).toLocalDate()
        val locked = RestrictionState(
            ready = true,
            settings = Settings(username = "demo", enabled = true, onboardingComplete = true),
            selectedPackages = setOf("sample.reader"),
            accessibilityEnabled = true,
            serviceConnected = true,
            now = now,
            zone = zone,
            today = today,
        )
        val state = mutableStateOf(locked)
        val verification = mutableStateOf(VerificationUiState())
        val offline = LeetCodeError(LeetCodeErrorKind.OFFLINE)
        compose.setContent {
            LeetckedTheme {
                HomeScreen(
                    state = state.value,
                    verification = verification.value,
                    now = now,
                    simulated = false,
                    onVerify = { verification.value = VerificationUiState(result = VerificationResult.Failed(offline)) },
                    onOpenLeetCode = {},
                    onOpenProblem = {},
                    onManageApps = {},
                    onOpenActivity = {},
                    onOpenSettings = {},
                    onEmergency = {},
                )
            }
        }
        compose.onNodeWithText("Day Locked").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Verify Solution").performScrollTo().performClick()
        compose.onNodeWithText(offline.message).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Day Locked").performScrollTo().assertIsDisplayed()

        val submission = Submission("1", "Two Sum", "two-sum", now, Difficulty.EASY)
        val completion = DailyCompletion(
            username = "demo",
            date = today,
            submissionId = submission.id,
            submittedAt = now,
            verifiedAt = now,
            zone = zone,
            expiresAt = today.plusDays(1).atStartOfDay(zone).toInstant(),
        )
        compose.runOnIdle {
            state.value = locked.copy(completion = completion, history = listOf(completion), submissions = listOf(submission))
            verification.value = VerificationUiState(result = VerificationResult.Verified(completion, submission))
        }
        compose.onNodeWithText("Day Unlocked").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Two Sum")[0].performScrollTo().assertIsDisplayed()
    }
}
