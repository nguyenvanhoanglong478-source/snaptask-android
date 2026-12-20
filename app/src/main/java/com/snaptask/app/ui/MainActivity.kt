package com.snaptask.app.ui

import android.Manifest
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.animation.doOnEnd
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.snaptask.app.R
import com.snaptask.app.data.preferences.FolderNames
import com.snaptask.app.SnapTaskApplication
import com.snaptask.app.domain.model.Task
import com.snaptask.app.reminder.TaskReminderScheduler
import com.snaptask.app.ui.components.DockTab
import com.snaptask.app.ui.components.SnapMotion
import com.snaptask.app.ui.components.SnapTaskNavHost
import com.snaptask.app.ui.screens.folders.BackupRestorePasswordDialog
import com.snaptask.app.ui.theme.SnapTaskTheme
import com.snaptask.app.ui.theme.snapColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class ScreenState {
    CAMERA_CREATOR,
    HOME,
    CALENDAR,
    HEATMAP,
    FOLDERS,
    BOARD,
    DETAIL,
    CAMERA_AFTER_PROOF,
    WEEKLY_RECAP,
    SHARE_CARD
}

class MainActivity : ComponentActivity() {

    private val pendingTaskIdState = mutableStateOf<Long?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractTaskId(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        pendingTaskIdState.value?.let { outState.putLong(STATE_PENDING_TASK_ID, it) }
    }

    private fun extractTaskId(intent: Intent?) {
        val i = intent ?: return
        val taskId = i.getLongExtra(TaskReminderScheduler.EXTRA_TASK_ID, -1L)
            .takeIf { it > 0L } ?: return
        pendingTaskIdState.value = taskId
        i.removeExtra(TaskReminderScheduler.EXTRA_TASK_ID)
    }

