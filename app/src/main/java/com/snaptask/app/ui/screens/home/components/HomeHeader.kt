package com.snaptask.app.ui.screens.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.snaptask.app.R
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.RoundIconButton
import com.snaptask.app.ui.components.SnapDateHelper
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.components.pressScale
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors

@Composable
fun HomeHeader(
    nowMillis: Long,
    isDarkTheme: Boolean,
    isSearchOpen: Boolean,
    onToggleSearch: () -> Unit,
    onOpenCalendar: (Long) -> Unit,
    onToggleTheme: () -> Unit,
    onOpenRecap: () -> Unit,
    modifier: Modifier = Modifier,
    doneTodayCount: Int = 0,
    totalTodayCount: Int = 0,
    currentStreakDays: Int = 0
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    val streakInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            val dateInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .pressScale(dateInteraction, pressedScale = 0.95f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        interactionSource = dateInteraction,
                        indication = null,
                        role = Role.Button
                    ) { onOpenCalendar(nowMillis) }
                    .padding(vertical = 2.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = SnapDateHelper.formatLocalizedDate(context, nowMillis),
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = SnapTaskIcons.ChevronRight,
                    contentDescription = stringResource(R.string.home_open_calendar),
                    tint = colors.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.home_title_today),
                    color = colors.text,
                    fontSize = 26.sp,
                    lineHeight = 31.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.6).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .semantics { heading() }
                )
                if (totalTodayCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accentSoft)
                            .padding(horizontal = 8.dp, vertical = 2.5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$doneTodayCount/$totalTodayCount",
                            color = if (colors.isDark) Color(0xFFFFD8CF) else colors.flash,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val activeAccentColor = if (colors.isDark) Color(0xFFFFD8CF) else colors.flash
            RoundIconButton(
                icon = if (isSearchOpen) SnapTaskIcons.Close else SnapTaskIcons.Search,
                contentDescription = stringResource(
                    if (isSearchOpen) R.string.home_close_search else R.string.home_search_tasks
                ),
                onClick = onToggleSearch,
                size = 40.dp,
                iconSize = 16.dp,
                tone = if (isSearchOpen) GlassTone.Selected else GlassTone.Neutral,
                contentColor = if (isSearchOpen) activeAccentColor else colors.text,
                enforceMinTouchTarget = false
            )

            RoundIconButton(
                icon = if (isDarkTheme) SnapTaskIcons.Sun else SnapTaskIcons.Moon,
                contentDescription = stringResource(R.string.home_toggle_theme),
                onClick = onToggleTheme,
                size = 40.dp,
                iconSize = 17.dp,
                enforceMinTouchTarget = false
            )

            // Liquid Glass Streak / Recap pill matching the approved preview
            val recapLabel = stringResource(R.string.home_weekly_recap)
            Box(
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .widthIn(min = 38.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        tone = GlassTone.Neutral,
                        interactionSource = streakInteraction,
                        pressedScale = 0.93f,
                        useBackdrop = false
                    )
                    .clickable(
                        interactionSource = streakInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = recapLabel,
                        onClick = onOpenRecap
                    )
                    .padding(horizontal = if (currentStreakDays > 0) 11.dp else 0.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = SnapTaskIcons.Flame,
                        contentDescription = recapLabel,
                        tint = if (currentStreakDays > 0) colors.flash else colors.text,
                        modifier = Modifier.size(17.dp)
                    )
                    if (currentStreakDays > 0) {
                        Text(
                            text = currentStreakDays.toString(),
                            color = colors.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
