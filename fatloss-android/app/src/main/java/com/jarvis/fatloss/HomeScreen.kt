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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.roundToInt

@Composable
fun HomeScreen(store: AppStore, showToast: (String) -> Unit) {
    val s = store.state
    val today = todayStr()
    val intake = s.intakeOn(today)
    val macros = s.macrosOn(today)
    val targets = macroTargets(s.profile)
    val b = budget(s.profile)
    val t = tdee(s.profile)
    val exercise = s.exerciseOn(today)
    val remain = b - intake
    val deficit = t + exercise - intake
    val water = s.waterOn(today)
    val meals = s.mealsOn(today).sortedBy { it.time }
    val completed = s.completedOn(today)
    val activeReminders = s.reminders.filter { it.enabled }

    var editingMeal by remember { mutableStateOf<Meal?>(null) }
    var editWater by remember { mutableStateOf(false) }
    var editExercise by remember { mutableStateOf(false) }

    ScreenColumn {
        TopBar(
            title = "${greeting()}，${s.profile.name}",
            subtitle = "${prettyDate()} · 已坚持 ${s.weightDays()} 天",
            emoji = "💪"
        )

        // ----- Calorie ring card -----
        PCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(138.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 12.dp.toPx()
                        val inset = stroke / 2
                        val arcSize = Size(size.width - stroke, size.height - stroke)
                        drawArc(
                            color = C.faint,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(stroke, cap = StrokeCap.Round)
                        )
                        val sweep = 360f * (intake.toFloat() / b.coerceAtLeast(1)).coerceIn(0f, 1f)
                        if (sweep > 0.5f) {
                            drawArc(
                                brush = Brush.linearGradient(listOf(Color(0xFF1FC98C), Color(0xFF0E8A5C))),
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(stroke, cap = StrokeCap.Round)
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (remain >= 0) fmtKcal(remain) else "−${fmtKcal(-remain)}",
                            color = if (remain < 0) C.danger else C.ink,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp
                        )
                        Text("还可摄入 kcal", color = C.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    InfoRow("今日预算", fmtKcal(b), "kcal")
                    HorizontalDivider(color = C.line, thickness = 1.dp)
                    InfoRow("已摄入", fmtKcal(intake), "kcal")
                    HorizontalDivider(color = C.line, thickness = 1.dp)
                    InfoRow("运动消耗 ✎", "$exercise", "kcal", onClick = { editExercise = true })
                }
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = C.line, thickness = 1.dp)
            Spacer(Modifier.height(10.dp))
            if (remain < 0) {
                Text(
                    buildAnnotatedString {
                        append("已超出预算 ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = C.ink)) { append("${fmtKcal(-remain)} kcal") }
                        append("。明天回到预算内即可，不必用极端节食去“补昨天的账”。")
                    },
                    color = C.muted,
                    fontSize = 11.5.sp,
                    lineHeight = 18.sp
                )
            } else {
                Text(
                    "预算 = 每日消耗 ${fmtKcal(t)} − 减脂缺口 500，已向下取整。",
                    color = C.muted,
                    fontSize = 11.5.sp,
                    lineHeight = 18.sp
                )
            }
        }

        Spacer(Modifier.height(2.dp))

        // ----- Deficit strip -----
        val deficitBrush = if (deficit >= 0) {
            Brush.linearGradient(listOf(Color(0xFF0F8F60), Color(0xFF16A974), Color(0xFF2BBD86)))
        } else {
            Brush.linearGradient(listOf(Color(0xFFD65454), Color(0xFFEA7A5B)))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(deficitBrush)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x33FFFFFF)),
                contentAlignment = Alignment.Center
            ) { Text("🔥", fontSize = 20.sp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (deficit >= 0) "今日已形成热量缺口" else "今日热量已超出消耗",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        if (deficit >= 0) fmtKcal(deficit) else "−${fmtKcal(-deficit)}",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "kcal",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 3.dp, bottom = 3.dp)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("= 消耗 ${fmtKcal(t + exercise)}", color = Color.White.copy(alpha = 0.88f), fontSize = 11.sp, lineHeight = 16.sp)
                Text("− 摄入 ${fmtKcal(intake)}", color = Color.White.copy(alpha = 0.88f), fontSize = 11.sp, lineHeight = 16.sp)
            }
        }

        Spacer(Modifier.height(14.dp))

        // ----- Macros -----
        PCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("三大营养素", color = C.ink, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                Text(
                    "蛋白完成 ${(macros.p * 100f / targets.p.coerceAtLeast(1)).toInt().coerceIn(0, 999)}%",
                    color = C.muted,
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MacroCol("蛋白质", macros.p, targets.p, C.accent, Modifier.weight(1f))
                MacroCol("碳水", macros.c, targets.c, C.blue, Modifier.weight(1f))
                MacroCol("脂肪", macros.f, targets.f, C.amber, Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(6.dp))

        // ----- Meals -----
        SectionTitle("今日饮食", "共 ${meals.size} 条")
        PCard(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 8.dp)) {
            if (meals.isEmpty()) {
                Text(
                    "还没有记录，点下方绿色相机拍一张，AI 帮你算热量。",
                    color = C.muted,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            } else {
                meals.forEachIndexed { i, meal ->
                    MealRow(meal, onClick = { editingMeal = meal })
                    if (i != meals.lastIndex) HorizontalDivider(color = C.line, thickness = 1.dp)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // ----- Water -----
        PCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(C.blueSoft),
                    contentAlignment = Alignment.Center
                ) { Text("💧", fontSize = 20.sp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).clickable { editWater = true }) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("%.2f".format(water / 1000.0), color = C.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(" / 2.0 L 今日饮水", color = C.muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp, bottom = 1.dp))
                        Text(" ✎", color = C.muted, fontSize = 10.sp, modifier = Modifier.padding(bottom = 1.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    ProgressBar(water / 2000f, C.blue, Modifier.fillMaxWidth())
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(C.blueSoft)
                        .clickable {
                            if (water >= 2000) {
                                showToast("今日饮水目标已完成 💧")
                            } else {
                                val n = store.addWater()
                                showToast("已记录饮水 250ml · 今日 ${"%.2f".format(n / 1000.0)}L")
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text("+250ml", color = Color(0xFF2563C9), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // ----- Reminders (today) -----
        SectionTitle("今日提醒", "点圆形勾选完成")
        PCard(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 7.dp, bottom = 7.dp)) {
            if (activeReminders.isEmpty()) {
                Text("没有开启的提醒，去「提醒」页开启或新建。", color = C.muted, fontSize = 12.5.sp, modifier = Modifier.padding(vertical = 8.dp))
            } else {
                activeReminders.take(3).forEachIndexed { i, r ->
                    val done = r.id in completed
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { store.toggleReminderDone(r.id) }
                            .padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CheckDot(done) { store.toggleReminderDone(r.id) }
                        Spacer(Modifier.width(11.dp))
                        Text(r.icon, fontSize = 17.sp, modifier = Modifier.width(24.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                r.name,
                                color = if (done) C.muted else C.ink,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(r.sub, color = C.muted, fontSize = 11.5.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                    if (i != activeReminders.take(3).lastIndex) HorizontalDivider(color = C.line, thickness = 1.dp)
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // ----- Tips -----
        SectionTitle("今日建议", "根据今日记录生成")
        PCard(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 8.dp)) {
            val proteinLeft = (targets.p - macros.p).coerceAtLeast(0)
            val tips = listOf(
                Triple(
                    "🥩",
                    C.accentSoft,
                    Pair(
                        if (proteinLeft > 0) "蛋白质还差 ${proteinLeft}g。" else "蛋白质已达标。",
                        if (proteinLeft > 0) "晚餐优先选鸡胸肉、鱼虾或豆腐，每餐 25g 以上蛋白能保住肌肉，减下去的是脂肪而不是代谢。"
                        else "保持每餐一掌心蛋白，配合力量训练，减脂同时守住肌肉与代谢。"
                    )
                ),
                Triple(
                    "💧",
                    C.blueSoft,
                    Pair(
                        if (water < 2000) "今天还差 ${2000 - water} ml 水。" else "今天的水喝够了。",
                        "水分不够时体重和饥饿感都会波动，少量多次比一次猛灌更有效。"
                    )
                ),
                Triple(
                    "🚶",
                    C.amberSoft,
                    Pair(
                        if (exercise < 200) "今日运动消耗 ${exercise} kcal。" else "今日运动消耗 ${exercise} kcal，不错。",
                        if (exercise < 200) "晚饭后散步 20 分钟，再加 2 轮深蹲或俯卧撑，把活动量补上。"
                        else "保持这个活动量，周三、周六再加一次 20 分钟抗阻训练，保住肌肉。"
                    )
                )
            )
            tips.forEachIndexed { i, (emoji, bg, texts) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 11.dp)) {
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(bg),
                        contentAlignment = Alignment.Center
                    ) { Text(emoji, fontSize = 15.sp) }
                    Spacer(Modifier.width(11.dp))
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = C.ink)) { append(texts.first) }
                            append(texts.second)
                        },
                        color = C.ink2,
                        fontSize = 12.5.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (i != tips.lastIndex) HorizontalDivider(color = C.line, thickness = 1.dp)
            }
        }
    }

    // Meal edit / delete
    editingMeal?.let { meal ->
        MealEditDialog(
            meal = meal,
            onDismiss = { editingMeal = null },
            onSave = { updated ->
                store.updateMeal(updated)
                editingMeal = null
                showToast("已修改：${updated.name}")
            },
            onDelete = {
                store.deleteMeal(meal.id)
                editingMeal = null
                showToast("已删除：${meal.name}")
            }
        )
    }
    if (editWater) {
        NumberEditDialog(
            title = "修改今日饮水",
            label = "今日已喝（ml）",
            initial = water.toString(),
            suffix = "ml",
            hint = "范围 0–5000 ml，按实际喝的量填。",
            onDismiss = { editWater = false },
            onSave = { v ->
                store.setWaterToday(v)
                editWater = false
                showToast("今日饮水已改为 ${"%.2f".format(v / 1000.0)} L")
            }
        )
    }
    if (editExercise) {
        NumberEditDialog(
            title = "修改今日运动消耗",
            label = "运动消耗（kcal）",
            initial = exercise.toString(),
            suffix = "kcal",
            hint = "填错或忘记记录时可以在这里改，范围 0–5000 kcal。",
            onDismiss = { editExercise = false },
            onSave = { v ->
                store.setExerciseToday(v)
                editExercise = false
                showToast("今日运动消耗已改为 $v kcal")
            }
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String, unit: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = C.muted, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
        NumberWithUnit(value, unit)
    }
}

@Composable
private fun NumberEditDialog(
    title: String,
    label: String,
    initial: String,
    suffix: String,
    hint: String,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White)
                .padding(20.dp)
        ) {
            Text(title, color = C.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(hint, color = C.muted, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter(Char::isDigit).take(4) },
                singleLine = true,
                label = { Text(label) },
                suffix = { Text(suffix, color = C.muted, fontSize = 13.sp) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                            val v = text.toIntOrNull()
                            if (v == null || v < 0 || v > 5000) error = "请输入 0–5000 的整数"
                            else onSave(v)
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) { Text("保存", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun MealEditDialog(meal: Meal, onDismiss: () -> Unit, onSave: (Meal) -> Unit, onDelete: () -> Unit) {
    var name by remember { mutableStateOf(meal.name) }
    var time by remember { mutableStateOf(meal.time) }
    var kcal by remember { mutableStateOf(meal.kcal.toString()) }
    var p by remember { mutableStateOf(meal.protein.roundToInt().toString()) }
    var c by remember { mutableStateOf(meal.carbs.roundToInt().toString()) }
    var f by remember { mutableStateOf(meal.fat.roundToInt().toString()) }
    var error by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White)
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("修改饮食记录", color = C.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(24) },
                label = { Text("名称") },
                singleLine = true,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it.take(5) },
                    label = { Text("时间 HH:MM") },
                    singleLine = true,
                    colors = fieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = kcal,
                    onValueChange = { kcal = it.filter(Char::isDigit).take(4) },
                    label = { Text("热量") },
                    suffix = { Text("kcal", color = C.muted, fontSize = 11.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = p,
                    onValueChange = { p = it.filter(Char::isDigit).take(3) },
                    label = { Text("蛋白 g") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = c,
                    onValueChange = { c = it.filter(Char::isDigit).take(3) },
                    label = { Text("碳水 g") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = f,
                    onValueChange = { f = it.filter(Char::isDigit).take(3) },
                    label = { Text("脂肪 g") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }
            if (error.isNotEmpty()) {
                Text(error, color = C.danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(14.dp))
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
                            val n = name.trim()
                            val t = time.trim().replace('：', ':')
                            val parts = t.split(":")
                            val hh = parts.getOrNull(0)?.toIntOrNull()
                            val mm = parts.getOrNull(1)?.toIntOrNull()
                            val k = kcal.toIntOrNull()
                            val pv = p.toIntOrNull() ?: 0
                            val cv = c.toIntOrNull() ?: 0
                            val fv = f.toIntOrNull() ?: 0
                            when {
                                n.isEmpty() -> error = "请填写食物名称"
                                parts.size != 2 || hh == null || mm == null || hh !in 0..23 || mm !in 0..59 -> error = "时间格式应为 HH:MM，如 12:30"
                                k == null || k !in 0..5000 -> error = "热量请填 0–5000 kcal"
                                else -> onSave(
                                    meal.copy(
                                        name = n,
                                        time = "%02d:%02d".format(hh, mm),
                                        kcal = k,
                                        protein = pv.toDouble(),
                                        carbs = cv.toDouble(),
                                        fat = fv.toDouble(),
                                        tag = "manual"
                                    )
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
private fun MacroCol(label: String, value: Int, target: Int, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(C.bg)
            .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 9.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = C.muted, fontSize = 11.sp)
            Text("/${target}g", color = C.muted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$value", color = C.ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            Text("g", color = C.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        ProgressBar(value.toFloat() / target.coerceAtLeast(1), color)
    }
}

@Composable
private fun MealRow(meal: Meal, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(C.accentSoft),
            contentAlignment = Alignment.Center
        ) { Text(meal.emoji, fontSize = 20.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                meal.name,
                color = C.ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(meal.time, color = C.muted, fontSize = 11.5.sp)
                Spacer(Modifier.width(6.dp))
                if (meal.tag == "ai") {
                    BadgePill("AI 识别", C.violetSoft, C.violet)
                } else {
                    BadgePill("手动记录", Color(0xFFEEF1F0), C.muted)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(fmtKcal(meal.kcal), color = C.ink, fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold)
            Text("kcal", color = C.muted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 2.dp, bottom = 1.dp))
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    danger: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White)
            .padding(20.dp)
    ) {
        Text(title, color = C.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(message, color = C.ink2, fontSize = 13.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(18.dp))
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
                    .background(if (danger) C.danger else C.accent)
                    .clickable(onClick = onConfirm)
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) { Text(confirmText, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold) }
        }
    }
}
