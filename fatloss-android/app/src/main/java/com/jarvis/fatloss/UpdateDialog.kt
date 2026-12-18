package com.jarvis.fatloss

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 应用内更新弹窗：检查 GitHub Release → 下载新版 APK → 调起系统安装器。
 * phase: checking / latest / found / needPerm / downloading / done / error
 */
@Composable
fun UpdateDialog(currentVersion: String, onDismiss: () -> Unit, onChecked: (UpdateInfo?) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val main = remember { Handler(Looper.getMainLooper()) }

    var phase by remember { mutableStateOf("checking") }
    var info by remember { mutableStateOf<UpdateInfo?>(null) }
    var err by remember { mutableStateOf("") }
    var pct by remember { mutableStateOf(0) }
    var pendingPerm by remember { mutableStateOf(false) }
    var failKind by remember { mutableStateOf("check") }

    fun check() {
        phase = "checking"
        err = ""
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { Updates.fetch() } }
            r.onSuccess { inf ->
                info = inf
                val newer = Updates.isNewer(inf.version, currentVersion)
                onChecked(if (newer) inf else null)
                phase = if (newer) "found" else "latest"
            }.onFailure { e ->
                failKind = "check"
                err = Updates.friendlyError(e)
                phase = "error"
            }
        }
    }

    fun startDownload() {
        val url = info?.apkUrl
        if (url.isNullOrBlank()) {
            err = "该版本没有可下载的 APK 附件"
            phase = "error"
            return
        }
        if (!Updates.canInstall(ctx)) {
            pendingPerm = true
            phase = "needPerm"
            Updates.openInstallPermission(ctx)
            return
        }
        pendingPerm = false
        err = ""
        pct = 0
        phase = "downloading"
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    Updates.download(ctx, url) { p -> main.post { pct = p } }
                }
            }
            outcome.onSuccess { file ->
                pct = 100
                runCatching { Updates.install(ctx, file) }.onSuccess {
                    phase = "done"
                }.onFailure { e ->
                    failKind = "download"
                    err = "无法启动安装器：${e.message ?: "未知错误"}"
                    phase = "error"
                }
            }.onFailure { e ->
                failKind = "download"
                err = Updates.friendlyError(e)
                phase = "error"
            }
        }
    }

    // 从「允许安装未知应用」系统设置返回后自动继续下载安装
    val lifecycle = (ctx as? LifecycleOwner)?.lifecycle
    DisposableEffect(lifecycle) {
        if (lifecycle == null) return@DisposableEffect onDispose {}
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && pendingPerm && phase == "needPerm") {
                if (Updates.canInstall(ctx)) {
                    pendingPerm = false
                    startDownload()
                }
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(Unit) { check() }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White)
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("检查更新", color = C.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("当前 v$currentVersion", color = C.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text("更新来源：github.com/CoffeeCatRush/qingjian 的 Releases", color = C.muted, fontSize = 11.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(14.dp))

            val inf = info
            when (phase) {
                "checking" -> {
                    HintBox("accentSoft") { Text("正在检查更新…", color = C.accent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold) }
                }
                "latest" -> {
                    HintBox("accentSoft") {
                        Text("✅ 当前已是最新版本 v$currentVersion", color = C.accent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp)
                    }
                }
                "error" -> {
                    HintBox("dangerSoft") {
                        Text("❌ $err", color = C.danger, fontSize = 12.5.sp, lineHeight = 18.sp)
                    }
                }
                else -> {
                    if (inf != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(C.amberSoft)
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text("发现新版本 v${inf.version}", color = Color(0xFFC26A22), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        val notes = cleanNotes(inf.notes)
                        if (notes.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(notes, color = C.ink2, fontSize = 12.sp, lineHeight = 19.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    when (phase) {
                        "needPerm" -> {
                            HintBox("amberSoft") {
                                Text(
                                    "需要先允许「安装未知应用」：在打开的系统设置页里打开「允许来自此来源的应用」，返回这里会自动继续。",
                                    color = Color(0xFFC26A22),
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                        "downloading" -> {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(C.bg)
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth((pct.coerceIn(0, 100)) / 100f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(C.accent)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("正在下载新版安装包… $pct%（约 14 MB）", color = C.muted, fontSize = 12.sp)
                        }
                        "done" -> {
                            HintBox("accentSoft") {
                                Text(
                                    "✅ 已下载并调起系统安装器，按提示完成安装即可。升级不会清除你的记录、提醒与 API Key。",
                                    color = C.accent,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (phase) {
                    "checking" -> {
                        DialogBtn("取消", Modifier.weight(1f)) { onDismiss() }
                    }
                    "latest" -> {
                        DialogBtn("关闭", Modifier.weight(1f)) { onDismiss() }
                        DialogBtn("重新检查", Modifier.weight(1f), primary = true) { check() }
                    }
                    "error" -> {
                        DialogBtn("关闭", Modifier.weight(1f)) { onDismiss() }
                        DialogBtn("重试", Modifier.weight(1f), primary = true) {
                            if (failKind == "download" && info != null) startDownload() else check()
                        }
                    }
                    "found" -> {
                        DialogBtn("稍后再说", Modifier.weight(1f)) { onDismiss() }
                        DialogBtn("下载并安装", Modifier.weight(1.2f), primary = true) { startDownload() }
                    }
                    "needPerm" -> {
                        DialogBtn("稍后再说", Modifier.weight(1f)) { onDismiss() }
                        DialogBtn("去设置", Modifier.weight(1f), primary = true) { Updates.openInstallPermission(ctx) }
                    }
                    "downloading" -> {
                        DialogBtn("正在下载 $pct%…", Modifier.weight(1f), enabled = false) {}
                    }
                    "done" -> {
                        DialogBtn("完成", Modifier.weight(1f)) { onDismiss() }
                        DialogBtn("重新打开安装器", Modifier.weight(1.2f), primary = true) {
                            val f = Updates.apkFile(ctx)
                            if (f.exists()) {
                                runCatching { Updates.install(ctx, f) }.onFailure { e ->
                                    err = "无法启动安装器：${e.message ?: "未知错误"}"
                                    phase = "error"
                                }
                            } else {
                                phase = "found"
                            }
                        }
                    }
                    else -> DialogBtn("关闭", Modifier.weight(1f)) { onDismiss() }
                }
            }
        }
    }
}

@Composable
private fun HintBox(kind: String, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (kind == "dangerSoft") C.dangerSoft else if (kind == "amberSoft") C.amberSoft else C.accentSoft)
            .padding(horizontal = 12.dp, vertical = 11.dp)
    ) { content() }
}

@Composable
private fun DialogBtn(
    text: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (primary) C.accent else C.bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (primary) Color.White else C.ink2,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

private fun cleanNotes(raw: String): String =
    raw.lines().map { line ->
        val t = line.trim()
        when {
            t.startsWith("### ") -> t.removePrefix("### ")
            t.startsWith("## ") -> t.removePrefix("## ")
            t.startsWith("- ") -> "· " + t.removePrefix("- ")
            else -> t
        }
    }.joinToString("\n").trim()
