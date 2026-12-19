package com.snaptask.app.ui.screens.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.snaptask.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors

@Composable
fun FeedEmptyCard(
    isFirstRun: Boolean,
    filterKey: String,
    onClearFilter: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenQuickNote: () -> Unit,
    modifier: Modifier = Modifier,
    searchQuery: String = ""
) {
    val colors = MaterialTheme.snapColors
    val hasSearch = searchQuery.isNotBlank()
    val isFilteredEmpty = hasSearch || (!isFirstRun && filterKey != "all")
    val emptyIcon = when {
        hasSearch -> SnapTaskIcons.Search
        filterKey == "done" -> SnapTaskIcons.Check
        filterKey == "urgent" -> SnapTaskIcons.Clock
        filterKey == "proof" -> SnapTaskIcons.CompareArrows
        filterKey.startsWith("folder:") -> SnapTaskIcons.Folder
        else -> SnapTaskIcons.Camera
    }
    val (headline, body) = when {
        hasSearch -> Pair(
            stringResource(R.string.empty_search_title),
            stringResource(R.string.empty_search_body, searchQuery.trim())
        )
        isFirstRun -> Pair(
            stringResource(R.string.empty_first_run_title),
            stringResource(R.string.empty_first_run_body)
        )
        filterKey == "done" -> Pair(
            stringResource(R.string.empty_done_title),
            stringResource(R.string.empty_done_body)
        )
        filterKey == "urgent" -> Pair(
            stringResource(R.string.empty_urgent_title),
            stringResource(R.string.empty_urgent_body)
        )
        filterKey == "proof" -> Pair(
            stringResource(R.string.empty_proof_title),
            stringResource(R.string.empty_proof_body)
        )
        filterKey.startsWith("folder:") -> Pair(
            stringResource(R.string.empty_folder_title),
            stringResource(R.string.empty_folder_body)
        )
        else -> Pair(
            stringResource(R.string.empty_all_done_title),
            stringResource(R.string.empty_all_done_body)
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(22.dp))
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(colors.elevated)
                .border(1.dp, colors.border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = emptyIcon,
                contentDescription = null,
                tint = colors.text,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = headline,
            color = colors.text,
            fontSize = 19.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            color = colors.textSecondary,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val primaryInteraction = remember { MutableInteractionSource() }
            val secondaryInteraction = remember { MutableInteractionSource() }
            if (isFilteredEmpty) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Accent,
                            interactionSource = primaryInteraction,
                            pressedScale = 0.95f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = primaryInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onClearFilter
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_clear_filter),
                        color = colors.onFlash,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Neutral,
                            interactionSource = secondaryInteraction,
                            pressedScale = 0.95f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = secondaryInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onOpenCamera
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_snap_new_task),
                        color = colors.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Accent,
                            interactionSource = primaryInteraction,
                            pressedScale = 0.95f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = primaryInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onOpenCamera
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_snap_new_task),
                        color = colors.onFlash,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Neutral,
                            interactionSource = secondaryInteraction,
                            pressedScale = 0.95f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = secondaryInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onOpenQuickNote
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_quick_note),
                        color = colors.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
