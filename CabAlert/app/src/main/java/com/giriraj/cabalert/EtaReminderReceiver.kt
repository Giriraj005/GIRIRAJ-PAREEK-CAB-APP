package com.giriraj.cabalert

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.json.JSONArray
import org.json.JSONObject

class EtaReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val stage = intent.getIntExtra(EXTRA_STAGE, -1)
        if (stage !in listOf(15, 5, 3, 1)) return
        val prefs = context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
        val sent = prefs.getString(MainActivity.KEY_SENT_STAGES, "").orEmpty()
            .split(",").mapNotNull(String::toIntOrNull).toSet()
        if (stage in sent) return

        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Cab Arrival Alerts", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Manual staged cab arrival reminders" }
            )
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            prefs.edit().putString(MainActivity.KEY_MONITOR_STATE, "Reminder time reached, but notifications are disabled").apply()
            return
        }

        val title = when (stage) {
            15 -> "Cab approaching · 15-minute reminder"
            5 -> "Get ready · 5-minute reminder"
            3 -> "Cab close · 3-minute reminder"
            else -> "Boarding soon · 1-minute reminder"
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_cab_alert_notification)
            .setContentTitle(title)
            .setContentText("Your manually entered Routematic ETA has reached approximately $stage minute(s).")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Check Routematic Employee and confirm the cab's actual arrival at your boarding point. This reminder is based on your manual ETA entry, not live vehicle tracking."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_BASE_ID + stage, notification)
            val updated = sent + stage
            prefs.edit()
                .putString(MainActivity.KEY_SENT_STAGES, updated.sortedDescending().joinToString(","))
                .putBoolean(MainActivity.KEY_ALERT_SENT, true)
                .putString(MainActivity.KEY_MONITOR_STATE, "$stage-minute manual ETA reminder delivered")
                .apply()
            val history = try {
                JSONArray(prefs.getString(MainActivity.KEY_ALERT_HISTORY, "[]") ?: "[]")
            } catch (_: Exception) { JSONArray() }
            val next = JSONArray().put(JSONObject().put("minutes", stage).put("stage", stage).put("timestamp", System.currentTimeMillis()))
            for (i in 0 until minOf(history.length(), 19)) history.optJSONObject(i)?.let(next::put)
            prefs.edit().putString(MainActivity.KEY_ALERT_HISTORY, next.toString()).apply()
        } catch (_: SecurityException) {
            prefs.edit().putString(MainActivity.KEY_MONITOR_STATE, "Reminder time reached, but Android blocked notifications").apply()
        }
    }

    companion object {
        const val EXTRA_STAGE = "stage"
        const val EXTRA_ETA = "eta"
        private const val CHANNEL_ID = "cab_alert_channel"
        private const val NOTIFICATION_BASE_ID = 1001
    }
}
