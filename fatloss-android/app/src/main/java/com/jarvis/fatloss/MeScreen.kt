package com.jarvis.fatloss

import android.content.Intent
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

private fun fmtNumM(v: Double): String =
    if (v == v.toInt().toDouble()) v.toInt().toString() else "%.1f".format(v)

private val ACTIVITY_OPTIONS = listOf(
    1.2 to "久坐少动（×1.2）",
    1.375 to "轻度活动（×1.375）",
    1.55 to "中度活动（×1.55）",
    1.725 to "高度活动（×1.725）"
)

@Composable
fun MeScreen(store: AppStore, showToast: (String) -> Unit) {
    val ctx = LocalContext.current
    val s = store.state
    val p = s.profile
    val current = s.currentWeight()
    val b = budget(p)
    val t = tdee(p)
    val targets = macroTargets(p)

    var showProfile by remember { mutableStateOf(false) }
    var showKey by remember { mutableStateOf(false) }
    var showUpdate by remember { mutableStateOf(false) }
    val curVer = remember { Updates.currentVersion(ctx) }
    var latest by remember { mutableStateOf<UpdateInfo?>(null) }

    // 进入「我的」页时静默检查一次更新，发现新版本在「关于」卡片上提示
    LaunchedEffect(Unit) {
        val r = withContext(Dispatchers.IO) { runCatching { Updates.fetchCached() } }
        r.getOrNull()?.let { if (Updates.isNewer(it.version, curVer)) latest = it }
    }

    ScreenColumn {
        TopBar("我的", "档案、AI 与数据", "🙂")

        // ----- Profile -----
        PCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF16B075), Color(0xFF0E8A5C)))),
                    contentAlignment = Alignment.Center
                ) { Text("🙂", fontSize = 26.sp) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, color = C.ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "${if (p.sex == "male") "男" else "女"} · ${p.age} 岁 · ${fmtNumM(p.heightCm)}cm · 目标 ${fmtNumM(p.targetKg)}kg",
                        color = C.muted,
                        fontSize = 12.sp
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            KvRow("当前体重", "${fmtNumM(current)} kg")
            KvRow("活动水平", "${if (p.activity <= 1.25) "久坐少动" else if (p.activity <= 1.40) "轻度活动" else if (p.activity <= 1.60) "中度活动" else "高度活动"}（×${fmtNumM(p.activity)}）")
            KvRow("每日热量预算", "$b kcal")
            KvRow("目标节奏", "每周 −${fmtNumM(weekKgLoss(p))} kg", last = true)
            Spacer(Modifier.height(10.dp))
            ActionChip("编辑档案") { showProfile = true }
        }

        Spacer(Modifier.height(6.dp))
        SectionTitle("拍照识别设置")
        PCard {
            KvRow("AI 服务商", "阿里云百炼 · 通义千问 VL")
            KvRow("模型", s.model)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("API Key", color = C.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (s.apiKey.isBlank()) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(C.amberSoft)
                            .clickable { showKey = true }
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) { Text("未填写 · 去填写", color = Color(0xFFC26A22), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                } else {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(C.accentSoft)
                            .clickable { showKey = true }
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) { Text("已填写 · 点击修改", color = C.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
            }
            KvRow("接口地址", "dashscope.aliyuncs.com/compatible-mode/v1", valueSize = 11, last = true)
            Spacer(Modifier.height(8.dp))
            Text(
                "新账号每个模型有 100 万 tokens 免费额度（90 天有效），识别一张餐食照片约消耗几千 tokens，折合约 0.001 元。Key 仅保存在本机应用私有存储中。",
                color = C.muted,
                fontSize = 11.5.sp,
                lineHeight = 18.sp
            )
            Spacer(Modifier.height(10.dp))
            ActionChip(if (s.apiKey.isBlank()) "填写 API Key" else "修改 API 设置") { showKey = true }
        }

        Spacer(Modifier.height(6.dp))
        SectionTitle("数据与隐私")
        PCard {
            KvRow("存储位置", "仅本机")
            KvRow("账号 / 云同步", "不需要")
            KvRow("原始食物照片", "识别后即删")
            KvRow("已记录", "体重 ${s.weights.size} 条 · 饮食 ${s.meals.size} 条", last = true)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionChip("导出 JSON") {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "轻减 · 数据导出")
                        putExtra(Intent.EXTRA_TEXT, store.exportJson())
                    }
                    ctx.startActivity(Intent.createChooser(send, "导出数据"))
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        SectionTitle("关于")
        PCard {
            KvRow("版本", "v$curVer")
            KvRow("形态", "原生 Android · Kotlin + Compose")
            KvRow("热量算法", "Mifflin-St Jeor")
            KvRow("开源协议", "MIT", last = true)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionChip("检查更新") { showUpdate = true }
                val newInfo = latest
                if (newInfo != null) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(C.amberSoft)
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text("发现新版本 v${newInfo.version}", color = Color(0xFFC26A22), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "更新会从 GitHub Releases 下载新版安装包并调起系统安装，升级不会清除本机记录、提醒与 API Key。",
                color = C.muted,
                fontSize = 11.5.sp,
                lineHeight = 18.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "本产品为减脂记录辅助工具，所有热量与营养数值为估算值，不替代医生或注册营养师的专业意见。",
                color = C.muted,
                fontSize = 11.5.sp,
                lineHeight = 19.sp
            )
        }
    }

    if (showUpdate) {
        UpdateDialog(curVer, onDismiss = { showUpdate = false }, onChecked = { latest = it })
    }

    if (showProfile) {
        ProfileDialog(p, current, onDismiss = { showProfile = false }) { np, newWeight ->
            store.updateProfile(np)
            if (kotlin.math.abs(newWeight - current) > 1e-6) store.recordWeight(newWeight)
            showProfile = false
            showToast("档案已更新")
        }
    }
    if (showKey) {
        KeyDialog(s.apiKey, s.model, onDismiss = { showKey = false }) { key, model ->
            store.setApiKey(key, model)
            showKey = false
            showToast(if (key.isBlank()) "已清除 API Key" else "AI 设置已保存")
        }
    }
}

