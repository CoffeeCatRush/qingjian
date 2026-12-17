package com.jarvis.fatloss

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class DishItem(
    val name: String,
    val grams: Int,
    val kcal: Int,
    val protein: Double,
    val carbs: Double,
    val fat: Double
)

data class DishResult(
    val dish: String,
    val emoji: String,
    val items: List<DishItem>
) {
    val totalKcal: Int get() = items.sumOf { it.kcal }
    val totalProtein: Double get() = items.sumOf { it.protein }
    val totalCarbs: Double get() = items.sumOf { it.carbs }
    val totalFat: Double get() = items.sumOf { it.fat }
}

object AiClient {
    private const val URL = "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private const val PROMPT =
        "你是营养师。识别这张餐食照片，估算图中每种食物的可食用部分重量（克）与营养成分。\n" +
            "只输出一个 JSON 对象，不要 markdown、不要解释、不要多余文字，格式：\n" +
            "{\"dish\":\"整餐的中文短名\",\"emoji\":\"一个代表这餐的食物 emoji\",\"items\":[{\"name\":\"食物中文名\",\"grams\":整数克重,\"kcal\":整数热量,\"protein\":蛋白质克数,\"carbs\":碳水克数,\"fat\":脂肪克数}]}\n" +
            "规则：重量按图中可见份量估算；中式家常菜按常见做法（含油）估算；不要遗漏饮品；所有数值只写数字、不带单位。"

    private const val TEXT_PROMPT =
        "你是营养师。根据用户对一餐的文字描述（可能没说分量），估算每种食物的可食用部分重量（克）与营养成分。\n" +
            "只输出一个 JSON 对象，不要 markdown、不要解释、不要多余文字，格式：\n" +
            "{\"dish\":\"整餐的中文短名\",\"emoji\":\"一个代表这餐的食物 emoji\",\"items\":[{\"name\":\"食物中文名\",\"grams\":整数克重,\"kcal\":整数热量,\"protein\":蛋白质克数,\"carbs\":碳水克数,\"fat\":脂肪克数}]}\n" +
            "规则：按常见中式份量估算（一碗米饭约 150–200 克熟重、一个鸡蛋约 50 克、一盘家常菜约 250–350 克）；描述含糊时给合理中位估算，不要反问；含油家常菜按常见做法估算；所有数值只写数字、不带单位。"

    fun recognize(apiKey: String, model: String, jpeg: ByteArray): DishResult {
        val b64 = Base64.encodeToString(jpeg, Base64.NO_WRAP)
        val content = JSONArray()
            .put(
                JSONObject().apply {
                    put("type", "image_url")
                    put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$b64"))
                }
            )
            .put(
                JSONObject().apply {
                    put("type", "text")
                    put("text", PROMPT)
                }
            )
        return chat(apiKey, model, content)
    }

    /** Text-only meal estimate: the user describes the meal, the model returns calories & macros. */
    fun recognizeText(apiKey: String, model: String, description: String): DishResult {
        val prompt = TEXT_PROMPT + "\n用户描述：" + description.trim()
        return chat(apiKey, model, prompt)
    }

    /** Sends a tiny prompt to verify Key / model / network. Returns the model reply, throws on failure. */
    fun testConnection(apiKey: String, model: String): String {
        val reply = requestContent(apiKey, model, "只回复两个字：正常", 0.0)
        if (reply.isBlank()) throw IllegalStateException("接口返回为空，请检查模型名")
        return reply.trim()
    }

    private fun chat(apiKey: String, model: String, content: Any): DishResult {
        val contentStr = requestContent(apiKey, model, content, 0.1)
        return parseResult(contentStr)
    }

    private fun requestContent(apiKey: String, model: String, content: Any, temperature: Double): String {
        val body = JSONObject().apply {
            put("model", model)
            put("temperature", temperature)
            put(
                "messages",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("content", content)
                    }
                )
            )
        }
        val req = Request.Builder()
            .url(URL)
            .header("Authorization", "Bearer $apiKey")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException(humanError(resp.code, text))
            }
            val root = try {
                JSONObject(text)
            } catch (_: Exception) {
                throw IllegalStateException("AI 返回内容无法解析，请重试")
            }
            val msg = root.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
            val contentStr = msg?.optString("content").orEmpty()
            if (contentStr.isBlank()) throw IllegalStateException("AI 未返回内容，请重试")
            return contentStr
        }
    }

    private fun humanError(code: Int, body: String): String {
        val detail = try {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        val base = when (code) {
            400 -> "请求被拒绝（400）"
            401 -> "API Key 无效或已过期（401）"
            403 -> "没有权限调用该模型（403）"
            404 -> "模型不存在（404）"
            429 -> "请求太频繁或免费额度已用完（429）"
            in 500..599 -> "服务暂时不可用（$code）"
            else -> "请求失败（$code）"
        }
        val short = detail.replace(Regex("\\s+"), " ").take(120)
        return if (short.isNotBlank()) "$base：$short" else base
    }

    private fun parseResult(raw: String): DishResult {
        var text = raw.trim()
        // strip ```json fences if present
        text = text.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) throw IllegalStateException("AI 返回格式异常，请重试")
        val obj = try {
            JSONObject(text.substring(start, end + 1))
        } catch (_: Exception) {
            throw IllegalStateException("AI 返回格式异常，请重试")
        }
        val dish = obj.optString("dish").trim().ifBlank { "这一餐" }
        val emoji = obj.optString("emoji").trim().ifBlank { "🍽️" }
        val items = mutableListOf<DishItem>()
        obj.optJSONArray("items")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name").trim()
                if (name.isBlank()) continue
                items.add(
                    DishItem(
                        name = name,
                        grams = o.optDouble("grams", 0.0).roundToInt(),
                        kcal = o.optDouble("kcal", 0.0).roundToInt().coerceAtLeast(0),
                        protein = o.optDouble("protein", 0.0),
                        carbs = o.optDouble("carbs", 0.0),
                        fat = o.optDouble("fat", 0.0)
                    )
                )
            }
        }
        if (items.isEmpty()) throw IllegalStateException("没认出食物，换个角度或光线重拍试试")
        return DishResult(dish, emoji.take(8), items)
    }

    /** Reads a content Uri into a JPEG byte array, downscaled to maxSide and EXIF-rotated. */
    fun loadJpeg(ctx: Context, uri: Uri, maxSide: Int = 1024, quality: Int = 85): ByteArray {
        val resolver = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        val longSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        while (longSide / (sample * 2) >= maxSide) sample *= 2

        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw IllegalStateException("无法读取这张照片")

        val orientation = try {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val rotate = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        val scaled = if (maxOf(decoded.width, decoded.height) > maxSide) {
            val s = maxSide.toFloat() / maxOf(decoded.width, decoded.height)
            Bitmap.createScaledBitmap(decoded, (decoded.width * s).roundToInt().coerceAtLeast(1), (decoded.height * s).roundToInt().coerceAtLeast(1), true)
        } else decoded

        val rotated = if (rotate != 0f) {
            Bitmap.createBitmap(scaled, 0, 0, scaled.width, scaled.height, Matrix().apply { postRotate(rotate) }, true)
        } else scaled

        val out = ByteArrayOutputStream()
        rotated.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }
}
