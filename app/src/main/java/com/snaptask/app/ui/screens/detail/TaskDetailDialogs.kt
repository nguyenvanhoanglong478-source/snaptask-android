package com.snaptask.app.ui.screens.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.snaptask.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import java.io.File

@Composable
internal fun DeleteTaskConfirmDialog(
    taskTitle: String,
    onConfirmDelete: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    Dialog(onDismissRequest = onCancel) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(26.dp))
                .padding(20.dp)
        ) {
            Text(
                text = stringResource(R.string.detail_delete_title),
                color = colors.text,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.detail_delete_body, taskTitle),
                color = colors.textSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val cancelInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Neutral,
                            interactionSource = cancelInteraction,
                            pressedScale = 0.95f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = cancelInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onCancel
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colors.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                val deleteInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Urgent,
                            interactionSource = deleteInteraction,
                            pressedScale = 0.95f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = deleteInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onConfirmDelete
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.detail_delete_confirm),
                        color = colors.urgent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
internal fun UnsavedChangesDialog(
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    Dialog(onDismissRequest = onCancel) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(26.dp))
                .padding(20.dp)
        ) {
            Text(
                text = stringResource(R.string.detail_unsaved_title),
                color = colors.text,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.detail_unsaved_body),
                color = colors.textSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.height(20.dp))

            val saveDlgInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        tone = GlassTone.Accent,
                        interactionSource = saveDlgInteraction,
                        pressedScale = 0.95f,
                        useBackdrop = false
                    )
                    .clickable(
                        interactionSource = saveDlgInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onSave
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    color = colors.onFlash,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val discardDlgInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Urgent,
                            interactionSource = discardDlgInteraction,
                            pressedScale = 0.95f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = discardDlgInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onDiscard
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.detail_discard_changes),
                        color = colors.urgent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                val cancelDlgInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Neutral,
                            interactionSource = cancelDlgInteraction,
                            pressedScale = 0.95f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = cancelDlgInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onCancel
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colors.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
internal fun FullscreenPhotoDialog(
    beforeFile: File?,
    afterFile: File?,
    initialShowingAfter: Boolean,
    completionCaption: String,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val canSwitch = beforeFile != null && afterFile != null
    var showingAfter by remember(initialShowingAfter, beforeFile, afterFile) {
        mutableStateOf(
            when {
                initialShowingAfter && afterFile != null -> true
                beforeFile != null -> false
                else -> afterFile != null
            }
        )
    }

    val activeFile = if (showingAfter && afterFile != null) afterFile else beforeFile
    var scale by remember(showingAfter) { mutableFloatStateOf(1f) }
    var offset by remember(showingAfter) { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0A09))
        ) {
            if (activeFile != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(activeFile)
                        .size(1440)
                        .crossfade(true)
                        .build(),
                    contentDescription = stringResource(
                        if (showingAfter) R.string.detail_fullscreen_after_cd
                        else R.string.detail_fullscreen_before_cd
                    ),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(showingAfter) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.05f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                        offset = Offset.Zero
                                    }
                                }
                            )
                        }
                        .pointerInput(showingAfter) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 4f)
                                val maxX = (size.width * (newScale - 1f)) / 2f
                                val maxY = (size.height * (newScale - 1f)) / 2f
                                scale = newScale
                                offset = if (newScale <= 1f) {
                                    Offset.Zero
                                } else {
                                    Offset(
                                        x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                        y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                    )
                                }
                            }
                        }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canSwitch) {
                    Row(
                        modifier = Modifier
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.CameraOverlay,
                                useBackdrop = false
                            )
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val beforeTabInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = if (!showingAfter) GlassTone.Accent else GlassTone.CameraOverlay,
                                    interactionSource = beforeTabInteraction,
                                    pressedScale = 0.94f,
                                    useBackdrop = false
                                )
                                .clickable(
                                    interactionSource = beforeTabInteraction,
                                    indication = null,
                                    role = Role.Tab
                                ) { showingAfter = false }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.label_before_caps),
                                color = if (!showingAfter) colors.onFlash else Color(0xFFFAFAF6),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        val afterTabInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = if (showingAfter) GlassTone.Accent else GlassTone.CameraOverlay,
                                    interactionSource = afterTabInteraction,
                                    pressedScale = 0.94f,
                                    useBackdrop = false
                                )
                                .clickable(
                                    interactionSource = afterTabInteraction,
                                    indication = null,
                                    role = Role.Tab
                                ) { showingAfter = true }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.label_after_caps),
                                color = if (showingAfter) colors.onFlash else Color(0xFFFAFAF6),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                } else {
                    CompareBadgeTag(
                        text = stringResource(if (showingAfter) R.string.label_after_caps else R.string.label_before_caps),
                        isAfter = showingAfter
                    )
                }

                val closeFsInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.CameraOverlay,
                            interactionSource = closeFsInteraction,
                            pressedScale = 0.92f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = closeFsInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onDismiss
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SnapTaskIcons.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = Color(0xFFFAFAF6),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showingAfter && completionCaption.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xAD1A1A18))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "“$completionCaption”",
                            color = Color(0xFFFAFAF6),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.detail_zoom_hint),
                    color = Color(0x99FAFAF6),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
internal fun CompareBadgeTag(
    text: String,
    isAfter: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    Box(
        modifier = modifier
            .width(if (isAfter) 66.dp else 76.dp)
            .height(28.dp)
            .liquidGlass(
                shape = CircleShape,
                tone = if (isAfter) GlassTone.Accent else GlassTone.CameraOverlay,
                useBackdrop = false
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isAfter) colors.onFlash else Color(0xFFFFFDF9),
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}
