package com.snaptask.app.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.snaptask.app.data.preferences.AppLanguage
import com.snaptask.app.data.preferences.AppSettings
import com.snaptask.app.data.preferences.FolderConfig
import com.snaptask.app.data.preferences.PhotoQualityPreset
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.data.preferences.StartDestination
import com.snaptask.app.domain.model.Task
import com.snaptask.app.ui.ScreenState
import com.snaptask.app.ui.SnapTaskViewModel
import com.snaptask.app.ui.screens.board.BoardScreen
import com.snaptask.app.ui.screens.calendar.CalendarScreen
import com.snaptask.app.ui.screens.camera.CameraAfterProofScreen
import com.snaptask.app.ui.screens.camera.CameraCreatorScreen
import com.snaptask.app.ui.screens.detail.TaskDetailScreen
import com.snaptask.app.ui.screens.folders.FolderManagerScreen
import com.snaptask.app.ui.screens.heatmap.HeatmapScreen
import com.snaptask.app.ui.screens.home.HomeScreen
import com.snaptask.app.ui.screens.recap.WeeklyRecapScreen
import com.snaptask.app.ui.screens.share.ShareCardScreen
import com.snaptask.app.ui.theme.snapColors

@Composable
fun SnapTaskNavHost(
    currentScreen: ScreenState,
    isResolvingDeepLink: Boolean,
    tasks: List<Task>,
    isLoadingTasks: Boolean,
    selectedTask: Task?,
    folderConfig: FolderConfig,
    hasCameraPermission: Boolean,
    isDarkTheme: Boolean,
    themeMode: String = SnapTaskViewModel.THEME_SYSTEM,
    appSettings: AppSettings = AppSettings(),
    calendarFocusMillis: Long,
    openQuickNoteSignal: Int = 0,
    onConsumeQuickNoteSignal: () -> Unit = {},
    onRequestCameraPermission: () -> Unit,
    onSaveCameraTask: (Task, RepeatCadence) -> Unit,
    onSaveQuickNote: (Task) -> Unit,
    onQuickComplete: (Task) -> Unit,
    onToggleTaskStatus: (Task) -> Unit,
    onSaveTaskDetail: (Task, RepeatCadence?) -> Unit,
    onDeleteTask: (Task) -> Unit,
    onProofCaptured: (Task, String, String) -> Unit,
    onBeforePhotoCaptured: (Task, String) -> Unit = { _, _ -> },
    onOpenTaskDetail: (Task, ScreenState) -> Unit,
    onOpenAfterProof: (Task, ScreenState) -> Unit,
    onOpenBeforeReplace: (Task, ScreenState) -> Unit = { _, _ -> },
    onOpenShareCard: (Task) -> Unit,
    onOpenCamera: () -> Unit,
    onOpenCalendar: (Long) -> Unit,
    onOpenHeatmap: () -> Unit,
    onOpenRecap: () -> Unit,
    onOpenFolders: () -> Unit,
    onGoHome: () -> Unit,
    onBackFromDetail: () -> Unit,
    onBackFromAfterProof: () -> Unit,
    onCloseShareCard: () -> Unit,
    onInvalidTaskFallback: () -> Unit,
    onSelectDockTab: (DockTab) -> Unit,
    onToggleTheme: () -> Unit,
    onSelectThemeMode: (String) -> Unit = {},
    onSelectAppLanguage: (AppLanguage) -> Unit = {},
    onSelectStartDestination: (StartDestination) -> Unit = {},
    onToggleHaptics: (Boolean) -> Unit = {},
    onSelectPhotoQuality: (PhotoQualityPreset) -> Unit = {},
    onSelectDefaultSnoozeMinutes: (Int) -> Unit = {},
    onToggleSmartUrgent: (Boolean) -> Unit,
    onToggleSmartProof: (Boolean) -> Unit,
    onMoveFolder: (Int, Int) -> Unit,
    onSaveFolder: (String?, String, String, Long, Boolean) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onBulkCompleteTasks: (List<Task>) -> Unit = {},
    onBulkMoveTasksToFolder: (List<Task>, String) -> Unit = { _, _ -> },
    onBulkDeleteTasks: (List<Task>) -> Unit = {},
    onExportBackup: (Uri) -> Unit,
    onStageExportPassword: (String?) -> Unit,
    onExportProtectedBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onDismissBackupReminder: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    if (isResolvingDeepLink) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
        )
        return
    }

    val activeDockTab = SnapMotion.dockTabForScreen(currentScreen)
    var lastDockTab by remember { mutableStateOf(activeDockTab ?: DockTab.TODAY) }
    var lastDockScreen by remember {
        mutableStateOf(if (activeDockTab != null) currentScreen else ScreenState.HOME)
    }
    if (activeDockTab != null) {
        lastDockTab = activeDockTab
        lastDockScreen = currentScreen
    }

    // Group all 5 dock-hosted tabs under a single AnimatedContent host state so switching
    // between bottom-dock tabs swaps immediately without double-rendering two full screens into
    // the GraphicsLayer simultaneously, keeping the gliding Liquid Glass dock 100% locked at 60/120fps.
    val animatedHostKey = if (activeDockTab != null) ScreenState.HOME else currentScreen
    val dockBackdropState = rememberLiquidGlassBackdropState()
    val dockTabTransition = updateTransition(targetState = lastDockScreen, label = "DockTabContent")
    val isDockTabTransitioning = dockTabTransition.currentState != dockTabTransition.targetState

    LaunchedEffect(activeDockTab, isDockTabTransitioning) {
        if (activeDockTab != null && isDockTabTransitioning) {
            while (true) {
                withFrameNanos { }
                dockBackdropState.invalidateFrame()
            }
        }
    }

    LaunchedEffect(currentScreen, lastDockScreen, isDockTabTransitioning, tasks.size, isDarkTheme) {
        if (activeDockTab != null && !isDockTabTransitioning) {
            dockBackdropState.invalidateFrame()
            withFrameNanos { }
            dockBackdropState.invalidateFrame()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        CompositionLocalProvider(
            LocalBackdropInvalidator provides if (activeDockTab != null) {
                { dockBackdropState.invalidateFrame() }
            } else {
                null
            }
        ) {
            AnimatedContent(
                targetState = animatedHostKey,
                transitionSpec = {
                    SnapMotion.screenTransition(initialState, targetState)
                },
                label = "SnapTaskNavHost",
                modifier = Modifier.fillMaxSize()
            ) { hostScreen ->
                if (hostScreen == ScreenState.HOME) {
                    // Isolate dockBackdropState strictly to the 5 dock-hosted tabs so full-screen
                    // routes (TaskDetailScreen, Camera, ShareCard) never inherit or mutate it mid-transition.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .liquidGlassBackdropSource(
                                state = dockBackdropState,
                                enabled = activeDockTab != null
                            )
                            .background(colors.bg)
                    ) {
                        dockTabTransition.AnimatedContent(
                            transitionSpec = {
                                SnapMotion.dockTabContentTransition(initialState, targetState)
                            },
                            modifier = Modifier.fillMaxSize()
                        ) { tabScreen ->
                            when (tabScreen) {
                                ScreenState.CALENDAR -> {
                                    CalendarScreen(
                                        tasks = tasks,
                                        isLoading = isLoadingTasks,
                                        initialSelectedDateMillis = calendarFocusMillis,
                                        onOpenHeatmap = onOpenHeatmap,
                                        onOpenCamera = onOpenCamera,
                                        onTaskClick = { task -> onOpenTaskDetail(task, ScreenState.CALENDAR) },
                                        onToggleTask = onToggleTaskStatus
                                    )
                                }

                                ScreenState.HEATMAP -> {
                                    HeatmapScreen(
                                        tasks = tasks,
                                        isLoading = isLoadingTasks,
                                        folders = folderConfig.folders,
                                        onOpenCalendar = onOpenCalendar
                                    )
                                }

                                ScreenState.FOLDERS -> {
                                    FolderManagerScreen(
                                        tasks = tasks,
                                        folders = folderConfig.folders,
                                        smartUrgentEnabled = folderConfig.smartUrgentEnabled,
                                        smartProofEnabled = folderConfig.smartProofEnabled,
                                        appSettings = appSettings,
                                        themeMode = themeMode,
                                        onToggleSmartUrgent = onToggleSmartUrgent,
                                        onToggleSmartProof = onToggleSmartProof,
                                        onMoveFolder = onMoveFolder,
                                        onSaveFolder = onSaveFolder,
                                        onDeleteFolder = onDeleteFolder,
                                        onSelectThemeMode = onSelectThemeMode,
                                        onSelectAppLanguage = onSelectAppLanguage,
                                        onSelectStartDestination = onSelectStartDestination,
                                        onToggleHaptics = onToggleHaptics,
                                        onSelectPhotoQuality = onSelectPhotoQuality,
                                        onSelectDefaultSnoozeMinutes = onSelectDefaultSnoozeMinutes,
                                        onExportBackup = onExportBackup,
                                        onStageExportPassword = onStageExportPassword,
                                        onExportProtectedBackup = onExportProtectedBackup,
                                        onImportBackup = onImportBackup
                                    )
                                }

                                ScreenState.BOARD -> {
                                    BoardScreen(
                                        tasks = tasks,
                                        isLoading = isLoadingTasks,
                                        folders = folderConfig.folders,
                                        onTaskClick = { task -> onOpenTaskDetail(task, ScreenState.BOARD) },
                                        onToggleTaskStatus = onToggleTaskStatus,
                                        onOpenCamera = onOpenCamera,
                                        onOpenFolders = onOpenFolders
                                    )
                                }

                                else -> {
                                    HomeScreen(
                                        tasks = tasks,
                                        isLoading = isLoadingTasks,
                                        folders = folderConfig.folders,
                                        smartUrgentEnabled = folderConfig.smartUrgentEnabled,
                                        smartProofEnabled = folderConfig.smartProofEnabled,
                                        repeatByTaskId = folderConfig.repeatByTaskId,
                                        lastBackupAtMillis = folderConfig.lastBackupAtMillis,
                                        backupReminderDismissedAtMillis = folderConfig.backupReminderDismissedAtMillis,
                                        onDismissBackupReminder = onDismissBackupReminder,
                                        isDarkTheme = isDarkTheme,
                                        onToggleTheme = onToggleTheme,
                                        onOpenCamera = onOpenCamera,
                                        onOpenProofCamera = { task -> onOpenAfterProof(task, ScreenState.HOME) },
                                        onQuickComplete = onQuickComplete,
                                        onToggleTaskStatus = onToggleTaskStatus,
                                        onTaskClick = { task -> onOpenTaskDetail(task, ScreenState.HOME) },
                                        onSaveQuickNote = onSaveQuickNote,
                                        onOpenCalendar = onOpenCalendar,
                                        onOpenRecap = onOpenRecap,
                                        onOpenFolders = onOpenFolders,
                                        openQuickNoteSignal = openQuickNoteSignal,
                                        onConsumeQuickNoteSignal = onConsumeQuickNoteSignal,
                                        onBulkComplete = onBulkCompleteTasks,
                                        onBulkMoveFolder = onBulkMoveTasksToFolder,
                                        onBulkDelete = onBulkDeleteTasks
                                    )
                                }
                            }
                        }
                    }
                } else {
                    when (hostScreen) {
                        ScreenState.CAMERA_CREATOR -> {
                            CameraCreatorScreen(
                                tasks = tasks,
                                folders = folderConfig.folders,
                                hasCameraPermission = hasCameraPermission,
                                onRequestCameraPermission = onRequestCameraPermission,
                                onSaveTask = onSaveCameraTask,
                                onSaveQuickNote = onSaveQuickNote,
                                onGoHome = onGoHome,
                                onOpenFolders = onOpenFolders
                            )
                        }

                        ScreenState.WEEKLY_RECAP -> {
                            WeeklyRecapScreen(
                                tasks = tasks,
                                onBack = onGoHome,
                                onOpenHeatmap = onOpenHeatmap,
                                onTaskClick = { task -> onOpenTaskDetail(task, ScreenState.WEEKLY_RECAP) }
                            )
                        }

                        ScreenState.CAMERA_AFTER_PROOF,
                        ScreenState.CAMERA_BEFORE_REPLACE -> {
                            val isBeforeMode = hostScreen == ScreenState.CAMERA_BEFORE_REPLACE
                            when {
                                isLoadingTasks -> Box(modifier = Modifier.fillMaxSize())
                                selectedTask != null -> {
                                    key(selectedTask.id, isBeforeMode) {
                                        CameraAfterProofScreen(
                                            task = selectedTask,
                                            captureBeforeOnly = isBeforeMode,
                                            onProofCaptured = { capturedUri, caption ->
                                                if (isBeforeMode) {
                                                    onBeforePhotoCaptured(selectedTask, capturedUri)
                                                } else {
                                                    onProofCaptured(selectedTask, capturedUri, caption)
                                                }
                                            },
                                            onClose = onBackFromAfterProof
                                        )
                                    }
                                }
                                hostScreen == currentScreen -> {
                                    LaunchedEffect(Unit) { onInvalidTaskFallback() }
                                }
                                else -> Box(modifier = Modifier.fillMaxSize())
                            }
                        }

                        ScreenState.DETAIL -> {
                            when {
                                isLoadingTasks -> Box(modifier = Modifier.fillMaxSize())
                                selectedTask != null -> {
                                    key(selectedTask.id) {
                                        val taskRepeat = folderConfig.repeatByTaskId[selectedTask.id]
                                            ?: RepeatCadence.fromKeyOrTag(selectedTask.tag)
                                        TaskDetailScreen(
                                            task = selectedTask,
                                            folders = folderConfig.folders,
                                            repeatCadence = taskRepeat,
                                            onBack = onBackFromDetail,
                                            onSaveTask = onSaveTaskDetail,
                                            onDeleteTask = onDeleteTask,
                                            onOpenBeforeCamera = { targetTask ->
                                                onOpenBeforeReplace(targetTask, ScreenState.DETAIL)
                                            },
                                            onOpenAfterCamera = { targetTask ->
                                                onOpenAfterProof(targetTask, ScreenState.DETAIL)
                                            },
                                            onOpenFolders = onOpenFolders,
                                            onOpenShareCard = onOpenShareCard
                                        )
                                    }
                                }
                                hostScreen == currentScreen -> {
                                    LaunchedEffect(Unit) { onInvalidTaskFallback() }
                                }
                                else -> Box(modifier = Modifier.fillMaxSize())
                            }
                        }

                        ScreenState.SHARE_CARD -> {
                            when {
                                isLoadingTasks -> Box(modifier = Modifier.fillMaxSize())
                                selectedTask != null -> {
                                    key(selectedTask.id) {
                                        ShareCardScreen(
                                            task = selectedTask,
                                            onClose = onCloseShareCard
                                        )
                                    }
                                }
                                hostScreen == currentScreen -> {
                                    LaunchedEffect(Unit) { onInvalidTaskFallback() }
                                }
                                else -> Box(modifier = Modifier.fillMaxSize())
                            }
                        }

                        else -> Box(modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }

        // Stationary single-pass Liquid Glass dock with pure fast fade so exiting HOME -> DETAIL
        // completes cleanly before AnimatedContent tears down the dock backdrop source and never
        // introduces a nested slide/transform GraphicsLayer on HyperOS/MIUI HWUI.
        AnimatedVisibility(
            visible = activeDockTab != null,
            enter = fadeIn(tween(140, easing = SnapMotion.EmphasizedDecelerate)),
            exit = fadeOut(tween(80, easing = SnapMotion.StandardEasing)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            CompositionLocalProvider(
                LocalLiquidGlassBackdrop provides if (activeDockTab != null) dockBackdropState else null
            ) {
                FloatingBottomDock(
                    activeTab = lastDockTab,
                    onSelectTab = onSelectDockTab,
                    onShutterClick = onOpenCamera
                )
            }
        }
    }
}
