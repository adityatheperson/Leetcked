package com.leetcked.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.leetcked.app.LeetckedApplication
import com.leetcked.app.MainActivity
import com.leetcked.app.domain.DebugScenario
import com.leetcked.app.domain.LeetCodeError
import com.leetcked.app.domain.LeetCodeErrorKind
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val container
        get() = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as LeetckedApplication).container

    @Before
    fun resetDebugState() {
        runBlocking {
            val debug = requireNotNull(container.debug)
            container.clearData()
            debug.setScenario(DebugScenario.NONE)
        }
    }

    @After
    fun cleanDebugState() {
        runBlocking { container.clearData() }
    }

    @Test
    fun onboardingValidatesUsernameAndReachesPermissionSetup() {
        awaitText("Get Started")
        compose.onNodeWithText("Get Started").performScrollTo().performClick()
        awaitText("Connect LeetCode")
        compose.onNodeWithText("Connect Account").assertIsNotEnabled()

        compose.onNode(hasSetTextAction()).performTextReplacement("invalid name")
        compose.onNodeWithText("Connect Account").performScrollTo().performClick()
        val error = LeetCodeError(LeetCodeErrorKind.INVALID_INPUT).message
        awaitText(error)

        compose.activityRule.scenario.recreate()
        awaitText("Connect LeetCode")
        compose.onNodeWithText(error).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Use demo username").performScrollTo().performClick()
        awaitText("Simulated profile")
        compose.onNodeWithText("@leetcked-demo").performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("Continue").performScrollTo().performClick()
        awaitText("Choose apps")
        compose.onNodeWithText("Continue").performClick()
        awaitText("Enable accessibility")
        compose.onNodeWithText("Open Accessibility Settings").performScrollTo().assertIsDisplayed()
    }

    private fun awaitText(value: String) {
        compose.waitUntil(timeoutMillis = 12_000) {
            compose.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
