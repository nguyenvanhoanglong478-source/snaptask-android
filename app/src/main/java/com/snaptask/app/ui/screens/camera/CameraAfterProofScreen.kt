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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview as ComposePreview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.R
import com.snaptask.app.domain.model.Task
import com.snaptask.app.ui.components.LiquidGlassBackdropState
import com.snaptask.app.ui.components.LiquidGlassSafety
import com.snaptask.app.ui.components.LocalLiquidGlassBackdrop
import com.snaptask.app.ui.components.isLowRamHardware
import com.snaptask.app.ui.components.liquidGlassBackdropSource
import com.snaptask.app.ui.components.liquidGlassLiveBitmapHost
import com.snaptask.app.ui.components.rememberFileExists
import com.snaptask.app.ui.components.rememberLiquidGlassBackdropState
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
    modifier: Modifier = Modifier,
    captureBeforeOnly: Boolean = false
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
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
                showCameraError(context.getString(R.string.proof_err_pick_gallery))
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

    val beforeExists = rememberFileExists(task.beforeImageUri)
    val beforeFile = remember(task.beforeImageUri, beforeExists) {
        if (beforeExists && task.beforeImageUri.isNotBlank()) File(task.beforeImageUri) else null
    }
    val handlePhotoCaptured: (String) -> Unit = { path ->
        val previousUnsaved = if (!isPhotoSaved) capturedPhotoPath else null
        capturedPhotoPath = path
        isPhotoSaved = false
        if (previousUnsaved != null && previousUnsaved != path) {
            FileUtils.deleteTaskImages(previousUnsaved)
        }
    }

    val handleSave: () -> Unit = save@{
        val finalPath = capturedPhotoPath ?: return@save
        isPhotoSaved = true
        onProofCaptured(finalPath, if (captureBeforeOnly) "" else completionCaption.trim())
    }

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
                CameraAfterProofViewfinderFrame(
                    cameraState = cameraState,
                    hasCameraPermission = hasCameraPermission,
                    cameraController = cameraController,
                    viewfinderBackdrop = viewfinderBackdrop,
                    beforeFile = beforeFile,
                    showGhostBeforeOverlay = showGhostBeforeOverlay,
                    onToggleGhost = { showGhostBeforeOverlay = !showGhostBeforeOverlay },
                    capturedPhotoPath = capturedPhotoPath,
                    completionCaption = completionCaption,
                    onCaptionChange = { completionCaption = it },
                    isBusy = isBusy,
                    onRequestCameraPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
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
                    CameraAfterProofHeader(
                        task = task,
                        cameraState = cameraState,
                        hasCameraPermission = hasCameraPermission,
                        cameraController = cameraController,
                        onClose = handleClose
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 12.dp)
                            .height(84.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (cameraState == CameraState.PREVIEWING) {
                            CameraAfterProofShutterRow(
                                cameraController = cameraController,
                                hasCameraPermission = hasCameraPermission,
                                isBusy = isBusy,
                                onOpenGalleryPicker = openGalleryPicker,
                                onPhotoCaptured = handlePhotoCaptured
                            )
                        } else {
                            CameraAfterProofCapturedActions(
                                isBusy = isBusy,
                                onRetake = discardUnsavedPhoto,
                                onSave = handleSave,
                                onOpenGalleryPicker = openGalleryPicker
                            )
                        }
                    }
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
                // Symmetrical Top Header: [42dp Close] | [Centered Task Title] | [42dp Flash]
                CameraAfterProofHeader(
                    task = task,
                    cameraState = cameraState,
                    hasCameraPermission = hasCameraPermission,
                    cameraController = cameraController,
                    captureBeforeOnly = captureBeforeOnly,
                    onClose = handleClose
                )

                CameraAfterProofViewfinderFrame(
                    cameraState = cameraState,
                    hasCameraPermission = hasCameraPermission,
                    cameraController = cameraController,
                    viewfinderBackdrop = viewfinderBackdrop,
                    beforeFile = if (captureBeforeOnly) null else beforeFile,
                    captureBeforeOnly = captureBeforeOnly,
                    showGhostBeforeOverlay = showGhostBeforeOverlay,
                    onToggleGhost = { showGhostBeforeOverlay = !showGhostBeforeOverlay },
                    capturedPhotoPath = capturedPhotoPath,
                    completionCaption = completionCaption,
                    onCaptionChange = { completionCaption = it },
                    isBusy = isBusy,
                    onRequestCameraPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                )

                // Symmetrical Shutter / Save Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 18.dp)
                        .height(84.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (cameraState == CameraState.PREVIEWING) {
                        CameraAfterProofShutterRow(
                            cameraController = cameraController,
                            hasCameraPermission = hasCameraPermission,
                            isBusy = isBusy,
                            filePrefix = if (captureBeforeOnly) "before_raw_" else "proof_raw_",
                            captureBeforeOnly = captureBeforeOnly,
                            onOpenGalleryPicker = openGalleryPicker,
                            onPhotoCaptured = handlePhotoCaptured
                        )
                    } else {
                        CameraAfterProofCapturedActions(
                            isBusy = isBusy,
                            captureBeforeOnly = captureBeforeOnly,
                            onRetake = discardUnsavedPhoto,
                            onSave = handleSave,
                            onOpenGalleryPicker = openGalleryPicker
                        )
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

@Composable
internal fun CameraAfterProofViewfinderFrame(
    cameraState: CameraState,
    hasCameraPermission: Boolean,
    cameraController: CameraXSessionController,
    viewfinderBackdrop: LiquidGlassBackdropState,
    beforeFile: File?,
    captureBeforeOnly: Boolean = false,
    showGhostBeforeOverlay: Boolean,
    onToggleGhost: () -> Unit,
    capturedPhotoPath: String?,
    completionCaption: String,
    onCaptionChange: (String) -> Unit,
    isBusy: Boolean,
    onRequestCameraPermission: () -> Unit,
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

                    if (showGhostBeforeOverlay && beforeFile != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(beforeFile)
                                .size(900)
                                .build(),
                            contentDescription = stringResource(R.string.proof_ghost_cd),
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
                        contentDescription = stringResource(R.string.proof_photo_cd),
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
            CameraAfterProofFlashBadge(
                cameraState = cameraState,
                hasCameraPermission = hasCameraPermission,
                cameraController = cameraController
            )

            CameraGhostBeforeThumbnail(
                beforeFile = beforeFile,
                cameraState = cameraState,
                showGhostBeforeOverlay = showGhostBeforeOverlay,
                onToggleGhost = onToggleGhost
            )

            if (cameraState == CameraState.PREVIEWING) {
                if (hasCameraPermission) {
                    CameraLensControlPills(
                        controller = cameraController,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                    )
                } else {
                    CameraAfterProofPermissionPrompt(
                        onRequestCameraPermission = onRequestCameraPermission
                    )
                }
            } else {
                CameraAfterProofDoneBadge(captureBeforeOnly = captureBeforeOnly)

                if (!captureBeforeOnly) {
                    CameraAfterProofCaptionPill(
                        completionCaption = completionCaption,
                        onCaptionChange = onCaptionChange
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
