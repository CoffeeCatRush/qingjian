package com.jarvis.fatloss

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

sealed class CaptureStage {
    data object Capture : CaptureStage()
    data object Scanning : CaptureStage()
    data class Result(val res: DishResult, val portion: Float) : CaptureStage()
    data class Error(val message: String) : CaptureStage()
}

@Composable
fun CaptureOverlay(
    stage: CaptureStage,
    onClose: () -> Unit,
    onShutter: () -> Unit,
    onAlbum: () -> Unit,
    onRetake: () -> Unit,
    onRetry: () -> Unit,
    onPortionChange: (Float) -> Unit,
    onConfirm: (DishResult, Float) -> Unit,
    onTextMeal: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    var showTextDialog by remember { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1512))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        when (stage) {
            is CaptureStage.Capture -> CaptureView(onClose, onShutter, onAlbum, onText = { showTextDialog = true })
            is CaptureStage.Scanning -> ScanningView()
            is CaptureStage.Result -> ResultSheet(
                res = stage.res,
                portion = stage.portion,
                onClose = onClose,
                onRetake = onRetake,
                onPortionChange = onPortionChange,
                onConfirm = { onConfirm(stage.res, stage.portion) }
            )
            is CaptureStage.Error -> ErrorView(
                message = stage.message,
                onClose = onClose,
                onRetry = onRetry,
                onOpenSettings = onOpenSettings
            )
        }
    }

    if (showTextDialog) {
        TextMealDialog(
            onDismiss = { showTextDialog = false },
            onSave = { desc ->
                showTextDialog = false
                onTextMeal(desc)
            }
        )
    }
}

