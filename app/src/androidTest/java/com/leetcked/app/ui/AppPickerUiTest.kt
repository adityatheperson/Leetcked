package com.leetcked.app.ui

import android.graphics.drawable.ColorDrawable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.leetcked.app.platform.InstalledApp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppPickerUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun pickerSearchesAndFiltersSelectedApps() {
        val apps = listOf(
            InstalledApp("sample.calendar", "Calendar", ColorDrawable()),
            InstalledApp("sample.reader", "Reader", ColorDrawable()),
        )
        var saved = -1
        compose.setContent {
            var selected by remember { mutableStateOf(emptySet<String>()) }
            LeetckedTheme {
                AppPicker(
                    apps,
                    selected,
                    com.leetcked.app.domain.RestrictionState(),
                    { pkg, checked, minutes ->
                        saved = minutes
                        selected = if (checked) selected + pkg else selected - pkg
                    },
                    { selected = apps.map { it.packageName }.toSet() },
                    { selected = emptySet() },
                )
            }
        }
        compose.onNodeWithText("Calendar").assertIsOff().performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Calendar").assertIsOff().performClick()
        compose.onNodeWithText("Daily time limit").assertIsDisplayed()
        compose.onNodeWithText("0h 0m").assertIsDisplayed()
        compose.onNodeWithContentDescription("Decrease Hours").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Increase Minutes").performClick()
        compose.onNodeWithText("0h 1m").assertIsDisplayed()
        compose.onNodeWithContentDescription("Hours").performSemanticsAction(SemanticsActions.SetProgress) { it(23f) }
        compose.onNodeWithContentDescription("Minutes").performSemanticsAction(SemanticsActions.SetProgress) { it(59f) }
        compose.onNodeWithText("23h 59m").assertIsDisplayed()
        compose.onNodeWithContentDescription("Increase Minutes").assertIsNotEnabled()
        compose.onNodeWithText("Save").performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals(1439, saved) }
        compose.onNodeWithText("Calendar").assertIsOn()
        compose.onNodeWithText("Selected (1)").performClick()
        compose.onNodeWithText("Calendar").assertIsDisplayed()
        compose.onNodeWithText("Reader").assertDoesNotExist()
        compose.onNodeWithText("All apps").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("missing app")
        compose.onNode(hasSetTextAction()).assertIsDisplayed().assertHeightIsAtLeast(56.dp)
        compose.onNodeWithText("No matching apps").assertIsDisplayed()
    }
}
