package com.leetcked.app.ui

import android.graphics.drawable.ColorDrawable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
        compose.setContent {
            var selected by remember { mutableStateOf(emptySet<String>()) }
            LeetckedTheme {
                AppPicker(
                    apps,
                    selected,
                    { pkg, checked -> selected = if (checked) selected + pkg else selected - pkg },
                    { selected = apps.map { it.packageName }.toSet() },
                    { selected = emptySet() },
                )
            }
        }
        compose.onNodeWithText("Calendar").assertIsOff().performClick().assertIsOn()
        compose.onNodeWithText("Selected (1)").performClick()
        compose.onNodeWithText("Calendar").assertIsDisplayed()
        compose.onNodeWithText("Reader").assertDoesNotExist()
        compose.onNodeWithText("All apps").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("missing app")
        compose.onNode(hasSetTextAction()).assertIsDisplayed().assertHeightIsAtLeast(56.dp)
        compose.onNodeWithText("No matching apps").assertIsDisplayed()
    }
}
