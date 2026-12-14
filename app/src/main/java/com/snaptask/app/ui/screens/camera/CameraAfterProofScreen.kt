package com.snaptask.app.ui.screens.camera

import android.Manifest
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.snaptask.app.ui.components.LocalLiquidGlassBackdrop
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.liquidGlassBackdropSource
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
    val cameraBackdrop = rememberLiquidGlassBackdropState()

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

    var capturedPhotoPath by remember { mutableStateOf<String?>(null) }
    var isPhotoSaved by remember { mutableStateOf(false) }
    var isCompressingGallery by remember { mutableStateOf(false) }
    var completionCaption by remember { mutableStateOf(task.completionCaption ?: "") }
    var showGhostBeforeOverlay by remember { mutableStateOf(false) }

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

    // Live 30fps backdrop updates for real AGSL Liquid Glass refraction over the camera stream.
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

    fun discardUnsavedPhoto() {
        if (!isPhotoSaved) {
            FileUtils.deleteTaskImages(capturedPhotoPath)
        }
        capturedPhotoPath = null
        isPhotoSaved = false
    }

    fun handleClose() {
        discardUnsavedPhoto()
        onClose()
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
                if (previousUnsaved != null && previousUnsaved != compressedPath) {
                    FileUtils.deleteTaskImages(previousUnsaved)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                showCameraError("Không thể chọn ảnh kết quả từ thư viện.")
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

    val beforeFile = remember(task.beforeImageUri) {
        task.beforeImageUri.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        // LAYER 1 (BACKDROP SOURCE): Full-bleed live camera + optional Before Ghost Alignment Overlay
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

                    // Optional translucent ghost overlay of Before photo to match the exact framing angle
                    if (showGhostBeforeOverlay && beforeFile != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(beforeFile)
                                .size(900)
                                .build(),
                            contentDescription = "Lớp gióng khung ảnh Trước",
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
                            .background(colors.bg)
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
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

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
                    .height(220.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            1.0f to edgeTint.copy(alpha = if (colors.isDark) 0.68f else 0.58f)
                        )
                    )
            )
        }

        if (cameraState == CameraState.PREVIEWING && hasCameraPermission) {
            CameraFocusReticleOverlay(
                controller = cameraController,
                modifier = Modifier.fillMaxSize()
            )
        }

        // LAYER 2 (FLOATING LIQUID GLASS HUD)
        CompositionLocalProvider(LocalLiquidGlassBackdrop provides cameraBackdrop) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Symmetrical Top Header: [42dp Close] | [Glass Title Capsule] | [42dp Flash]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val closeInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.CameraOverlay,
                                interactionSource = closeInteraction,
                                pressedScale = 0.92f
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
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.CameraOverlay
                            )
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = task.title,
                            color = colors.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "ẢNH KẾT QUẢ (SAU)",
                            color = colors.flash,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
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
                }

                // Middle Viewport: Before PiP Reference (Tap to Toggle Ghost Alignment!) + Lens Controls / Caption
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp)
                ) {
                    if (beforeFile != null) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(top = 4.dp),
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
                                        color = if (showGhostBeforeOverlay) colors.flash else Color(0xB3FFFFFF),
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
                                        color = if (showGhostBeforeOverlay) colors.flash else colors.text,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            if (cameraState == CameraState.PREVIEWING) {
                                Text(
                                    text = "Chạm để gióng góc",
                                    color = colors.text,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (cameraState == CameraState.PREVIEWING) {
                        if (hasCameraPermission) {
                            CameraLensControlPills(
                                controller = cameraController,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 10.dp)
                            )
                        } else {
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
                                Text(
                                    text = "Cấp quyền máy ảnh để chụp ảnh Sau",
                                    color = colors.text,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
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
                                .padding(top = 4.dp)
                                .height(28.dp)
                                .liquidGlass(shape = CircleShape, tone = GlassTone.Success)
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
                                .padding(bottom = 10.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(22.dp),
                                    tone = GlassTone.CameraOverlay
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            if (completionCaption.isEmpty()) {
                                Text(
                                    text = "Ghi chú kết quả hoàn thành (tuỳ chọn)...",
                                    color = colors.textSecondary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            BasicTextField(
                                value = completionCaption,
                                onValueChange = { if (it.length <= 140) completionCaption = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = colors.text,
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
                                            onClickLabel = "Chọn ảnh kết quả từ thư viện"
                                        ) { openGalleryPicker() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = SnapTaskIcons.Gallery,
                                        contentDescription = "Chọn ảnh kết quả từ thư viện",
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
