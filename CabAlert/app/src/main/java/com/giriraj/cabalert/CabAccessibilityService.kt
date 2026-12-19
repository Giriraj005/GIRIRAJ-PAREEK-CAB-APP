package com.giriraj.cabalert

import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

class CabAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.packageName?.toString() != EMPLOYEE_PACKAGE) return
        val prefs = getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
        val root = rootInActiveWindow ?: return
        val screenText = try {
            collectText(root).lowercase()
        } finally {
            @Suppress("DEPRECATION")
            root.recycle()
        }
        if (screenText.isBlank()) return

        val now = System.currentTimeMillis()
        if (END_OF_TRIP_MARKERS.any { marker -> screenText.contains(marker) }) {
            prefs.edit().putBoolean(MainActivity.KEY_ALERT_SENT, false)
                .putString(MainActivity.KEY_MONITOR_STATE, "Previous trip ended · Ready for next trip").apply()
            return
        }

        // Routematic's employee map shows a clock ETA; the parser also retains
        // support for relative minute text when that is all Accessibility exposes.
        val minutes = EtaParser.findMinutes(screenText, now)
        if (minutes == null) {
            prefs.edit().putString(MainActivity.KEY_MONITOR_STATE, "Routematic screen detected · Waiting for a readable arrival time").apply()
            return
        }

        prefs.edit().putInt(MainActivity.KEY_LAST_ETA, minutes)
            .putLong(MainActivity.KEY_LAST_ETA_AT, now)
            .putString(MainActivity.KEY_MONITOR_STATE, "Arrival countdown detected from Routematic Employee").apply()

        val threshold = prefs.getInt(MainActivity.KEY_THRESHOLD, MainActivity.DEFAULT_THRESHOLD_MINUTES).coerceIn(1, 60)
        if (minutes <= threshold && !prefs.getBoolean(MainActivity.KEY_ALERT_SENT, false)) {
            if (fireAlert(minutes)) {
                recordAlert(prefs, minutes, now)
                prefs.edit().putBoolean(MainActivity.KEY_ALERT_SENT, true)
                    .putLong(KEY_LAST_ALERT_AT, now)
                    .putString(MainActivity.KEY_MONITOR_STATE, "Approaching notification posted").apply()
            } else {
                // Do not mark an alert as sent when Android blocks notification delivery.
                // A later accessibility event can retry after the employee enables notifications.
                prefs.edit().putString(
                    MainActivity.KEY_MONITOR_STATE,
                    "ETA is within $threshold minutes · Notifications are disabled; alert not delivered"
                ).apply()
            }
        }
    }

    private fun recordAlert(prefs: SharedPreferences, minutes: Int, timestamp: Long) {
        val previous = try {
            JSONArray(prefs.getString(MainActivity.KEY_ALERT_HISTORY, "[]") ?: "[]")
        } catch (_: Exception) {
            JSONArray()
        }
        val updated = JSONArray()
        updated.put(JSONObject().put("minutes", minutes).put("timestamp", timestamp))
        for (index in 0 until minOf(previous.length(), 19)) {
            val item = previous.optJSONObject(index) ?: continue
            updated.put(item)
        }
        prefs.edit().putString(MainActivity.KEY_ALERT_HISTORY, updated.toString()).apply()
    }

    private fun collectText(node: AccessibilityNodeInfo, builder: StringBuilder = StringBuilder()): String {
        if (builder.length >= MAX_SCREEN_TEXT_LENGTH) return builder.toString()
        node.text?.let { builder.append(it).append(' ') }
        node.contentDescription?.let { builder.append(it).append(' ') }
        for (index in 0 until node.childCount) {
            if (builder.length >= MAX_SCREEN_TEXT_LENGTH) break
            val child = node.getChild(index) ?: continue
            try {
                collectText(child, builder)
            } finally {
                @Suppress("DEPRECATION")
                child.recycle()
            }
        }
        return builder.toString()
    }

    private fun fireAlert(minutesLeft: Int): Boolean {
        val notificationManager = getSystemService(NotificationManager::class.java)
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Cab Arrival Alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Alerts when your Routematic Employee cab is close"
                enableVibration(true)
                setSound(soundUri, AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            }
            notificationManager.createNotificationChannel(channel)
        }

        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            notificationManager.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE
        ) return false

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Your cab is approaching")
            .setContentText("Routematic shows approximately $minutesLeft minute(s) to arrival.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Your Routematic Employee screen shows approximately $minutesLeft minute(s) to arrival. Please get ready."))
            .setSmallIcon(R.drawable.ic_cab_alert_notification)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()
        try {
            notificationManager.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            return false
        }

        @Suppress("DEPRECATION")
        val vibrator = getSystemService(VIBRATOR_SERVICE) as? Vibrator
        vibrator?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) it.vibrate(VibrationEffect.createOneShot(700, VibrationEffect.DEFAULT_AMPLITUDE))
            else it.vibrate(700)
        }
        return true
    }

    override fun onInterrupt() {
        // Screen text is processed on this device only and is not uploaded.
    }

    companion object {
        private const val EMPLOYEE_PACKAGE = "com.routematic.employee"
        private const val CHANNEL_ID = "cab_alert_channel"
        private const val NOTIFICATION_ID = 1001
        private const val MAX_SCREEN_TEXT_LENGTH = 12000
        private const val KEY_LAST_ALERT_AT = "last_alert_at"
        private val END_OF_TRIP_MARKERS = listOf("trip completed", "ride completed", "trip cancelled", "ride cancelled", "drop completed")
    }
}
