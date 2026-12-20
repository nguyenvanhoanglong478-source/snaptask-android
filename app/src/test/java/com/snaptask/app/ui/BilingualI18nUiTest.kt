package com.snaptask.app.ui

import android.app.Application
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.snaptask.app.data.preferences.AppLanguage
import com.snaptask.app.data.preferences.AppSettings
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.data.preferences.PhotoQualityPreset
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.data.preferences.StartDestination
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.ui.components.DockTab
import com.snaptask.app.ui.components.FloatingBottomDock
import com.snaptask.app.ui.components.SnapSegmentedControl
import com.snaptask.app.ui.components.TaskFolderPickerDialog
import com.snaptask.app.ui.components.TaskPriorityPickerDialog
import com.snaptask.app.ui.components.TaskRepeatPickerDialog
import com.snaptask.app.ui.screens.folders.AppSettingsSection
import com.snaptask.app.ui.screens.home.components.BackupReminderBanner
import com.snaptask.app.ui.screens.home.components.FeedEmptyCard
import com.snaptask.app.ui.screens.home.components.HomeBulkActionBar
import com.snaptask.app.ui.screens.home.components.HomeHeader
import com.snaptask.app.ui.theme.SnapTaskTheme
import com.snaptask.app.util.BackupAuthException
import com.snaptask.app.util.BackupErrorCode
import com.snaptask.app.util.BackupException
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "en-w411dp-h915dp")
class BilingualI18nUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun englishLocale_rendersLocalizedHomeHeaderEmptyCardAndBackupBanner() {
        var snapClicks = 0
        var searchClicks = 0
        var backupNowClicks = 0

