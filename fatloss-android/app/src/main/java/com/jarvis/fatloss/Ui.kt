package com.jarvis.fatloss

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------- Palette (mirrors the prototype) ----------

object C {
    val bg = Color(0xFFF5F8F6)
    val card = Color(0xFFFFFFFF)
    val ink = Color(0xFF12241D)
    val ink2 = Color(0xFF3D534A)
    val muted = Color(0xFF7B8F87)
    val line = Color(0xFFE5ECE8)
    val accent = Color(0xFF12A06A)
    val accentSoft = Color(0xFFE4F4EC)
    val amber = Color(0xFFE8833A)
    val amberSoft = Color(0xFFFDF0E3)
    val blue = Color(0xFF3B82F6)
    val blueSoft = Color(0xFFE8F0FE)
    val danger = Color(0xFFE05B5B)
    val dangerSoft = Color(0xFFFDEAEA)
    val violet = Color(0xFF7C6CF0)
    val violetSoft = Color(0xFFEEEBFD)
    val barBg = Color(0xFFE4EBE7)
    val tabIdle = Color(0xFF9AABA4)
    val faint = Color(0xFFEDF3F0)
}

// ---------- Line-icon drawing (same SVG paths as the prototype) ----------

@Composable
fun GlyphIcon(kind: String, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.width / 24f
        scale(s, s, pivot = Offset.Zero) {
            val sw = 1.9.dp.toPx() / s
            val style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun p(d: String) {
                drawPath(PathParser().parsePathString(d).toPath(), color = color, style = style)
            }
            when (kind) {
                "home" -> {
                    p("M4 11.2 12 4l8 7.2")
                    p("M6 10v9a1 1 0 0 0 1 1h10a1 1 0 0 0 1-1v-9")
                    p("M10 20v-5h4v5")
                }
                "chart" -> {
                    p("M4 19V5")
                    p("M4 19h16")
                    p("M7 15l4-4 3 2.5 5-6")
                }
                "bell" -> {
                    p("M6 9a6 6 0 1 1 12 0c0 5 2 6 2 6H4s2-1 2-6")
                    p("M10 19a2 2 0 0 0 4 0")
                }
                "user" -> {
                    drawCircle(color, radius = 3.6f, center = Offset(12f, 8f), style = style)
                    p("M5 20c1.2-3.6 3.8-5.2 7-5.2s5.8 1.6 7 5.2")
                }
                "camera" -> {
                    p("M4 8.5A2 2 0 0 1 6 6.5h2l1.2-2h5.6L16 6.5h2a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2z")
                    drawCircle(color, radius = 3.4f, center = Offset(12f, 12.5f), style = style)
                }
                "check" -> p("M4 12.5 9.5 18 20 6.5")
            }
        }
    }
}

// ---------- Building blocks ----------

@Composable
fun PCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(20.dp),
                clip = false,
                ambientColor = Color(0x1412241D),
                spotColor = Color(0x1412241D)
            )
            .clip(RoundedCornerShape(20.dp))
            .background(C.card)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun ProgressBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(5.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(C.barBg)
    ) {
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(99.dp))
                    .background(color)
            )
        }
    }
}

@Composable
fun MiniSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val bg = if (checked) C.accent else Color(0xFFD8E2DC)
    Box(
        Modifier
            .size(width = 42.dp, height = 25.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onChange(!checked) },
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            Modifier
                .padding(2.5.dp)
                .size(20.dp)
                .shadow(1.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun CheckDot(done: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (done) C.accent else Color.White)
            .border(2.dp, if (done) C.accent else Color(0xFFCFDCD5), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (done) {
            GlyphIcon("check", Color.White, Modifier.size(12.dp))
        }
    }
}

@Composable
fun TopBar(title: String, subtitle: String, emoji: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = C.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = C.muted, fontSize = 12.5.sp)
        }
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(C.accentSoft),
            contentAlignment = Alignment.Center
        ) {
            Text(emoji, fontSize = 18.sp)
        }
    }
}

@Composable
fun SectionTitle(title: String, trailing: String = "") {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = C.ink2, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (trailing.isNotEmpty()) {
            Text(trailing, color = C.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun BadgePill(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, color = fg, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp)
    }
}

@Composable
fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 110.dp),
        content = content
    )
}

// ---------- Bottom bar ----------

@Composable
fun BottomBar(tab: Int, onTab: (Int) -> Unit, onFab: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Color.White)
            .padding(top = 30.dp)
            .navigationBarsPadding()
    ) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            HorizontalDivider(color = C.line, thickness = 1.dp)
            Row(Modifier.fillMaxWidth().height(76.dp)) {
                BottomTab("home", "今日", 0, tab, onTab, Modifier.weight(1f))
                BottomTab("chart", "趋势", 1, tab, onTab, Modifier.weight(1f))
                Spacer(Modifier.weight(1f))
                BottomTab("bell", "提醒", 2, tab, onTab, Modifier.weight(1f))
                BottomTab("user", "我的", 3, tab, onTab, Modifier.weight(1f))
            }
        }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .size(62.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = Color(0x6610967A),
                    spotColor = Color(0x6610967A)
                )
                .border(5.dp, C.bg, CircleShape)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF16B075), Color(0xFF0E8A5C))))
                .clickable(onClick = onFab),
            contentAlignment = Alignment.Center
        ) {
            GlyphIcon("camera", Color.White, Modifier.size(27.dp))
        }
    }
}

@Composable
private fun BottomTab(icon: String, label: String, index: Int, current: Int, onTab: (Int) -> Unit, modifier: Modifier = Modifier) {
    val active = current == index
    val color = if (active) C.accent else C.tabIdle
    Column(
        modifier
            .fillMaxWidth()
            .height(76.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onTab(index) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        GlyphIcon(icon, color, Modifier.size(23.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = color, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ---------- Toast ----------

@Composable
fun ToastHost(toast: String?) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        if (!toast.isNullOrEmpty()) {
            Box(
                Modifier
                    .padding(bottom = 118.dp)
                    .padding(horizontal = 28.dp)
                    .widthIn(max = 330.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color(0xEB10231C))
                    .padding(horizontal = 18.dp, vertical = 11.dp)
            ) {
                Text(
                    toast,
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ---------- Small helpers ----------

fun fmtKcal(n: Int): String = n.toString().reversed().chunked(3).joinToString(",").reversed()

@Composable
fun NumberWithUnit(value: String, unit: String, valueSize: Int = 15, unitSize: Int = 11, color: Color = C.ink, unitColor: Color = C.muted) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, color = color, fontSize = valueSize.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.width(1.dp))
        Text(unit, color = unitColor, fontSize = unitSize.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 1.dp))
    }
}

@Composable
fun VSpace(h: Dp) = Spacer(Modifier.height(h))
