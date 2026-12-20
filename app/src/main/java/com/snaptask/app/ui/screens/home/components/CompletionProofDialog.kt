package com.snaptask.app.ui.screens.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.snaptask.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.domain.model.Task
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.RoundIconButton
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.rememberFileExists
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompletionProofBottomSheet(
    task: Task,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    onDismissRequest: () -> Unit,
    onCaptureProof: () -> Unit,
    onQuickComplete: () -> Unit
) {
    val colors = MaterialTheme.snapColors

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = colors.surface,
        scrimColor = Color(0x99000000), // Modal scrim overlay
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 32.dp)
        ) {
            // Header: Title + Close Icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.proof_dialog_title),
                    color = colors.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                RoundIconButton(
                    icon = SnapTaskIcons.Close,
                    contentDescription = stringResource(R.string.action_close),
                    onClick = onDismissRequest,
                    size = 34.dp,
                    iconSize = 16.dp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Task Summary Card with Before photo thumbnail
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg, RoundedCornerShape(16.dp))
                    .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val beforeFile = remember(task.beforeImageUri) { File(task.beforeImageUri) }
                val hasBefore = rememberFileExists(task.beforeImageUri)
                if (hasBefore) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(beforeFile)
                            .size(200)
                            .crossfade(true)
                            .build(),
                        contentDescription = stringResource(R.string.label_before),
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(colors.elevated, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.Camera,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        color = colors.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.proof_dialog_body),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Option 1: Primary CTA (Chụp ảnh kết quả After Proof)
            val primaryInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .liquidGlass(
                        shape = RoundedCornerShape(16.dp),
                        tone = GlassTone.Accent,
                        interactionSource = primaryInteraction,
                        pressedScale = 0.96f
                    )
                    .clickable(
                        interactionSource = primaryInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onCaptureProof
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.proof_dialog_camera_cta),
                    color = colors.onFlash,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Option 2: Secondary CTA (Hoàn thành nhanh không chụp ảnh)
            val secondaryInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .liquidGlass(
                        shape = RoundedCornerShape(16.dp),
                        tone = GlassTone.Neutral,
                        interactionSource = secondaryInteraction,
                        pressedScale = 0.96f
                    )
                    .clickable(
                        interactionSource = secondaryInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onQuickComplete
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.proof_dialog_quick_cta),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = colors.text
                )
            }
        }
    }
}
