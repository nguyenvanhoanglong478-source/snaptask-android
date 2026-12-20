package com.snaptask.app.ui.screens.folders

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snaptask.app.R
import com.snaptask.app.data.preferences.AppLanguage
import com.snaptask.app.data.preferences.AppSettings
import com.snaptask.app.data.preferences.PhotoQualityPreset
import com.snaptask.app.data.preferences.StartDestination
import com.snaptask.app.ui.SnapTaskViewModel
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.SnapSwitch
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.theme.snapColors

private data class SettingsOption<T>(
    val value: T,
    val label: String
)

/**
 * Compact settings section hosted inside [FolderManagerScreen] for quick access to theme,
 * in-app language, startup tab, photo compression quality, default snooze, and haptics.
 */
@Composable
internal fun AppSettingsSection(
    appSettings: AppSettings,
    themeMode: String,
    onSelectThemeMode: (String) -> Unit,
    onSelectAppLanguage: (AppLanguage) -> Unit,
    onSelectStartDestination: (StartDestination) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onSelectPhotoQuality: (PhotoQualityPreset) -> Unit,
    onSelectDefaultSnoozeMinutes: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.snapColors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 6.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_section_title),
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
            SettingsSegmentedRow(
                title = stringResource(R.string.settings_theme_label),
                options = listOf(
                    SettingsOption(SnapTaskViewModel.THEME_SYSTEM, stringResource(R.string.settings_theme_system)),
                    SettingsOption(SnapTaskViewModel.THEME_LIGHT, stringResource(R.string.settings_theme_light)),
                    SettingsOption(SnapTaskViewModel.THEME_DARK, stringResource(R.string.settings_theme_dark))
                ),
                selectedValue = themeMode,
                onSelect = onSelectThemeMode
            )

            HorizontalDivider(color = colors.border, thickness = 1.dp)

            SettingsSegmentedRow(
                title = stringResource(R.string.settings_language_label),
                options = AppLanguage.entries.map { lang ->
                    SettingsOption(lang, stringResource(lang.labelRes))
                },
                selectedValue = appSettings.language,
                onSelect = onSelectAppLanguage
            )

            HorizontalDivider(color = colors.border, thickness = 1.dp)

            SettingsSegmentedRow(
                title = stringResource(R.string.settings_start_screen_label),
                options = StartDestination.entries.map { dest ->
                    SettingsOption(dest, stringResource(dest.labelRes))
                },
                selectedValue = appSettings.startDestination,
                onSelect = onSelectStartDestination
            )

            HorizontalDivider(color = colors.border, thickness = 1.dp)

            SettingsSegmentedRow(
                title = stringResource(R.string.settings_photo_quality_label),
                subtitle = stringResource(R.string.settings_photo_quality_desc),
                options = PhotoQualityPreset.entries.map { preset ->
                    SettingsOption(preset, stringResource(preset.labelRes))
                },
                selectedValue = appSettings.photoQuality,
                onSelect = onSelectPhotoQuality
            )

            HorizontalDivider(color = colors.border, thickness = 1.dp)

            SettingsSegmentedRow(
                title = stringResource(R.string.settings_snooze_label),
                options = AppSettings.SNOOZE_PRESETS.map { minutes ->
                    val label = when (minutes) {
                        60 -> stringResource(R.string.settings_snooze_1h)
                        30 -> stringResource(R.string.settings_snooze_30m)
                        else -> stringResource(R.string.settings_snooze_10m)
                    }
                    SettingsOption(minutes, label)
                },
                selectedValue = appSettings.defaultSnoozeMinutes,
                onSelect = onSelectDefaultSnoozeMinutes
            )

            HorizontalDivider(color = colors.border, thickness = 1.dp)

            SettingsToggleRow(
                title = stringResource(R.string.settings_haptics_label),
                subtitle = stringResource(R.string.settings_haptics_subtitle),
                checked = appSettings.hapticsEnabled,
                onCheckedChange = onToggleHaptics,
                switchContentDescription = stringResource(R.string.settings_haptics_cd)
            )
        }
    }
}

@Composable
private fun <T> SettingsSegmentedRow(
    title: String,
    options: List<SettingsOption<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    subtitle: String? = null
) {
    val colors = MaterialTheme.snapColors
    val selectedColor = if (colors.isDark) Color(0xFFFFD8CF) else colors.flash

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = title,
            color = colors.text,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { option ->
                val isSelected = option.value == selectedValue
                val interaction = remember { MutableInteractionSource() }
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) selectedColor else colors.textSecondary,
                    animationSpec = tween(150),
                    label = "SettingChipTxt"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .semantics { this.selected = isSelected }
                        .liquidGlass(
                            shape = RoundedCornerShape(14.dp),
                            tone = if (isSelected) GlassTone.Selected else GlassTone.Neutral,
                            interactionSource = interaction,
                            pressedScale = 0.96f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.RadioButton
                        ) {
                            onSelect(option.value)
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.label,
                        color = labelColor,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchContentDescription: String
) {
    val colors = MaterialTheme.snapColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }

        SnapSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            contentDescription = switchContentDescription
        )
    }
}
