package com.snaptask.app.util

/**
 * Giữ tạm 1 chuỗi bí mật (mật khẩu sao lưu) chỉ trong RAM: không vào SavedStateHandle/Bundle,
 * và [consume] trả về rồi xóa ngay nên chỉ dùng được đúng 1 lần.
 */
class OneShotSecret {
    private var value: String? = null

    @Synchronized
    fun stage(secret: String?) {
        value = secret?.takeIf { it.isNotEmpty() }
    }

    @Synchronized
    fun consume(): String? {
        val current = value
        value = null
        return current
    }
}
