package com.snaptask.app.ui.screens.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.snaptask.app.R
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.RoundIconButton
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors

@Composable
internal fun HomeSelectionTopBar(
    selectedCount: Int,
    allSelected: Boolean,
    onToggleSelectAll: () -> Unit,
    onExitSelection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            RoundIconButton(
                icon = SnapTaskIcons.Close,
                contentDescription = stringResource(R.string.action_cancel),
                onClick = onExitSelection,
                size = 38.dp,
                iconSize = 18.dp
            )
            Text(
                text = pluralStringResource(R.plurals.home_selected_count, selectedCount, selectedCount),
                color = colors.text,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        val selectAllInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .heightIn(min = 38.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Selected,
                    interactionSource = selectAllInteraction,
                    pressedScale = 0.94f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = selectAllInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onToggleSelectAll
                )
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(
                    if (allSelected) R.string.home_clear_selection else R.string.home_select_all
                ),
                color = colors.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun HomeBulkActionBar(
    hasOpenSelected: Boolean,
    onBulkComplete: () -> Unit,
    onOpenMoveFolder: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors
    val barShape = RoundedCornerShape(24.dp)

    Row(
        modifier = modifier
            .widthIn(max = 540.dp)
            .fillMaxWidth()
            .shadow(
                elevation = 14.dp,
                shape = barShape,
                ambientColor = colors.text.copy(alpha = 0.16f),
                spotColor = colors.text.copy(alpha = 0.20f)
            )
            .clip(barShape)
            .background(colors.surface)
            .border(1.dp, colors.border, barShape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val completeInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 42.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = if (hasOpenSelected) GlassTone.Accent else GlassTone.Neutral,
                    interactionSource = completeInteraction,
                    pressedScale = 0.95f,
                    enabled = hasOpenSelected,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = completeInteraction,
                    indication = null,
                    enabled = hasOpenSelected,
                    role = Role.Button,
                    onClick = onBulkComplete
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = SnapTaskIcons.Check,
                contentDescription = null,
                tint = if (hasOpenSelected) colors.onFlash else colors.textMuted,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.action_complete),
                color = if (hasOpenSelected) colors.onFlash else colors.textMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        val moveInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 42.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Neutral,
                    interactionSource = moveInteraction,
                    pressedScale = 0.95f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = moveInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onOpenMoveFolder
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = SnapTaskIcons.Folder,
                contentDescription = null,
                tint = colors.text,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.bulk_move_folder),
                color = colors.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        val deleteInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .weight(0.92f)
                .heightIn(min = 42.dp)
                .liquidGlass(
                    shape = CircleShape,
                    tone = GlassTone.Urgent,
                    interactionSource = deleteInteraction,
                    pressedScale = 0.95f,
                    useBackdrop = false
                )
                .clickable(
                    interactionSource = deleteInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onRequestDelete
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = SnapTaskIcons.Trash,
                contentDescription = null,
                tint = colors.urgent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.action_delete),
                color = colors.urgent,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun HomeBulkDeleteDialog(
    selectedCount: Int,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(colors.bg)
                .border(1.dp, colors.border, RoundedCornerShape(26.dp))
                .padding(20.dp)
        ) {
            Text(
                text = pluralStringResource(R.plurals.bulk_delete_confirm_title, selectedCount, selectedCount),
                color = colors.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.bulk_delete_confirm_body),
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val cancelInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Neutral,
                            interactionSource = cancelInteraction,
                            pressedScale = 0.96f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = cancelInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onDismiss
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colors.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                val deleteInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Urgent,
                            interactionSource = deleteInteraction,
                            pressedScale = 0.96f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = deleteInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onConfirmDelete
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = colors.urgent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}
