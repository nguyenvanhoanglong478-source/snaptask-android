package com.snaptask.app.data.preferences

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.snaptask.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

@Immutable
data class CustomFolder(
    val id: String,
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean
)

enum class RepeatCadence(
    val key: String,
    val chipLabel: String,
    val badgeLabel: String,
    @StringRes val chipLabelRes: Int,
    @StringRes val badgeLabelRes: Int
) {
    NONE("NONE", "Lặp lại", "", R.string.repeat_none, 0),
    DAILY("DAILY", "Hằng ngày", "Hằng ngày", R.string.repeat_daily, R.string.repeat_daily),
    WEEKDAYS("WEEKDAYS", "T2 - T6", "Ngày làm việc", R.string.repeat_weekdays, R.string.repeat_weekdays_badge),
    EVERY_3_DAYS("EVERY_3_DAYS", "3 ngày", "Mỗi 3 ngày", R.string.repeat_every_3_days, R.string.repeat_every_3_days_badge),
    WEEKLY("WEEKLY", "Hằng tuần", "Hằng tuần", R.string.repeat_weekly, R.string.repeat_weekly),
    MONTHLY("MONTHLY", "Hằng tháng", "Hằng tháng", R.string.repeat_monthly, R.string.repeat_monthly);

    fun next(): RepeatCadence = when (this) {
        NONE -> DAILY
        DAILY -> WEEKDAYS
        WEEKDAYS -> EVERY_3_DAYS
        EVERY_3_DAYS -> WEEKLY
        WEEKLY -> MONTHLY
        MONTHLY -> NONE
    }

    fun toTaskTag(): String = if (this == NONE) "PERSONAL" else "REPEAT_${key}"

    companion object {
        fun fromKeyOrTag(value: String?): RepeatCadence {
            if (value.isNullOrBlank()) return NONE
            val cleaned = value.trim().uppercase(Locale.ROOT).removePrefix("REPEAT_")
            return entries.firstOrNull { it.key.equals(cleaned, ignoreCase = true) } ?: NONE
        }
    }
}

@Immutable
data class FolderColorPreset(
    val hex: Long,
    val label: String,
    @StringRes val labelRes: Int = 0
)

@Immutable
data class FolderConfig(
    val folders: List<CustomFolder>,
    val smartUrgentEnabled: Boolean,
    val smartProofEnabled: Boolean,
    val repeatByTaskId: Map<Long, RepeatCadence>,
    val lastBackupAtMillis: Long = 0L,
    val backupReminderDismissedAtMillis: Long = 0L
)

/** Kết quả lưu thư mục: tên cũ (nếu đổi tên), tên mới, và cờ báo bị chặn vì trùng tên thư mục khác. */
data class SaveFolderResult(
    val oldNameIfRenamed: String?,
    val newName: String,
    val rejectedDuplicate: Boolean = false
)

// Persists custom folders, smart folder switches, and repeat cadence without altering Room schema v3.
class FolderPreferencesRepository(context: Context) {

