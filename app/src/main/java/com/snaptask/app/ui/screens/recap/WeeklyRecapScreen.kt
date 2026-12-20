package com.snaptask.app.ui.screens.recap

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.snaptask.app.R
import com.snaptask.app.domain.model.Task
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.RoundIconButton
import com.snaptask.app.ui.components.SnapDateHelper
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.rememberLifecycleTickerMillis
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.FileUtils
import com.snaptask.app.util.GalleryUtils
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun WeeklyRecapScreen(
    tasks: List<Task>,
    onBack: () -> Unit,
    onOpenHeatmap: () -> Unit,
    onTaskClick: (Task) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isExporting by remember { mutableStateOf(false) }
    // Ticker theo vòng đời: sang ngày mới hoặc quay lại app thì tuần tự cập nhật.
    val nowMillis = rememberLifecycleTickerMillis()
    val todayKey = SnapDateHelper.dayKey(nowMillis)

    val (weekStartKey, weekEndKey, weekNumber) = remember(todayKey) {
        val cal = Calendar.getInstance().apply { timeInMillis = todayKey }
        val wk = cal.get(Calendar.WEEK_OF_YEAR)
        val offsetFromMonday = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        cal.add(Calendar.DAY_OF_YEAR, -offsetFromMonday)
        val start = SnapDateHelper.dayKey(cal.timeInMillis)
        cal.add(Calendar.DAY_OF_YEAR, 6)
        val end = SnapDateHelper.dayKey(cal.timeInMillis)
        Triple(start, end, wk)
    }

    val rangeFormatter = remember { SimpleDateFormat("dd/MM", Locale.getDefault()) }
    val weekRangeLabel = remember(weekStartKey, weekEndKey) {
        "${rangeFormatter.format(Date(weekStartKey))} - ${rangeFormatter.format(Date(weekEndKey))}"
    }

    val weekDoneTasks = remember(tasks, weekStartKey, weekEndKey) {
        tasks.filter { task ->
            if (!task.isCompleted) false
            else {
                val d = SnapDateHelper.dayKey(task.completedAt ?: task.createdAt)
                d in weekStartKey..weekEndKey
            }
        }.sortedByDescending { it.completedAt ?: it.createdAt }
    }

    val (currentStreak, _) = remember(tasks) {
        SnapDateHelper.computeStreaks(tasks)
    }

    val avgMinutes = remember(weekDoneTasks) {
        if (weekDoneTasks.isEmpty()) 0
        else weekDoneTasks.map { SnapDateHelper.durationMinutes(it) }.average().toInt()
    }

    val busiestWeekdayInt = remember(weekDoneTasks) {
        if (weekDoneTasks.isEmpty()) null
        else {
            val cal = Calendar.getInstance()
            weekDoneTasks.groupBy {
                cal.timeInMillis = it.completedAt ?: it.createdAt
                cal.get(Calendar.DAY_OF_WEEK)
            }.maxByOrNull { it.value.size }?.key
        }
    }
    val busiestWeekday = busiestWeekdayInt?.let {
        SnapDateHelper.weekdayShort(context, it)
    } ?: stringResource(R.string.recap_empty_day)

    var bestProofTask by remember(weekDoneTasks, tasks) { mutableStateOf<Task?>(null) }
    LaunchedEffect(weekDoneTasks, tasks) {
        bestProofTask = withContext(Dispatchers.IO) {
            val hasBothFiles: (Task) -> Boolean = { t ->
                val before = FileUtils.toLocalFile(t.beforeImageUri)
                val after = FileUtils.toLocalFile(t.afterImageUri)
                t.hasProof && before != null && after != null &&
                    runCatching { before.exists() && after.exists() }.getOrDefault(false)
            }
            weekDoneTasks.firstOrNull(hasBothFiles)
                ?: tasks.filter { it.isCompleted }.firstOrNull(hasBothFiles)
        }
    }

    var weekPhotoItems by remember(weekDoneTasks) {
        mutableStateOf<List<Triple<Task, File, Int>>>(emptyList())
    }
    LaunchedEffect(weekDoneTasks) {
        weekPhotoItems = withContext(Dispatchers.IO) {
            val cal = Calendar.getInstance()
            weekDoneTasks.mapNotNull { t ->
                val path = if (!t.afterImageUri.isNullOrBlank()) t.afterImageUri else t.beforeImageUri
                val f = FileUtils.toLocalFile(path)
                if (f != null && runCatching { f.exists() }.getOrDefault(false)) {
                    cal.timeInMillis = t.completedAt ?: t.createdAt
                    Triple(t, f, cal.get(Calendar.DAY_OF_WEEK))
                } else {
                    null
                }
            }
        }
    }

    val headlineText = stringResource(
        R.string.recap_headline,
        pluralStringResource(R.plurals.count_done_short, weekDoneTasks.size, weekDoneTasks.size),
        pluralStringResource(R.plurals.unit_days, currentStreak, currentStreak)
    )
    val weekTitleText = stringResource(R.string.recap_title_week, weekNumber)
    val doneLabelText = stringResource(R.string.recap_stat_done)
    val avgMinutesText = pluralStringResource(R.plurals.unit_minutes, avgMinutes, avgMinutes)
    val avgLabelText = stringResource(R.string.recap_stat_avg)
    val streakValueText = pluralStringResource(R.plurals.unit_days, currentStreak, currentStreak)
    val streakLabelText = stringResource(R.string.recap_stat_streak)
    val footerText = stringResource(R.string.recap_poster_footer)

    val exportRecapPoster: (saveToGalleryOnly: Boolean) -> Unit = { saveToGalleryOnly ->
        if (!isExporting) {
            scope.launch {
                isExporting = true
                var posterBitmap: Bitmap? = null
                try {
                    val data = RecapPosterData(
                        weekTitle = weekTitleText,
                        weekRange = weekRangeLabel,
                        headline = headlineText,
                        doneCountValue = weekDoneTasks.size.toString(),
                        doneLabel = doneLabelText,
                        avgMinutesValue = avgMinutesText,
                        avgLabel = avgLabelText,
                        streakValue = streakValueText,
                        streakLabel = streakLabelText,
                        highlightPhotoPaths = weekPhotoItems.take(4).map { it.second.absolutePath },
                        footerText = footerText
                    )
                    val rendered = withContext(Dispatchers.IO) {
                        renderWeeklyRecapPosterBitmap(data = data, isDarkTheme = colors.isDark)
                    }
                    posterBitmap = rendered
                    if (saveToGalleryOnly) {
                        val savedOk = withContext(Dispatchers.IO) {
                            GalleryUtils.saveBitmapToGallery(
                                context = context,
                                bitmap = rendered,
                                fileName = "snaptask_recap_w${weekNumber}_${System.currentTimeMillis()}.png"
                            )
                        }
                        Toast.makeText(
                            context,
                            context.getString(
                                if (savedOk) R.string.share_saved_gallery else R.string.share_save_failed
                            ),
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        val shareUri = withContext(Dispatchers.IO) {
                            GalleryUtils.createShareImageUri(
                                context = context,
                                bitmap = rendered,
                                fileName = "snaptask_recap_w${weekNumber}.png"
                            )
                        }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, shareUri)
                            putExtra(Intent.EXTRA_TEXT, "$weekTitleText ($weekRangeLabel)")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(
                            Intent.createChooser(sendIntent, context.getString(R.string.recap_share_chooser))
                        )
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
                    if (posterBitmap != null && !posterBitmap.isRecycled) {
                        posterBitmap.recycle()
                    }
                    isExporting = false
                }
            }
        }
    }

    val storagePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            exportRecapPoster(true)
        } else {
            Toast.makeText(
                context,
                context.getString(R.string.share_storage_perm_required),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val triggerSavePoster: () -> Unit = {
        val needsPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPerm) {
            storagePermLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            exportRecapPoster(true)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 36.dp)
        ) {
            item(key = "recap_topbar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoundIconButton(
                        icon = SnapTaskIcons.ChevronLeft,
                        contentDescription = stringResource(R.string.action_back),
                        onClick = onBack
                    )
                    Text(
                        text = weekRangeLabel,
                        color = colors.textSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    RoundIconButton(
                        icon = SnapTaskIcons.HeatMap,
                        contentDescription = stringResource(R.string.recap_open_heatmap_cd),
                        onClick = onOpenHeatmap
                    )
                }
            }

            item(key = "recap_headline") {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Text(
                        text = stringResource(R.string.recap_title_week, weekNumber),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.7.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            R.string.recap_headline,
                            pluralStringResource(R.plurals.count_done_short, weekDoneTasks.size, weekDoneTasks.size),
                            pluralStringResource(R.plurals.unit_days, currentStreak, currentStreak)
                        ),
                        color = colors.text,
                        fontSize = 30.sp,
                        lineHeight = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.8).sp
                    )
                }
            }

            item(key = "recap_stats") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(colors.flash)
                            .border(1.dp, Color(0x24181614), RoundedCornerShape(22.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = weekDoneTasks.size.toString(),
                            color = colors.onFlash,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.recap_stat_done),
                            color = colors.onFlash.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = pluralStringResource(R.plurals.unit_minutes, avgMinutes, avgMinutes),
                            color = colors.text,
                            fontSize = 18.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.recap_stat_avg),
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = busiestWeekday,
                            color = colors.text,
                            fontSize = if (busiestWeekday.length > 3) 18.sp else 24.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.recap_stat_best_day),
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button, onClick = onOpenHeatmap)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = SnapTaskIcons.HeatMap,
                                contentDescription = null,
                                tint = colors.text,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.recap_open_heatmap_cta),
                                color = colors.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Icon(
                            imageVector = SnapTaskIcons.ChevronRight,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            item(key = "recap_export_actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val saveInteraction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.Neutral,
                                interactionSource = saveInteraction,
                                pressedScale = 0.96f,
                                enabled = !isExporting,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = saveInteraction,
                                indication = null,
                                enabled = !isExporting,
                                role = Role.Button,
                                onClick = triggerSavePoster
                            )
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.Download,
                            contentDescription = null,
                            tint = colors.text,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.recap_save_poster),
                            color = colors.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val shareInteraction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.Accent,
                                interactionSource = shareInteraction,
                                pressedScale = 0.96f,
                                enabled = !isExporting,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = shareInteraction,
                                indication = null,
                                enabled = !isExporting,
                                role = Role.Button,
                                onClick = { exportRecapPoster(false) }
                            )
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.ShareUp,
                            contentDescription = null,
                            tint = colors.onFlash,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.recap_share_poster),
                            color = colors.onFlash,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item(key = "recap_highlight") {
                Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp)) {
                    Text(
                        text = stringResource(R.string.recap_proof_section),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.7.sp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )

                    val bestProof = bestProofTask
                    if (bestProof != null) {
                        val beforeFile = remember(bestProof.beforeImageUri) { FileUtils.toLocalFile(bestProof.beforeImageUri) ?: File("") }
                        val afterFile = remember(bestProof.afterImageUri) { FileUtils.toLocalFile(bestProof.afterImageUri) ?: File("") }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(204.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(28.dp))
                                .clickable { onTaskClick(bestProof) }
                        ) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(beforeFile)
                                        .size(560)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = stringResource(R.string.label_before),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .fillMaxHeight()
                                        .background(Color(0xFFFAFAF6))
                                )
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(afterFile)
                                        .size(560)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = stringResource(R.string.label_after),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    contentScale = ContentScale.Crop
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.5f to Color.Transparent,
                                            1.0f to Color(0xCC0A0A09)
                                        )
                                    )
                            )

                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                                    .height(26.dp)
                                    .clip(CircleShape)
                                    .background(colors.bubble)
                                    .border(1.dp, Color(0x2EFFFFFF), CircleShape)
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.label_before_caps),
                                    color = Color(0xFFFAFAF6),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp)
                                    .height(26.dp)
                                    .clip(CircleShape)
                                    .background(colors.flash)
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.label_after_caps),
                                    color = colors.onFlash,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(12.dp)
                                    .clip(CircleShape)
                                    .background(colors.bubble)
                                    .border(1.dp, Color(0x2EFFFFFF), CircleShape)
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                val bestProofMins = SnapDateHelper.durationMinutes(bestProof)
                                Text(
                                    text = stringResource(
                                        R.string.tile_folder_meta,
                                        bestProof.title,
                                        pluralStringResource(R.plurals.unit_minutes, bestProofMins, bestProofMins)
                                    ),
                                    color = Color(0xFFFAFAF6),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(24.dp))
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.recap_no_proof_title),
                                color = colors.text,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.recap_no_proof_body),
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
            }

            item(key = "recap_week_photos") {
                Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp)) {
                    Text(
                        text = pluralStringResource(R.plurals.recap_week_photos, weekPhotoItems.size, weekPhotoItems.size),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.7.sp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )

                    if (weekPhotoItems.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.recap_no_photos_title),
                                color = colors.text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.recap_no_photos_body),
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            weekPhotoItems.chunked(3).forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    for (colIdx in 0 until 3) {
                                        if (colIdx < row.size) {
                                            val (taskItem, file, wdDayOfWeek) = row[colIdx]
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(18.dp))
                                                    .background(colors.surface)
                                                    .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                                                    .clickable { onTaskClick(taskItem) }
                                            ) {
                                                AsyncImage(
                                                    model = ImageRequest.Builder(context)
                                                        .data(file)
                                                        .size(240)
                                                        .crossfade(true)
                                                        .build(),
                                                    contentDescription = taskItem.title,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .padding(6.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(0xC7181614))
                                                        .border(1.dp, Color(0x24FFFFFF), CircleShape)
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                ) {
                                                    Text(
                                                        text = SnapDateHelper.weekdayShort(context, wdDayOfWeek),
                                                        color = Color(0xFFFAFAF6),
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isExporting) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x52000000)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = colors.flash,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(38.dp)
                )
            }
        }
    }
}
