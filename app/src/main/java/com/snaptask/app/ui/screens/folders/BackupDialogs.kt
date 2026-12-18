package com.snaptask.app.ui.screens.folders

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.snaptask.app.ui.components.GlassTone
import com.snaptask.app.ui.components.liquidGlass
import com.snaptask.app.ui.theme.snapColors

internal const val MIN_BACKUP_PASSWORD_LENGTH = 4

/** Kiểm tra mật khẩu sao lưu khi xuất; trả thông báo lỗi hoặc null nếu hợp lệ. */
internal fun validateBackupPassword(password: String, confirm: String): String? = when {
    password.length < MIN_BACKUP_PASSWORD_LENGTH -> "Mật khẩu cần ít nhất $MIN_BACKUP_PASSWORD_LENGTH ký tự."
    password != confirm -> "Hai ô mật khẩu chưa khớp."
    else -> null
}

@Composable
internal fun BackupExportDialog(
    onDismiss: () -> Unit,
    onExportPlain: () -> Unit,
    onExportProtected: (String) -> Unit
) {
    val colors = MaterialTheme.snapColors
    var useProtection by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }
    val error = if (useProtection) validateBackupPassword(password, confirm) else null

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(26.dp))
                .padding(20.dp)
        ) {
            Text(
                text = "Sao lưu dữ liệu",
                color = colors.text,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(12.dp))

            BackupChoiceRow(
                title = "Xuất nhanh (.zip)",
                subtitle = "Không mật khẩu, mở được bằng mọi công cụ giải nén.",
                selected = !useProtection,
                onClick = { useProtection = false }
            )
            Spacer(modifier = Modifier.height(8.dp))
            BackupChoiceRow(
                title = "Đặt mật khẩu bảo vệ (.snaptask)",
                subtitle = "Mã hóa AES-256, cần mật khẩu để khôi phục.",
                selected = useProtection,
                onClick = { useProtection = true }
            )

            if (useProtection) {
                Spacer(modifier = Modifier.height(12.dp))
                BackupPasswordField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "Mật khẩu",
                    visible = visible,
                    onToggleVisible = { visible = !visible }
                )
                Spacer(modifier = Modifier.height(8.dp))
                BackupPasswordField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    placeholder = "Nhập lại mật khẩu",
                    visible = visible,
                    onToggleVisible = { visible = !visible }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "SnapTask không lưu mật khẩu này — quên sẽ không khôi phục được tệp.",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                if (showError && error != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = error,
                        color = colors.urgent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BackupDialogButton(
                    label = "Hủy",
                    tone = GlassTone.Neutral,
                    emphasized = false,
                    modifier = Modifier.weight(1f),
                    onClick = onDismiss
                )
                BackupDialogButton(
                    label = "Tiếp tục",
                    tone = GlassTone.Accent,
                    emphasized = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (!useProtection) {
                            onExportPlain()
                        } else if (error == null) {
                            onExportProtected(password)
                        } else {
                            showError = true
                        }
                    }
                )
            }
        }
    }
}

@Composable
internal fun BackupRestorePasswordDialog(
    wrongPassword: Boolean,
    isWorking: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = { if (!isWorking) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(26.dp))
                .padding(20.dp)
        ) {
            Text(
                text = "Bản sao lưu có mật khẩu",
                color = colors.text,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Nhập mật khẩu đã đặt lúc sao lưu để khôi phục.",
                color = colors.textSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            BackupPasswordField(
                value = password,
                onValueChange = { password = it },
                placeholder = "Mật khẩu",
                visible = visible,
                onToggleVisible = { visible = !visible }
            )
            if (wrongPassword) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Sai mật khẩu hoặc tệp đã bị sửa. Thử nhập lại nhé.",
                    color = colors.urgent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BackupDialogButton(
                    label = "Hủy",
                    tone = GlassTone.Neutral,
                    emphasized = false,
                    modifier = Modifier.weight(1f),
                    enabled = !isWorking,
                    onClick = onDismiss
                )
                BackupDialogButton(
                    label = if (isWorking) "Đang khôi phục…" else "Khôi phục",
                    tone = GlassTone.Accent,
                    emphasized = true,
                    modifier = Modifier.weight(1f),
                    enabled = !isWorking && password.isNotEmpty(),
                    onClick = { onConfirm(password) }
                )
            }
        }
    }
}

@Composable
private fun BackupChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) colors.accentSoft else colors.elevated)
            .border(1.dp, if (selected) colors.flash else colors.border, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = title,
            color = colors.text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = subtitle,
            color = colors.textSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun BackupPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    visible: Boolean,
    onToggleVisible: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = colors.textMuted, fontSize = 13.sp) },
        textStyle = TextStyle(color = colors.text, fontSize = 14.sp),
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            Text(
                text = if (visible) "Ẩn" else "Hiện",
                color = colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onToggleVisible)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
        },
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = colors.text,
            unfocusedTextColor = colors.text,
            focusedContainerColor = colors.elevated,
            unfocusedContainerColor = colors.elevated,
            focusedBorderColor = colors.text,
            unfocusedBorderColor = colors.border
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
internal fun BackupDialogButton(
    label: String,
    tone: GlassTone,
    emphasized: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.snapColors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .liquidGlass(
                shape = CircleShape,
                tone = tone,
                interactionSource = interaction,
                pressedScale = 0.95f,
                useBackdrop = false
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = (if (emphasized) colors.onFlash else colors.text).copy(alpha = if (enabled) 1f else 0.5f),
            fontSize = 14.sp,
            fontWeight = if (emphasized) FontWeight.ExtraBold else FontWeight.Bold,
            maxLines = 1
        )
    }
}