    @Suppress("DEPRECATION")
    private fun applyEdgeToEdgeBars(darkBars: Boolean) {
        runCatching {
            enableEdgeToEdge(
                statusBarStyle = if (darkBars) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                },
                navigationBarStyle = if (darkBars) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
            )
            WindowCompat.setDecorFitsSystemWindows(window, false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                window.statusBarColor = AndroidColor.TRANSPARENT
                window.navigationBarColor = AndroidColor.TRANSPARENT
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !darkBars
                isAppearanceLightNavigationBars = !darkBars
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            extractTaskId(intent)
        } else if (savedInstanceState.containsKey(STATE_PENDING_TASK_ID)) {
            pendingTaskIdState.value = savedInstanceState.getLong(STATE_PENDING_TASK_ID)
        }

        val prefs = getSharedPreferences(SnapTaskViewModel.THEME_PREFS_NAME, Context.MODE_PRIVATE)
        val initialThemeMode = prefs.getString(
            SnapTaskViewModel.KEY_THEME_MODE,
            SnapTaskViewModel.THEME_SYSTEM
        ) ?: SnapTaskViewModel.THEME_SYSTEM
        val initialSystemDark =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val initialIsDark = when (initialThemeMode) {
            SnapTaskViewModel.THEME_LIGHT -> false
            SnapTaskViewModel.THEME_DARK -> true
            else -> initialSystemDark
        }
        applyEdgeToEdgeBars(darkBars = initialIsDark)

        var keepSplashScreen = true
        splashScreen.setKeepOnScreenCondition { keepSplashScreen }
        lifecycleScope.launch {
            delay(250)
            keepSplashScreen = false
        }

        splashScreen.setOnExitAnimationListener { splashScreenView ->
            // On Xiaomi HyperOS / Android 12-15 widget launches, splashScreenView.iconView can throw
            // NullPointerException when the system skips rendering the splash icon.
            runCatching {
                val rootView = splashScreenView.view
                val iconView = runCatching { splashScreenView.iconView }.getOrNull()
                val alpha = ObjectAnimator.ofFloat(rootView, View.ALPHA, 1f, 0f)
                AnimatorSet().apply {
                    if (iconView != null) {
                        val scaleX = ObjectAnimator.ofFloat(iconView, View.SCALE_X, 1f, 1.08f)
                        val scaleY = ObjectAnimator.ofFloat(iconView, View.SCALE_Y, 1f, 1.08f)
                        playTogether(scaleX, scaleY, alpha)
                    } else {
                        play(alpha)
                    }
                    duration = 200
                    interpolator = AccelerateDecelerateInterpolator()
                    doOnEnd { runCatching { splashScreenView.remove() } }
                    start()
                }
            }.onFailure {
                runCatching { splashScreenView.remove() }
            }
        }

        val app = application as SnapTaskApplication

        setContent {
            val viewModel: SnapTaskViewModel = viewModel(
                factory = remember(app) { SnapTaskViewModel.factory(app) }
            )
            val themePrefs = remember {
                getSharedPreferences(SnapTaskViewModel.THEME_PREFS_NAME, Context.MODE_PRIVATE)
            }
            val themeMode by viewModel.themeMode.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                SnapTaskViewModel.THEME_LIGHT -> false
                SnapTaskViewModel.THEME_DARK -> true
                else -> systemDark
            }

            var currentScreen by rememberSaveable { mutableStateOf(ScreenState.CAMERA_CREATOR) }
            var detailOriginScreen by rememberSaveable { mutableStateOf(ScreenState.HOME) }
            var afterProofOriginScreen by rememberSaveable { mutableStateOf(ScreenState.HOME) }
            var selectedTaskId by rememberSaveable { mutableStateOf<Long?>(null) }
            var calendarFocusMillis by rememberSaveable {
                mutableLongStateOf(System.currentTimeMillis())
            }
            var hasPromptedNotifications by rememberSaveable {
                mutableStateOf(themePrefs.getBoolean(KEY_NOTIF_PROMPTED, false))
            }
            var hasPromptedOnReminderThisSession by rememberSaveable { mutableStateOf(false) }

            DisposableEffect(isDark) {
                applyEdgeToEdgeBars(darkBars = isDark)
                onDispose {}
            }

            SnapTaskTheme(
                darkTheme = isDark,
                darkSystemBars = isDark,
                manageSystemBars = false
            ) {
                val colors = MaterialTheme.snapColors
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(viewModel) {
                    viewModel.feedback.presentInOrder { item ->
                        var handledAction = false
                        try {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(
                                message = item.message,
                                actionLabel = item.actionLabel,
                                withDismissAction = item.actionLabel != null,
                                duration = if (item.actionLabel != null) {
                                    SnackbarDuration.Long
                                } else {
                                    SnackbarDuration.Short
                                }
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                handledAction = true
                                item.onAction?.invoke()
                            }
                        } finally {
                            if (!handledAction) {
                                item.onDismissWithoutAction?.invoke()
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = colors.bg
                ) {
                    val tasks by viewModel.tasksState.collectAsState()
                    val isLoadingTasks = tasks == null
                    val displayTasks = tasks ?: emptyList()
                    val selectedTask = displayTasks.find { it.id == selectedTaskId }

                    val folderConfig by viewModel.folderConfig.collectAsState()
                    val restorePrompt by viewModel.restorePrompt.collectAsState()
                    val lifecycleOwner = LocalLifecycleOwner.current

                    LaunchedEffect(isLoadingTasks) {
                        if (!isLoadingTasks) {
                            keepSplashScreen = false
                        }
                    }

                    var hasCameraPermission by remember {
                        mutableStateOf(
                            ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                        )
                    }

                    DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) {
                                hasCameraPermission = ContextCompat.checkSelfPermission(
                                    this@MainActivity,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    // Chỉ chạy lại khi tập tên thư mục thật sự đổi (không phải mỗi lần tick xong hay sửa ghi chú).
                    val discoveredFolderNames = remember(tasks) {
                        tasks?.map { it.folderName.trim() }
                            ?.filter { it.isNotEmpty() }
                            ?.distinctBy { FolderNames.normalize(it) }
                            ?.toSet()
                    }
                    LaunchedEffect(discoveredFolderNames) {
                        val names = discoveredFolderNames ?: return@LaunchedEffect
                        viewModel.syncDiscoveredFolderNames(names)
                    }

                    LaunchedEffect(currentScreen) {
                        if (currentScreen !in setOf(
                                ScreenState.DETAIL,
                                ScreenState.SHARE_CARD,
                                ScreenState.CAMERA_AFTER_PROOF
                            )
                        ) {
                            delay(160)
                            selectedTaskId = null
                        }
                    }

                    BackHandler(enabled = currentScreen != ScreenState.HOME) {
                        when (currentScreen) {
                            ScreenState.SHARE_CARD -> currentScreen = ScreenState.DETAIL
                            ScreenState.CAMERA_AFTER_PROOF -> currentScreen = afterProofOriginScreen
                            ScreenState.DETAIL -> currentScreen = detailOriginScreen
                            ScreenState.HEATMAP -> currentScreen = ScreenState.CALENDAR
                            else -> {
                                currentScreen = ScreenState.HOME
                                selectedTaskId = null
                            }
                        }
                    }

                    LaunchedEffect(tasks, pendingTaskIdState.value) {
                        val targetId = pendingTaskIdState.value ?: return@LaunchedEffect
                        val loadedTasks = tasks ?: return@LaunchedEffect
                        val found = loadedTasks.find { it.id == targetId }
                        if (found != null) {
                            selectedTaskId = targetId
                            detailOriginScreen = ScreenState.HOME
                            currentScreen = ScreenState.DETAIL
                        } else {
                            selectedTaskId = null
                            currentScreen = ScreenState.HOME
                        }
                        pendingTaskIdState.value = null
                    }

                    val notifPermissionLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestPermission()
                    ) { isGranted ->
                        if (!isGranted) {
                            Toast.makeText(
                                this@MainActivity,
                                getString(R.string.perm_notifications_off),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }

                    val requestNotificationPermissionIfNeeded: (Boolean) -> Unit = { fromReminder ->
                        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        val alreadyPrompted = if (fromReminder) {
                            hasPromptedOnReminderThisSession
                        } else {
                            hasPromptedNotifications
                        }
                        if (needsPermission && !alreadyPrompted) {
                            hasPromptedNotifications = true
                            themePrefs.edit().putBoolean(KEY_NOTIF_PROMPTED, true).apply()
                            if (fromReminder) {
                                hasPromptedOnReminderThisSession = true
                            }
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }

                    LaunchedEffect(currentScreen, pendingTaskIdState.value) {
                        if (currentScreen == ScreenState.HOME && pendingTaskIdState.value == null) {
                            requestNotificationPermissionIfNeeded(false)
                        }
                    }

                    var pendingCameraTarget by rememberSaveable { mutableStateOf(ScreenState.CAMERA_CREATOR) }
                    val permissionLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestPermission()
                    ) { isGranted ->
                        hasCameraPermission = isGranted
                        if (isGranted) {
                            currentScreen = pendingCameraTarget
                        } else {
                            Toast.makeText(
                                this@MainActivity,
                                getString(R.string.perm_camera_required),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }

                    val openAfterProofWithCheck: (Task, ScreenState) -> Unit = { task, origin ->
                        selectedTaskId = task.id
                        afterProofOriginScreen = origin
                        if (origin != ScreenState.DETAIL) {
                            detailOriginScreen = origin
                        }
                        pendingCameraTarget = ScreenState.CAMERA_AFTER_PROOF
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        hasCameraPermission = granted
                        if (granted) {
                            currentScreen = ScreenState.CAMERA_AFTER_PROOF
                        } else {
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    }

                    val openTaskDetail: (Task, ScreenState) -> Unit = { task, origin ->
                        selectedTaskId = task.id
                        detailOriginScreen = origin
                        currentScreen = ScreenState.DETAIL
                    }

                    val handleDockSelect: (DockTab) -> Unit = { tab ->
                        selectedTaskId = null
                        currentScreen = when (tab) {
                            DockTab.TODAY -> ScreenState.HOME
                            DockTab.CALENDAR -> ScreenState.CALENDAR
                            DockTab.BOARD -> ScreenState.BOARD
                            DockTab.FOLDERS -> ScreenState.FOLDERS
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        SnapTaskNavHost(
                            currentScreen = currentScreen,
                            isResolvingDeepLink = pendingTaskIdState.value != null,
                            tasks = displayTasks,
                            isLoadingTasks = isLoadingTasks,
                            selectedTask = selectedTask,
                            folderConfig = folderConfig,
                            hasCameraPermission = hasCameraPermission,
                            isDarkTheme = isDark,
                            calendarFocusMillis = calendarFocusMillis,
                            onRequestCameraPermission = {
                                pendingCameraTarget = ScreenState.CAMERA_CREATOR
                                permissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            onSaveCameraTask = { newTask, cadence ->
                                if (newTask.hasReminder) {
                                    requestNotificationPermissionIfNeeded(true)
                                }
                                viewModel.saveCameraTask(newTask, cadence) {
                                    currentScreen = ScreenState.HOME
                                }
                            },
                            onSaveQuickNote = { noteTask ->
                                if (noteTask.hasReminder) {
                                    requestNotificationPermissionIfNeeded(true)
                                }
                                viewModel.saveQuickNote(noteTask) {
                                    currentScreen = ScreenState.HOME
                                }
                            },
                            onQuickComplete = viewModel::quickCompleteTask,
                            onToggleTaskStatus = viewModel::toggleTaskStatus,
                            onSaveTaskDetail = { updated, repeat ->
                                if (updated.hasReminder) {
                                    requestNotificationPermissionIfNeeded(true)
                                }
                                viewModel.saveTaskDetail(updated, repeat)
                            },
                            onDeleteTask = { toDelete ->
                                viewModel.deleteTaskWithUndo(toDelete) {
                                    currentScreen = detailOriginScreen
                                    selectedTaskId = null
                                }
                            },
                            onProofCaptured = { targetTask, afterUri, caption ->
                                viewModel.saveAfterProof(targetTask, afterUri, caption) {
                                    selectedTaskId = targetTask.id
                                    currentScreen = ScreenState.DETAIL
                                }
                            },
                            onOpenTaskDetail = openTaskDetail,
                            onOpenAfterProof = openAfterProofWithCheck,
                            onOpenShareCard = { latestSnapshot ->
                                viewModel.prepareShareCard(latestSnapshot, selectedTask) { id ->
                                    selectedTaskId = id
                                    currentScreen = ScreenState.SHARE_CARD
                                }
                            },
                            onOpenCamera = { currentScreen = ScreenState.CAMERA_CREATOR },
                            onOpenCalendar = { focusDate ->
                                calendarFocusMillis = focusDate
                                currentScreen = ScreenState.CALENDAR
                            },
                            onOpenHeatmap = { currentScreen = ScreenState.HEATMAP },
                            onOpenRecap = { currentScreen = ScreenState.WEEKLY_RECAP },
                            onOpenFolders = { currentScreen = ScreenState.FOLDERS },
                            onGoHome = { currentScreen = ScreenState.HOME },
                            onBackFromDetail = { currentScreen = detailOriginScreen },
                            onBackFromAfterProof = { currentScreen = afterProofOriginScreen },
                            onCloseShareCard = { currentScreen = ScreenState.DETAIL },
                            onInvalidTaskFallback = {
                                currentScreen = ScreenState.HOME
                                selectedTaskId = null
                            },
                            onSelectDockTab = handleDockSelect,
                            onToggleTheme = viewModel::cycleThemeMode,
                            onToggleSmartUrgent = viewModel::toggleSmartUrgent,
                            onToggleSmartProof = viewModel::toggleSmartProof,
                            onMoveFolder = viewModel::moveFolder,
                            onSaveFolder = viewModel::saveFolder,
                            onDeleteFolder = viewModel::deleteFolder,
                            onExportBackup = viewModel::exportBackup,
                            onStageExportPassword = viewModel::stageExportPassword,
                            onExportProtectedBackup = viewModel::exportProtectedBackup,
                            onImportBackup = viewModel::importBackup,
                            onDismissBackupReminder = viewModel::dismissBackupReminder
                        )

                        restorePrompt?.let { prompt ->
                            BackupRestorePasswordDialog(
                                wrongPassword = prompt.wrongPassword,
                                isWorking = prompt.isWorking,
                                onConfirm = { password -> viewModel.importBackup(prompt.uri, password) },
                                onDismiss = viewModel::cancelRestorePrompt
                            )
                        }

                        val hasDockVisible = SnapMotion.dockTabForScreen(currentScreen) != null
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    bottom = if (hasDockVisible) 98.dp else 18.dp
                                )
                        ) { data ->
                            Snackbar(
                                snackbarData = data,
                                shape = RoundedCornerShape(18.dp),
                                containerColor = if (colors.isDark) colors.elevated else colors.text,
                                contentColor = if (colors.isDark) colors.text else colors.surface,
                                actionColor = colors.flash
                            )
                        }
                    }
                }
            }
        }
    }

    private companion object {
        private const val KEY_NOTIF_PROMPTED = "notif_permission_prompted"
        private const val STATE_PENDING_TASK_ID = "state_pending_task_id"
    }
}