    companion object {
        const val UNASSIGNED_FOLDER_NAME = "Không thư mục"

        val ICON_KEYS = listOf("home", "brief", "heart", "wrench", "cart", "leaf", "book", "bike")

        val COLOR_PRESETS = listOf(
            FolderColorPreset(0xFFCC321B, "Đỏ son", R.string.color_vermilion),
            FolderColorPreset(0xFF1E6B4B, "Xanh rêu", R.string.color_moss),
            FolderColorPreset(0xFFC97A16, "Hổ phách", R.string.color_amber),
            FolderColorPreset(0xFF2E5EA8, "Lam mực", R.string.color_cobalt),
            FolderColorPreset(0xFF8B3A62, "Mận đất", R.string.color_plum),
            FolderColorPreset(0xFF5A554D, "Mực đá", R.string.color_slate)
        )

        private const val PREFS_NAME = "snaptask_snappop_prefs"
        private const val KEY_FOLDERS_JSON = "custom_folders_json"
        private const val KEY_SMART_URGENT = "smart_urgent_enabled"
        private const val KEY_SMART_PROOF = "smart_proof_enabled"
        private const val KEY_REPEAT_JSON = "task_repeat_json"
        private const val KEY_LAST_BACKUP_AT = "last_backup_at_millis"
        private const val KEY_BACKUP_REMINDER_DISMISSED_AT = "backup_reminder_dismissed_at_millis"
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _configFlow = MutableStateFlow(loadFromDisk())
    val configFlow: StateFlow<FolderConfig> = _configFlow.asStateFlow()

    private fun defaultSeedFolders(): List<CustomFolder> = listOf(
        CustomFolder(id = "nha", name = "Nhà", iconKey = "home", colorHex = 0xFFCC321B, isDefault = true),
        CustomFolder(id = "congviec", name = "Công việc", iconKey = "brief", colorHex = 0xFF2E5EA8, isDefault = false),
        CustomFolder(id = "canhan", name = "Cá nhân", iconKey = "leaf", colorHex = 0xFF1E6B4B, isDefault = false),
        CustomFolder(id = "giadinh", name = "Gia đình", iconKey = "heart", colorHex = 0xFFC97A16, isDefault = false)
    )

    private fun loadFromDisk(): FolderConfig {
        val rawFolders = prefs.getString(KEY_FOLDERS_JSON, null)
        val folders = if (rawFolders == null) {
            val seed = defaultSeedFolders()
            persistFolders(seed)
            seed
        } else {
            runCatching {
                val arr = JSONArray(rawFolders.trim())
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val rawId = if (obj.isNull("id")) "" else obj.optString("id", "")
                        val rawName = if (obj.isNull("name")) "" else obj.optString("name", "")
                        val rawIcon = if (obj.isNull("iconKey")) "" else obj.optString("iconKey", "")
                        add(
                            CustomFolder(
                                id = rawId.ifBlank { "f_$i" },
                                name = rawName.trim().ifBlank { "Thư mục" },
                                iconKey = rawIcon.ifBlank { "home" },
                                colorHex = obj.optLong("colorHex", 0xFFCC321B),
                                isDefault = obj.optBoolean("isDefault", false)
                            )
                        )
                    }
                }
            }.getOrElse { defaultSeedFolders() }
        }