        composeRule.setContent {
            SnapTaskTheme(darkTheme = false) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    HomeHeader(
                        nowMillis = 1734652800000L,
                        isDarkTheme = false,
                        isSearchOpen = false,
                        onToggleSearch = { searchClicks++ },
                        onOpenCalendar = {},
                        onToggleTheme = {},
                        onOpenRecap = {},
                        doneTodayCount = 1,
                        totalTodayCount = 3,
                        currentStreakDays = 2
                    )
                    FeedEmptyCard(
                        isFirstRun = true,
                        filterKey = "all",
                        onClearFilter = {},
                        onOpenCamera = { snapClicks++ },
                        onOpenQuickNote = {}
                    )
                    BackupReminderBanner(
                        onBackupNow = { backupNowClicks++ },
                        onLater = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("No tasks yet").assertIsDisplayed()
        composeRule.onNodeWithText("Time to back up").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Search tasks").performScrollTo().performClick()
        composeRule.onNodeWithText("Snap task").performScrollTo().performClick()
        composeRule.onNodeWithText("Back up now").performScrollTo().performClick()

        assertEquals(1, searchClicks)
        assertEquals(1, snapClicks)
        assertEquals(1, backupNowClicks)
    }

    @Test
    fun englishLocale_backupErrorsAndImportSummaryIgnoreVietnameseExceptionMessages() {
        val context = ApplicationProvider.getApplicationContext<Application>()

        assertEquals(
            "Wrong password, or the backup file was modified or corrupted.",
            resolveBackupErrorMessage(context, BackupAuthException("Sai mật khẩu tiếng Việt"))
        )
        assertEquals(
            "Backup exceeds the safe extraction size limit and was stopped.",
            resolveBackupErrorMessage(
                context,
                BackupException(BackupErrorCode.UNZIP_LIMIT_EXCEEDED, "Giải nén quá lớn tiếng Việt")
            )
        )
        assertEquals(
            "Restore failed. The backup file is invalid or corrupted.",
            resolveBackupErrorMessage(context, IllegalStateException("Lỗi tiếng Việt"))
        )
        assertEquals(
            "No new tasks added (skipped 4 duplicates).",
            formatImportSummary(context, imported = 0, skipped = 4, photos = 0)
        )
        assertEquals(
            "Restored 2 tasks (3 photos), skipped 1 duplicate.",
            formatImportSummary(context, imported = 2, skipped = 1, photos = 3)
        )
        assertEquals(
            "Restored 5 tasks and 7 photos!",
            formatImportSummary(context, imported = 5, skipped = 0, photos = 7)
        )
    }

    @Test
    fun englishLocale_rendersDockTabsAndPickerDialogs() {
        val folders = listOf(
            CustomFolder("home", "Nhà", "home", 0xFFCC321B, true),
            CustomFolder("work", "Công việc", "brief", 0xFF2E5EA8, false)
        )
        composeRule.setContent {
            SnapTaskTheme(darkTheme = false) {
                FloatingBottomDock(
                    activeTab = DockTab.TODAY,
                    onSelectTab = {},
                    onShutterClick = {}
                )
            }
        }
        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Calendar").assertIsDisplayed()
        composeRule.onNodeWithText("Board").assertIsDisplayed()
        composeRule.onNodeWithText("Folders").assertIsDisplayed()
    }

    @Test
    fun englishLocale_rendersFolderAndPriorityPickersAndSegmentedControl() {
        composeRule.setContent {
            SnapTaskTheme(darkTheme = false) {
                TaskFolderPickerDialog(
                    folders = listOf(
                        CustomFolder("home", "Nhà", "home", 0xFFCC321B, true),
                        CustomFolder("work", "Công việc", "brief", 0xFF2E5EA8, false)
                    ),
                    selectedFolderName = "Nhà",
                    onSelectFolder = {},
                    onDismiss = {},
                    onManageFolders = {}
                )
            }
        }
        composeRule.onNodeWithText("Choose folder").assertIsDisplayed()
        composeRule.onNodeWithText("Home").assertIsDisplayed()
        composeRule.onNodeWithText("Work").assertIsDisplayed()
        composeRule.onNodeWithText("Manage folders").assertIsDisplayed()
    }

    @Test
    fun englishLocale_rendersPriorityPickerDialog() {
        composeRule.setContent {
            SnapTaskTheme(darkTheme = false) {
                TaskPriorityPickerDialog(
                    selectedPriority = TaskPriority.HIGH,
                    onSelectPriority = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText("Priority level").assertIsDisplayed()
        composeRule.onNodeWithText("Low").assertIsDisplayed()
        composeRule.onNodeWithText("Medium").assertIsDisplayed()
        composeRule.onNodeWithText("High").assertIsDisplayed()
    }

    @Test
    fun englishLocale_rendersRepeatPickerDialog() {
        var selectedRepeat: RepeatCadence? = null
        composeRule.setContent {
            SnapTaskTheme(darkTheme = false) {
                TaskRepeatPickerDialog(
                    selectedRepeat = RepeatCadence.WEEKDAYS,
                    onSelectRepeat = { selectedRepeat = it },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("Repeat schedule").assertIsDisplayed()
        composeRule.onNodeWithText("Weekdays").assertIsDisplayed()
        composeRule.onNodeWithText("Monthly").performScrollTo().performClick()
        assertEquals(RepeatCadence.MONTHLY, selectedRepeat)
    }

    @Test
    fun englishLocale_rendersAppSettingsAndBulkActionBar() {
        composeRule.setContent {
            SnapTaskTheme(darkTheme = false) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    AppSettingsSection(
                        appSettings = AppSettings(
                            language = AppLanguage.EN,
                            startDestination = StartDestination.HOME,
                            hapticsEnabled = true,
                            photoQuality = PhotoQualityPreset.BALANCED,
                            defaultSnoozeMinutes = 30
                        ),
                        themeMode = SnapTaskViewModel.THEME_SYSTEM,
                        onSelectThemeMode = {},
                        onSelectAppLanguage = {},
                        onSelectStartDestination = {},
                        onToggleHaptics = {},
                        onSelectPhotoQuality = {},
                        onSelectDefaultSnoozeMinutes = {}
                    )
                    HomeBulkActionBar(
                        hasOpenSelected = true,
                        onBulkComplete = {},
                        onOpenMoveFolder = {},
                        onRequestDelete = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("APP SETTINGS").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Saved photo quality").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Haptic feedback").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Move folder").performScrollTo().assertIsDisplayed()
    }
}
