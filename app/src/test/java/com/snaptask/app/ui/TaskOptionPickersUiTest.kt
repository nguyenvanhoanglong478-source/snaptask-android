package com.snaptask.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.ui.components.SnapSegmentedControl
import com.snaptask.app.ui.components.TaskFolderPickerDialog
import com.snaptask.app.ui.components.TaskPriorityPickerDialog
import com.snaptask.app.ui.theme.SnapTaskTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "vi")
class TaskOptionPickersUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun folderPickerDialog_selectsFolderAndTriggersManageFolders() {
        val folders = listOf(
            CustomFolder("home", "Nhà", "home", 0xFFCC321B, true),
            CustomFolder("work", "Công việc", "briefcase", 0xFF2563EB, false)
        )
        var pickedFolder: CustomFolder? = null
        var dismissed = false
        var managed = false

        composeRule.setContent {
            SnapTaskTheme(darkTheme = false) {
                TaskFolderPickerDialog(
                    folders = folders,
                    selectedFolderName = "Nhà",
                    onSelectFolder = { pickedFolder = it },
                    onDismiss = { dismissed = true },
                    onManageFolders = { managed = true }
                )
            }
        }

        composeRule.onNodeWithText("Chọn thư mục").assertIsDisplayed()
        composeRule.onNodeWithText("Công việc").performClick()

        assertEquals("Công việc", pickedFolder?.name)
        assertTrue(dismissed)

        composeRule.onNodeWithText("Quản lý thư mục").performClick()
        assertTrue(managed)
    }

    @Test
    fun priorityPickerDialog_selectsPriorityAndDismisses() {
        var picked: TaskPriority? = null
        var dismissed = false

        composeRule.setContent {
            SnapTaskTheme(darkTheme = false) {
                TaskPriorityPickerDialog(
                    selectedPriority = TaskPriority.LOW,
                    onSelectPriority = { picked = it },
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeRule.onNodeWithText("Độ quan trọng").assertIsDisplayed()
        composeRule.onNodeWithText("Gấp").performClick()

        assertEquals(TaskPriority.HIGH, picked)
        assertTrue(dismissed)
    }

    @Test
    fun segmentedControl_rendersOptionsAndUpdatesSelection() {
        var selectedIdx = 0

        composeRule.setContent {
            SnapTaskTheme(darkTheme = false) {
                SnapSegmentedControl(
                    options = listOf("Thông báo nhẹ", "Báo thức lớn"),
                    selectedIndex = selectedIdx,
                    onSelect = { selectedIdx = it }
                )
            }
        }

        composeRule.onNodeWithText("Thông báo nhẹ").assertIsDisplayed()
        composeRule.onNodeWithText("Báo thức lớn").performClick()

        assertEquals(1, selectedIdx)
    }
}
