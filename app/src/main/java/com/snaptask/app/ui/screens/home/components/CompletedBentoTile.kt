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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.domain.model.Task
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.SnapDateHelper
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.pressScale
import com.snaptask.app.ui.components.rememberFileExists
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import java.io.File

/**
 * Completed 2-column Bento tile harmonized with the full-bleed rounded photo aesthetic of the preview.
 */
@Composable
fun CompletedBentoTile(
    task: Task,
    onClick: () -> Unit,
    onReopen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val beforeFile = remember(task.beforeImageUri) {
        val clean = task.beforeImageUri.trim().removePrefix("file://")
        if (clean.isNotEmpty()) File(clean) else null
    }
    val afterFile = remember(task.afterImageUri) {
        val clean = task.afterImageUri?.trim()?.removePrefix("file://").orEmpty()
        if (clean.isNotEmpty()) File(clean) else null
    }
    val hasBefore = rememberFileExists(task.beforeImageUri)
    val hasAfter = rememberFileExists(task.afterImageUri)
    val mins = SnapDateHelper.durationMinutes(task)
    val tileShape = RoundedCornerShape(18.dp)

    if (hasBefore || hasAfter) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(1.02f)
                .pressScale(interaction, pressedScale = 0.97f)
                .clip(tileShape)
                .background(colors.elevated)
                .border(
                    width = 1.dp,
                    color = if (colors.isDark) Color(0x1AFFFFFF) else Color(0x1614100C),
                    shape = tileShape
                )
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick
                )
        ) {
            if (hasBefore && hasAfter) {
                Row(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(beforeFile)
                            .size(360)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Trước",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(Color(0xD9FFFDF9))
                    )
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(afterFile)
                            .size(360)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Sau",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentScale = ContentScale.Crop
                    )
                }
            } else {
                val single = if (hasAfter) afterFile else beforeFile
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(single)
                        .size(360)
                        .crossfade(true)
                        .build(),
                    contentDescription = task.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }

            // Smooth bottom scrim so white title reads cleanly over any photo
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0x140E0C0A),
                            0.46f to Color.Transparent,
                            1.0f to Color(0xCC0E0C0A)
                        )
                    )
            )

            // Top-left Before/After indicator (if pair) + Top-right tappable "Xong" pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasBefore && hasAfter) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0x8F12100E)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.CompareArrows,
                            contentDescription = "Trước / Sau",
                            tint = Color(0xFFFFFDF9),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(1.dp))
                }

                val reopenInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Success,
                            interactionSource = reopenInteraction,
                            pressedScale = 0.92f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = reopenInteraction,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = "Mở lại việc",
                            onClick = onReopen
                        )
                        .padding(horizontal = 9.dp, vertical = 3.5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Xong",
                        color = Color(0xFFFFFDF9),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // Bottom white caption + duration
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = task.title,
                    color = Color(0xFFFFFDF9),
                    fontSize = 13.5.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (hasBefore && hasAfter) "Trước / Sau · $mins phút" else "$mins phút · ${task.folderName}",
                    color = Color(0xCCFFFDF9),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        // Text-only completed note tile matching Vermilion Paper surface
        Column(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(1.02f)
                .pressScale(interaction, pressedScale = 0.97f)
                .clip(tileShape)
                .background(colors.surface)
                .border(1.dp, colors.border, tileShape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = SnapTaskIcons.TextAa,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(16.dp)
                )
                val reopenNoteInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Success,
                            interactionSource = reopenNoteInteraction,
                            pressedScale = 0.92f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = reopenNoteInteraction,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = "Mở lại việc",
                            onClick = onReopen
                        )
                        .padding(horizontal = 9.dp, vertical = 3.5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Xong",
                        color = colors.done,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = task.title,
                    color = colors.text,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = task.description.ifBlank { task.folderName },
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "$mins phút",
                color = colors.done,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