        val rawRepeat = prefs.getString(KEY_REPEAT_JSON, "{}") ?: "{}"
        val repeatMap = runCatching {
            val obj = JSONObject(rawRepeat.ifBlank { "{}" })
            val map = mutableMapOf<Long, RepeatCadence>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (obj.isNull(k)) continue
                val taskId = k.toLongOrNull() ?: continue
                val cadence = RepeatCadence.fromKeyOrTag(obj.optString(k, ""))
                if (cadence != RepeatCadence.NONE) {
                    map[taskId] = cadence
                }
            }
            map.toMap()
        }.getOrElse { emptyMap() }

        return FolderConfig(
            folders = ensureSingleDefault(folders),
            smartUrgentEnabled = prefs.getBoolean(KEY_SMART_URGENT, true),
            smartProofEnabled = prefs.getBoolean(KEY_SMART_PROOF, true),
            lastBackupAtMillis = prefs.getLong(KEY_LAST_BACKUP_AT, 0L),
            backupReminderDismissedAtMillis = prefs.getLong(KEY_BACKUP_REMINDER_DISMISSED_AT, 0L),
            repeatByTaskId = repeatMap
        )
    }

    private fun ensureSingleDefault(list: List<CustomFolder>): List<CustomFolder> {
        if (list.isEmpty()) return list
        val firstDefIdx = list.indexOfFirst { it.isDefault }.let { if (it >= 0) it else 0 }
        return list.mapIndexed { idx, f -> f.copy(isDefault = idx == firstDefIdx) }
    }

    private fun persistFolders(list: List<CustomFolder>) {
        val arr = JSONArray()
        list.forEach { f ->
            arr.put(
                JSONObject().apply {
                    put("id", f.id)
                    put("name", f.name)
                    put("iconKey", f.iconKey)
                    put("colorHex", f.colorHex)
                    put("isDefault", f.isDefault)
                }
            )
        }
        prefs.edit().putString(KEY_FOLDERS_JSON, arr.toString()).apply()
    }

    private fun persistRepeats(map: Map<Long, RepeatCadence>) {
        val obj = JSONObject()
        map.forEach { (id, cadence) ->
            if (cadence != RepeatCadence.NONE) {
                obj.put(id.toString(), cadence.key)
            }
        }
        prefs.edit().putString(KEY_REPEAT_JSON, obj.toString()).apply()
    }

    /** Ghi nhận xuất sao lưu thành công; đồng thời xóa mốc "Để sau". */
    @Synchronized
    fun recordBackupSuccess(nowMillis: Long) {
        prefs.edit()
            .putLong(KEY_LAST_BACKUP_AT, nowMillis)
            .putLong(KEY_BACKUP_REMINDER_DISMISSED_AT, 0L)
            .apply()
        _configFlow.value = _configFlow.value.copy(
            lastBackupAtMillis = nowMillis,
            backupReminderDismissedAtMillis = 0L
        )
    }

    /** "Để sau": ẩn banner nhắc sao lưu trong 7 ngày. */
    @Synchronized
    fun dismissBackupReminder(nowMillis: Long) {
        prefs.edit().putLong(KEY_BACKUP_REMINDER_DISMISSED_AT, nowMillis).apply()
        _configFlow.value = _configFlow.value.copy(backupReminderDismissedAtMillis = nowMillis)
    }

    @Synchronized
    fun setSmartUrgentEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SMART_URGENT, enabled).apply()
        _configFlow.value = _configFlow.value.copy(smartUrgentEnabled = enabled)
    }

    @Synchronized
    fun setSmartProofEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SMART_PROOF, enabled).apply()
        _configFlow.value = _configFlow.value.copy(smartProofEnabled = enabled)
    }

    @Synchronized
    fun moveFolder(index: Int, delta: Int) {
        val current = _configFlow.value.folders.toMutableList()
        val target = index + delta
        if (index !in current.indices || target !in current.indices) return
        val tmp = current[index]
        current[index] = current[target]
        current[target] = tmp
        persistFolders(current)
        _configFlow.value = _configFlow.value.copy(folders = current)
    }

    @Synchronized
    fun saveFolder(
        editingId: String?,
        rawName: String,
        iconKey: String,
        colorHex: Long,
        makeDefault: Boolean
    ): SaveFolderResult {
        val cleanName = rawName.trim().ifBlank { "Thư mục mới" }
        val cleanIcon = iconKey.ifBlank { ICON_KEYS.first() }
        val current = _configFlow.value.folders.toMutableList()
        var oldNameIfRenamed: String? = null

        // Không cho đổi tên trùng với thư mục khác (so khớp tiếng Việt không phân biệt hoa/thường).
        if (editingId != null &&
            current.any { it.id != editingId && FolderNames.same(it.name, cleanName) }
        ) {
            return SaveFolderResult(null, cleanName, rejectedDuplicate = true)
        }

        val cleared = if (makeDefault) {
            current.map { it.copy(isDefault = false) }.toMutableList()
        } else current

        if (editingId != null) {
            val idx = cleared.indexOfFirst { it.id == editingId }
            if (idx >= 0) {
                val prev = cleared[idx]
                if (prev.name != cleanName) {
                    oldNameIfRenamed = prev.name
                }
                cleared[idx] = prev.copy(
                    name = cleanName,
                    iconKey = cleanIcon,
                    colorHex = colorHex,
                    isDefault = makeDefault || prev.isDefault
                )
            }
        } else {
            val existingSameName = cleared.indexOfFirst { FolderNames.same(it.name, cleanName) }
            if (existingSameName >= 0) {
                val prev = cleared[existingSameName]
                cleared[existingSameName] = prev.copy(
                    iconKey = cleanIcon,
                    colorHex = colorHex,
                    isDefault = makeDefault || prev.isDefault
                )
            } else {
                cleared.add(
                    CustomFolder(
                        id = "f_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
                        name = cleanName,
                        iconKey = cleanIcon,
                        colorHex = colorHex,
                        isDefault = makeDefault || cleared.isEmpty()
                    )
                )
            }
        }

        val normalized = ensureSingleDefault(cleared)
        persistFolders(normalized)
        _configFlow.value = _configFlow.value.copy(folders = normalized)
        return SaveFolderResult(oldNameIfRenamed, cleanName)
    }

    @Synchronized
    fun deleteFolder(id: String): String? {
        val current = _configFlow.value.folders
        val target = current.firstOrNull { it.id == id } ?: return null
        val remaining = ensureSingleDefault(current.filterNot { it.id == id })
        persistFolders(remaining)
        _configFlow.value = _configFlow.value.copy(folders = remaining)
        // Tasks belong to folders by name: if another folder still has this name, leave them there.
        return target.name.takeIf { name -> remaining.none { FolderNames.same(it.name, name) } }
    }

    @Synchronized
    fun syncDiscoveredFolders(taskFolderNames: List<String>) {
        val current = _configFlow.value.folders.toMutableList()
        var changed = false
        for (raw in taskFolderNames) {
            val name = raw.trim()
            if (name.isBlank() || name.equals(UNASSIGNED_FOLDER_NAME, ignoreCase = true)) continue
            if (current.none { FolderNames.same(it.name, name) }) {
                val color = COLOR_PRESETS[current.size % COLOR_PRESETS.size].hex
                val icon = ICON_KEYS[current.size % ICON_KEYS.size]
                current.add(
                    CustomFolder(
                        id = "disc_${name.lowercase(Locale.ROOT).hashCode()}",
                        name = name,
                        iconKey = icon,
                        colorHex = color,
                        isDefault = current.isEmpty()
                    )
                )
                changed = true
            }
        }
        if (changed) {
            val normalized = ensureSingleDefault(current)
            persistFolders(normalized)
            _configFlow.value = _configFlow.value.copy(folders = normalized)
        }
    }

    @Synchronized
    fun setTaskRepeat(taskId: Long, cadence: RepeatCadence) {
        if (taskId <= 0L) return
        val next = _configFlow.value.repeatByTaskId.toMutableMap()
        if (cadence == RepeatCadence.NONE) {
            next.remove(taskId)
        } else {
            next[taskId] = cadence
        }
        persistRepeats(next)
        _configFlow.value = _configFlow.value.copy(repeatByTaskId = next)
    }

    /** Ghi nhiều chu kỳ lặp trong một lần persist (dùng khi khôi phục sao lưu). */
    @Synchronized
    fun setTaskRepeats(repeats: Map<Long, RepeatCadence>) {
        val valid = repeats.filter { (id, cadence) -> id > 0L && cadence != RepeatCadence.NONE }
        if (valid.isEmpty()) return
        val next = _configFlow.value.repeatByTaskId.toMutableMap().apply { putAll(valid) }
        persistRepeats(next)
        _configFlow.value = _configFlow.value.copy(repeatByTaskId = next)
    }

    @Synchronized
    fun removeTaskRepeat(taskId: Long) {
        if (taskId <= 0L) return
        val current = _configFlow.value.repeatByTaskId
        if (!current.containsKey(taskId)) return
        val next = current.toMutableMap().apply { remove(taskId) }
        persistRepeats(next)
        _configFlow.value = _configFlow.value.copy(repeatByTaskId = next)
    }

    @Synchronized
    fun getTaskRepeat(taskId: Long): RepeatCadence {
        if (taskId <= 0L) return RepeatCadence.NONE
        return _configFlow.value.repeatByTaskId[taskId] ?: RepeatCadence.NONE
    }

    @Synchronized
    fun mergeImportedFolders(imported: List<CustomFolder>): Int {
        if (imported.isEmpty()) return 0
        val current = _configFlow.value.folders.toMutableList()
        var added = 0
        for (folder in imported) {
            val cleanName = folder.name.trim()
            if (cleanName.isBlank() || cleanName.equals(UNASSIGNED_FOLDER_NAME, ignoreCase = true)) continue
            if (current.none { FolderNames.same(it.name, cleanName) }) {
                current.add(
                    CustomFolder(
                        id = folder.id.ifBlank { "imp_${UUID.randomUUID().toString().take(8)}" },
                        name = cleanName,
                        iconKey = folder.iconKey.ifBlank { ICON_KEYS.first() },
                        colorHex = folder.colorHex,
                        isDefault = false
                    )
                )
                added++
            }
        }
        if (added > 0) {
            val normalized = ensureSingleDefault(current)
            persistFolders(normalized)
            _configFlow.value = _configFlow.value.copy(folders = normalized)
        }
        return added
    }
}
