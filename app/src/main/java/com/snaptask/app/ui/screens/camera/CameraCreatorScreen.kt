package com.snaptask.app.ui.screens.camera

import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview as ComposePreview
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.R
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.data.preferences.FolderPreferencesRepository
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.domain.model.Task
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.ui.components.LiquidGlassBackdropState
import com.snaptask.app.ui.components.LiquidGlassSafety
import com.snaptask.app.ui.components.LocalLiquidGlassBackdrop
import com.snaptask.app.ui.components.SnapDateHelper
import com.snaptask.app.ui.components.isLowRamHardware
import com.snaptask.app.ui.components.liquidGlassBackdropSource
import com.snaptask.app.ui.components.liquidGlassLiveBitmapHost
import com.snaptask.app.ui.components.rememberExistingFiles
import com.snaptask.app.ui.components.rememberLifecycleTickerMillis
import com.snaptask.app.ui.components.TaskFolderPickerDialog
import com.snaptask.app.ui.components.TaskPriorityPickerDialog
import com.snaptask.app.ui.components.TaskRepeatPickerDialog
import com.snaptask.app.ui.components.rememberLiquidGlassBackdropState
import com.snaptask.app.ui.screens.editor.ReminderPickerDialog
import com.snaptask.app.ui.screens.home.components.QuickNoteBottomSheet
import com.snaptask.app.ui.theme.SnapTaskTheme
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.DateTimeUtils
import com.snaptask.app.util.FileUtils
import com.snaptask.app.util.ImageCompressor
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class CameraFlashMode {
    OFF,
    ON,
    AUTO,
    TORCH;

    fun next(): CameraFlashMode = when (this) {
        OFF -> ON
        ON -> AUTO
        AUTO -> TORCH
        TORCH -> OFF
    }
}

enum class CameraState {
    PREVIEWING,
    CAPTURED
}

