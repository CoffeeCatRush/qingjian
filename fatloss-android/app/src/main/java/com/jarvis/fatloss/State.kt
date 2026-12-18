package com.jarvis.fatloss

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.floor
import kotlin.math.roundToInt

// ---------- Models ----------

data class Profile(
    val name: String = "",
    val sex: String = "male",
    val age: Int = 0,
    val heightCm: Double = 0.0,
    val weightKg: Double = 0.0,
    val targetKg: Double = 0.0,
    val activity: Double = 1.375
)

data class WeightEntry(val date: String, val kg: Double)

data class Meal(
    val id: Long,
    val date: String,
    val time: String,
    val name: String,
    val kcal: Int,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val tag: String,   // "ai" | "manual"
    val emoji: String
)

data class Reminder(
    val id: String,
    val icon: String,
    val name: String,
    val sub: String,
    val type: String,       // t-med | t-vit | t-water | t-body | t-other
    val hours: List<String>, // "HH:mm"
    val enabled: Boolean
)

data class Macros(val p: Int, val c: Int, val f: Int)

data class AppState(
    val onboarded: Boolean = false,
    val profile: Profile = Profile(),
    val weights: List<WeightEntry> = emptyList(),
    val meals: List<Meal> = emptyList(),
    val water: Map<String, Int> = emptyMap(),
    val exercise: Map<String, Int> = emptyMap(),
    val reminders: List<Reminder> = emptyList(),
    val completed: Map<String, List<String>> = emptyMap(),
    val weekDeficits: List<Int> = emptyList(),
    val apiKey: String = "",
    val model: String = "qwen3-vl-flash"
)

// ---------- Date helpers ----------

fun todayStr(): String = LocalDate.now().toString()

fun nowTime(): String {
    val t = LocalTime.now()
    return "%02d:%02d".format(t.hour, t.minute)
}

private val WEEK_NAMES = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

fun prettyDate(d: LocalDate = LocalDate.now()): String {
    val w = WEEK_NAMES[d.dayOfWeek.value - 1]
    return "${d.monthValue}月${d.dayOfMonth}日 $w"
}

fun greeting(now: LocalTime = LocalTime.now()): String = when (now.hour) {
    in 0..4 -> "夜深了"
    in 5..10 -> "早上好"
    in 11..12 -> "中午好"
    in 13..17 -> "下午好"
    else -> "晚上好"
}

// ---------- Calculations ----------

fun bmr(p: Profile): Int =
    (10 * p.weightKg + 6.25 * p.heightCm - 5 * p.age + if (p.sex == "male") 5 else -161).roundToInt()

fun tdee(p: Profile): Int = (bmr(p) * p.activity).roundToInt()

fun budget(p: Profile): Int = floor((tdee(p) - 500) / 10.0).toInt() * 10

fun macroTargets(p: Profile): Macros {
    val b = budget(p).coerceAtLeast(1000)
    val protein = floor(p.weightKg * 1.25).toInt()
    val fat = (b * 0.29 / 9.0).roundToInt()
    val carbs = (b * 0.44 / 4.0).roundToInt()
    return Macros(protein, carbs, fat)
}

fun weekKgLoss(p: Profile): Double = ((tdee(p) - budget(p)) * 7 / 7700.0 * 10).roundToInt() / 10.0

fun AppState.mealsOn(date: String): List<Meal> = meals.filter { it.date == date }
fun AppState.intakeOn(date: String): Int = mealsOn(date).sumOf { it.kcal }
fun AppState.macrosOn(date: String): Macros {
    val ms = mealsOn(date)
    return Macros(
        ms.sumOf { it.protein }.roundToInt(),
        ms.sumOf { it.carbs }.roundToInt(),
        ms.sumOf { it.fat }.roundToInt()
    )
}

fun AppState.waterOn(date: String): Int = water[date] ?: 0
fun AppState.exerciseOn(date: String): Int = exercise[date] ?: 0
fun AppState.completedOn(date: String): List<String> = completed[date] ?: emptyList()

