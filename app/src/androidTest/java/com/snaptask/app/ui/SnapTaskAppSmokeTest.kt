package com.snaptask.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.snaptask.app.R
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SnapTaskAppSmokeTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(SnapTaskViewModel.THEME_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("notif_permission_prompted", true)
            .commit()
    }

    @Test
    fun mainActivityLaunches_navigatesToTodayAndSettings() {
        val goHomeCd = context.getString(R.string.cam_go_home_cd)
        val foldersTabLabel = context.getString(R.string.dock_folders)
        val folderSmartHeader = context.getString(R.string.folder_smart_section)
        val settingsHeader = context.getString(R.string.settings_section_title)
        val goHomeMatcher = SemanticsMatcher("onClickLabel=$goHomeCd") { node ->
            node.config.getOrNull(SemanticsActions.OnClick)?.label == goHomeCd
        }

        ActivityScenario.launch<MainActivity>(
            Intent(context, MainActivity::class.java)
        ).use {
            composeRule.waitUntil(timeoutMillis = 12_000L) {
                composeRule.onAllNodes(goHomeMatcher)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeRule.onAllNodes(goHomeMatcher).onFirst().performClick()

            composeRule.waitUntil(timeoutMillis = 8_000L) {
                composeRule.onAllNodesWithText(foldersTabLabel)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeRule.onNodeWithText(foldersTabLabel).performClick()

            composeRule.waitUntil(timeoutMillis = 8_000L) {
                composeRule.onAllNodesWithText(folderSmartHeader)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeRule.onAllNodes(hasScrollAction())
                .onFirst()
                .performScrollToNode(hasText(settingsHeader))
            composeRule.onNodeWithText(settingsHeader).assertIsDisplayed()
        }
    }

    @Test
    fun quickNoteShortcutIntent_createsTaskAndDisplaysInTodayFeed() {
        val noteTitle = "Quick smoke note ${System.currentTimeMillis()}"
        val saveLabel = context.getString(R.string.qnote_save_button)

        ActivityScenario.launch<MainActivity>(
            Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_QUICK_NOTE
            }
        ).use {
            composeRule.waitUntil(timeoutMillis = 12_000L) {
                composeRule.onAllNodes(hasSetTextAction())
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeRule.onAllNodes(hasSetTextAction()).onFirst().performTextInput(noteTitle)
            composeRule.onNodeWithText(saveLabel).performScrollTo().performClick()

            composeRule.waitUntil(timeoutMillis = 10_000L) {
                composeRule.onAllNodesWithText(noteTitle)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeRule.onNodeWithText(noteTitle).assertIsDisplayed()
        }
    }
}
