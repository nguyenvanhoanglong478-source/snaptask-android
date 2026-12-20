package com.snaptask.app.data.preferences

import android.content.Context
import com.snaptask.app.R
import java.text.Normalizer
import java.util.Locale

/**
 * Một nguồn duy nhất để so khớp tên thư mục: bỏ khoảng trắng đầu/cuối, chuẩn hoá Unicode (NFC)
 * và hạ chữ thường theo tiếng Việt, nên "Đồ án" = "đồ án", "Ăn sáng" = "ăn sáng".
 * (SQLite NOCASE chỉ xử lý A-Z nên việc so khớp được làm ở đây, trong Kotlin.)
 */
object FolderNames {
    private val VI: Locale = Locale.forLanguageTag("vi-VN")

    fun normalize(name: String): String =
        Normalizer.normalize(name.trim(), Normalizer.Form.NFC).lowercase(VI)

    fun same(a: String, b: String): Boolean = normalize(a) == normalize(b)

    fun displayName(canonicalName: String, context: Context): String = when {
        same(canonicalName, "Nhà") -> context.getString(R.string.folder_default_home)
        same(canonicalName, "Công việc") -> context.getString(R.string.folder_default_work)
        same(canonicalName, "Cá nhân") -> context.getString(R.string.folder_default_personal)
        same(canonicalName, "Gia đình") -> context.getString(R.string.folder_default_family)
        same(canonicalName, FolderPreferencesRepository.UNASSIGNED_FOLDER_NAME) ->
            context.getString(R.string.folder_unassigned)
        else -> canonicalName
    }
}
