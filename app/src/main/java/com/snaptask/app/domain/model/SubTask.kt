package com.snaptask.app.domain.model

import androidx.compose.runtime.Immutable
import java.util.UUID

@Immutable
data class SubTask(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val isDone: Boolean = false
)