fun AppState.currentWeight(): Double = weights.maxByOrNull { it.date }?.kg ?: profile.weightKg

fun AppState.weightDays(): Int {
    val first = weights.minOfOrNull { it.date } ?: return 1
    val days = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(first), LocalDate.now()).toInt()
    return (days + 1).coerceAtLeast(1)
}

fun AppState.ema(days: Int = 7): List<Double> {
    val k = 2.0 / (days + 1)
    var prev: Double? = null
    return weights.sortedBy { it.date }.map { w ->
        val v = if (prev == null) w.kg else w.kg * k + prev!! * (1 - k)
        prev = v
        v
    }
}

fun AppState.weekDeficitTotal(): Int = weekDeficits.sum()

// ---------- Initial state (no sample data; user fills profile in onboarding) ----------

fun defaultReminders(): List<Reminder> = listOf(
    Reminder("med", "💊", "按时服药", "每日 08:00 · 20:00（遵医嘱）", "t-med", listOf("08:00", "20:00"), true),
    Reminder("vc", "🍊", "维生素 C", "每日 12:30 · 午餐后", "t-vit", listOf("12:30"), true),
    Reminder("water", "💧", "喝水提醒", "10:00–20:00 每 2 小时一次", "t-water", listOf("10:00", "12:00", "14:00", "16:00", "18:00", "20:00"), true),
    Reminder("weigh", "⚖️", "晨起称重", "每日 07:30 · 空腹如厕后", "t-body", listOf("07:30"), true)
)

fun initialState(): AppState = AppState(reminders = defaultReminders())

// ---------- JSON codec ----------

private fun JsonReminder(r: Reminder) = JSONObject().apply {
    put("id", r.id)
    put("icon", r.icon)
    put("name", r.name)
    put("sub", r.sub)
    put("type", r.type)
    put("hours", JSONArray(r.hours))
    put("enabled", r.enabled)
}

fun encodeState(s: AppState): String {
    val p = s.profile
    val root = JSONObject()
    root.put("onboarded", s.onboarded)
    root.put("profile", JSONObject().apply {
        put("name", p.name)
        put("sex", p.sex)
        put("age", p.age)
        put("heightCm", p.heightCm)
        put("weightKg", p.weightKg)
        put("targetKg", p.targetKg)
        put("activity", p.activity)
    })
    root.put("weights", JSONArray().apply {
        s.weights.forEach { w -> put(JSONObject().put("date", w.date).put("kg", w.kg)) }
    })
    root.put("meals", JSONArray().apply {
        s.meals.forEach { m ->
            put(JSONObject().apply {
                put("id", m.id)
                put("date", m.date)
                put("time", m.time)
                put("name", m.name)
                put("kcal", m.kcal)
                put("protein", m.protein)
                put("carbs", m.carbs)
                put("fat", m.fat)
                put("tag", m.tag)
                put("emoji", m.emoji)
            })
        }
    })
    root.put("water", JSONObject().apply { s.water.forEach { (k, v) -> put(k, v) } })
    root.put("exercise", JSONObject().apply { s.exercise.forEach { (k, v) -> put(k, v) } })
    root.put("reminders", JSONArray().apply { s.reminders.forEach { put(JsonReminder(it)) } })
    root.put("completed", JSONObject().apply {
        s.completed.forEach { (d, ids) -> put(d, JSONArray(ids)) }
    })
    root.put("weekDeficits", JSONArray(s.weekDeficits))
    root.put("apiKey", s.apiKey)
    root.put("model", s.model)
    return root.toString()
}

