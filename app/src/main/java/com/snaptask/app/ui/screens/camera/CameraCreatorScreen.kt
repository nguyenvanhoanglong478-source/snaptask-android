package com.snaptask.app.ui.screens.camera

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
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
import com.snaptask.app.ui.components.LocalLiquidGlassBackdrop
import com.snaptask.app.ui.components.SnapDateHelper
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.liquidGlassBackdropSource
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
    AUTO,
    ON,
    TORCH;

    fun next(): CameraFlashMode = when (this) {
        OFF -> AUTO
        AUTO -> ON
        ON -> TORCH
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
    val cameraBackdrop = rememberLiquidGlassBackdropState()

    var capturedPhotoPath by remember { mutableStateOf<String?>(null) }
    var isPhotoSaved by remember { mutableStateOf(false) }
    var isFromGallery by remember { mutableStateOf(false) }
    var isCompressingGallery by remember { mutableStateOf(false) }

    var title by remember { mutableStateOf("") }
    var selectedPriority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var repeatCadence by remember { mutableStateOf(RepeatCadence.NONE) }
    var reminderTime by remember { mutableStateOf<Long?>(null) }
    var reminderType by remember { mutableStateOf("NOTIFICATION") }
    var showReminderPicker by remember { mutableStateOf(false) }
    var showQuickNoteSheet by remember { mutableStateOf(false) }

    val defaultFolderIdx = remember(folders) {
        folders.indexOfFirst { it.isDefault }.let { if (it >= 0) it else 0 }
    }
    var selectedFolderIdx by remember(folders.size) { mutableIntStateOf(defaultFolderIdx) }
    val activeFolder = folders.getOrNull(
        selectedFolderIdx.coerceIn(0, (folders.size - 1).coerceAtLeast(0))
    )

    val cameraState = if (capturedPhotoPath != null) CameraState.CAPTURED else CameraState.PREVIEWING

    fun showCameraError(message: String) {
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
        onError = ::showCameraError
    )

    // Feed live 30fps camera video frames into the AGSL Liquid Glass backdrop sampler on Android 12+.
    LaunchedEffect(cameraState, hasCameraPermission) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            cameraState == CameraState.PREVIEWING &&
            hasCameraPermission
        ) {
            while (isActive) {
                cameraBackdrop.invalidateFrame()
                delay(33L)
            }
        }
    }

    val isBusy = cameraController.isCapturing || isCompressingGallery

    val nowMillis = System.currentTimeMillis()
    val doneToday = remember(tasks) {
        tasks.count {
            it.isCompleted && SnapDateHelper.isSameDay(it.completedAt ?: it.createdAt, nowMillis)
        }
    }
    val openTasks = remember(tasks) {
        tasks.filter { !it.isCompleted }.sortedByDescending { it.createdAt }
    }
    val openCount = openTasks.size
    val totalToday = doneToday + openCount
    val pendingThumbFiles = remember(openTasks) {
        openTasks.mapNotNull { t ->
            if (t.hasImage) File(t.beforeImageUri).takeIf { it.exists() } else null
        }.take(2)
    }

    fun discardUnsavedPhoto() {
        if (!isPhotoSaved) {
            FileUtils.deleteTaskImages(capturedPhotoPath)
        }
        capturedPhotoPath = null
        isPhotoSaved = false
        isFromGallery = false
    }

    fun handleGoHome() {
        discardUnsavedPhoto()
        onGoHome()
    }

    fun handleOpenFolders() {
        discardUnsavedPhoto()
        onOpenFolders()
    }

    fun cycleFolder() {
        if (folders.isEmpty()) {
            handleOpenFolders()
            return
        }
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        selectedFolderIdx = (selectedFolderIdx + 1) % folders.size
    }

    DisposableEffect(Unit) {
        onDispose {
            if (!isPhotoSaved) {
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
            } catch (_: Exception) {
                showCameraError("Không thể đọc ảnh đã chọn. Vui lòng thử ảnh khác.")
            } finally {
                isCompressingGallery = false
            }
        }
    }

    fun openGalleryPicker() {
        if (isBusy) return
        try {
            galleryPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (_: Exception) {
            showCameraError("Không thể mở thư viện ảnh trên thiết bị này.")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        // LAYER 1 (BACKDROP SOURCE): Full-bleed live camera stream / captured photo / ambient paper canvas.
        // Every floating Liquid Glass button in Layer 2 samples, blurs, and refracts these real pixels.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlassBackdropSource(cameraBackdrop)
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
                    // Ambient Vermilion Paper light mesh so glass controls still catch real light before camera permission.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.bg)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        colors.flash.copy(alpha = if (colors.isDark) 0.22f else 0.16f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.8f, size.height * 0.2f),
                                    radius = size.width * 0.72f
                                )
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        colors.done.copy(alpha = if (colors.isDark) 0.14f else 0.10f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.18f, size.height * 0.78f),
                                    radius = size.width * 0.68f
                                )
                            )
                        }
                    }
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
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Gentle theme-aware edge scrims so top/bottom HUD remains legible without hiding refraction.
            val edgeTint = if (colors.isDark) Color(0xFF0E0C0B) else Color(0xFFF7F4EE)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            0.0f to edgeTint.copy(alpha = if (colors.isDark) 0.56f else 0.48f),
                            1.0f to Color.Transparent
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            1.0f to edgeTint.copy(alpha = if (colors.isDark) 0.68f else 0.58f)
                        )
                    )
            )
        }

        // Focus reticle overlay above preview surface (outside backdrop source so reticle stays crisp).
        if (cameraState == CameraState.PREVIEWING && hasCameraPermission) {
            CameraFocusReticleOverlay(
                controller = cameraController,
                modifier = Modifier.fillMaxSize()
            )
        }

        // LAYER 2 (FLOATING LIQUID GLASS HUD): Real AGSL optical lenses refracting Layer 1 in real time.
        CompositionLocalProvider(LocalLiquidGlassBackdrop provides cameraBackdrop) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Symmetrical 3-Zone Floating Liquid Glass Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Zone
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        val progressInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .height(42.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = GlassTone.CameraOverlay,
                                    interactionSource = progressInteraction,
                                    pressedScale = 0.94f
                                )
                                .clickable(
                                    interactionSource = progressInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClickLabel = "Về trang Hôm nay"
                                ) { handleGoHome() }
                                .padding(horizontal = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            val progressFraction =
                                if (totalToday <= 0) 0f else (doneToday.toFloat() / totalToday).coerceIn(0f, 1f)
                            Canvas(modifier = Modifier.size(16.dp)) {
                                val stroke = 2.3.dp.toPx()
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

                    // Center Zone: Active Folder Selector Glass Pill
                    val folderColor = Color(activeFolder?.colorHex ?: 0xFFB0AFA7)
                    val folderIcon = SnapTaskIcons.folderIconByKey(activeFolder?.iconKey ?: "folder")
                    val folderLabel = activeFolder?.name ?: "Thư mục"
                    val folderInteraction = remember { MutableInteractionSource() }

                    Row(
                        modifier = Modifier
                            .widthIn(min = 104.dp, max = 148.dp)
                            .height(42.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.CameraOverlay,
                                interactionSource = folderInteraction,
                                pressedScale = 0.95f
                            )
                            .clickable(
                                interactionSource = folderInteraction,
                                indication = null,
                                role = Role.Button,
                                onClickLabel = "Đổi thư mục"
                            ) { cycleFolder() }
                            .padding(horizontal = 13.dp),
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
                            modifier = Modifier.size(14.dp)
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

                    // Right Zone: Stable [Flash (42dp)] + [Manage Folders (42dp)]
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
                                .size(42.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = if (isFlashActive) GlassTone.Accent else GlassTone.CameraOverlay,
                                    interactionSource = flashInteraction,
                                    pressedScale = 0.92f,
                                    enabled = isFlashSupported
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
                                tint = if (isFlashActive) colors.onFlash else colors.text,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        val manageFolderInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = GlassTone.CameraOverlay,
                                    interactionSource = manageFolderInteraction,
                                    pressedScale = 0.92f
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
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // Middle open viewport area (badges / permission card / zoom & EV pills / caption input)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp)
                ) {
                    if (cameraState == CameraState.PREVIEWING) {
                        if (hasCameraPermission) {
                            if (cameraController.hasFlashUnit && cameraController.flashMode != CameraFlashMode.OFF) {
                                val flashBadgeText = when (cameraController.flashMode) {
                                    CameraFlashMode.AUTO -> "FLASH TỰ ĐỘNG"
                                    CameraFlashMode.ON -> "FLASH BẬT · CHỐNG CHÓI"
                                    CameraFlashMode.TORCH -> "ĐÈN PIN LIÊN TỤC"
                                    CameraFlashMode.OFF -> ""
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 4.dp)
                                        .height(28.dp)
                                        .liquidGlass(shape = CircleShape, tone = GlassTone.CameraOverlay)
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = flashBadgeText,
                                        color = colors.text,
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
                                    .padding(bottom = 10.dp)
                            )
                        } else {
                            // Centered Light/Dark Permission Card in Real Liquid Glass
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .fillMaxWidth()
                                    .liquidGlass(
                                        shape = RoundedCornerShape(30.dp),
                                        tone = GlassTone.CameraOverlay
                                    )
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .liquidGlass(shape = CircleShape, tone = GlassTone.Selected),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = SnapTaskIcons.Camera,
                                        contentDescription = null,
                                        tint = colors.flash,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "Mở máy ảnh để chụp việc nhanh",
                                    color = colors.text,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "SnapTask cần quyền máy ảnh để chụp ảnh Trước / Sau trực tiếp.",
                                    color = colors.textSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(20.dp))

                                val permInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .liquidGlass(
                                            shape = CircleShape,
                                            tone = GlassTone.Accent,
                                            interactionSource = permInteraction,
                                            pressedScale = 0.95f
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
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .liquidGlass(
                                            shape = CircleShape,
                                            tone = GlassTone.Neutral,
                                            interactionSource = pickAltInteraction,
                                            pressedScale = 0.95f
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
                        // Captured Badge + Floating Liquid Glass Caption Bar
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(top = 4.dp)
                                .height(28.dp)
                                .liquidGlass(shape = CircleShape, tone = GlassTone.CameraOverlay)
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isFromGallery) "ẢNH THƯ VIỆN" else "ẢNH TRƯỚC",
                                color = colors.text,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.4.sp
                            )
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(22.dp),
                                    tone = GlassTone.CameraOverlay
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            if (title.isEmpty()) {
                                Text(
                                    text = "Gõ tên việc cần làm...",
                                    color = colors.textSecondary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            BasicTextField(
                                value = title,
                                onValueChange = { if (it.length <= 120) title = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = colors.text,
                                    fontSize = 15.sp,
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

                // Symmetrical 3-Column Liquid Glass Metadata Chips when Captured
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
                                .height(42.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = if (hasReminder) GlassTone.Selected else GlassTone.CameraOverlay,
                                    interactionSource = remInteraction,
                                    pressedScale = 0.95f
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
                                tint = if (hasReminder) colors.flash else colors.text,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = remLabel,
                                color = if (hasReminder) colors.flash else colors.text,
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
                                .height(42.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = if (isHighPrio) GlassTone.Urgent else GlassTone.CameraOverlay,
                                    interactionSource = prioInteraction,
                                    pressedScale = 0.95f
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
                                .height(42.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = if (hasRepeat) GlassTone.Selected else GlassTone.CameraOverlay,
                                    interactionSource = repInteraction,
                                    pressedScale = 0.95f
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
                                tint = if (hasRepeat) colors.flash else colors.text,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = repeatCadence.chipLabel,
                                color = if (hasRepeat) colors.flash else colors.text,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Symmetrical Shutter / Save Row
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .height(82.dp),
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
                                        .size(54.dp)
                                        .liquidGlass(
                                            shape = CircleShape,
                                            tone = GlassTone.CameraOverlay,
                                            interactionSource = galleryInteraction,
                                            pressedScale = 0.92f,
                                            enabled = !isBusy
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
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            val shutterInteraction = remember { MutableInteractionSource() }
                            val canShoot = hasCameraPermission && !isBusy
                            Box(
                                modifier = Modifier
                                    .size(78.dp)
                                    .liquidGlass(
                                        shape = CircleShape,
                                        tone = GlassTone.CameraOverlay,
                                        interactionSource = shutterInteraction,
                                        pressedScale = 0.91f,
                                        enabled = canShoot,
                                        borderWidth = 1.5.dp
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
                                    .padding(7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .shadow(
                                            elevation = 8.dp,
                                            shape = CircleShape,
                                            ambientColor = colors.flash.copy(alpha = 0.45f),
                                            spotColor = colors.flash.copy(alpha = 0.45f)
                                        )
                                        .liquidGlass(
                                            shape = CircleShape,
                                            tone = GlassTone.Accent,
                                            borderWidth = 1.dp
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
                                        .size(54.dp)
                                        .liquidGlass(
                                            shape = CircleShape,
                                            tone = GlassTone.CameraOverlay,
                                            interactionSource = flipInteraction,
                                            pressedScale = 0.92f,
                                            enabled = canFlip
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
                                        modifier = Modifier.size(22.dp)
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
                                    .size(54.dp)
                                    .liquidGlass(
                                        shape = CircleShape,
                                        tone = GlassTone.CameraOverlay,
                                        interactionSource = retakeInteraction,
                                        pressedScale = 0.92f,
                                        enabled = !isBusy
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
                                        enabled = !isBusy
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
                                    .size(54.dp)
                                    .liquidGlass(
                                        shape = CircleShape,
                                        tone = GlassTone.CameraOverlay,
                                        interactionSource = replaceInteraction,
                                        pressedScale = 0.92f,
                                        enabled = !isBusy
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

                // Symmetrical 50/50 Floating Liquid Glass Bottom Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val homePillInteraction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.CameraOverlay,
                                interactionSource = homePillInteraction,
                                pressedScale = 0.95f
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
                            .height(48.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.CameraOverlay,
                                interactionSource = notePillInteraction,
                                pressedScale = 0.95f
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
            existingFolders = folders.map { it.name }.ifEmpty { listOf("Nhà", "Công việc", "Cá nhân") }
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
