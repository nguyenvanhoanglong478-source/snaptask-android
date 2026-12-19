package com.snaptask.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.snaptask.app.ui.screens.home.components.BackupReminderBanner
import com.snaptask.app.ui.screens.home.components.FeedEmptyCard
import com.snaptask.app.ui.screens.home.components.HomeHeader
import com.snaptask.app.ui.theme.SnapTaskTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "vi")
class ComposeComponentsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun feedEmptyCard_firstRun_invokesCameraAndQuickNoteCallbacks() {
        var cameraClicks = 0
        var quickNoteClicks = 0

        composeRule.setContent {
            SnapTaskTheme(darkTheme = false) {
                FeedEmptyCard(
                    isFirstRun = true,
                    filterKey = "all",
                    onClearFilter = {},
                    onOpenCamera = { cameraClicks++ },
                    onOpenQuickNote = { quickNoteClicks++ }
                )
            }
        }

        composeRule.onNodeWithText("Chưa có việc nào").assertIsDisplayed()
        composeRule.onNodeWithText("Chụp việc mới").performClick()
        composeRule.onNodeWithText("Ghi chú chữ").performClick()

        assertEquals(1, cameraClicks)
        assertEquals(1, quickNoteClicks)
    }

    @Test
    fun feedEmptyCard_searchEmpty_invokesClearFilterCallback() {
        var clearClicks = 0

        composeRule.setContent {
            SnapTaskTheme(darkTheme = false) {
                FeedEmptyCard(
                    isFirstRun = false,
                    filterKey = "all",
                    searchQuery = "mua sữa",
                    onClearFilter = { clearClicks++ },
                    onOpenCamera = {},
                    onOpenQuickNote = {}
                )
            }
        }

        composeRule.onNodeWithText("Không tìm thấy kết quả").assertIsDisplayed()
        composeRule.onNodeWithText("Xóa bộ lọc").performClick()

        assertEquals(1, clearClicks)
    }

    @Test
    fun homeHeader_displaysProgressAndDispatchesActions() {
        var searchClicks = 0
        var recapClicks = 0

        composeRule.setContent {
            SnapTaskTheme(darkTheme = false) {
                HomeHeader(
                    nowMillis = 1734652800000L,
                    isDarkTheme = false,
                    isSearchOpen = false,
                    onToggleSearch = { searchClicks++ },
                    onOpenCalendar = {},
                    onToggleTheme = {},
                    onOpenRecap = { recapClicks++ },
                    doneTodayCount = 2,
                    totalTodayCount = 5,
                    currentStreakDays = 3
                )
            }
        }

        composeRule.onNodeWithText("Việc hôm nay").assertIsDisplayed()
        composeRule.onNodeWithText("2/5").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Tìm kiếm công việc").performClick()
        composeRule.onNodeWithContentDescription("Nhìn lại tuần").performClick()

        assertEquals(1, searchClicks)
        assertEquals(1, recapClicks)
    }

    @Test
    fun backupReminderBanner_invokesBackupNowAndLaterCallbacks() {
        var backupClicks = 0
        var laterClicks = 0

        composeRule.setContent {
            SnapTaskTheme(darkTheme = false) {
                BackupReminderBanner(
                    onBackupNow = { backupClicks++ },
                    onLater = { laterClicks++ }
                )
            }
        }

        composeRule.onNodeWithText("Đã lâu chưa sao lưu").assertIsDisplayed()
        composeRule.onNodeWithText("Sao lưu ngay").performClick()
        composeRule.onNodeWithText("Để sau").performClick()

        assertEquals(1, backupClicks)
        assertEquals(1, laterClicks)
    }
}