fun decodeState(raw: String): AppState {
    val root = JSONObject(raw)
    val pj = root.optJSONObject("profile")
    val profile = if (pj == null) Profile() else Profile(
        name = pj.optString("name", ""),
        sex = pj.optString("sex", "male"),
        age = pj.optInt("age", 0),
        heightCm = pj.optDouble("heightCm", 0.0),
        weightKg = pj.optDouble("weightKg", 0.0),
        targetKg = pj.optDouble("targetKg", 0.0),
        activity = pj.optDouble("activity", 1.375)
    )
    val weights = mutableListOf<WeightEntry>()
    root.optJSONArray("weights")?.let { arr ->
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            weights.add(WeightEntry(o.optString("date"), o.optDouble("kg", 0.0)))
        }
    }
    val meals = mutableListOf<Meal>()
    root.optJSONArray("meals")?.let { arr ->
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            meals.add(
                Meal(
                    id = o.optLong("id"),
                    date = o.optString("date"),
                    time = o.optString("time"),
                    name = o.optString("name"),
                    kcal = o.optInt("kcal"),
                    protein = o.optDouble("protein", 0.0),
                    carbs = o.optDouble("carbs", 0.0),
                    fat = o.optDouble("fat", 0.0),
                    tag = o.optString("tag", "manual"),
                    emoji = o.optString("emoji", "🍽️")
                )
            )
        }
    }
    val water = mutableMapOf<String, Int>()
    root.optJSONObject("water")?.let { o -> o.keys().forEach { k -> water[k] = o.optInt(k) } }
    val exercise = mutableMapOf<String, Int>()
    root.optJSONObject("exercise")?.let { o -> o.keys().forEach { k -> exercise[k] = o.optInt(k) } }
    val reminders = mutableListOf<Reminder>()
    root.optJSONArray("reminders")?.let { arr ->
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val hours = mutableListOf<String>()
            o.optJSONArray("hours")?.let { h -> for (j in 0 until h.length()) hours.add(h.optString(j)) }
            reminders.add(
                Reminder(
                    id = o.optString("id"),
                    icon = o.optString("icon", "⏰"),
                    name = o.optString("name"),
                    sub = o.optString("sub"),
                    type = o.optString("type", "t-other"),
                    hours = hours,
                    enabled = o.optBoolean("enabled", true)
                )
            )
        }
    }
    val completed = mutableMapOf<String, List<String>>()
    root.optJSONObject("completed")?.let { o ->
        o.keys().forEach { k ->
            val list = mutableListOf<String>()
            o.optJSONArray(k)?.let { a -> for (i in 0 until a.length()) list.add(a.optString(i)) }
            completed[k] = list
        }
    }
    val weekDeficits = mutableListOf<Int>()
    root.optJSONArray("weekDeficits")?.let { a -> for (i in 0 until a.length()) weekDeficits.add(a.optInt(i)) }
    // 兼容旧版本存档：没有 onboarded 字段时，已有完整档案和体重记录视为已完成引导
    val onboarded = if (root.has("onboarded")) root.optBoolean("onboarded", false)
    else profile.age >= 12 && weights.isNotEmpty()
    return AppState(
        onboarded = onboarded,
        profile = profile,
        weights = weights.sortedBy { it.date },
        meals = meals,
        water = water,
        exercise = exercise,
        reminders = reminders,
        completed = completed,
        weekDeficits = weekDeficits,
        apiKey = root.optString("apiKey", ""),
        model = root.optString("model", "qwen3-vl-flash")
    )
}

// ---------- Persistence helpers (usable from receivers without Compose) ----------

object StateStore {
    private const val PREFS = "fatloss_v1"
    private const val KEY = "state"

    fun prefs(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(ctx: Context): AppState {
        val raw = prefs(ctx).getString(KEY, null)
        if (raw != null) {
            try {
                return decodeState(raw)
            } catch (_: Exception) {
                // fall through to a fresh state
            }
        }
        val fresh = initialState()
        save(ctx, fresh)
        return fresh
    }

    fun save(ctx: Context, state: AppState) {
        prefs(ctx).edit().putString(KEY, encodeState(state)).apply()
    }
}

// ---------- Compose-facing store ----------

class AppStore(private val ctx: Context) {
    var state by mutableStateOf(StateStore.load(ctx))
        private set

    private fun set(next: AppState) {
        state = next
        StateStore.save(ctx, next)
    }