@Composable
private fun CaptureView(onClose: () -> Unit, onShutter: () -> Unit, onAlbum: () -> Unit, onText: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1C2C26), Color(0xFF0B1512)),
                    center = Offset(540f, 760f),
                    radius = 1300f
                )
            )
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(50.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("拍照记一餐", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0x24FFFFFF))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) { Text("✕", color = Color.White, fontSize = 14.sp) }
            }
            Spacer(Modifier.height(56.dp))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(258.dp)
                        .clip(RoundedCornerShape(34.dp))
                        .border(2.dp, Color(0x57FFFFFF), RoundedCornerShape(34.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFFF3EDE0), Color(0xFFE3DAC7), Color(0xFFCDC2AB)),
                                center = Offset(430f, 430f),
                                radius = 600f
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .size(200.dp)
                            .clip(CircleShape)
                            .background(Color(0xB8FFFFFF))
                    )
                    Text("🍛", fontSize = 104.sp)
                }
                Spacer(Modifier.height(18.dp))
                Text("把餐盘放进框内，光线充足识别更准", color = Color(0xA8FFFFFF), fontSize = 12.5.sp)
            }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp)
                    .padding(bottom = 34.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x1FFFFFFF))
                        .clickable(onClick = onAlbum),
                    contentAlignment = Alignment.Center
                ) { Text("相册", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }

                Box(
                    Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .border(4.dp, Color(0xD9FFFFFF), CircleShape)
                        .clickable(onClick = onShutter)
                        .padding(5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                }

                Box(
                    Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x1FFFFFFF))
                        .clickable(onClick = onText),
                    contentAlignment = Alignment.Center
                ) { Text("文字", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun ScanningView() {
    val steps = listOf("识别食物种类", "估算份量与克重", "计算热量与三大营养素")
    var step by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        var i = 0
        while (true) {
            delay(750)
            i = (i + 1) % steps.size
            step = i
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xDB08120F)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                color = Color(0xFF1FC98C),
                trackColor = Color(0x2EFFFFFF),
                strokeWidth = 3.dp,
                modifier = Modifier.size(66.dp)
            )
            Spacer(Modifier.height(20.dp))
            Text("AI 正在识别这餐饭…", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(steps[step], color = Color(0x9EFFFFFF), fontSize = 12.sp)
            Spacer(Modifier.height(18.dp))
            LinearProgressIndicator(
                color = Color(0xFF1FC98C),
                trackColor = Color(0x24FFFFFF),
                modifier = Modifier
                    .width(190.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
            )
        }
    }
}

@Composable
private fun ErrorView(message: String, onClose: () -> Unit, onRetry: () -> Unit, onOpenSettings: () -> Unit) {
    val keyIssue = message.contains("API Key") || message.contains("401") || message.contains("权限") || message.contains("模型")
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1512)),
        contentAlignment = Alignment.Center
    ) {
        Column(Modifier.padding(horizontal = 34.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("😵", fontSize = 44.sp)
            Spacer(Modifier.height(12.dp))
            Text("识别失败", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(message, color = Color(0xB8FFFFFF), fontSize = 12.5.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x24FFFFFF))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) { Text("关闭", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                if (keyIssue) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(C.accent)
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) { Text("去修改 AI 设置", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                } else {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(C.accent)
                            .clickable(onClick = onRetry)
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) { Text("重试", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun ResultSheet(
    res: DishResult,
    portion: Float,
    onClose: () -> Unit,
    onRetake: () -> Unit,
    onPortionChange: (Float) -> Unit,
    onConfirm: () -> Unit
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xB80B1512))
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .background(C.bg)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 22.dp)
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color(0xFFCFDCD5))
            )
            Spacer(Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("AI 识别结果", color = C.ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(3.dp))
                    Text("请核对食物与份量 · 估算误差约 ±15%", color = C.muted, fontSize = 11.5.sp)
                }
                BadgePill("通义千问 VL", C.violetSoft, C.violet)
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(C.bg)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) { Text("✕", color = C.muted, fontSize = 12.sp) }
            }
            Spacer(Modifier.height(14.dp))

            // Dish line
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(horizontal = 13.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(C.accentSoft),
                    contentAlignment = Alignment.Center
                ) { Text(res.emoji, fontSize = 22.sp) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(res.dish, color = C.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text("识别到 ${res.items.size} 种食物", color = C.muted, fontSize = 11.5.sp)
                }
            }
            Spacer(Modifier.height(12.dp))

            // Items
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(horizontal = 13.dp, vertical = 4.dp)
            ) {
                res.items.forEachIndexed { i, item ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, color = C.ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(3.dp))
                            Text("约 ${(item.grams * portion).roundToInt()} g", color = C.muted, fontSize = 11.5.sp)
                        }
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("${(item.kcal * portion).roundToInt()}", color = C.ink, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                            Text(" kcal", color = C.muted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 1.dp))
                        }
                    }
                    if (i != res.items.lastIndex) HorizontalDivider(color = C.line, thickness = 1.dp)
                }
            }
            Spacer(Modifier.height(12.dp))

            // Portion
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("实际吃了多少", color = C.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (portion == 1f) "按 1 份估算" else "按 ${(portion * 100).roundToInt()}% 份量估算",
                        color = C.muted,
                        fontSize = 11.sp
                    )
                }
                Row(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(C.bg)
                        .padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(32.dp)
                            .alpha(if (portion <= 0.5f) 0.35f else 1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color.White)
                            .clickable(enabled = portion > 0.5f) { onPortionChange(portion - 0.25f) },
                        contentAlignment = Alignment.Center
                    ) { Text("−", color = C.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                    Text(
                        "×${portionLabel(portion)}",
                        color = C.ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(52.dp)
                    )
                    Box(
                        Modifier
                            .size(32.dp)
                            .alpha(if (portion >= 2f) 0.35f else 1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color.White)
                            .clickable(enabled = portion < 2f) { onPortionChange(portion + 0.25f) },
                        contentAlignment = Alignment.Center
                    ) { Text("＋", color = C.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                }
            }
            Spacer(Modifier.height(6.dp))

            // Total
            val total = (res.totalKcal * portion).roundToInt()
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Text("估算热量", color = C.muted, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                Text("$total", color = C.ink, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
                Text("kcal", color = C.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 2.dp, bottom = 4.dp))
            }
            Spacer(Modifier.height(2.dp))

            // Buttons
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .width(108.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFE6EDE9))
                        .clickable(onClick = onRetake)
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center
                ) { Text("重拍", color = C.ink2, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold) }
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF16B075), Color(0xFF0E8A5C))))
                        .clickable(onClick = onConfirm)
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center
                ) { Text("确认入账", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold) }
            }
        }
    }
}

private fun portionLabel(portion: Float): String {
    val v = (portion * 100).roundToInt()
    return when {
        v % 100 == 0 -> "${v / 100}.0"
        v % 10 == 0 -> "${v / 100}.${(v % 100) / 10}"
        else -> "${v / 100}.${(v % 100).toString().padStart(2, '0')}"
    }
}

@Composable
private fun TextMealDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var desc by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White)
                .padding(20.dp)
        ) {
            Text("文字记一餐", color = C.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("忘了拍照就打字描述，AI 自动估算热量和蛋白/碳水/脂肪，不用自己填。", color = C.muted, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = desc,
                onValueChange = { desc = it.take(200) },
                label = { Text("这一餐吃了什么") },
                placeholder = { Text("如：番茄炒蛋一盘 + 半碗米饭") },
                minLines = 3,
                maxLines = 5,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            if (error.isNotEmpty()) {
                Text(error, color = C.danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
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
                            val d = desc.trim()
                            if (d.isEmpty()) error = "请先描述这一餐吃了什么" else onSave(d)
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) { Text("AI 估算热量", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
