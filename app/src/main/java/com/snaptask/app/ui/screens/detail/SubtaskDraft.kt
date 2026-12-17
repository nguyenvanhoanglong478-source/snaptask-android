package com.snaptask.app.ui.screens.detail

import com.snaptask.app.domain.model.SubTask
import java.util.UUID

/**
 * Gom ô "thêm bước" đang gõ dở vào danh sách bước trước khi lưu, để chữ chưa bấm "+" không bị mất.
 * Chữ rỗng hoặc chỉ có khoảng trắng thì không tạo bước rỗng.
 */
fun mergePendingSubtask(
    subtasks: List<SubTask>,
    pendingText: String,
    newId: () -> String = { UUID.randomUUID().toString() }
): List<SubTask> {
    val trimmed = pendingText.trim()
    if (trimmed.isEmpty()) return subtasks
    return subtasks + SubTask(id = newId(), title = trimmed, isDone = false)
}