    fun addMeal(name: String, kcal: Int, protein: Double, carbs: Double, fat: Double, tag: String, emoji: String) {
        val ts = todayStr()
        val meal = Meal(
            id = System.currentTimeMillis(),
            date = ts,
            time = nowTime(),
            name = name,
            kcal = kcal,
            protein = protein,
            carbs = carbs,
            fat = fat,
            tag = tag,
            emoji = emoji
        )
        set(state.copy(meals = state.meals + meal))
    }

    fun deleteMeal(id: Long) {
        set(state.copy(meals = state.meals.filter { it.id != id }))
    }

    fun updateMeal(meal: Meal) {
        set(state.copy(meals = state.meals.map { if (it.id == meal.id) meal else it }))
    }

    fun completeOnboarding(p: Profile, weightKg: Double) {
        val ts = todayStr()
        set(
            state.copy(
                onboarded = true,
                profile = p.copy(weightKg = weightKg),
                weights = listOf(WeightEntry(ts, weightKg)),
                reminders = state.reminders.ifEmpty { defaultReminders() }
            )
        )
        ReminderScheduler.syncAll(ctx, state.reminders)
    }

    fun addWater(): Int {
        val ts = todayStr()
        val cur = state.water[ts] ?: 0
        if (cur >= 2000) return cur
        val next = (cur + 250).coerceAtMost(2000)
        set(state.copy(water = state.water + (ts to next)))
        return next
    }

    fun setWaterToday(ml: Int) {
        val ts = todayStr()
        set(state.copy(water = state.water + (ts to ml.coerceIn(0, 5000))))
    }

    fun setExerciseToday(kcal: Int) {
        val ts = todayStr()
        set(state.copy(exercise = state.exercise + (ts to kcal.coerceIn(0, 5000))))
    }

    fun recordWeight(kg: Double) {
        val ts = todayStr()
        val list = state.weights.filter { it.date != ts } + WeightEntry(ts, kg)
        val sorted = list.sortedBy { it.date }
        set(
            state.copy(
                profile = state.profile.copy(weightKg = sorted.last().kg),
                weights = sorted
            )
        )
    }

    fun updateWeight(date: String, kg: Double) {
        val list = (state.weights.filter { it.date != date } + WeightEntry(date, kg)).sortedBy { it.date }
        set(
            state.copy(
                profile = state.profile.copy(weightKg = list.last().kg),
                weights = list
            )
        )
    }

    fun deleteWeight(date: String) {
        val list = state.weights.filter { it.date != date }.sortedBy { it.date }
        val latest = list.lastOrNull()?.kg ?: state.profile.weightKg
        set(state.copy(weights = list, profile = state.profile.copy(weightKg = latest)))
    }

    fun toggleReminderDone(id: String) {
        val ts = todayStr()
        val cur = state.completed[ts] ?: emptyList()
        val next = if (id in cur) cur - id else cur + id
        set(state.copy(completed = state.completed + (ts to next)))
    }

    fun setReminderEnabled(id: String, enabled: Boolean) {
        set(state.copy(reminders = state.reminders.map { if (it.id == id) it.copy(enabled = enabled) else it }))
        ReminderScheduler.syncAll(ctx, state.reminders)
    }

    fun addReminder(rem: Reminder) {
        set(state.copy(reminders = state.reminders + rem))
        ReminderScheduler.syncAll(ctx, state.reminders)
    }

    fun updateReminder(rem: Reminder) {
        set(state.copy(reminders = state.reminders.map { if (it.id == rem.id) rem else it }))
        ReminderScheduler.syncAll(ctx, state.reminders)
    }

    fun deleteReminder(id: String) {
        set(state.copy(reminders = state.reminders.filter { it.id != id }))
        ReminderScheduler.syncAll(ctx, state.reminders)
    }

    fun updateProfile(p: Profile) {
        set(state.copy(profile = p))
    }

    fun setApiKey(key: String, model: String) {
        set(state.copy(apiKey = key.trim(), model = model.trim().ifEmpty { "qwen3-vl-flash" }))
    }

    fun exportJson(): String = encodeState(state)
}
