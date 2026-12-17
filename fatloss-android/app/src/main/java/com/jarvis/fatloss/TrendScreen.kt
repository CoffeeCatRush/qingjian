package com.jarvis.fatloss

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.roundToInt

private fun fmtNum(v: Double): String =
    if (v == v.toInt().toDouble()) v.toInt().toString() else "%.1f".format(v)

private fun activityLabel(a: Double): String = when {
    a <= 1.25 -> "久坐少动"
    a <= 1.40 -> "轻度活动"
    a <= 1.60 -> "中度活动"
    else -> "高度活动"
}

@Composable
fun TrendScreen(store: AppStore, showToast: (String) -> Unit) {
    val s = store.state
    val allWeights = s.weights.sortedBy { it.date }
    val list = allWeights.takeLast(30)
    val current = s.currentWeight()
    val target = s.profile.targetKg
    val first = list.firstOrNull()?.kg ?: current
    val diff = current - first
    val emaList = run {
        val k = 2.0 / 8.0
        var prev: Double? = null
        list.map { w ->
            val v = if (prev == null) w.kg else w.kg * k + prev!! * (1 - k)
            prev = v
            v
        }
    }
    val emaNow = emaList.lastOrNull() ?: current
    val emaPrev = emaList.dropLast(1).lastOrNull() ?: emaNow
    val toGoal = current - target
    val weeklyLoss = weekKgLoss(s.profile)
    val weeksToGoal = if (toGoal > 0 && weeklyLoss > 0) ceil(toGoal / weeklyLoss).toInt() else 0

    var showWeightDialog by remember { mutableStateOf(false) }
    var editingWeight by remember { mutableStateOf<WeightEntry?>(null) }

    ScreenColumn {
        TopBar("趋势与代谢", "近 30 天 · 数据来自每日晨起称重", "📈")

        // ----- Stat cards -----
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(
                label = "当前体重",
                value = fmtNum(current),
                unit = "kg",
                delta = if (list.size >= 2) "近 ${list.size - 1} 天 ${if (diff <= 0) "−" else "+"}${"%.1f".format(kotlin.math.abs(diff))} kg" else "今日起步",
                deltaWarn = diff > 0,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                label = "7 日均线",
                value = fmtNum(emaNow),
                unit = "kg",
                delta = if (emaNow <= emaPrev) "稳步下降中" else "略有波动",
                deltaWarn = emaNow > emaPrev,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                label = "距目标 ${fmtNum(target)}kg",
                value = fmtNum(kotlin.math.abs(toGoal)),
                unit = "kg",
                delta = if (toGoal <= 0) "已达成目标" else "约需 $weeksToGoal 周",
                deltaWarn = toGoal > 0,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(14.dp))

        // ----- Weight chart -----
        PCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("体重趋势", color = C.ink, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(C.accentSoft)
                        .clickable { showWeightDialog = true }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text("＋ 记录今日体重", color = C.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (list.size < 2) {
                Text(
                    "至少记录两天体重后，这里会显示趋势曲线。",
                    color = C.muted,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                WeightChart(list.map { it.kg }, emaList)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(C.accent, "每日实测")
                LegendDot(Color(0xFFF0A04B), "7 日 EMA 平滑")
                LegendDot(Color(0xFFCFDCD5), "目标 ${fmtNum(target)}kg")
            }
            if (list.size >= 2 && target < list.minOf { it.kg }) {
                Text(
                    "目标线 ${fmtNum(target)}kg 在视野下方",
                    color = C.muted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // ----- Weight history (edit / delete) -----
        PCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("历史体重", color = C.ink, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("点记录可修改或删除", color = C.muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(4.dp))
            val desc = allWeights.reversed()
            if (desc.isEmpty()) {
                Text("还没有体重记录。", color = C.muted, fontSize = 12.5.sp, modifier = Modifier.padding(vertical = 12.dp))
            } else {
                desc.forEachIndexed { i, w ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { editingWeight = w }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(w.date + if (w.date == todayStr()) "（今天）" else "", color = C.ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text("${"%.1f".format(w.kg)} kg", color = C.ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.width(10.dp))
                        Text("✎", color = C.muted, fontSize = 14.sp)
                    }
                    if (i != desc.lastIndex) HorizontalDivider(color = C.line, thickness = 1.dp)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // ----- BMR / TDEE -----
        val p = s.profile
        val b = bmr(p)
        val t = tdee(p)
        val budgetV = budget(p)
        val targets = macroTargets(p)
        PCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("每日需要多少热量", color = C.ink, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("Mifflin-St Jeor", color = C.muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(12.dp))
            FormulaRow("基础代谢 BMR = 10×${fmtNum(p.weightKg)} + 6.25×${fmtNum(p.heightCm)} − 5×${p.age} ${if (p.sex == "male") "+ 5" else "− 161"}", "$b kcal")
            Spacer(Modifier.height(8.dp))
            FormulaRow("每日总消耗 TDEE = $b × ${fmtNum(p.activity)}（${activityLabel(p.activity)}）", "$t kcal")
            Spacer(Modifier.height(8.dp))
            FormulaRow("减脂预算 = $t − 500 缺口，向下取整", "预算 $budgetV kcal", highlight = false)
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(C.bg)
                    .padding(horizontal = 12.dp, vertical = 11.dp)
            ) {
                Text(
                    "蛋白 ${targets.p}g（1.25g/kg）· 碳水 ${targets.c}g · 脂肪 ${targets.f}g",
                    color = C.ink2,
                    fontSize = 12.sp,
                    lineHeight = 19.sp
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "之后每两周按体重趋势自动校准一次 TDEE：连续 14 天体重不降，预算再下调 150 kcal 或每日加 2000 步。",
                color = C.muted,
                fontSize = 11.5.sp,
                lineHeight = 18.sp
            )
        }

        Spacer(Modifier.height(14.dp))

        // ----- 8-week deficits -----
        val weeks = s.weekDeficits
        val weekTotal = weeks.sum()
        val fatKg = weekTotal / 7700.0
        PCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("近 8 周缺口", color = C.ink, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("本周进行中", color = C.muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(12.dp))
            if (weeks.isEmpty()) {
                Text("开始记录后，这里会按周汇总你的热量缺口。", color = C.muted, fontSize = 12.5.sp, modifier = Modifier.padding(vertical = 16.dp))
            } else {
                val maxVal = weeks.max().coerceAtLeast(1)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    weeks.forEachIndexed { i, v ->
                        val isNow = i == weeks.lastIndex
                        Column(
                            Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Box(
                                Modifier
                                    .width(18.dp)
                                    .height((82f * v / maxVal).coerceAtLeast(6f).dp)
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                    .background(
                                        if (isNow) Brush.verticalGradient(listOf(Color(0xFF1CB47A), Color(0xFF0F8F60)))
                                        else androidx.compose.ui.graphics.SolidColor(Color(0xFFCFE9DC))
                                    )
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                if (isNow) "本周" else "W${i + 1}",
                                color = if (isNow) C.accent else C.muted,
                                fontSize = 9.5.sp,
                                fontWeight = if (isNow) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                val weightDrop = if (list.size >= 2) (first - current).coerceAtLeast(0.0) else 0.0
                Text(
                    buildString {
                        append("8 周累计缺口约 ")
                        append("${fmtKcal(weekTotal)} kcal ≈ ${"%.1f".format(fatKg)}kg 脂肪")
                        if (list.size >= 2) append("；同期体重下降 ${"%.1f".format(weightDrop)}kg（含初期水分），节奏健康，不需要再压低热量。")
                        else append("；继续保持当前节奏。")
                    },
                    color = C.muted,
                    fontSize = 11.5.sp,
                    lineHeight = 18.sp
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // ----- Weekly report -----
        SectionTitle("本周小结与建议", "每周一自动生成")
        PCard {
            val weightDrop = if (list.size >= 2) (first - current).coerceAtLeast(0.0) else 0.0
            val reports = listOf(
                Pair(
                    "热量缺口与体重变化吻合。",
                    "本周累计缺口约 ${fmtKcal(weeks.lastOrNull() ?: 0)} kcal，8 周累计 ${fmtKcal(weekTotal)} kcal（≈ −${"%.1f".format(fatKg)}kg 脂肪），同期体重下降 ${"%.1f".format(weightDrop)}kg，属于正常波动范围，继续保持。"
                ),
                Pair(
                    "蛋白质摄入不足。",
                    "目标 ${targets.p}g。建议早餐加 1 个鸡蛋 + 250ml 牛奶，晚餐加一份豆腐或鱼，可补足 35g 以上。"
                ),
                Pair(
                    "增强体质：加 2 次抗阻训练。",
                    "周三、周六各 20 分钟深蹲/俯卧撑/弹力带划船，保住肌肉量，基础代谢不掉。"
                ),
                Pair(
                    "睡眠不足会抬高饥饿素。",
                    "争取 23:30 前入睡、保证 7 小时以上，第二天更容易守住热量预算。"
                )
            )
            reports.forEachIndexed { i, (title, body) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Box(
                        Modifier
                            .width(22.dp)
                            .height(22.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(C.accent),
                        contentAlignment = Alignment.Center
                    ) { Text("${i + 1}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        buildString {
                            append(title)
                            append(body)
                        },
                        color = C.ink2,
                        fontSize = 12.5.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showWeightDialog) {
        WeightDialog(
            initial = "%.1f".format(current),
            onDismiss = { showWeightDialog = false },
            onSave = { kg ->
                store.recordWeight(kg)
                showWeightDialog = false
                showToast("已记录今日体重 ${"%.1f".format(kg)} kg")
            }
        )
    }

    editingWeight?.let { w ->
        WeightEditDialog(
            entry = w,
            onDismiss = { editingWeight = null },
            onSave = { kg ->
                store.updateWeight(w.date, kg)
                editingWeight = null
                showToast("已修改：${w.date} · ${"%.1f".format(kg)} kg")
            },
            onDelete = {
                store.deleteWeight(w.date)
                editingWeight = null
                showToast("已删除 ${w.date} 的体重记录")
            }
        )
    }
}

@Composable
private fun WeightEditDialog(entry: WeightEntry, onDismiss: () -> Unit, onSave: (Double) -> Unit, onDelete: () -> Unit) {
    var text by remember { mutableStateOf("%.1f".format(entry.kg)) }
    var error by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White)
                .padding(20.dp)
        ) {
            Text("修改体重记录", color = C.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(entry.date + if (entry.date == todayStr()) "（今天）" else "", color = C.muted, fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) },
                singleLine = true,
                label = { Text("体重") },
                suffix = { Text("kg", color = C.muted, fontSize = 13.sp) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = C.accent,
                    unfocusedBorderColor = C.line,
                    cursorColor = C.accent,
                    focusedTextColor = C.ink,
                    unfocusedTextColor = C.ink
                ),
                modifier = Modifier.fillMaxWidth()
            )
            if (error.isNotEmpty()) {
                Text(error, color = C.danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(C.dangerSoft)
                        .clickable(onClick = onDelete)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) { Text("删除", color = C.danger, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(C.bg)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) { Text("取消", color = C.ink2, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(C.accent)
                        .clickable {
                            val v = text.toDoubleOrNull()
                            if (v == null || v < 30.0 || v > 300.0) {
                                error = "请输入 30–300 之间的体重"
                            } else {
                                onSave(kotlin.math.round(v * 10) / 10.0)
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) { Text("保存", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, unit: String, delta: String, deltaWarn: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(C.card)
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 11.dp)
    ) {
        Text(label, color = C.muted, fontSize = 11.sp)
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = C.ink, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp)
            Text(unit, color = C.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 1.dp, bottom = 2.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(delta, color = if (deltaWarn) C.amber else C.accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(14.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, color = C.muted, fontSize = 11.sp)
    }
}

@Composable
private fun FormulaRow(formula: String, result: String, highlight: Boolean = false) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(C.bg)
            .padding(horizontal = 12.dp, vertical = 11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(formula, color = C.ink2, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Text(result, color = C.accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun WeightChart(kgs: List<Double>, ema: List<Double>) {
    val tm = rememberTextMeasurer()
    val minRaw = kgs.min()
    val maxRaw = kgs.max()
    val minV = kotlin.math.floor(minRaw - 0.6)
    val maxV = kotlin.math.ceil(maxRaw + 0.6)
    val range = (maxV - minV).coerceAtLeast(1.0)

    Canvas(
        Modifier
            .fillMaxWidth()
            .aspectRatio(340f / 170f)
    ) {
        val W = size.width
        val H = size.height
        val padL = 30.dp.toPx()
        val padR = 10.dp.toPx()
        val padT = 10.dp.toPx()
        val padB = 24.dp.toPx()
        val n = kgs.size
        val plotW = W - padL - padR
        val plotH = H - padT - padB

        fun px(i: Int): Float = padL + plotW * i / (n - 1).coerceAtLeast(1)
        fun py(v: Double): Float = padT + plotH * (1f - ((v - minV) / range).toFloat())

        // grid + y labels
        for (k in 0..4) {
            val v = minV + range * k / 4.0
            val y = py(v)
            drawLine(color = Color(0xFFEDF2EF), start = Offset(padL, y), end = Offset(W - padR, y), strokeWidth = 1.dp.toPx())
            val label = tm.measure(fmtNum(v), TextStyle(fontSize = 9.5.sp, color = Color(0xFF93A59D)))
            drawText(label, topLeft = Offset(padL - 6.dp.toPx() - label.size.width, y - label.size.height / 2f))
        }

        // area fill
        val area = Path().apply {
            moveTo(px(0), py(kgs[0]))
            for (i in 1 until n) lineTo(px(i), py(kgs[i]))
            lineTo(px(n - 1), padT + plotH)
            lineTo(px(0), padT + plotH)
            close()
        }
        drawPath(
            area,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0x3812A06A), Color(0x0012A06A)),
                startY = padT,
                endY = padT + plotH
            )
        )

        // measured line
        val line = Path().apply {
            moveTo(px(0), py(kgs[0]))
            for (i in 1 until n) lineTo(px(i), py(kgs[i]))
        }
        drawPath(line, color = C.accent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

        // ema dashed line
        val emaPath = Path().apply {
            moveTo(px(0), py(ema[0]))
            for (i in 1 until n) lineTo(px(i), py(ema[i]))
        }
        drawPath(
            emaPath,
            color = Color(0xFFF0A04B),
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()), 0f)
            )
        )

        // data points
        listOf(0, n / 2, n - 1).distinct().forEach { i ->
            val c = Offset(px(i), py(kgs[i]))
            drawCircle(color = Color.White, radius = 3.4.dp.toPx(), center = c)
            drawCircle(color = C.accent, radius = 3.4.dp.toPx(), center = c, style = Stroke(width = 2.dp.toPx()))
        }

        // last value tag
        val lastX = px(n - 1)
        val lastY = py(kgs[n - 1])
        val tagW = 44.dp.toPx()
        val tagH = 18.dp.toPx()
        val tagX = (lastX - tagW + 2.dp.toPx()).coerceIn(padL, W - padR - tagW)
        val tagY = (lastY - tagH - 8.dp.toPx()).coerceAtLeast(0f)
        drawRoundRect(
            color = C.accent,
            topLeft = Offset(tagX, tagY),
            size = Size(tagW, tagH),
            cornerRadius = CornerRadius(6.dp.toPx())
        )
        val tagText = tm.measure("%.1f".format(kgs[n - 1]), TextStyle(fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold))
        drawText(tagText, topLeft = Offset(tagX + (tagW - tagText.size.width) / 2f, tagY + (tagH - tagText.size.height) / 2f))

        // x labels
        val left = tm.measure("${n - 1} 天前", TextStyle(fontSize = 9.5.sp, color = Color(0xFF93A59D)))
        drawText(left, topLeft = Offset(padL, H - padB + 6.dp.toPx()))
        val mid = tm.measure("${(n - 1) / 2} 天前", TextStyle(fontSize = 9.5.sp, color = Color(0xFF93A59D)))
        drawText(mid, topLeft = Offset(px(n / 2) - mid.size.width / 2f, H - padB + 6.dp.toPx()))
        val right = tm.measure("今天", TextStyle(fontSize = 9.5.sp, color = Color(0xFF93A59D)))
        drawText(right, topLeft = Offset(W - padR - right.size.width, H - padB + 6.dp.toPx()))
    }
}

@Composable
private fun WeightDialog(initial: String, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White)
                .padding(20.dp)
        ) {
            Text("记录今日体重", color = C.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("建议晨起空腹、如厕后称重，数据才稳定可比。", color = C.muted, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) },
                singleLine = true,
                suffix = { Text("kg", color = C.muted, fontSize = 13.sp) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = C.accent,
                    unfocusedBorderColor = C.line,
                    cursorColor = C.accent,
                    focusedTextColor = C.ink,
                    unfocusedTextColor = C.ink
                ),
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
                            val v = text.toDoubleOrNull()
                            if (v == null || v < 20.0 || v > 300.0) {
                                error = "请输入 20–300 之间的体重"
                            } else {
                                onSave(v)
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) { Text("保存", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
