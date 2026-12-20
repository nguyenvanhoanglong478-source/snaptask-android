package com.snaptask.app.ui.screens.editor

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.snaptask.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.RoundIconButton
import com.snaptask.app.ui.components.SnapSegmentedControl
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.theme.SnapTaskIcons
import com.snaptask.app.ui.theme.snapColors
import com.snaptask.app.util.DateTimeUtils
import com.snaptask.app.util.NotificationPermissionHelper
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderPickerDialog(
    initialReminderTime: Long?,
    initialReminderType: String,
    onConfirm: (reminderTime: Long?, reminderType: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    val context = LocalContext.current
    var selectedTime by rememberSaveable { mutableStateOf(initialReminderTime) }
    var selectedType by rememberSaveable { mutableStateOf(if (initialReminderType == "NONE") "NOTIFICATION" else initialReminderType) }
    var notificationsEnabled by remember { mutableStateOf(NotificationPermissionHelper.areNotificationsEnabled(context)) }
    var exactAlarmsEnabled by remember { mutableStateOf(NotificationPermissionHelper.canScheduleExactAlarms(context)) }
    var ignoringBatteryOpt by remember { mutableStateOf(NotificationPermissionHelper.isIgnoringBatteryOptimizations(context)) }

    // Quay lại từ Cài đặt hệ thống thì cập nhật lại quyền ngay.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsEnabled = NotificationPermissionHelper.areNotificationsEnabled(context)
                exactAlarmsEnabled = NotificationPermissionHelper.canScheduleExactAlarms(context)
                ignoringBatteryOpt = NotificationPermissionHelper.isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val setQuickTime: (Int) -> Unit = { offsetMinutes ->
        selectedTime = ReminderTimeRules.truncateToMinute(
            System.currentTimeMillis() + offsetMinutes * 60 * 1000L
        )
    }

    val setTargetTime: (Int, Int, Boolean) -> Unit = { hour, minute, nextDayIfPast ->
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (nextDayIfPast && timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        selectedTime = cal.timeInMillis
    }

    val openDateTimePicker: () -> Unit = {
        val currentCal = Calendar.getInstance().apply {
            selectedTime?.let { timeInMillis = it }
        }

        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                TimePickerDialog(
                    context,
                    { _, hourOfDay, minute ->
                        val picked = ReminderTimeRules.buildMillis(year, month, dayOfMonth, hourOfDay, minute)
                        if (ReminderTimeRules.isInPast(picked, System.currentTimeMillis())) {
                            Toast.makeText(context, context.getString(R.string.rem_past_time_error), Toast.LENGTH_LONG).show()
                        } else {
                            selectedTime = picked
                        }
                    },
                    currentCal.get(Calendar.HOUR_OF_DAY),
                    currentCal.get(Calendar.MINUTE),
                    true
                ).show()
            },
            currentCal.get(Calendar.YEAR),
            currentCal.get(Calendar.MONTH),
            currentCal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.bg,
        contentColor = colors.text,
        tonalElevation = 0.dp,
        scrimColor = Color(0x99000000), // Modal scrim overlay
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 32.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.rem_dialog_title),
                    color = colors.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                RoundIconButton(
                    icon = SnapTaskIcons.Close,
                    contentDescription = stringResource(R.string.action_close),
                    onClick = onDismiss,
                    size = 34.dp,
                    iconSize = 16.dp
                )
            }

            // Notification permission warning if turned off in system settings
            if (!notificationsEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                val notifWarnInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = RoundedCornerShape(12.dp),
                            tone = GlassTone.Urgent,
                            interactionSource = notifWarnInteraction,
                            pressedScale = 0.97f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = notifWarnInteraction,
                            indication = null,
                            role = Role.Button
                        ) { NotificationPermissionHelper.openNotificationSettings(context) }
                        .padding(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.reminder_notif_disabled_warning),
                        color = colors.urgent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Exact alarm permission guidance on Android 12+ (Alarm and Notification modes)
            if ((selectedType == "ALARM" || selectedType == "NOTIFICATION") && !exactAlarmsEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                val alarmWarnInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = RoundedCornerShape(12.dp),
                            tone = GlassTone.Urgent,
                            interactionSource = alarmWarnInteraction,
                            pressedScale = 0.97f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = alarmWarnInteraction,
                            indication = null,
                            role = Role.Button
                        ) { NotificationPermissionHelper.openExactAlarmSettings(context) }
                        .padding(10.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (selectedType == "ALARM") {
                                R.string.reminder_exact_alarm_warning
                            } else {
                                R.string.reminder_exact_notif_warning
                            }
                        ),
                        color = colors.urgent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Play-safe battery optimization / OEM Doze guidance (uses settings list, never privileged request intent)
            if ((selectedType == "ALARM" || selectedType == "NOTIFICATION") && !ignoringBatteryOpt) {
                Spacer(modifier = Modifier.height(10.dp))
                val batteryHintInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = RoundedCornerShape(12.dp),
                            tone = GlassTone.Neutral,
                            interactionSource = batteryHintInteraction,
                            pressedScale = 0.97f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = batteryHintInteraction,
                            indication = null,
                            role = Role.Button
                        ) { NotificationPermissionHelper.openBatteryOptimizationSettings(context) }
                        .padding(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.reminder_battery_opt_hint),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.rem_type_section),
                color = colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))

            SnapSegmentedControl(
                options = listOf(
                    stringResource(R.string.rem_type_notif),
                    stringResource(R.string.rem_type_alarm)
                ),
                selectedIndex = if (selectedType == "ALARM") 1 else 0,
                onSelect = { idx ->
                    selectedType = if (idx == 1) "ALARM" else "NOTIFICATION"
                }
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = stringResource(R.string.rem_quick_section),
                color = colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val m5Interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidGlass(
                                shape = RoundedCornerShape(12.dp),
                                tone = GlassTone.Neutral,
                                interactionSource = m5Interaction,
                                pressedScale = 0.95f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = m5Interaction,
                                indication = null,
                                role = Role.Button
                            ) { setQuickTime(5) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(stringResource(R.string.rem_quick_5m), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    val m15Interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidGlass(
                                shape = RoundedCornerShape(12.dp),
                                tone = GlassTone.Neutral,
                                interactionSource = m15Interaction,
                                pressedScale = 0.95f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = m15Interaction,
                                indication = null,
                                role = Role.Button
                            ) { setQuickTime(15) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(stringResource(R.string.rem_quick_15m), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    val h1Interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidGlass(
                                shape = RoundedCornerShape(12.dp),
                                tone = GlassTone.Neutral,
                                interactionSource = h1Interaction,
                                pressedScale = 0.95f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = h1Interaction,
                                indication = null,
                                role = Role.Button
                            ) { setQuickTime(60) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(stringResource(R.string.rem_quick_1h), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val tonightInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidGlass(
                                shape = RoundedCornerShape(12.dp),
                                tone = GlassTone.Neutral,
                                interactionSource = tonightInteraction,
                                pressedScale = 0.95f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = tonightInteraction,
                                indication = null,
                                role = Role.Button
                            ) { setTargetTime(20, 0, true) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(stringResource(R.string.rem_quick_tonight), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    val tomorrowInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidGlass(
                                shape = RoundedCornerShape(12.dp),
                                tone = GlassTone.Neutral,
                                interactionSource = tomorrowInteraction,
                                pressedScale = 0.95f,
                                useBackdrop = false
                            )
                            .clickable(
                                interactionSource = tomorrowInteraction,
                                indication = null,
                                role = Role.Button
                            ) { setTargetTime(8, 0, true) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(stringResource(R.string.rem_quick_tomorrow), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3. Custom Date/Time Picker Button
            val customTimeInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(14.dp),
                        tone = GlassTone.Neutral,
                        interactionSource = customTimeInteraction,
                        pressedScale = 0.97f,
                        useBackdrop = false
                    )
                    .clickable(
                        interactionSource = customTimeInteraction,
                        indication = null,
                        role = Role.Button
                    ) { openDateTimePicker() }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(SnapTaskIcons.Calendar, contentDescription = stringResource(R.string.dock_calendar), tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        val chosenTime = selectedTime
                        Text(
                            text = if (chosenTime != null) {
                                stringResource(R.string.rem_selected_time, DateTimeUtils.formatDateTime(chosenTime))
                            } else {
                                stringResource(R.string.rem_pick_custom)
                            },
                            color = if (chosenTime != null) colors.text else colors.textMuted,
                            fontSize = 13.sp,
                            fontWeight = if (chosenTime != null) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                    Text(stringResource(R.string.rem_change_btn), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action Buttons
            val confirmInteraction = remember { MutableInteractionSource() }
            val canConfirm = selectedTime != null
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        tone = if (canConfirm) GlassTone.Accent else GlassTone.Neutral,
                        interactionSource = confirmInteraction,
                        pressedScale = 0.95f,
                        enabled = canConfirm,
                        useBackdrop = false
                    )
                    .clickable(
                        interactionSource = confirmInteraction,
                        indication = null,
                        enabled = canConfirm,
                        role = Role.Button
                    ) {
                        val chosen = selectedTime
                        if (chosen != null && ReminderTimeRules.isInPast(chosen, System.currentTimeMillis())) {
                            Toast.makeText(context, context.getString(R.string.rem_past_time_error), Toast.LENGTH_LONG).show()
                            return@clickable
                        }
                        if (!NotificationPermissionHelper.areNotificationsEnabled(context)) {
                            Toast.makeText(context, context.getString(R.string.rem_notif_required_toast), Toast.LENGTH_LONG).show()
                            NotificationPermissionHelper.openNotificationSettings(context)
                        }
                        onConfirm(selectedTime, selectedType)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.rem_confirm_btn),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    color = if (canConfirm) colors.onFlash else colors.textMuted
                )
            }

            if (selectedTime != null) {
                Spacer(modifier = Modifier.height(8.dp))
                val clearRemInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            tone = GlassTone.Neutral,
                            interactionSource = clearRemInteraction,
                            pressedScale = 0.95f,
                            useBackdrop = false
                        )
                        .clickable(
                            interactionSource = clearRemInteraction,
                            indication = null,
                            role = Role.Button
                        ) {
                            selectedTime = null
                            onConfirm(null, "NONE")
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.rem_clear_btn), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary)
                }
            }
        }
    }
}
