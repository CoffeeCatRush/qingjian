package com.jarvis.fatloss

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

private val ICON_CHOICES = listOf("💊", "🍊", "🌙", "🐟", "💧", "⚖️", "🥗", "🏃")
private val TIME_REGEX = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$")

private fun typeForIcon(icon: String): String = when (icon) {
    "💧" -> "t-water"
    "⚖️" -> "t-body"
    "🍊", "🌙", "🐟" -> "t-vit"
    "💊" -> "t-med"
    else -> "t-other"
}

private fun iconBg(type: String): Color = when (type) {
    "t-med" -> C.violetSoft
    "t-vit" -> C.amberSoft
    "t-water" -> C.blueSoft
    else -> C.accentSoft
}

private fun normalizeTime(raw: String): String? {
    val m = TIME_REGEX.matchEntire(raw.trim()) ?: return null
    val h = m.groupValues[1].toInt()
    val mi = m.groupValues[2].toInt()
    return "%02d:%02d".format(h, mi)
}

@Composable
fun RemindScreen(store: AppStore, showToast: (String) -> Unit) {
    val s = store.state
    val today = todayStr()
    val completed = s.completedOn(today)
    val enabled = s.reminders.filter { it.enabled }
    val doneCount = enabled.count { it.id in completed }

    var showAdd by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Reminder?>(null) }

    ScreenColumn {
        TopBar("提醒", "今日 ${enabled.size} 项 · 已完成 $doneCount 项", "⏰")

        s.reminders.forEach { r ->
            ReminderCard(
                r = r,
                onToggle = { checked ->
                    store.setReminderEnabled(r.id, checked)
                    showToast(if (checked) "已开启提醒：${r.name}" else "已关闭提醒：${r.name}")
                },
                onDelete = { pendingDelete = r }
            )
        }

        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, Color(0xFFBCD3C8), RoundedCornerShape(16.dp))
                .clickable { showAdd = true }
                .padding(vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("＋ 新建提醒", color = C.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(14.dp))
        Text(
            "提醒通过系统本地通知推送，不联网、不上传。用药提醒仅为按时提醒工具，不构成用药建议，请遵医嘱。",
            color = C.muted,
            fontSize = 11.5.sp,
            lineHeight = 18.sp
        )
    }

    if (showAdd) {
        AddReminderDialog(
            onDismiss = { showAdd = false },
            onSave = { name, icon, hours, sub ->
                val rem = Reminder(
                    id = "r${System.currentTimeMillis()}",
                    icon = icon,
                    name = name,
                    sub = sub.ifBlank { "每日 ${hours.joinToString(" · ")}" },
                    type = typeForIcon(icon),
                    hours = hours,
                    enabled = true
                )
                store.addReminder(rem)
                showAdd = false
                showToast("已新建提醒：$name")
            }
        )
    }

    pendingDelete?.let { r ->
        Dialog(onDismissRequest = { pendingDelete = null }) {
            ConfirmDialog(
                title = "删除这条提醒？",
                message = "${r.name} · ${r.sub}",
                confirmText = "删除",
                danger = true,
                onConfirm = {
                    store.deleteReminder(r.id)
                    pendingDelete = null
                    showToast("已删除提醒：${r.name}")
                },
                onDismiss = { pendingDelete = null }
            )
        }
    }
}

@Composable
private fun ReminderCard(r: Reminder, onToggle: (Boolean) -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .alpha(if (r.enabled) 1f else 0.52f)
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(18.dp),
                clip = false,
                ambientColor = Color(0x1412241D),
                spotColor = Color(0x1412241D)
            )
            .clip(RoundedCornerShape(18.dp))
            .background(C.card)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(iconBg(r.type)),
            contentAlignment = Alignment.Center
        ) { Text(r.icon, fontSize = 19.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(r.name, color = C.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(r.sub, color = C.muted, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp))
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onDelete)
                .padding(6.dp)
        ) {
            Text("✕", color = C.muted, fontSize = 12.sp)
        }
        Spacer(Modifier.width(2.dp))
        MiniSwitch(checked = r.enabled, onChange = onToggle)
    }
}

@Composable
private fun AddReminderDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, icon: String, hours: List<String>, sub: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("💊") }
    var timeText by remember { mutableStateOf("08:00") }
    var sub by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White)
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("新建提醒", color = C.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))

            Text("图标", color = C.muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ICON_CHOICES.forEach { e ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (icon == e) C.accentSoft else C.bg)
                            .border(if (icon == e) 1.5.dp else 0.dp, if (icon == e) C.accent else Color.Transparent, RoundedCornerShape(11.dp))
                            .clickable { icon = e },
                        contentAlignment = Alignment.Center
                    ) { Text(e, fontSize = 17.sp) }
                }
            }
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(24) },
                label = { Text("名称（如：维生素 C）") },
                singleLine = true,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = timeText,
                onValueChange = { timeText = it.take(40) },
                label = { Text("每日时间（如 08:00 或 08:00,20:00）") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = sub,
                onValueChange = { sub = it.take(40) },
                label = { Text("备注（可选，如：午餐后 / 睡前）") },
                singleLine = true,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            if (error.isNotEmpty()) {
                Text(error, color = C.danger, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(C.bg)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) { Text("取消", color = C.ink2, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(C.accent)
                        .clickable {
                            val n = name.trim()
                            val parts = timeText.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }
                            val times = parts.map { normalizeTime(it) }
                            when {
                                n.isEmpty() -> error = "请填写提醒名称"
                                parts.isEmpty() -> error = "请填写每日时间，如 08:00"
                                times.any { it == null } -> error = "时间格式应为 HH:mm，多个用逗号分隔"
                                else -> onSave(n, icon, times.filterNotNull().distinct(), sub.trim())
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) { Text("保存", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = C.accent,
    unfocusedBorderColor = C.line,
    focusedLabelColor = C.accent,
    unfocusedLabelColor = C.muted,
    cursorColor = C.accent,
    focusedTextColor = C.ink,
    unfocusedTextColor = C.ink
)
