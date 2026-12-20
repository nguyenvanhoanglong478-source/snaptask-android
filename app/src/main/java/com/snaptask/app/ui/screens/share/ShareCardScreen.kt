package com.snaptask.app.ui.screens.share

import androidx.compose.ui.res.pluralStringResource
import com.snaptask.app.R
import com.snaptask.app.util.FileUtils
import androidx.compose.ui.res.stringResource
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.liquidGlass
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.domain.model.Task
import com.snaptask.app.ui.components.RoundIconButton
import com.snaptask.app.ui.components.SnapMotion
import com.snaptask.app.ui.components.SnapDateHelper
import com.snaptask.app.ui.components.rememberFileExists
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ShareTarget {
    STORY,
    ZALO,
    SAVE_GALLERY,
    MORE
}

@Composable
fun ShareCardScreen(
    task: Task,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var formatIndex by rememberSaveable { mutableIntStateOf(0) }
    var isExporting by remember { mutableStateOf(false) }

    val beforeFile = remember(task.beforeImageUri) {
        FileUtils.toLocalFile(task.beforeImageUri)
    }
    val afterFile = remember(task.afterImageUri) {
        FileUtils.toLocalFile(task.afterImageUri)
    }

    val df = remember { SimpleDateFormat("dd/MM", Locale.getDefault()) }
    val dateStr = remember(task.isCompleted, task.completedAt, task.createdAt) {
        df.format(Date(if (task.isCompleted) (task.completedAt ?: task.createdAt) else task.createdAt))
    }
    val dateLabel = if (task.isCompleted) {
        val mins = SnapDateHelper.durationMinutes(task)
        stringResource(
            R.string.tile_folder_meta,
            dateStr,
            pluralStringResource(R.plurals.unit_minutes, mins, mins)
        )
    } else {
        dateStr
    }

    val exportAndDispatch: (ShareTarget) -> Unit = { target ->
        if (!isExporting) scope.launch {
            isExporting = true
            var bitmap: Bitmap? = null
            try {
                val beforeLabel = context.getString(R.string.label_before_caps)
                val afterLabel = context.getString(R.string.label_after_caps)
                val currentLabel = context.getString(R.string.label_current_caps)
                val rendered = withContext(Dispatchers.IO) {
                    renderSharePosterBitmap(
                        task = task,
                        dateLabel = dateLabel,
                        formatIndex = formatIndex,
                        beforeLabel = beforeLabel,
                        afterLabel = afterLabel,
                        currentLabel = currentLabel
                    )
                }
                bitmap = rendered

                if (target == ShareTarget.SAVE_GALLERY) {
                    val savedOk = withContext(Dispatchers.IO) {
                        saveBitmapToGallery(
                            context,
                            rendered,
                            "snaptask_${task.id}_${System.currentTimeMillis()}.png"
                        )
                    }
                    val msg = context.getString(
                        if (savedOk) R.string.share_saved_gallery else R.string.share_save_failed
                    )
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                } else {
                    val uri = withContext(Dispatchers.IO) {
                        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
                        val outFile = File(dir, "snaptask_card_${task.id}.png")
                        FileOutputStream(outFile).use { out ->
                            rendered.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                        FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            outFile
                        )
                    }

                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT, "${task.title} ($dateLabel)")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }

                    when (target) {
                        ShareTarget.ZALO -> {
                            val hasZalo = context.packageManager.getLaunchIntentForPackage("com.zing.zalo") != null
                            if (hasZalo) {
                                sendIntent.setPackage("com.zing.zalo")
                                runCatching { context.startActivity(sendIntent) }.onFailure {
                                    sendIntent.setPackage(null)
                                    context.startActivity(
                                        Intent.createChooser(sendIntent, context.getString(R.string.share_via_zalo))
                                    )
                                }
                            } else {
                                context.startActivity(
                                    Intent.createChooser(sendIntent, context.getString(R.string.share_card_chooser))
                                )
                            }
                        }
                        ShareTarget.STORY -> {
                            context.startActivity(
                                Intent.createChooser(sendIntent, context.getString(R.string.share_post_story))
                            )
                        }
                        else -> {
                            context.startActivity(
                                Intent.createChooser(sendIntent, context.getString(R.string.share_card_chooser))
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                Toast.makeText(
                    context,
                    context.getString(R.string.share_export_failed),
                    Toast.LENGTH_SHORT
                ).show()
            } finally {
                if (bitmap != null && !bitmap.isRecycled) {
                    bitmap.recycle()
                }
                isExporting = false
            }
        }
    }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            exportAndDispatch(ShareTarget.SAVE_GALLERY)
        } else {
            Toast.makeText(
                context,
                context.getString(R.string.share_storage_perm_required),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val saveToGallery: () -> Unit = {
        val needsPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            exportAndDispatch(ShareTarget.SAVE_GALLERY)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundIconButton(
                icon = SnapTaskIcons.Close,
                contentDescription = stringResource(R.string.action_close),
                onClick = onClose,
                containerColor = colors.elevated,
                contentColor = colors.text
            )
            Text(
                text = stringResource(R.string.share_title),
                color = colors.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.size(44.dp))
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            val cardAspect by animateFloatAsState(
                targetValue = if (formatIndex == 0) 9f / 13.8f else 1f,
                animationSpec = SnapMotion.ToggleSpring,
                label = "ShareCardAspect"
            )
            Column(
                modifier = Modifier
                    .aspectRatio(cardAspect, matchHeightConstraintsFirst = formatIndex == 0)
                    .clip(RoundedCornerShape(30.dp))
                    .background(Color(0xFFF7F4EE))
                    .border(1.5.dp, Color(0xFFE2DCD0), RoundedCornerShape(30.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SnapTask",
                        color = Color(0xFF181614),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.3).sp
                    )
                    Text(
                        text = dateLabel,
                        color = Color(0xFFCC321B),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                AnimatedContent(
                    targetState = formatIndex,
                    transitionSpec = {
                        SnapMotion.directionalOptionTransition(initialState, targetState)
                    },
                    contentKey = { it == 2 },
                    label = "ShareCardPhotoLayout",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { targetFormat ->
                    if (targetFormat == 2) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PosterPhotoSlot(
                                file = beforeFile,
                                tagText = stringResource(R.string.label_before_caps),
                                isAfter = false,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            val afterExists = rememberFileExists(afterFile?.absolutePath)
                            PosterPhotoSlot(
                                file = if (afterExists) afterFile else beforeFile,
                                tagText = stringResource(
                                    if (afterExists) R.string.label_after_caps else R.string.label_current_caps
                                ),
                                isAfter = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PosterPhotoSlot(
                                file = beforeFile,
                                tagText = stringResource(R.string.label_before_caps),
                                isAfter = false,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                            val afterExists = rememberFileExists(afterFile?.absolutePath)
                            PosterPhotoSlot(
                                file = if (afterExists) afterFile else beforeFile,
                                tagText = stringResource(
                                    if (afterExists) R.string.label_after_caps else R.string.label_current_caps
                                ),
                                isAfter = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = task.title,
                        color = Color(0xFF181614),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFCC321B)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.Check,
                            contentDescription = null,
                            tint = Color(0xFFFFFDF9),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            if (isExporting) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xE6181614))
                        .border(1.dp, Color(0x33FFFFFF), CircleShape)
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFFF05238),
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.share_exporting),
                            color = Color(0xFFFFFDF9),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    stringResource(R.string.share_fmt_vertical),
                    stringResource(R.string.share_fmt_square),
                    stringResource(R.string.share_fmt_side_by_side)
                ).forEachIndexed { idx, label ->
                    val selected = idx == formatIndex
                    val fmtInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = if (selected) GlassTone.Selected else GlassTone.Neutral,
                                interactionSource = fmtInteraction,
                                pressedScale = 0.95f
                            )
                            .clickable(
                                interactionSource = fmtInteraction,
                                indication = null,
                                role = Role.Tab
                            ) { formatIndex = idx },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) colors.flash else colors.text,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShareActionColumn(
                    icon = SnapTaskIcons.ShareUp,
                    label = "Story",
                    enabled = !isExporting,
                    onClick = { exportAndDispatch(ShareTarget.STORY) }
                )
                ShareActionColumn(
                    icon = SnapTaskIcons.ShareUp,
                    label = "Zalo",
                    enabled = !isExporting,
                    onClick = { exportAndDispatch(ShareTarget.ZALO) }
                )
                ShareActionColumn(
                    icon = SnapTaskIcons.Download,
                    label = stringResource(R.string.share_save_btn),
                    enabled = !isExporting,
                    onClick = { saveToGallery() }
                )
                ShareActionColumn(
                    icon = SnapTaskIcons.MoreHorizontal,
                    label = stringResource(R.string.share_more_btn),
                    enabled = !isExporting,
                    onClick = { exportAndDispatch(ShareTarget.MORE) }
                )
            }
        }
    }
    }
}

@Composable
private fun PosterPhotoSlot(
    file: File?,
    tagText: String,
    isAfter: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fileExists = rememberFileExists(file?.absolutePath)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF171715))
    ) {
        if (file != null && fileExists) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(file)
                    .size(720)
                    .crossfade(true)
                    .build(),
                contentDescription = tagText,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.share_no_photo),
                    color = Color(0xFFB0AFA7),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .height(22.dp)
                .clip(CircleShape)
                .background(if (isAfter) Color(0xFFCC321B) else Color(0xC7181614))
                .padding(horizontal = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tagText,
                color = Color(0xFFFFFDF9),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun ShareActionColumn(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    val actionInteraction = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Neutral,
                    interactionSource = actionInteraction,
                    pressedScale = 0.92f,
                    enabled = enabled
                )
                .clickable(
                    interactionSource = actionInteraction,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = label,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = colors.text,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
