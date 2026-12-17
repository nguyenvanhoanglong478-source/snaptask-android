package com.snaptask.app.ui.screens.camera

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.domain.model.Task
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.LiquidGlassSafety
import com.snaptask.app.ui.components.LocalLiquidGlassBackdrop
import com.snaptask.app.ui.components.isLowRamHardware
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.liquidGlassBackdropSource
import com.snaptask.app.ui.components.liquidGlassLiveBitmapHost
import com.snaptask.app.ui.components.rememberFileExists
import com.snaptask.app.ui.components.rememberLiquidGlassBackdropState
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.SnapTaskTheme
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.FileUtils
import com.snaptask.app.util.ImageCompressor
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun CameraAfterProofScreen(
    task: Task,
    onProofCaptured: (afterImagePath: String, completionCaption: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val viewfinderBackdrop = rememberLiquidGlassBackdropState()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    // Người dùng cấp/thu hồi quyền trong Cài đặt rồi quay lại: đồng bộ lại ngay.
    val permissionLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(permissionLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCameraPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        permissionLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { permissionLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var capturedPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var isPhotoSaved by rememberSaveable { mutableStateOf(false) }
    var isCompressingGallery by remember { mutableStateOf(false) }
    var completionCaption by rememberSaveable { mutableStateOf(task.completionCaption ?: "") }
    var showGhostBeforeOverlay by rememberSaveable { mutableStateOf(false) }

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
    LaunchedEffect(cameraState, hasCameraPermission, isLowRam) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !isLowRam &&
            cameraState == CameraState.PREVIEWING &&
            hasCameraPermission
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

    val discardUnsavedPhoto: () -> Unit = {
        if (!isPhotoSaved) {
            FileUtils.deleteTaskImages(capturedPhotoPath)
        }
        capturedPhotoPath = null
        isPhotoSaved = false
    }

    val handleClose: () -> Unit = {
        discardUnsavedPhoto()
        onClose()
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
                if (previousUnsaved != null && previousUnsaved != compressedPath) {
                    FileUtils.deleteTaskImages(previousUnsaved)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                showCameraError("Không thể chọn ảnh kết quả từ thư viện.")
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

    val beforeExists = rememberFileExists(task.beforeImageUri)
    val beforeFile = remember(task.beforeImageUri, beforeExists) {
        if (beforeExists && task.beforeImageUri.isNotBlank()) File(task.beforeImageUri) else null
    }
    val viewfinderShape = RoundedCornerShape(28.dp)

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
            // Symmetrical Top Header: [42dp Close] | [Centered Task Title] | [42dp Flash]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val closeInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Neutral,
                            interactionSource = closeInteraction,
                            pressedScale = 0.92f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = closeInteraction,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = "Đóng màn hình chụp kết quả"
                        ) { handleClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SnapTaskIcons.Close,
                        contentDescription = "Đóng",
                        tint = colors.text,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = task.title,
                        color = colors.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "ẢNH KẾT QUẢ (SAU)",
                        color = colors.flash,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    )
                }

                val isFlashSupported =
                    cameraState == CameraState.PREVIEWING && hasCameraPermission && cameraController.hasFlashUnit
                val isFlashActive = isFlashSupported && cameraController.flashMode != CameraFlashMode.OFF
                val flashInteraction = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .size(42.dp)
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
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Polished Locket-Style Rounded Viewfinder with Ghost Before Alignment + Crystal Liquid Glass HUD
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

                            if (showGhostBeforeOverlay && beforeFile != null) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(beforeFile)
                                        .size(900)
                                        .build(),
                                    contentDescription = "Lớp gióng góc ảnh Trước",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .alpha(0.32f)
                                )
                            }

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
                        val afterFile = remember(capturedPhotoPath) {
                            capturedPhotoPath?.let { File(it) }
                        }
                        if (afterFile != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(afterFile)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Ảnh kết quả Sau",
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
                    if (cameraState == CameraState.PREVIEWING &&
                        hasCameraPermission &&
                        cameraController.hasFlashUnit &&
                        cameraController.flashMode != CameraFlashMode.OFF
                    ) {
                        val flashBadgeInteraction = remember { MutableInteractionSource() }
                        val flashBadgeText = when (cameraController.flashMode) {
                            CameraFlashMode.ON -> "FLASH BẬT"
                            CameraFlashMode.AUTO -> "FLASH TỰ ĐỘNG"
                            CameraFlashMode.TORCH -> "ĐÈN PIN LIÊN TỤC"
                            CameraFlashMode.OFF -> ""
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(14.dp)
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
                                .padding(horizontal = 12.dp),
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

                    if (beforeFile != null) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 82.dp, height = 104.dp)
                                    .shadow(6.dp, RoundedCornerShape(18.dp))
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(
                                        width = if (showGhostBeforeOverlay) 2.dp else 1.5.dp,
                                        color = if (showGhostBeforeOverlay) colors.flash else Color(0xCCFFFFFF),
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .clickable(
                                        enabled = cameraState == CameraState.PREVIEWING,
                                        role = Role.Switch
                                    ) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showGhostBeforeOverlay = !showGhostBeforeOverlay
                                    }
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(beforeFile)
                                        .size(240)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Ảnh Trước đối chiếu",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 5.dp)
                                        .liquidGlass(shape = CircleShape, tone = GlassTone.CameraOverlay)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (showGhostBeforeOverlay) "GIÓNG BẬT" else "TRƯỚC",
                                        color = if (showGhostBeforeOverlay) colors.flash else Color(0xFFFFFDF9),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            if (cameraState == CameraState.PREVIEWING) {
                                Box(
                                    modifier = Modifier
                                        .liquidGlass(shape = CircleShape, tone = GlassTone.CameraOverlay)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Chạm gióng góc",
                                        color = Color(0xFFFFFDF9),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (cameraState == CameraState.PREVIEWING) {
                        if (hasCameraPermission) {
                            CameraLensControlPills(
                                controller = cameraController,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 14.dp)
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(28.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Cấp quyền máy ảnh để chụp ảnh Sau",
                                    color = colors.text,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(18.dp))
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
                                        ) {
                                            permissionLauncher.launch(Manifest.permission.CAMERA)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Cấp quyền máy ảnh",
                                        color = colors.onFlash,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(14.dp)
                                .height(28.dp)
                                .liquidGlass(shape = CircleShape, tone = GlassTone.Success, useBackdrop = true)
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "SAU · ĐÃ XONG",
                                color = colors.done,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(22.dp),
                                    tone = GlassTone.CameraOverlay,
                                    useBackdrop = true
                                )
                                .padding(horizontal = 16.dp, vertical = 13.dp)
                        ) {
                            if (completionCaption.isEmpty()) {
                                Text(
                                    text = "Ghi chú kết quả hoàn thành (tuỳ chọn)...",
                                    color = Color(0xC7FFFDF9),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            BasicTextField(
                                value = completionCaption,
                                onValueChange = { if (it.length <= 140) completionCaption = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Color(0xFFFFFDF9),
                                    fontSize = 14.sp,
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

            // Symmetrical Shutter / Save Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 18.dp)
                    .height(84.dp),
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
                                        onClickLabel = "Chọn ảnh kết quả từ thư viện"
                                    ) { openGalleryPicker() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = SnapTaskIcons.Gallery,
                                    contentDescription = "Chọn ảnh kết quả từ thư viện",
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
                                    onClickLabel = "Chụp ảnh kết quả"
                                ) {
                                    cameraController.capturePhoto(
                                        filePrefix = "proof_raw_",
                                        onTriggerHaptic = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onCaptured = { path ->
                                            val previousUnsaved = if (!isPhotoSaved) capturedPhotoPath else null
                                            capturedPhotoPath = path
                                            isPhotoSaved = false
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
                                        onClickLabel = "Đổi camera"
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
                                    onClickLabel = "Chụp lại ảnh kết quả"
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
                                    onProofCaptured(finalPath, completionCaption.trim())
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
                                text = "Lưu & Hoàn thành",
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
}

@ComposePreview(widthDp = 390, heightDp = 844)
@Composable
private fun PreviewCameraAfterProofScreenLight() {
    SnapTaskTheme(darkTheme = false) {
        CameraAfterProofScreen(
            task = Task(
                id = 1,
                title = "Dọn bàn làm việc",
                beforeImageUri = "",
                folderName = "Nhà"
            ),
            onProofCaptured = { _, _ -> },
            onClose = {}
        )
    }
}
