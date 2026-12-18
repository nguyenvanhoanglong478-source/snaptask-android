package com.snaptask.app.ui.screens.folders

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import com.snaptask.app.data.preferences.CustomFolder
import com.snaptask.app.data.preferences.FolderPreferencesRepository
import com.snaptask.app.domain.model.Task
import com.snaptask.app.domain.model.TaskPriority
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.LocalBackdropInvalidator
import com.snaptask.app.ui.components.RoundIconButton
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.pressScale
import com.snaptask.app.ui.components.SnapSwitch
import com.snaptask.app.ui.components.SquareIconButton
import com.snaptask.app.ui.components.rememberLifecycleTickerMillis
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.CrashLogStore
import com.snaptask.app.util.DateTimeUtils
import com.snaptask.app.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderManagerScreen(
    tasks: List<Task>,
    folders: List<CustomFolder>,
    smartUrgentEnabled: Boolean,
    smartProofEnabled: Boolean,
    onToggleSmartUrgent: (Boolean) -> Unit,
    onToggleSmartProof: (Boolean) -> Unit,
    onMoveFolder: (index: Int, delta: Int) -> Unit,
    onSaveFolder: (editingId: String?, name: String, iconKey: String, colorHex: Long, makeDefault: Boolean) -> Unit,
    onDeleteFolder: (id: String) -> Unit,
    onExportBackup: ((Uri, String?) -> Unit)? = null,
    onImportBackup: ((Uri) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Mật khẩu chỉ giữ trong bộ nhớ tới khi người dùng chọn xong nơi lưu, không đưa vào saved state.
    var showExportDialog by remember { mutableStateOf(false) }
    var pendingExportPassword by remember { mutableStateOf<String?>(null) }
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            onExportBackup?.invoke(uri, null)
        }
    }
    val exportProtectedBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val password = pendingExportPassword
        pendingExportPassword = null
        if (uri != null && !password.isNullOrEmpty()) {
            onExportBackup?.invoke(uri, password)
        }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportBackup?.invoke(uri)
        }
    }
    val nowMillis = rememberLifecycleTickerMillis(intervalMs = 30_000L)
    var cacheRefreshKey by remember { mutableIntStateOf(0) }
    var isClearingCache by remember { mutableStateOf(false) }
    var lastCrashReport by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        lastCrashReport = withContext(Dispatchers.IO) { CrashLogStore.readLastReport(context) }
    }

    val imageFootprintKey = remember(tasks) {
        Triple(tasks.size, tasks.count { it.hasImage }, tasks.count { it.hasProof })
    }
    var storageStats by remember { mutableStateOf("0 KB" to "0 KB") }
    LaunchedEffect(imageFootprintKey, cacheRefreshKey) {
        storageStats = withContext(Dispatchers.IO) {
            val photos = runCatching { FileUtils.getStorageUsedFormatted(context) }.getOrDefault("0 KB")
            val cache = runCatching { FileUtils.getCacheUsedFormatted(context) }.getOrDefault("0 KB")
            photos to cache
        }
    }

    val urgentCount = remember(tasks, nowMillis) {
        tasks.count {
            !it.isCompleted && (
                it.priorityEnum == TaskPriority.HIGH ||
                    (it.reminderTime != null && it.reminderTime < nowMillis) ||
                    DateTimeUtils.isOverdue(it.dueDate?.takeIf { d -> d > 0L }, it.isCompleted, nowMillis)
                )
        }
    }
    val proofCount = remember(tasks) {
        tasks.count { it.hasProof }
    }

    var showEditorSheet by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var editName by remember { mutableStateOf("") }
    var editIconKey by remember { mutableStateOf("home") }
    var editColorHex by remember { mutableLongStateOf(0xFFCC321B) }
    var editMakeDefault by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }

    val openNewFolderSheet: () -> Unit = {
        editingId = null
        editName = ""
        editIconKey = FolderPreferencesRepository.ICON_KEYS.first()
        editColorHex = FolderPreferencesRepository.COLOR_PRESETS.first().hex
        editMakeDefault = folders.isEmpty()
        confirmingDelete = false
        showEditorSheet = true
    }

    val openEditFolderSheet: (CustomFolder) -> Unit = { folder ->
        editingId = folder.id
        editName = folder.name
        editIconKey = folder.iconKey
        editColorHex = folder.colorHex
        editMakeDefault = folder.isDefault
        confirmingDelete = false
        showEditorSheet = true
    }

    if (showExportDialog) {
        BackupExportDialog(
            onDismiss = { showExportDialog = false },
            onExportPlain = {
                showExportDialog = false
                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                exportBackupLauncher.launch("snaptask_backup_$stamp.zip")
            },
            onExportProtected = { password ->
                showExportDialog = false
                pendingExportPassword = password
                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                exportProtectedBackupLauncher.launch("snaptask_backup_$stamp.snaptask")
            }
        )
    }

    val listState = rememberLazyListState()
    val backdropInvalidator = LocalBackdropInvalidator.current
    LaunchedEffect(listState, backdropInvalidator) {
        val invalidate = backdropInvalidator ?: return@LaunchedEffect
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.collect {
            invalidate()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter)
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 136.dp)
        ) {
            item(key = "folders_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Thư mục",
                        color = colors.text,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.8).sp,
                        modifier = Modifier.semantics { heading() }
                    )

                    val createFolderInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .width(116.dp)
                            .height(38.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                tone = GlassTone.Accent,
                                interactionSource = createFolderInteraction,
                                pressedScale = 0.94f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = createFolderInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = openNewFolderSheet
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+ Tạo mới",
                            color = colors.onFlash,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            item(key = "smart_folders_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "THƯ MỤC THÔNG MINH (TỰ ĐỘNG GOM)",
                        color = colors.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(24.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(colors.urgentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = SnapTaskIcons.Clock,
                                    contentDescription = null,
                                    tint = colors.urgent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Gấp & Trễ hạn",
                                    color = colors.text,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "$urgentCount việc đang cần chú ý",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            SnapSwitch(
                                checked = smartUrgentEnabled,
                                onCheckedChange = onToggleSmartUrgent,
                                contentDescription = "Bật thư mục thông minh Gấp & Trễ hạn"
                            )
                        }

                        HorizontalDivider(color = colors.border, thickness = 1.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(colors.elevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = SnapTaskIcons.CompareArrows,
                                    contentDescription = null,
                                    tint = colors.text,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Đủ ảnh Trước / Sau",
                                    color = colors.text,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "$proofCount cặp ảnh đã hoàn thành",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            SnapSwitch(
                                checked = smartProofEnabled,
                                onCheckedChange = onToggleSmartProof,
                                contentDescription = "Bật thư mục thông minh Trước / Sau"
                            )
                        }
                    }
                }
            }

            item(key = "custom_folders_title") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "THƯ MỤC CỦA TÔI · ${folders.size}",
                        color = colors.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "Mũi tên để đổi thứ tự",
                        color = colors.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            itemsIndexed(folders, key = { _, f -> f.id }) { idx, folder ->
                val folderTasks = remember(tasks, folder.name) {
                    tasks.filter { it.folderName.equals(folder.name, ignoreCase = true) }
                }
                val openInFolder = remember(folderTasks) {
                    folderTasks.count { !it.isCompleted }
                }

                Row(
                    modifier = Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.size(46.dp)) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .align(Alignment.BottomStart)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.elevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = SnapTaskIcons.folderIconByKey(folder.iconKey),
                                contentDescription = null,
                                tint = colors.text,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .background(Color(folder.colorHex))
                                .border(1.5.dp, colors.surface, CircleShape)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = folder.name,
                                color = colors.text,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (folder.isDefault) {
                                Box(
                                    modifier = Modifier
                                        .height(20.dp)
                                        .clip(CircleShape)
                                        .background(colors.flash)
                                        .padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Mặc định",
                                        color = colors.onFlash,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${folderTasks.size} việc · $openInFolder cần làm",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SquareIconButton(
                            icon = SnapTaskIcons.ChevronUp,
                            contentDescription = "Chuyển lên",
                            onClick = { onMoveFolder(idx, -1) },
                            size = 34.dp,
                            iconSize = 15.dp,
                            enabled = idx > 0,
                            enforceMinTouchTarget = false
                        )
                        SquareIconButton(
                            icon = SnapTaskIcons.ChevronDown,
                            contentDescription = "Chuyển xuống",
                            onClick = { onMoveFolder(idx, 1) },
                            size = 34.dp,
                            iconSize = 15.dp,
                            enabled = idx < folders.lastIndex,
                            enforceMinTouchTarget = false
                        )
                        val editFolderInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(34.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(11.dp),
                                    tone = GlassTone.Neutral,
                                    interactionSource = editFolderInteraction,
                                    pressedScale = 0.93f,
                                    useBackdrop = false
                                )
                                .clickable(
                                    interactionSource = editFolderInteraction,
                                    indication = null,
                                    role = Role.Button
                                ) { openEditFolderSheet(folder) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Sửa",
                                color = colors.text,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item(key = "add_folder_dashed") {
                val addFolderInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .height(50.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(18.dp),
                            tone = GlassTone.Neutral,
                            interactionSource = addFolderInteraction,
                            pressedScale = 0.96f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = addFolderInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = openNewFolderSheet
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = SnapTaskIcons.Plus,
                            contentDescription = null,
                            tint = colors.text,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Thêm thư mục mới",
                            color = colors.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item(key = "storage_cache_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 6.dp)
                ) {
                    Text(
                        text = "LƯU TRỮ & BỘ NHỚ ĐỆM",
                        color = colors.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(24.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Ảnh nhiệm vụ",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = storageStats.first,
                                    color = colors.text,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(30.dp)
                                    .background(colors.border)
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Bộ nhớ đệm",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = storageStats.second,
                                    color = colors.text,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        HorizontalDivider(color = colors.border, thickness = 1.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Xóa file tạm và cache ảnh, giữ nguyên toàn bộ ảnh công việc.",
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                modifier = Modifier.weight(1f)
                            )

                            val cleanCacheInteraction = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .liquidGlass(
                                        shape = CircleShape,
                                        tone = GlassTone.Neutral,
                                        interactionSource = cleanCacheInteraction,
                                        pressedScale = 0.94f,
                                        enabled = !isClearingCache,
                                        useBackdrop = false
                                    )
                                    .clickable(
                                        interactionSource = cleanCacheInteraction,
                                        indication = null,
                                        enabled = !isClearingCache,
                                        role = Role.Button
                                    ) {
                                        isClearingCache = true
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                runCatching { FileUtils.clearImageAndTempCache(context) }
                                            }
                                            runCatching { Coil.imageLoader(context).memoryCache?.clear() }
                                            cacheRefreshKey++
                                            isClearingCache = false
                                            Toast.makeText(
                                                context,
                                                "Đã dọn bộ nhớ đệm ảnh!",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = SnapTaskIcons.Trash,
                                    contentDescription = null,
                                    tint = colors.text,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Dọn bộ nhớ đệm",
                                    color = colors.text,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            if (onExportBackup != null || onImportBackup != null) {
                item(key = "backup_restore_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 6.dp)
                    ) {
                        Text(
                            text = "SAO LƯU & KHÔI PHỤC CỤC BỘ",
                            color = colors.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(24.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Đóng gói toàn bộ công việc, thư mục và ảnh Trước / Sau thành 1 tệp lưu hoàn toàn trên máy của bạn. Có thể đặt mật khẩu để mã hóa tệp.",
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                lineHeight = 18.sp
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (onExportBackup != null) {
                                    val exportInteraction = remember { MutableInteractionSource() }
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .liquidGlass(
                                                shape = CircleShape,
                                                tone = GlassTone.Accent,
                                                interactionSource = exportInteraction,
                                                pressedScale = 0.95f,
                                                useBackdrop = false
                                            )
                                            .clickable(
                                                interactionSource = exportInteraction,
                                                indication = null,
                                                role = Role.Button
                                            ) {
                                                showExportDialog = true
                                            }
                                            .padding(horizontal = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = SnapTaskIcons.ShareUp,
                                            contentDescription = null,
                                            tint = colors.onFlash,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Sao lưu",
                                            color = colors.onFlash,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1
                                        )
                                    }
                                }

                                if (onImportBackup != null) {
                                    val importInteraction = remember { MutableInteractionSource() }
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .liquidGlass(
                                                shape = CircleShape,
                                                tone = GlassTone.Neutral,
                                                interactionSource = importInteraction,
                                                pressedScale = 0.95f,
                                                useBackdrop = false
                                            )
                                            .clickable(
                                                interactionSource = importInteraction,
                                                indication = null,
                                                role = Role.Button
                                            ) {
                                                importBackupLauncher.launch(
                                                    arrayOf("application/zip", "application/octet-stream", "*/*")
                                                )
                                            }
                                            .padding(horizontal = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = SnapTaskIcons.Download,
                                            contentDescription = null,
                                            tint = colors.text,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Khôi phục",
                                            color = colors.text,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val crashText = lastCrashReport
            if (!crashText.isNullOrBlank()) {
                item(key = "crash_diagnostic_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 6.dp)
                    ) {
                        Text(
                            text = "NHẬT KÝ SỰ CỐ GẦN NHẤT",
                            color = colors.urgent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.urgent.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = crashText,
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                maxLines = 8,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val copyCrashInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .liquidGlass(
                                            shape = CircleShape,
                                            tone = GlassTone.Urgent,
                                            interactionSource = copyCrashInteraction,
                                            pressedScale = 0.95f,
                                            useBackdrop = false
                                        )
                                        .clickable(
                                            interactionSource = copyCrashInteraction,
                                            indication = null,
                                            role = Role.Button
                                        ) {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("SnapTask Crash", crashText))
                                            Toast.makeText(context, "Đã sao chép nhật ký lỗi", Toast.LENGTH_SHORT).show()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Sao chép lỗi",
                                        color = colors.urgent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }

                                val clearCrashInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .liquidGlass(
                                            shape = CircleShape,
                                            tone = GlassTone.Neutral,
                                            interactionSource = clearCrashInteraction,
                                            pressedScale = 0.95f,
                                            useBackdrop = false
                                        )
                                        .clickable(
                                            interactionSource = clearCrashInteraction,
                                            indication = null,
                                            role = Role.Button
                                        ) {
                                            scope.launch {
                                                withContext(Dispatchers.IO) {
                                                    CrashLogStore.clearLastReport(context)
                                                }
                                                lastCrashReport = null
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Xóa nhật ký",
                                        color = colors.text,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditorSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEditorSheet = false },
            sheetState = sheetState,
            containerColor = colors.surface,
            scrimColor = Color(0x99000000),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (editingId == null) "Thư mục mới" else "Chỉnh sửa thư mục",
                        color = colors.text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    RoundIconButton(
                        icon = SnapTaskIcons.Close,
                        contentDescription = "Đóng",
                        onClick = { showEditorSheet = false },
                        size = 36.dp,
                        iconSize = 18.dp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.bg)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Xem trước nhãn",
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Box(
                        modifier = Modifier
                            .width(152.dp)
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(colors.elevated)
                            .border(1.dp, colors.border, CircleShape)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(editColorHex))
                            )
                            Icon(
                                imageVector = SnapTaskIcons.folderIconByKey(editIconKey),
                                contentDescription = null,
                                tint = colors.text,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = editName.trim().ifBlank { "Thư mục mới" },
                                color = colors.text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "TÊN THƯ MỤC",
                    color = colors.textMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = editName,
                    onValueChange = { if (it.length <= 22) editName = it },
                    placeholder = {
                        Text(
                            text = "Ví dụ: Góc học tập",
                            color = colors.textMuted,
                            fontSize = 15.sp
                        )
                    },
                    textStyle = TextStyle(
                        color = colors.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.text,
                        unfocusedTextColor = colors.text,
                        focusedContainerColor = colors.elevated,
                        unfocusedContainerColor = colors.elevated,
                        focusedBorderColor = colors.text,
                        unfocusedBorderColor = colors.border
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "BIỂU TƯỢNG",
                    color = colors.textMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FolderPreferencesRepository.ICON_KEYS.chunked(4).forEach { rowKeys ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowKeys.forEach { key ->
                                val selected = key == editIconKey
                                val iconInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .liquidGlass(
                                            shape = RoundedCornerShape(12.dp),
                                            tone = if (selected) GlassTone.Selected else GlassTone.Neutral,
                                            interactionSource = iconInteraction,
                                            pressedScale = 0.93f,
                                            useBackdrop = false
                                        )
                                        .clickable(
                                            interactionSource = iconInteraction,
                                            indication = null,
                                            role = Role.RadioButton
                                        ) { editIconKey = key },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = SnapTaskIcons.folderIconByKey(key),
                                        contentDescription = key,
                                        tint = if (selected) (if (colors.isDark) Color(0xFFFFD8CF) else colors.flash) else colors.text,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "MÀU NHẬN DIỆN",
                    color = colors.textMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FolderPreferencesRepository.COLOR_PRESETS.forEach { preset ->
                        val selected = preset.hex == editColorHex
                        val colorInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .pressScale(colorInteraction, pressedScale = 0.92f)
                                .clip(CircleShape)
                                .background(Color(preset.hex))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) colors.text else colors.border,
                                    shape = CircleShape
                                )
                                .clickable(
                                    interactionSource = colorInteraction,
                                    indication = null,
                                    role = Role.RadioButton,
                                    onClickLabel = preset.label
                                ) { editColorHex = preset.hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFFFDF9))
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.elevated)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mặc định khi mở Camera",
                            color = colors.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Gắn sẵn nhãn này cho ảnh việc mới",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    SnapSwitch(
                        checked = editMakeDefault,
                        onCheckedChange = { editMakeDefault = it },
                        contentDescription = "Đặt làm thư mục mặc định"
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                if (confirmingDelete && editingId != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.urgentSoft)
                            .border(1.dp, colors.urgent, RoundedCornerShape(18.dp))
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Xóa thư mục này?",
                            color = colors.urgent,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Các việc bên trong sẽ chuyển sang \"${FolderPreferencesRepository.UNASSIGNED_FOLDER_NAME}\", không mất ảnh hay lịch nhắc.",
                            color = colors.text,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val keepInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .liquidGlass(
                                        shape = CircleShape,
                                        tone = GlassTone.Neutral,
                                        interactionSource = keepInteraction,
                                        pressedScale = 0.95f,
                                        useBackdrop = false
                                    )
                                    .clickable(
                                        interactionSource = keepInteraction,
                                        indication = null,
                                        role = Role.Button
                                    ) { confirmingDelete = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Giữ lại",
                                    color = colors.text,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            val confirmDelInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .liquidGlass(
                                        shape = CircleShape,
                                        tone = GlassTone.Urgent,
                                        interactionSource = confirmDelInteraction,
                                        pressedScale = 0.95f,
                                        useBackdrop = false
                                    )
                                    .clickable(
                                        interactionSource = confirmDelInteraction,
                                        indication = null,
                                        role = Role.Button
                                    ) {
                                        val idToRemove = editingId
                                        showEditorSheet = false
                                        if (idToRemove != null) {
                                            onDeleteFolder(idToRemove)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Xác nhận xóa",
                                    color = colors.urgent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (editingId != null && folders.size > 1) {
                            val deleteBtnInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .width(104.dp)
                                    .height(48.dp)
                                    .liquidGlass(
                                        shape = CircleShape,
                                        tone = GlassTone.Urgent,
                                        interactionSource = deleteBtnInteraction,
                                        pressedScale = 0.95f,
                                        useBackdrop = false
                                    )
                                    .clickable(
                                        interactionSource = deleteBtnInteraction,
                                        indication = null,
                                        role = Role.Button
                                    ) { confirmingDelete = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Xóa",
                                    color = colors.urgent,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        val saveFolderInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    tone = GlassTone.Accent,
                                    interactionSource = saveFolderInteraction,
                                    pressedScale = 0.95f,
                                    useBackdrop = false
                                )
                                .clickable(
                                    interactionSource = saveFolderInteraction,
                                    indication = null,
                                    role = Role.Button
                                ) {
                                    onSaveFolder(
                                        editingId,
                                        editName,
                                        editIconKey,
                                        editColorHex,
                                        editMakeDefault
                                    )
                                    showEditorSheet = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Lưu thư mục",
                                color = colors.onFlash,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}
