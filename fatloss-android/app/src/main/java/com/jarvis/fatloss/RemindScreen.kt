package com.jarvis.fatloss

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay

private val ICON_CHOICES = listOf("💊", "🍊", "🌙", "🐟", "💧", "⚖️", "🥗", "🏃")
private const val MAX_TIMES = 8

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

private fun extractNote(r: Reminder): String {
    val base = "每日 " + r.hours.joinToString(" · ")
    if (!r.sub.startsWith(base)) return ""
    return r.sub.removePrefix(base).trim().removePrefix("·").trim()
}

private fun openNotificationSettings(ctx: Context) {
    try {
        val i = if (Build.VERSION.SDK_INT >= 26) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))
        }
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }
}

private fun openExactAlarmSettings(ctx: Context) {
    try {
        val i = if (Build.VERSION.SDK_INT >= 31) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName))
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))
        }
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }
}

@Composable
fun RemindScreen(store: AppStore, showToast: (String) -> Unit) {
    val ctx = LocalContext.current
    val s = store.state
    val today = todayStr()
    val completed = s.completedOn(today)
    val enabled = s.reminders.filter { it.enabled }
    val doneCount = enabled.count { it.id in completed }

    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Reminder?>(null) }
    var pendingDelete by remember { mutableStateOf<Reminder?>(null) }

    // 权限状态：通知权限 + 精准闹钟。进入页面与从系统设置返回后都会刷新并重新排程。
    var tick by remember { mutableStateOf(0) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val notifGranted = Build.VERSION.SDK_INT < 33 ||
        ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    val notifOk = notifGranted && Notify.enabled(ctx)
    val exactOk = ReminderScheduler.canExact(ctx)

    LaunchedEffect(Unit) {
        var last = ""
        while (true) {
            val cur = "$notifOk/$exactOk"
            if (cur != last) {
                last = cur
                tick++
            }
            delay(1200)
        }
    }
    LaunchedEffect(tick) {
        ReminderScheduler.syncAll(ctx, store.state.reminders)
    }

    ScreenColumn {
        TopBar("提醒", "今日 ${enabled.size} 项 · 已完成 $doneCount 项", "⏰")

        if (!notifOk) {
            PermissionBanner(
                text = "通知权限未开启，到点不会弹出提醒。",
                action = "开启通知",
                onAction = {
                    if (Build.VERSION.SDK_INT >= 33 && !notifGranted) {
                        permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openNotificationSettings(ctx)
                    }
                }
            )
        }
        if (!exactOk) {
            PermissionBanner(
                text = "「精准闹钟」未开启，系统可能把提醒推迟几分钟甚至更久。",
                action = "去开启",
                onAction = { openExactAlarmSettings(ctx) }
            )
        }

        s.reminders.forEach { r ->
            ReminderCard(
                r = r,
                onEdit = { editing = r },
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
            "点任意一条提醒可改名称、时间、备注。提醒通过系统本地通知推送，不联网、不上传。若到点仍收不到，请到系统设置里允许「轻减」自启动与后台运行（小米/华为/OPPO/vivo 等机型常见限制）。用药提醒仅为按时提醒工具，不构成用药建议，请遵医嘱。",
            color = C.muted,
            fontSize = 11.5.sp,
            lineHeight = 18.sp
        )
    }

    if (showAdd) {
        ReminderDialog(
            initial = null,
            onDismiss = { showAdd = false },
            onSave = { name, icon, hours, sub ->
                store.addReminder(
                    Reminder(
                        id = "r${System.currentTimeMillis()}",
                        icon = icon,
                        name = name,
                        sub = sub,
                        type = typeForIcon(icon),
                        hours = hours,
                        enabled = true
                    )
                )
                showAdd = false
                showToast("已新建提醒：$name")
            }
        )
    }

    editing?.let { cur ->
        ReminderDialog(
            initial = cur,
            onDismiss = { editing = null },
            onSave = { name, icon, hours, sub ->
                store.updateReminder(
                    cur.copy(
                        name = name,
                        icon = icon,
                        sub = sub,
                        type = typeForIcon(icon),
                        hours = hours
                    )
                )
                editing = null
                showToast("已保存提醒：$name")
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
private fun PermissionBanner(text: String, action: String, onAction: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(C.amberSoft)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = Color(0xFFA86A2A), fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White)
                .clickable(onClick = onAction)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(action, color = C.amber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ReminderCard(
    r: Reminder,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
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
        Row(
            Modifier
                .weight(1f)
                .clickable(onClick = onEdit),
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(r.name, color = C.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Text("✎", color = C.muted, fontSize = 11.sp)
                }
                Text(r.sub, color = C.muted, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp))
            }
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
private fun ReminderDialog(
    initial: Reminder?,
    onDismiss: () -> Unit,
    onSave: (name: String, icon: String, hours: List<String>, sub: String) -> Unit
) {
    val ctx = LocalContext.current
    val isEdit = initial != null
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var icon by remember { mutableStateOf(initial?.icon?.takeIf { it in ICON_CHOICES } ?: "💊") }
    val times = remember {
        mutableStateListOf<String>().apply {
            addAll(initial?.hours?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() } ?: listOf("08:00"))
        }
    }
    var note by remember { mutableStateOf(initial?.let { extractNote(it) } ?: "") }
    var error by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White)
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(if (isEdit) "编辑提醒" else "新建提醒", color = C.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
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
                            .border(
                                if (icon == e) 1.5.dp else 0.dp,
                                if (icon == e) C.accent else Color.Transparent,
                                RoundedCornerShape(11.dp)
                            )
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
            Spacer(Modifier.height(10.dp))

            Text("每日时间（最多 $MAX_TIMES 个，点时间可删除）", color = C.muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                times.forEach { t ->
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(C.accentSoft)
                            .clickable {
                                times.remove(t)
                                error = ""
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(t, color = Color(0xFF0E8A5C), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        Text("✕", color = Color(0xFF0E8A5C), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .border(1.dp, Color(0xFFBCD3C8), RoundedCornerShape(99.dp))
                        .clickable {
                            val first = times.firstOrNull() ?: "08:00"
                            val parts = first.split(":")
                            val h = parts.getOrNull(0)?.toIntOrNull() ?: 8
                            val mi = parts.getOrNull(1)?.toIntOrNull() ?: 0
                            TimePickerDialog(
                                ctx,
                                { _, hh, mm ->
                                    val t = "%02d:%02d".format(hh, mm)
                                    when {
                                        t in times -> error = "这个时间已经加过了"
                                        times.size >= MAX_TIMES -> error = "最多添加 $MAX_TIMES 个时间"
                                        else -> {
                                            times.add(t)
                                            times.sort()
                                            error = ""
                                        }
                                    }
                                },
                                h,
                                mi,
                                true
                            ).show()
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text("＋ 添加时间", color = C.accent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(30) },
                label = { Text("备注（可选，如：午餐后 / 遵医嘱）") },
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
                            val clean = times.distinct().sorted()
                            when {
                                n.isEmpty() -> error = "请填写提醒名称"
                                clean.isEmpty() -> error = "请至少添加一个时间"
                                else -> {
                                    val sub = buildString {
                                        append("每日 ")
                                        append(clean.joinToString(" · "))
                                        val nt = note.trim()
                                        if (nt.isNotEmpty()) {
                                            append(" · ")
                                            append(nt)
                                        }
                                    }
                                    onSave(n, icon, clean, sub)
                                }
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
