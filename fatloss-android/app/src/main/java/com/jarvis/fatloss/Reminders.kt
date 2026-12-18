package com.jarvis.fatloss

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.Calendar

object ReminderScheduler {
    const val ACTION_FIRE = "com.jarvis.fatloss.REMINDER_FIRE"
    const val EXTRA_ID = "reminder_id"
    const val EXTRA_TITLE = "reminder_title"
    const val EXTRA_SUB = "reminder_sub"
    const val EXTRA_SLOT = "reminder_slot"
    private const val ALARM_PREFS = "fatloss_alarms"

    private fun reqCode(id: String, slot: Int): Int = ((id.hashCode() and 0x7fffffff) % 5000) * 10 + slot + 100

    private fun baseIntent(ctx: Context): Intent =
        Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_FIRE)

    private fun nextTrigger(hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= now.timeInMillis) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    private fun schedule(ctx: Context, r: Reminder, slot: Int, hhmm: String) {
        val parts = hhmm.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val pi = PendingIntent.getBroadcast(
            ctx,
            reqCode(r.id, slot),
            baseIntent(ctx)
                .putExtra(EXTRA_ID, r.id)
                .putExtra(EXTRA_TITLE, r.name)
                .putExtra(EXTRA_SUB, r.sub)
                .putExtra(EXTRA_SLOT, slot),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val trigger = nextTrigger(h, m)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        try {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
        }
    }

    fun canExact(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return true
        return am.canScheduleExactAlarms()
    }

    private fun cancelCode(ctx: Context, code: Int) {
        val pi = PendingIntent.getBroadcast(
            ctx, code, baseIntent(ctx),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        ctx.getSystemService(AlarmManager::class.java)?.cancel(pi)
        pi.cancel()
    }

    /** Cancels every previously scheduled alarm and re-arms the currently enabled reminders. */
    fun syncAll(ctx: Context, reminders: List<Reminder>) {
        val app = ctx.applicationContext
        val prefs = app.getSharedPreferences(ALARM_PREFS, Context.MODE_PRIVATE)
        val prev = prefs.getStringSet("codes", emptySet()) ?: emptySet()
        prev.forEach { code -> code.toIntOrNull()?.let { cancelCode(app, it) } }

        val next = mutableSetOf<String>()
        reminders.filter { it.enabled }.forEach { r ->
            r.hours.forEachIndexed { slot, hhmm ->
                val rc = reqCode(r.id, slot)
                next.add(rc.toString())
                schedule(app, r, slot, hhmm)
            }
        }
        prefs.edit().putStringSet("codes", next).apply()
    }
}

object Notify {
    const val CHANNEL_ID = "reminders"

    fun enabled(ctx: Context): Boolean = NotificationManagerCompat.from(ctx.applicationContext).areNotificationsEnabled()

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val ch = NotificationChannel(CHANNEL_ID, "提醒", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "用药、补剂、喝水与称重提醒"
            enableVibration(true)
        }
        nm.createNotificationChannel(ch)
    }

    fun show(ctx: Context, id: String, slot: Int, title: String, text: String) {
        val app = ctx.applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(app)
        val tap = PendingIntent.getActivity(
            app,
            10000 + ((id.hashCode() and 0x7fffffff) % 5000),
            Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(tap)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        val nm = app.getSystemService(NotificationManager::class.java) ?: return
        nm.notify(((id.hashCode() and 0x7fffffff) % 5000) * 10 + slot + 1, notif)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getStringExtra(ReminderScheduler.EXTRA_ID) ?: return
        val slot = intent.getIntExtra(ReminderScheduler.EXTRA_SLOT, 0)
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "提醒"
        val sub = intent.getStringExtra(ReminderScheduler.EXTRA_SUB) ?: ""

        val state = StateStore.load(ctx)
        val r = state.reminders.firstOrNull { it.id == id } ?: return
        if (!r.enabled) return
        if (r.hours.getOrNull(slot) == null) return

        Notify.show(ctx, id, slot, title, sub.ifBlank { "该完成今天的提醒了" })
        // Re-arm everything: fired slots roll over to tomorrow via nextTrigger().
        ReminderScheduler.syncAll(ctx, state.reminders)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val state = StateStore.load(ctx)
        ReminderScheduler.syncAll(ctx, state.reminders)
    }
}
