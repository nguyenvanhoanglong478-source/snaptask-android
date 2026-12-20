package com.snaptask.app.domain.model

import androidx.annotation.StringRes
import com.snaptask.app.R

enum class TaskPriority(
    val label: String,
    @StringRes val labelRes: Int
) {
    LOW("Thấp", R.string.priority_low_title),
    MEDIUM("Vừa", R.string.priority_medium_title),
    HIGH("Gấp", R.string.priority_high_title);
}
