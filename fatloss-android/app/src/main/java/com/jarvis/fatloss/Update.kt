package com.jarvis.fatloss

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val tag: String,
    val version: String,
    val notes: String,
    val apkUrl: String?,
    val apkName: String?,
    val pageUrl: String
)

/**
 * 应用内检查更新：读取 GitHub 仓库的最新 Release（公开仓库，无需 token）。
 * 注意：所有网络方法都是阻塞的，必须在 IO 线程调用。
 */
object Updates {
    private const val API = "https://api.github.com/repos/CoffeeCatRush/qingjian/releases/latest"
    private const val PAGE = "https://github.com/CoffeeCatRush/qingjian/releases/latest"
    private const val UA = "QingJian-Android"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    @Volatile
    private var cache: UpdateInfo? = null

    @Volatile
    private var cacheAt = 0L

    fun currentVersion(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "0.0.0"
    } catch (_: Exception) {
        "0.0.0"
    }

    /** 比较语义化版本号：latest 是否比 current 新。 */
    fun isNewer(latest: String, current: String): Boolean {
        fun parts(s: String) = s.trim().removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
        val a = parts(latest)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    fun fetch(): UpdateInfo {
        val req = Request.Builder()
            .url(API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", UA)
            .build()
        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (resp.code == 404) throw IllegalStateException("未找到发布信息（仓库可能未公开或尚无 Release）")
            if (resp.code == 403) throw IllegalStateException("请求过于频繁，请稍后再试")
            if (!resp.isSuccessful) throw IllegalStateException("GitHub 返回 HTTP ${resp.code}")
            val root = try {
                JSONObject(text)
            } catch (_: Exception) {
                throw IllegalStateException("更新信息解析失败")
            }
            val tag = root.optString("tag_name").trim()
            if (tag.isEmpty()) throw IllegalStateException("更新信息不完整")
            var apkUrl: String? = null
            var apkName: String? = null
            root.optJSONArray("assets")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val n = o.optString("name")
                    if (n.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = o.optString("browser_download_url").takeIf { it.isNotBlank() }
                        apkName = n
                        break
                    }
                }
            }
            val info = UpdateInfo(
                tag = tag,
                version = tag.removePrefix("v").removePrefix("V"),
                notes = if (root.isNull("body")) "" else root.optString("body").trim(),
                apkUrl = apkUrl,
                apkName = apkName,
                pageUrl = root.optString("html_url").ifBlank { PAGE }
            )
            cache = info
            cacheAt = System.currentTimeMillis()
            return info
        }
    }

    /** 自动静默检查用：10 分钟内复用上次结果，避免频繁切页重复请求 GitHub。 */
    @Synchronized
    fun fetchCached(): UpdateInfo {
        val c = cache
        if (c != null && System.currentTimeMillis() - cacheAt < 10 * 60 * 1000L) return c
        return fetch()
    }

    fun apkFile(ctx: Context): File = File(ctx.cacheDir, "updates/qingjian-update.apk")

    /** 下载 APK 到应用缓存目录；onProgress 回调 0..100。返回下载好的文件。 */
    fun download(ctx: Context, url: String, onProgress: (Int) -> Unit): File {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { runCatching { it.delete() } }
        val target = File(dir, "qingjian-update.apk")
        val part = File(dir, "qingjian-update.apk.part")
        val req = Request.Builder().url(url).header("User-Agent", UA).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("下载失败：HTTP ${resp.code}")
            val body = resp.body ?: throw IllegalStateException("下载失败：响应为空")
            val total = body.contentLength()
            var lastPct = -1
            part.outputStream().use { out ->
                body.byteStream().use { inp ->
                    val buf = ByteArray(32 * 1024)
                    var done = 0L
                    while (true) {
                        val n = inp.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val pct = ((done * 100) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                }
            }
        }
        // 简单校验：必须是 zip(apk) 且不是几百 KB 的错误页
        val head = ByteArray(2)
        part.inputStream().use { it.read(head) }
        if (head[0] != 'P'.code.toByte() || head[1] != 'K'.code.toByte() || part.length() < 500_000) {
            runCatching { part.delete() }
            throw IllegalStateException("下载的文件不是有效安装包（可能被网络拦截）")
        }
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) throw IllegalStateException("保存安装包失败")
        return target
    }

    fun canInstall(ctx: Context): Boolean = try {
        ctx.packageManager.canRequestPackageInstalls()
    } catch (_: Exception) {
        true
    }

    fun openInstallPermission(ctx: Context) {
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            try {
                ctx.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
        }
    }

    fun install(ctx: Context, apk: File) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }

    /** 把网络异常转成用户能看懂的一句话。 */
    fun friendlyError(t: Throwable): String {
        val raw = t.message.orEmpty()
        return when {
            t is java.net.UnknownHostException -> "无法连接 GitHub，请检查网络后重试"
            t is java.net.SocketTimeoutException -> "连接超时，请检查网络后重试"
            t is javax.net.ssl.SSLException -> "SSL 连接失败，请检查网络或代理设置"
            t is java.net.ConnectException -> "网络连接失败，请检查网络后重试"
            raw.contains("Unable to resolve host", true) -> "无法连接 GitHub，请检查网络后重试"
            raw.isNotBlank() -> raw
            else -> "未知错误"
        }
    }
}
