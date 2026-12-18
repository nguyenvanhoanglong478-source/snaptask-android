package com.snaptask.app.ui.screens.camera

import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview as ComposePreview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.data.preferences.FolderPreferencesRepository
import com.snaptask.app.data.preferences.RepeatCadence
import com.snaptask.app.domain.model.Task
import com.snaptask.app.domain.model.TaskPriority
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.LiquidGlassSafety
import com.snaptask.app.ui.components.LocalLiquidGlassBackdrop
import com.snaptask.app.ui.components.SnapDateHelper
import com.snaptask.app.ui.components.isLowRamHardware
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.liquidGlassBackdropSource
import com.snaptask.app.ui.components.liquidGlassLiveBitmapHost
import com.snaptask.app.ui.components.rememberExistingFiles
import com.snaptask.app.ui.components.rememberLifecycleTickerMillis
import com.snaptask.app.ui.components.rememberLiquidGlassBackdropState
import com.snaptask.app.ui.screens.editor.ReminderPickerDialog
import com.snaptask.app.ui.screens.home.components.QuickNoteBottomSheet
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.SnapTaskTheme
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.DateTimeUtils
import com.snaptask.app.util.FileUtils
import com.snaptask.app.util.ImageCompressor
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
    val focusManager = LocalFocusManager.current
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
    LaunchedEffect(cameraState, hasCameraPermission, showReminderPicker, showQuickNoteSheet, isLowRam) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !isLowRam &&
            cameraState == CameraState.PREVIEWING &&
            hasCameraPermission &&
            !showReminderPicker &&
            !showQuickNoteSheet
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
            val currentIdx = folders.indexOfFirst { it.id == activeFolder?.id }.coerceAtLeast(0)
            selectedFolderId = folders[(currentIdx + 1) % folders.size].id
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
                showCameraError("Không thể đọc ảnh đã chọn. Vui lòng thử ảnh khác.")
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
                showCameraError("Không thể mở thư viện ảnh trên thiết bị này.")
            }
        }
    }

    val viewfinderShape = RoundedCornerShape(28.dp)
    val selectedChipTextColor = if (colors.isDark) Color(0xFFFFD8CF) else colors.flash

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Symmetrical 3-Zone Top Bar: [Left Progress] | [Center Folder] | [Right Flash + Folders]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val progressInteraction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.Neutral,
                                interactionSource = progressInteraction,
                                pressedScale = 0.94f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = progressInteraction,
                                indication = null,
                                role = Role.Button,
                                onClickLabel = "Về trang Hôm nay"
                            ) { handleGoHome() }
                            .padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        val progressFraction =
                            if (totalToday <= 0) 0f else (doneToday.toFloat() / totalToday).coerceIn(0f, 1f)
                        Canvas(modifier = Modifier.size(15.dp)) {
                            val stroke = 2.2.dp.toPx()
                            drawCircle(color = colors.borderHighlight, style = Stroke(width = stroke))
                            if (progressFraction > 0f) {
                                drawArc(
                                    color = colors.flash,
                                    startAngle = -90f,
                                    sweepAngle = 360f * progressFraction,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$doneToday/$totalToday",
                            color = colors.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }

                val folderColor = Color(activeFolder?.colorHex ?: 0xFFB0AFA7)
                val folderIcon = SnapTaskIcons.folderIconByKey(activeFolder?.iconKey ?: "folder")
                val folderLabel = activeFolder?.name ?: "Thư mục"
                val folderInteraction = remember { MutableInteractionSource() }

                Row(
                    modifier = Modifier
                        .widthIn(min = 100.dp, max = 148.dp)
                        .height(38.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Neutral,
                            interactionSource = folderInteraction,
                            pressedScale = 0.95f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = folderInteraction,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = "Đổi thư mục"
                        ) { cycleFolder() }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(folderColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = folderIcon,
                        contentDescription = null,
                        tint = colors.text,
                        modifier = Modifier.size(13.5.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = folderLabel,
                        color = colors.text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isFlashSupported =
                        cameraState == CameraState.PREVIEWING && hasCameraPermission && cameraController.hasFlashUnit
                    val isFlashActive = isFlashSupported && cameraController.flashMode != CameraFlashMode.OFF
                    val flashInteraction = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = if (isFlashActive) GlassTone.Accent else GlassTone.Neutral,
                                interactionSource = flashInteraction,
                                pressedScale = 0.92f,
                                enabled = isFlashSupported,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = flashInteraction,
                                indication = null,
                                enabled = isFlashSupported,
                                role = Role.Button,
                                onClickLabel = "Chế độ đèn flash"
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                cameraController.cycleFlashMode()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (cameraController.flashMode) {
                                CameraFlashMode.OFF -> SnapTaskIcons.FlashOff
                                CameraFlashMode.AUTO -> SnapTaskIcons.FlashAuto
                                CameraFlashMode.ON, CameraFlashMode.TORCH -> SnapTaskIcons.FlashOn
                            },
                            contentDescription = "Đèn flash",
                            tint = if (isFlashActive) Color(0xFFFFFDF9) else colors.text,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    val manageFolderInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.Neutral,
                                interactionSource = manageFolderInteraction,
                                pressedScale = 0.92f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = manageFolderInteraction,
                                indication = null,
                                role = Role.Button,
                                onClickLabel = "Quản lý thư mục"
                            ) { handleOpenFolders() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.Folder,
                            contentDescription = "Quản lý thư mục",
                            tint = colors.text,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Polished Locket-Style Rounded Viewfinder Frame matching the approved preview (28dp radius)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 4.dp)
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
                // Live preview uses safe TextureView bitmap sampling; captured photo uses GraphicsLayer.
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
                                contentDescription = "Ảnh nhiệm vụ vừa chụp",
                                contentScale = ContentScale.Crop,
                                onSuccess = { viewfinderBackdrop.invalidateFrame() },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        // Crisp subtle bottom scrim ONLY on captured photo so white caption stays legible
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

                // Crisp optical focus reticle over live preview
                if (cameraState == CameraState.PREVIEWING && hasCameraPermission) {
                    CameraFocusReticleOverlay(
                        controller = cameraController,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Real-time sculpted AGSL Liquid Glass HUD over BOTH live viewfinder & captured photo.
                val provideBackdrop = enableLiveCameraGlass || enablePhotoBackdrop
                CompositionLocalProvider(
                    LocalLiquidGlassBackdrop provides if (provideBackdrop) viewfinderBackdrop else null
                ) {
                    if (cameraState == CameraState.PREVIEWING) {
                        if (hasCameraPermission) {
                            if (cameraController.hasFlashUnit && cameraController.flashMode != CameraFlashMode.OFF) {
                                val flashBadgeInteraction = remember { MutableInteractionSource() }
                                val flashBadgeText = when (cameraController.flashMode) {
                                    CameraFlashMode.ON -> "FLASH BẬT"
                                    CameraFlashMode.AUTO -> "FLASH TỰ ĐỘNG"
                                    CameraFlashMode.TORCH -> "ĐÈN PIN LIÊN TỤC"
                                    CameraFlashMode.OFF -> ""
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 12.dp)
                                        .height(28.dp)
                                        .liquidGlass(
                                            shape = CircleShape,
                                            tone = GlassTone.CameraOverlay,
                                            interactionSource = flashBadgeInteraction,
                                            pressedScale = 0.94f,
                                            useBackdrop = true
                                        )
                                        .clickable(
                                            interactionSource = flashBadgeInteraction,
                                            indication = null,
                                            role = Role.Button,
                                            onClickLabel = "Đổi chế độ đèn flash"
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            cameraController.cycleFlashMode()
                                        }
                                        .padding(horizontal = 13.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = flashBadgeText,
                                        color = Color(0xFFFFFDF9),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.4.sp
                                    )
                                }
                            }

                            CameraLensControlPills(
                                controller = cameraController,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 70.dp)
                            )

                            // Persistent Liquid Glass caption input pill right at the bottom of the live viewfinder
                            // (matching the approved preview; typed title carries straight into Captured state).
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                                    .liquidGlass(
                                        shape = RoundedCornerShape(22.dp),
                                        tone = GlassTone.CameraOverlay,
                                        useBackdrop = true
                                    )
                                    .padding(horizontal = 15.dp, vertical = 12.dp)
                            ) {
                                if (title.isEmpty()) {
                                    Text(
                                        text = "Gõ tên việc cần làm...",
                                        color = Color(0xD6FFFDF9),
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                BasicTextField(
                                    value = title,
                                    onValueChange = { if (it.length <= 120) title = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = Color(0xFFFFFDF9),
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    cursorBrush = SolidColor(colors.flash),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(
                                        onDone = { focusManager.clearFocus() }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(28.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(62.dp)
                                        .liquidGlass(
                                            shape = CircleShape,
                                            tone = GlassTone.Selected,
                                            useBackdrop = false
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = SnapTaskIcons.Camera,
                                        contentDescription = null,
                                        tint = colors.flash,
                                        modifier = Modifier.size(27.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Mở máy ảnh để chụp việc nhanh",
                                    color = colors.text,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "SnapTask cần quyền máy ảnh để chụp góc cần làm và lưu ảnh Trước / Sau.",
                                    color = colors.textSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(22.dp))

                                val permInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.82f)
                                        .height(48.dp)
                                        .liquidGlass(
                                            shape = CircleShape,
                                            tone = GlassTone.Accent,
                                            interactionSource = permInteraction,
                                            pressedScale = 0.95f,
                                            useBackdrop = false
                                        )
                                        .clickable(
                                            interactionSource = permInteraction,
                                            indication = null,
                                            role = Role.Button
                                        ) { onRequestCameraPermission() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Cấp quyền máy ảnh",
                                        color = colors.onFlash,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                val pickAltInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.82f)
                                        .height(44.dp)
                                        .liquidGlass(
                                            shape = CircleShape,
                                            tone = GlassTone.Neutral,
                                            interactionSource = pickAltInteraction,
                                            pressedScale = 0.95f,
                                            useBackdrop = false
                                        )
                                        .clickable(
                                            interactionSource = pickAltInteraction,
                                            indication = null,
                                            role = Role.Button
                                        ) { openGalleryPicker() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Chọn ảnh từ thư viện",
                                        color = colors.text,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    } else {
                        // Captured Badge + Real Crystal Liquid Glass Caption Input over the photo
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(14.dp)
                                .height(28.dp)
                                .liquidGlass(shape = CircleShape, tone = GlassTone.CameraOverlay, useBackdrop = true)
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isFromGallery) "ẢNH THƯ VIỆN" else "ẢNH TRƯỚC",
                                color = Color(0xFFFFFDF9),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.4.sp
                            )
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(22.dp),
                                    tone = GlassTone.CameraOverlay,
                                    useBackdrop = true
                                )
                                .padding(horizontal = 15.dp, vertical = 12.dp)
                        ) {
                            if (title.isEmpty()) {
                                Text(
                                    text = "Gõ tên việc cần làm...",
                                    color = Color(0xD6FFFDF9),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            BasicTextField(
                                value = title,
                                onValueChange = { if (it.length <= 120) title = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Color(0xFFFFFDF9),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                cursorBrush = SolidColor(colors.flash),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = { focusManager.clearFocus() }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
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

            // Symmetrical 3-Column Metadata Chips when Captured
            if (cameraState == CameraState.CAPTURED) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val hasReminder = reminderTime != null
                    val remLabel = reminderTime?.let {
                        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it))
                    } ?: "Nhắc giờ"
                    val remInteraction = remember { MutableInteractionSource() }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = if (hasReminder) GlassTone.Selected else GlassTone.Neutral,
                                interactionSource = remInteraction,
                                pressedScale = 0.95f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = remInteraction,
                                indication = null,
                                role = Role.Button
                            ) { showReminderPicker = true }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.Clock,
                            contentDescription = null,
                            tint = if (hasReminder) selectedChipTextColor else colors.text,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = remLabel,
                            color = if (hasReminder) selectedChipTextColor else colors.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val isHighPrio = selectedPriority == TaskPriority.HIGH
                    val prioText = when (selectedPriority) {
                        TaskPriority.LOW -> "Thấp"
                        TaskPriority.MEDIUM -> "Vừa"
                        TaskPriority.HIGH -> "Gấp"
                    }
                    val prioInteraction = remember { MutableInteractionSource() }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = if (isHighPrio) GlassTone.Urgent else GlassTone.Neutral,
                                interactionSource = prioInteraction,
                                pressedScale = 0.95f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = prioInteraction,
                                indication = null,
                                role = Role.Button
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val nextIdx = (selectedPriority.ordinal + 1) % TaskPriority.entries.size
                                selectedPriority = TaskPriority.entries[nextIdx]
                            }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.FlagPriority,
                            contentDescription = null,
                            tint = if (isHighPrio) colors.urgent else colors.text,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = prioText,
                            color = if (isHighPrio) colors.urgent else colors.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    val hasRepeat = repeatCadence != RepeatCadence.NONE
                    val repInteraction = remember { MutableInteractionSource() }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = if (hasRepeat) GlassTone.Selected else GlassTone.Neutral,
                                interactionSource = repInteraction,
                                pressedScale = 0.95f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = repInteraction,
                                indication = null,
                                role = Role.Button
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                repeatCadence = repeatCadence.next()
                            }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.Repeat,
                            contentDescription = null,
                            tint = if (hasRepeat) selectedChipTextColor else colors.text,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = repeatCadence.chipLabel,
                            color = if (hasRepeat) selectedChipTextColor else colors.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            val galleryInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .liquidGlass(
                                        shape = CircleShape,
                                        tone = GlassTone.Neutral,
                                        interactionSource = galleryInteraction,
                                        pressedScale = 0.92f,
                                        enabled = !isBusy,
                                        useBackdrop = false
                                    )
                                    .clickable(
                                        interactionSource = galleryInteraction,
                                        indication = null,
                                        enabled = !isBusy,
                                        role = Role.Button,
                                        onClickLabel = "Chọn ảnh từ thư viện"
                                    ) { openGalleryPicker() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = SnapTaskIcons.Gallery,
                                    contentDescription = "Chọn ảnh từ thư viện",
                                    tint = colors.text,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        val shutterInteraction = remember { MutableInteractionSource() }
                        val canShoot = hasCameraPermission && !isBusy
                        Box(
                            modifier = Modifier
                                .size(74.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = GlassTone.Neutral,
                                    interactionSource = shutterInteraction,
                                    pressedScale = 0.91f,
                                    enabled = canShoot,
                                    borderWidth = 0.9.dp,
                                    useBackdrop = false
                                )
                                .clickable(
                                    interactionSource = shutterInteraction,
                                    indication = null,
                                    enabled = canShoot,
                                    role = Role.Button,
                                    onClickLabel = "Chụp ảnh nhiệm vụ"
                                ) {
                                    cameraController.capturePhoto(
                                        filePrefix = "raw_",
                                        onTriggerHaptic = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onCaptured = { path ->
                                            val previousUnsaved = if (!isPhotoSaved) capturedPhotoPath else null
                                            capturedPhotoPath = path
                                            isPhotoSaved = false
                                            isFromGallery = false
                                            if (previousUnsaved != null && previousUnsaved != path) {
                                                FileUtils.deleteTaskImages(previousUnsaved)
                                            }
                                        }
                                    )
                                }
                                .padding(6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .shadow(
                                        elevation = 6.dp,
                                        shape = CircleShape,
                                        ambientColor = colors.flash.copy(alpha = 0.45f),
                                        spotColor = colors.flash.copy(alpha = 0.45f)
                                    )
                                    .liquidGlass(
                                        shape = CircleShape,
                                        tone = GlassTone.Accent,
                                        borderWidth = 0.75.dp,
                                        useBackdrop = false
                                    )
                            )
                        }

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            val flipInteraction = remember { MutableInteractionSource() }
                            val canFlip = hasCameraPermission && !isBusy
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .liquidGlass(
                                        shape = CircleShape,
                                        tone = GlassTone.Neutral,
                                        interactionSource = flipInteraction,
                                        pressedScale = 0.92f,
                                        enabled = canFlip,
                                        useBackdrop = false
                                    )
                                    .clickable(
                                        interactionSource = flipInteraction,
                                        indication = null,
                                        enabled = canFlip,
                                        role = Role.Button,
                                        onClickLabel = "Đổi camera trước sau"
                                    ) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        cameraController.flipCamera()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = SnapTaskIcons.CameraFlip,
                                    contentDescription = "Đổi camera",
                                    tint = colors.text,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val retakeInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = GlassTone.Neutral,
                                    interactionSource = retakeInteraction,
                                    pressedScale = 0.92f,
                                    enabled = !isBusy,
                                    useBackdrop = false
                                )
                                .clickable(
                                    interactionSource = retakeInteraction,
                                    indication = null,
                                    enabled = !isBusy,
                                    role = Role.Button,
                                    onClickLabel = "Chụp lại"
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    discardUnsavedPhoto()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = SnapTaskIcons.Retake,
                                contentDescription = "Chụp lại",
                                tint = colors.text,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        val saveInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .shadow(
                                    elevation = 8.dp,
                                    shape = CircleShape,
                                    ambientColor = colors.flash.copy(alpha = 0.35f),
                                    spotColor = colors.flash.copy(alpha = 0.40f)
                                )
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = GlassTone.Accent,
                                    interactionSource = saveInteraction,
                                    pressedScale = 0.95f,
                                    enabled = !isBusy,
                                    useBackdrop = false
                                )
                                .clickable(
                                    interactionSource = saveInteraction,
                                    indication = null,
                                    enabled = !isBusy,
                                    role = Role.Button
                                ) {
                                    val finalPath = capturedPhotoPath ?: return@clickable
                                    isPhotoSaved = true
                                    val createdTime = System.currentTimeMillis()
                                    val cleanTitle = title.trim().ifBlank {
                                        "Việc mới ${DateTimeUtils.formatTime(createdTime)}"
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
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = SnapTaskIcons.Check,
                                contentDescription = null,
                                tint = colors.onFlash,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Lưu việc",
                                color = colors.onFlash,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        val replaceInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = GlassTone.Neutral,
                                    interactionSource = replaceInteraction,
                                    pressedScale = 0.92f,
                                    enabled = !isBusy,
                                    useBackdrop = false
                                )
                                .clickable(
                                    interactionSource = replaceInteraction,
                                    indication = null,
                                    enabled = !isBusy,
                                    role = Role.Button,
                                    onClickLabel = "Chọn ảnh khác từ thư viện"
                                ) { openGalleryPicker() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = SnapTaskIcons.Gallery,
                                contentDescription = "Đổi ảnh thư viện",
                                tint = colors.text,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Symmetrical 50/50 Bottom Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val homePillInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Neutral,
                            interactionSource = homePillInteraction,
                            pressedScale = 0.95f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = homePillInteraction,
                            indication = null,
                            role = Role.Button
                        ) { handleGoHome() }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (pendingThumbFiles.isNotEmpty()) {
                        val stackWidth = (24 + (pendingThumbFiles.size - 1) * 13).dp
                        Box(
                            modifier = Modifier
                                .width(stackWidth)
                                .height(24.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            pendingThumbFiles.forEachIndexed { idx, file ->
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(file)
                                        .size(100)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .offset(x = (idx * 13).dp)
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, colors.surface, CircleShape)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(7.dp))
                    } else {
                        Icon(
                            imageVector = SnapTaskIcons.Today,
                            contentDescription = null,
                            tint = colors.text,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    Text(
                        text = "Việc của tôi ($openCount)",
                        color = colors.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val notePillInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Neutral,
                            interactionSource = notePillInteraction,
                            pressedScale = 0.95f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = notePillInteraction,
                            indication = null,
                            role = Role.Button
                        ) { showQuickNoteSheet = true }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = SnapTaskIcons.TextAa,
                        contentDescription = null,
                        tint = colors.text,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Ghi chú nhanh",
                        color = colors.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
