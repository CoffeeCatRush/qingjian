package com.jarvis.fatloss

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )
        setContent { AppRoot() }
    }
}

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    val store = remember { AppStore(ctx) }
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf(0) }
    var toast by remember { mutableStateOf<String?>(null) }
    var toastJob by remember { mutableStateOf<Job?>(null) }
    var stage by remember { mutableStateOf<CaptureStage?>(null) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }

    fun showToast(msg: String) {
        toast = msg
        toastJob?.cancel()
        toastJob = scope.launch {
            delay(2200)
            toast = null
        }
    }

    // Arm reminders + notification channel, and ask for notification permission once.
    LaunchedEffect(Unit) {
        Notify.ensureChannel(ctx)
        ReminderScheduler.syncAll(ctx, store.state.reminders)
    }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun startRecognition(uri: Uri) {
        stage = CaptureStage.Scanning
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val jpeg = AiClient.loadJpeg(ctx, uri)
                    AiClient.recognize(store.state.apiKey, store.state.model, jpeg)
                }
            }
            outcome.onSuccess { stage = CaptureStage.Result(it, 1f) }
                .onFailure { stage = CaptureStage.Error(it.message ?: "识别出错，请重试") }
        }
    }

    fun startTextRecognition(desc: String) {
        stage = CaptureStage.Scanning
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    AiClient.recognizeText(store.state.apiKey, store.state.model, desc)
                }
            }
            outcome.onSuccess { stage = CaptureStage.Result(it, 1f) }
                .onFailure { stage = CaptureStage.Error(it.message ?: "估算出错，请重试") }
        }
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingUri
        if (ok && uri != null) startRecognition(uri)
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) startRecognition(uri)
    }

    fun launchCamera() {
        try {
            val dir = File(ctx.cacheDir, "meal_photos").apply { mkdirs() }
            val file = File(dir, "meal_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
            pendingUri = uri
            takePicture.launch(uri)
        } catch (e: Exception) {
            showToast("无法打开相机：${e.message ?: "未知错误"}")
        }
    }

    fun launchAlbum() {
        try {
            pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (e: Exception) {
            showToast("无法打开相册：${e.message ?: "未知错误"}")
        }
    }

    fun openCamera() {
        if (store.state.apiKey.isBlank()) {
            showToast("请先在「我的 → 拍照识别设置」填写百炼 API Key")
            tab = 3
        } else {
            stage = CaptureStage.Capture
        }
    }

    fun confirmMeal(res: DishResult, portion: Float) {
        val kcal = (res.totalKcal * portion).roundToInt()
        store.addMeal(
            name = res.dish,
            kcal = kcal,
            protein = res.totalProtein * portion,
            carbs = res.totalCarbs * portion,
            fat = res.totalFat * portion,
            tag = "ai",
            emoji = res.emoji
        )
        stage = null
        tab = 0
        showToast("已入账：${res.dish} · $kcal kcal")
    }

    if (!store.state.onboarded) {
        OnboardingScreen(store) { tab = 0 }
        return
    }

    Box(Modifier.fillMaxSize().background(C.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> HomeScreen(store, ::showToast)
                    1 -> TrendScreen(store, ::showToast)
                    2 -> RemindScreen(store, ::showToast)
                    else -> MeScreen(store, ::showToast)
                }
            }
            BottomBar(tab = tab, onTab = { tab = it }, onFab = { openCamera() })
        }

        val cur = stage
        if (cur != null) {
            CaptureOverlay(
                stage = cur,
                onClose = { stage = null },
                onShutter = { launchCamera() },
                onAlbum = { launchAlbum() },
                onRetake = { stage = CaptureStage.Capture },
                onRetry = { stage = CaptureStage.Capture },
                onPortionChange = { f ->
                    val s = stage
                    if (s is CaptureStage.Result) stage = s.copy(portion = f.coerceIn(0.5f, 2f))
                },
                onConfirm = { res, portion -> confirmMeal(res, portion) },
                onTextMeal = { desc -> startTextRecognition(desc) },
                onOpenSettings = {
                    stage = null
                    tab = 3
                }
            )
        }

        ToastHost(toast)
    }
}