@Composable
fun CameraCreatorScreen(
    tasks: List<Task>,
    folders: List<CustomFolder>,
    hasCameraPermission: Boolean,
    onRequestCameraPermission: () -> Unit,
    onSaveTask: (Task, RepeatCadence) -> Unit,
    onSaveQuickNote: (Task) -> Unit,
    onGoHome: () -> Unit,
    onOpenFolders: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val viewfinderBackdrop = rememberLiquidGlassBackdropState()

    var capturedPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var isPhotoSaved by rememberSaveable { mutableStateOf(false) }
    var isFromGallery by rememberSaveable { mutableStateOf(false) }
    var isCompressingGallery by remember { mutableStateOf(false) }

    var title by rememberSaveable { mutableStateOf("") }
    var selectedPriority by rememberSaveable { mutableStateOf(TaskPriority.MEDIUM) }
    var repeatCadence by rememberSaveable { mutableStateOf(RepeatCadence.NONE) }
    var reminderTime by rememberSaveable { mutableStateOf<Long?>(null) }
    var reminderType by rememberSaveable { mutableStateOf("NOTIFICATION") }
    var showReminderPicker by rememberSaveable { mutableStateOf(false) }
    var showQuickNoteSheet by rememberSaveable { mutableStateOf(false) }
    var showFolderPicker by rememberSaveable { mutableStateOf(false) }
    var showPriorityPicker by rememberSaveable { mutableStateOf(false) }
    var showRepeatPicker by rememberSaveable { mutableStateOf(false) }

    // Chọn thư mục theo id (không theo vị trí) để thêm/xoá thư mục không làm nhảy nhầm.
    var selectedFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    val activeFolder = folders.firstOrNull { it.id == selectedFolderId }
        ?: folders.firstOrNull { it.isDefault }
        ?: folders.firstOrNull()

    val cameraState = if (capturedPhotoPath != null) CameraState.CAPTURED else CameraState.PREVIEWING

    val showCameraError: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    val cameraController = rememberCameraXSessionController(
        hasCameraPermission = hasCameraPermission,
        isPreviewing = cameraState == CameraState.PREVIEWING,
        onError = showCameraError
    )

    val isLowRam = remember(context) { isLowRamHardware(context) }

    // VSync-paced 30fps TextureView sampling eliminates beat-frequency stutter on live camera glass.
    LaunchedEffect(
        cameraState,
        hasCameraPermission,
        showReminderPicker,
        showQuickNoteSheet,
        showFolderPicker,
        showPriorityPicker,
        isLowRam
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !isLowRam &&
            cameraState == CameraState.PREVIEWING &&
            hasCameraPermission &&
            !showReminderPicker &&
            !showQuickNoteSheet &&
            !showFolderPicker &&
            !showPriorityPicker
        ) {
            delay(120L)
            var lastSampleNanos = 0L
            while (isActive) {
                val frameNanos = withFrameNanos { it }
                if (lastSampleNanos == 0L ||
                    frameNanos - lastSampleNanos >= LiquidGlassSafety.LIVE_CAMERA_FRAME_INTERVAL_NANOS
                ) {
                    val frame = cameraController.captureLiveBackdropFrame()
                    if (frame != null) {
                        viewfinderBackdrop.updateLiveBitmap(frame.first, frame.second)
                        lastSampleNanos = frameNanos
                    }
                }
            }
        } else {
            viewfinderBackdrop.clearLiveBitmap()
            if (cameraState == CameraState.CAPTURED) {
                viewfinderBackdrop.invalidateFrame()
            }
        }
    }

    val isBusy = cameraController.isCapturing || isCompressingGallery

    val nowMillis = rememberLifecycleTickerMillis(intervalMs = 60_000L)
    val doneToday = remember(tasks, nowMillis / 60_000L) {
        tasks.count {
            it.isCompleted && SnapDateHelper.isSameDay(it.completedAt ?: it.createdAt, nowMillis)
        }
    }
    val openTasks = remember(tasks) {
        tasks.filter { !it.isCompleted }.sortedByDescending { it.createdAt }
    }
    val openCount = openTasks.size
    val totalToday = doneToday + openCount
    val pendingThumbCandidatePaths = remember(openTasks) {
        openTasks.asSequence()
            .filter { it.hasImage }
            .map { it.beforeImageUri }
            .take(6)
            .toList()
    }
    val pendingThumbFiles = rememberExistingFiles(pendingThumbCandidatePaths, maxCount = 2)

    val discardUnsavedPhoto: () -> Unit = {
        if (!isPhotoSaved) {
            FileUtils.deleteTaskImages(capturedPhotoPath)
        }
        capturedPhotoPath = null
        isPhotoSaved = false
        isFromGallery = false
    }

    val handleGoHome: () -> Unit = {
        discardUnsavedPhoto()
        onGoHome()
    }

    val handleOpenFolders: () -> Unit = {
        discardUnsavedPhoto()
        onOpenFolders()
    }

    val cycleFolder: () -> Unit = {
        if (folders.isEmpty()) {
            handleOpenFolders()
        } else {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showFolderPicker = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val isRotating = (context as? Activity)?.isChangingConfigurations == true
            if (!isPhotoSaved && !isRotating) {
                FileUtils.deleteTaskImages(capturedPhotoPath)
            }
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null || isBusy) return@rememberLauncherForActivityResult
        isCompressingGallery = true
        scope.launch {
            try {
                val compressedPath = ImageCompressor.compressUri(context, uri)
                val previousUnsaved = if (!isPhotoSaved) capturedPhotoPath else null
                capturedPhotoPath = compressedPath
                isPhotoSaved = false
                isFromGallery = true
                if (previousUnsaved != null && previousUnsaved != compressedPath) {
                    FileUtils.deleteTaskImages(previousUnsaved)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                showCameraError(context.getString(R.string.cam_err_read_gallery))
            } finally {
                isCompressingGallery = false
            }
        }
    }

    val openGalleryPicker: () -> Unit = {
        if (!isBusy) {
            try {
                galleryPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            } catch (_: Exception) {
                showCameraError(context.getString(R.string.cam_err_open_gallery))
            }
        }
    }

    val cyclePriority: () -> Unit = {
        showPriorityPicker = true
    }

    val cycleRepeat: () -> Unit = {
        showRepeatPicker = true
    }

    val handlePhotoCaptured: (String) -> Unit = { path ->
        val previousUnsaved = if (!isPhotoSaved) capturedPhotoPath else null
        capturedPhotoPath = path
        isPhotoSaved = false
        isFromGallery = false
        if (previousUnsaved != null && previousUnsaved != path) {
            FileUtils.deleteTaskImages(previousUnsaved)
        }
    }

    val handleSave: () -> Unit = save@{
        val finalPath = capturedPhotoPath ?: return@save
        isPhotoSaved = true
        val createdTime = System.currentTimeMillis()
        val cleanTitle = title.trim().ifBlank {
            context.getString(R.string.cam_new_task_default_title, DateTimeUtils.formatTime(createdTime))
        }
        val folderName = activeFolder?.name
            ?: FolderPreferencesRepository.UNASSIGNED_FOLDER_NAME
        val newTask = Task(
            id = 0,
            title = cleanTitle,
            beforeImageUri = finalPath,
            folderName = folderName,
            priority = selectedPriority.name,
            tag = repeatCadence.toTaskTag(),
            reminderTime = reminderTime,
            reminderType = if (reminderTime != null) reminderType else "NONE",
            createdAt = createdTime
        )
        onSaveTask(newTask, repeatCadence)
    }

    val selectedChipTextColor = if (colors.isDark) Color(0xFFFFD8CF) else colors.flash
    val configuration = LocalConfiguration.current
    val isCompactLandscape =
        configuration.screenWidthDp > configuration.screenHeightDp && configuration.screenHeightDp < 600

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .imePadding()
    ) {
        if (isCompactLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CameraCreatorViewfinderFrame(
                    cameraState = cameraState,
                    hasCameraPermission = hasCameraPermission,
                    cameraController = cameraController,
                    viewfinderBackdrop = viewfinderBackdrop,
                    capturedPhotoPath = capturedPhotoPath,
                    isFromGallery = isFromGallery,
                    isBusy = isBusy,
                    title = title,
                    onTitleChange = { title = it },
                    onRequestCameraPermission = onRequestCameraPermission,
                    onOpenGalleryPicker = openGalleryPicker,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                Column(
                    modifier = Modifier
                        .widthIn(min = 250.dp, max = 310.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    CameraCreatorTopBar(
                        doneToday = doneToday,
                        totalToday = totalToday,
                        activeFolder = activeFolder,
                        cameraState = cameraState,
                        hasCameraPermission = hasCameraPermission,
                        cameraController = cameraController,
                        onGoHome = handleGoHome,
                        onCycleFolder = cycleFolder,
                        onOpenFolders = handleOpenFolders
                    )

                    if (cameraState == CameraState.CAPTURED) {
                        CameraCreatorMetadataChips(
                            reminderTime = reminderTime,
                            selectedPriority = selectedPriority,
                            repeatCadence = repeatCadence,
                            selectedChipTextColor = selectedChipTextColor,
                            onOpenReminderPicker = { showReminderPicker = true },
                            onCyclePriority = cyclePriority,
                            onCycleRepeat = cycleRepeat
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .height(78.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (cameraState == CameraState.PREVIEWING) {
                            CameraCreatorShutterRow(
                                cameraController = cameraController,
                                hasCameraPermission = hasCameraPermission,
                                isBusy = isBusy,
                                onOpenGalleryPicker = openGalleryPicker,
                                onPhotoCaptured = handlePhotoCaptured
                            )
                        } else {
                            CameraCreatorCapturedActions(
                                isBusy = isBusy,
                                onRetake = discardUnsavedPhoto,
                                onSave = handleSave,
                                onOpenGalleryPicker = openGalleryPicker
                            )
                        }
                    }

                    CameraCreatorBottomPills(
                        openCount = openCount,
                        pendingThumbFiles = pendingThumbFiles,
                        onGoHome = handleGoHome,
                        onOpenQuickNote = { showQuickNoteSheet = true }
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Symmetrical 3-Zone Top Bar: [Left Progress] | [Center Folder] | [Right Flash + Folders]
                CameraCreatorTopBar(
                    doneToday = doneToday,
                    totalToday = totalToday,
                    activeFolder = activeFolder,
                    cameraState = cameraState,
                    hasCameraPermission = hasCameraPermission,
                    cameraController = cameraController,
                    onGoHome = handleGoHome,
                    onCycleFolder = cycleFolder,
                    onOpenFolders = handleOpenFolders
                )

                CameraCreatorViewfinderFrame(
                    cameraState = cameraState,
                    hasCameraPermission = hasCameraPermission,
                    cameraController = cameraController,
                    viewfinderBackdrop = viewfinderBackdrop,
                    capturedPhotoPath = capturedPhotoPath,
                    isFromGallery = isFromGallery,
                    isBusy = isBusy,
                    title = title,
                    onTitleChange = { title = it },
                    onRequestCameraPermission = onRequestCameraPermission,
                    onOpenGalleryPicker = openGalleryPicker,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                )

                // Symmetrical 3-Column Metadata Chips when Captured
                if (cameraState == CameraState.CAPTURED) {
                    CameraCreatorMetadataChips(
                        reminderTime = reminderTime,
                        selectedPriority = selectedPriority,
                        repeatCadence = repeatCadence,
                        selectedChipTextColor = selectedChipTextColor,
                        onOpenReminderPicker = { showReminderPicker = true },
                        onCyclePriority = cyclePriority,
                        onCycleRepeat = cycleRepeat
                    )
                }

                // Symmetrical Shutter / Save Row matching the approved preview (74dp double-ring shutter, 48dp side buttons)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .height(78.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (cameraState == CameraState.PREVIEWING) {
                        CameraCreatorShutterRow(
                            cameraController = cameraController,
                            hasCameraPermission = hasCameraPermission,
                            isBusy = isBusy,
                            onOpenGalleryPicker = openGalleryPicker,
                            onPhotoCaptured = handlePhotoCaptured
                        )
                    } else {
                        CameraCreatorCapturedActions(
                            isBusy = isBusy,
                            onRetake = discardUnsavedPhoto,
                            onSave = handleSave,
                            onOpenGalleryPicker = openGalleryPicker
                        )
                    }
                }

                // Symmetrical 50/50 Bottom Pills
                CameraCreatorBottomPills(
                    openCount = openCount,
                    pendingThumbFiles = pendingThumbFiles,
                    onGoHome = handleGoHome,
                    onOpenQuickNote = { showQuickNoteSheet = true }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = colors.surface,
                contentColor = colors.text,
                actionColor = colors.flash,
                shape = RoundedCornerShape(16.dp)
            )
        }
    }

    if (showReminderPicker) {
        ReminderPickerDialog(
            initialReminderTime = reminderTime,
            initialReminderType = reminderType,
            onConfirm = { pickedTime, pickedType ->
                reminderTime = pickedTime
                reminderType = pickedType
                showReminderPicker = false
            },
            onDismiss = { showReminderPicker = false }
        )
    }

    if (showQuickNoteSheet) {
        QuickNoteBottomSheet(
            onDismissRequest = { showQuickNoteSheet = false },
            onSave = { newTask ->
                showQuickNoteSheet = false
                onSaveQuickNote(newTask)
            },
            folders = folders
        )
    }

    if (showFolderPicker) {
        TaskFolderPickerDialog(
            folders = folders,
            selectedFolderName = activeFolder?.name ?: "",
            onSelectFolder = { chosen -> selectedFolderId = chosen.id },
            onManageFolders = {
                showFolderPicker = false
                handleOpenFolders()
            },
            onDismiss = { showFolderPicker = false }
        )
    }

    if (showPriorityPicker) {
        TaskPriorityPickerDialog(
            selectedPriority = selectedPriority,
            onSelectPriority = { chosen -> selectedPriority = chosen },
            onDismiss = { showPriorityPicker = false }
        )
    }

    if (showRepeatPicker) {
        TaskRepeatPickerDialog(
            selectedRepeat = repeatCadence,
            onSelectRepeat = { chosen -> repeatCadence = chosen },
            onDismiss = { showRepeatPicker = false }
        )
    }
}

@Composable
internal fun CameraCreatorViewfinderFrame(
    cameraState: CameraState,
    hasCameraPermission: Boolean,
    cameraController: CameraXSessionController,
    viewfinderBackdrop: LiquidGlassBackdropState,
    capturedPhotoPath: String?,
    isFromGallery: Boolean,
    isBusy: Boolean,
    title: String,
    onTitleChange: (String) -> Unit,
    onRequestCameraPermission: () -> Unit,
    onOpenGalleryPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val viewfinderShape = RoundedCornerShape(28.dp)

    Box(
        modifier = modifier
            .shadow(
                elevation = 10.dp,
                shape = viewfinderShape,
                ambientColor = Color(0x1E000000),
                spotColor = Color(0x2B000000)
            )
            .clip(viewfinderShape)
            .background(colors.surface)
            .border(
                width = 1.dp,
                color = if (colors.isDark) Color(0x1CFFFFFF) else Color(0x1A181410),
                shape = viewfinderShape
            )
    ) {
        val enableLiveCameraGlass = cameraState == CameraState.PREVIEWING && hasCameraPermission
        val enablePhotoBackdrop = cameraState == CameraState.CAPTURED
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlassLiveBitmapHost(
                    state = viewfinderBackdrop,
                    enabled = enableLiveCameraGlass
                )
                .liquidGlassBackdropSource(
                    state = viewfinderBackdrop,
                    enabled = enablePhotoBackdrop
                )
        ) {
            if (cameraState == CameraState.PREVIEWING) {
                if (hasCameraPermission) {
                    CameraLivePreviewSurface(
                        controller = cameraController,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (cameraController.showShutterFlash) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = 0.45f))
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.surface)
                    )
                }
            } else {
                val photoFile = remember(capturedPhotoPath) {
                    capturedPhotoPath?.let { File(it) }
                }
                if (photoFile != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(photoFile)
                            .crossfade(true)
                            .build(),
                        contentDescription = stringResource(R.string.cam_captured_cd),
                        contentScale = ContentScale.Crop,
                        onSuccess = { viewfinderBackdrop.invalidateFrame() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                1.0f to Color(0x880D0B0A)
                            )
                        )
                )
            }
        }

        if (cameraState == CameraState.PREVIEWING && hasCameraPermission) {
            CameraFocusReticleOverlay(
                controller = cameraController,
                modifier = Modifier.fillMaxSize()
            )
        }

        val provideBackdrop = enableLiveCameraGlass || enablePhotoBackdrop
        CompositionLocalProvider(
            LocalLiquidGlassBackdrop provides if (provideBackdrop) viewfinderBackdrop else null
        ) {
            if (cameraState == CameraState.PREVIEWING) {
                if (hasCameraPermission) {
                    CameraFlashBadge(cameraController = cameraController)

                    CameraLensControlPills(
                        controller = cameraController,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 70.dp)
                    )

                    CameraCaptionPill(
                        title = title,
                        onTitleChange = onTitleChange
                    )
                } else {
                    CameraPermissionPrompt(
                        onRequestCameraPermission = onRequestCameraPermission,
                        onOpenGalleryPicker = onOpenGalleryPicker
                    )
                }
            } else {
                CameraCapturedBadge(isFromGallery = isFromGallery)

                CameraCaptionPill(
                    title = title,
                    onTitleChange = onTitleChange
                )
            }
        }

        if (isBusy) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x52000000)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = colors.flash,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

@ComposePreview(widthDp = 390, heightDp = 844)
@Composable
private fun PreviewCameraCreatorScreenLight() {
    SnapTaskTheme(darkTheme = false) {
        CameraCreatorScreen(
            tasks = emptyList(),
            folders = listOf(
                CustomFolder("nha", "Nhà", "home", 0xFFCC321B, true)
            ),
            hasCameraPermission = false,
            onRequestCameraPermission = {},
            onSaveTask = { _, _ -> },
            onSaveQuickNote = {},
            onGoHome = {},
            onOpenFolders = {}
        )
    }
}