@Composable
private fun KvRow(label: String, value: String, valueSize: Int = 13, last: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = C.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        Text(value, color = C.ink, fontSize = valueSize.sp, fontWeight = FontWeight.Bold)
    }
    if (!last) HorizontalDivider(color = C.line, thickness = 1.dp)
}

@Composable
private fun ActionChip(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(C.accentSoft)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(text, color = C.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ProfileDialog(
    initial: Profile,
    currentWeight: Double,
    onDismiss: () -> Unit,
    onSave: (Profile, Double) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var sex by remember { mutableStateOf(initial.sex) }
    var age by remember { mutableStateOf(initial.age.toString()) }
    var height by remember { mutableStateOf(fmtNumM(initial.heightCm)) }
    var target by remember { mutableStateOf(fmtNumM(initial.targetKg)) }
    var weight by remember { mutableStateOf(fmtNumM(currentWeight)) }
    var activity by remember { mutableStateOf(initial.activity) }
    var error by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White)
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("编辑档案", color = C.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(12) },
                label = { Text("称呼") },
                singleLine = true,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("male" to "男", "female" to "女").forEach { (value, label) ->
                    val sel = sex == value
                    Box(
                        Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (sel) C.accentSoft else C.bg)
                            .border(if (sel) 1.5.dp else 0.dp, if (sel) C.accent else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable { sex = value },
                        contentAlignment = Alignment.Center
                    ) { Text(label, color = if (sel) C.accent else C.ink2, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                }
            }
            Spacer(Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = age,
                    onValueChange = { age = it.filter(Char::isDigit).take(3) },
                    label = { Text("年龄") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = height,
                    onValueChange = { height = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) },
                    label = { Text("身高 cm") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = target,
                onValueChange = { target = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) },
                label = { Text("目标体重 kg") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = weight,
                onValueChange = { weight = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) },
                label = { Text("当前体重 kg（保存记为今日）") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))

            Text("活动水平", color = C.muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            ACTIVITY_OPTIONS.forEach { (factor, label) ->
                val sel = activity == factor
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (sel) C.accentSoft else C.bg)
                        .border(if (sel) 1.5.dp else 0.dp, if (sel) C.accent else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable { activity = factor }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, color = if (sel) C.accent else C.ink2, fontSize = 12.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                }
            }

            if (error.isNotEmpty()) {
                Text(error, color = C.danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(12.dp))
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
                            val a = age.toIntOrNull()
                            val h = height.toDoubleOrNull()
                            val tg = target.toDoubleOrNull()
                            val wt = weight.toDoubleOrNull()
                            when {
                                name.trim().isEmpty() -> error = "请填写称呼"
                                a == null || a !in 12..100 -> error = "年龄请输入 12–100"
                                h == null || h !in 120.0..230.0 -> error = "身高请输入 120–230 cm"
                                tg == null || tg !in 30.0..200.0 -> error = "目标体重请输入 30–200 kg"
                                wt == null || wt !in 30.0..300.0 -> error = "当前体重请输入 30–300 kg"
                                else -> onSave(
                                    initial.copy(
                                        name = name.trim(),
                                        sex = sex,
                                        age = a,
                                        heightCm = h,
                                        targetKg = tg,
                                        activity = activity
                                    ),
                                    wt
                                )
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) { Text("保存", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun KeyDialog(apiKey: String, model: String, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var key by remember { mutableStateOf(apiKey) }
    var mdl by remember { mutableStateOf(model) }
    var testing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    var resultOk by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun effModel() = mdl.trim().ifEmpty { "qwen3-vl-flash" }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White)
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("拍照识别设置", color = C.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "服务商固定为阿里云百炼（OpenAI 兼容接口）。在百炼控制台 → API-KEY 创建密钥后粘贴到下方。",
                color = C.muted,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = key,
                onValueChange = { key = it.filter { ch -> !ch.isWhitespace() }.take(128); result = "" },
                label = { Text("API Key（sk-…）") },
                singleLine = true,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = mdl,
                onValueChange = { mdl = it.filter { ch -> !ch.isWhitespace() }.take(48); result = "" },
                label = { Text("模型") },
                singleLine = true,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Text("常用：qwen3-vl-flash（快、便宜）或 qwen3-vl-plus（更准）。", color = C.muted, fontSize = 11.5.sp)
            if (result.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(result, color = if (resultOk) C.accent else C.danger, fontSize = 12.sp, lineHeight = 18.sp)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(C.accentSoft)
                        .clickable(enabled = !testing) {
                            val k = key.trim()
                            val m = effModel()
                            if (k.isEmpty()) {
                                resultOk = false
                                result = "请先填写 API Key"
                                return@clickable
                            }
                            testing = true
                            resultOk = false
                            result = "正在测试连接…"
                            scope.launch {
                                val outcome = withContext(Dispatchers.IO) {
                                    runCatching { AiClient.testConnection(k, m) }
                                }
                                testing = false
                                outcome.onSuccess { reply ->
                                    resultOk = true
                                    result = "✅ 连接正常，模型返回：“${reply.take(20)}”。记得点保存。"
                                }.onFailure { e ->
                                    resultOk = false
                                    result = "❌ 测试失败：${e.message ?: "未知错误"}"
                                }
                            }
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) { Text(if (testing) "测试中…" else "测试连接", color = C.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(C.accent)
                        .clickable { onSave(key.trim(), effModel()) }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) { Text("保存", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(C.bg)
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) { Text("取消", color = C.ink2, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        }
    }
}
