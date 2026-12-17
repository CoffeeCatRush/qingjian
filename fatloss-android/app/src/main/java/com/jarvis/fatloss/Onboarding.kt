package com.jarvis.fatloss

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ONBOARD_ACTIVITY = listOf(
    1.2 to "久坐（×1.2）",
    1.375 to "轻度活动（×1.375）",
    1.55 to "中度活动（×1.55）",
    1.725 to "高强度（×1.725）"
)

/** First launch: the user fills in their own profile. No sample data is shipped. */
@Composable
fun OnboardingScreen(store: AppStore, onDone: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var sex by remember { mutableStateOf("male") }
    var age by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var activity by remember { mutableStateOf(1.375) }
    var error by remember { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .background(C.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 20.dp, bottom = 32.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF16B075), Color(0xFF0E8A5C))))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) { Text("🥗", fontSize = 26.sp) }
            Spacer(Modifier.padding(start = 12.dp))
            Column {
                Text("欢迎使用轻减", color = C.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(4.dp))
                Text("先填写你的个人信息", color = C.muted, fontSize = 12.5.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "这些信息只用来计算你的每日热量预算，仅保存在本机、不会上传；之后可在「我的 → 编辑档案」随时修改。",
            color = C.muted,
            fontSize = 12.5.sp,
            lineHeight = 19.sp
        )
        Spacer(Modifier.height(14.dp))

        PCard {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(12) },
                label = { Text("昵称") },
                placeholder = { Text("怎么称呼你") },
                singleLine = true,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))

            Text("性别", color = C.muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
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
            Spacer(Modifier.height(10.dp))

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
            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = weight,
                    onValueChange = { weight = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) },
                    label = { Text("当前体重 kg") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) },
                    label = { Text("目标体重 kg") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(12.dp))

            Text("日常活动水平", color = C.muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            ONBOARD_ACTIVITY.forEach { (factor, label) ->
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
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF16B075), Color(0xFF0E8A5C))))
                    .clickable {
                        val a = age.toIntOrNull()
                        val h = height.toDoubleOrNull()
                        val w = weight.toDoubleOrNull()
                        val tg = target.toDoubleOrNull()
                        when {
                            name.trim().isEmpty() -> error = "请填写昵称"
                            a == null || a !in 12..100 -> error = "年龄请输入 12–100"
                            h == null || h !in 120.0..230.0 -> error = "身高请输入 120–230 cm"
                            w == null || w !in 30.0..300.0 -> error = "当前体重请输入 30–300 kg"
                            tg == null || tg !in 30.0..200.0 -> error = "目标体重请输入 30–200 kg"
                            else -> {
                                store.completeOnboarding(
                                    Profile(
                                        name = name.trim(),
                                        sex = sex,
                                        age = a,
                                        heightCm = h,
                                        weightKg = w,
                                        targetKg = tg,
                                        activity = activity
                                    ),
                                    w
                                )
                                onDone()
                            }
                        }
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) { Text("完成，开始使用", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            "下一步：到「我的 → 拍照识别设置」填写阿里云百炼 API Key（可点「测试连接」验证），就能拍照或打字让 AI 算热量。",
            color = C.muted,
            fontSize = 11.5.sp,
            lineHeight = 18.sp
        )
    }
}
