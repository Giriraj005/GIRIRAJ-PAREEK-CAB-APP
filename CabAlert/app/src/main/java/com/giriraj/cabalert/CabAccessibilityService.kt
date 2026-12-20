package com.giriraj.cabalert

import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.json.JSONArray
import org.json.JSONObject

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
        if (END_OF_TRIP_MARKERS.any(screenText::contains)) {
            prefs.edit()
                .putString(KEY_SENT_STAGES, "")
                .putBoolean(MainActivity.KEY_ALERT_SENT, false)
                .putString(MainActivity.KEY_MONITOR_STATE, "Previous trip ended · Alert stages reset for next trip")
                .apply()
            return
        }

        val minutes = EtaParser.findMinutes(screenText, now)
        if (minutes == null) {
            prefs.edit().putString(MainActivity.KEY_MONITOR_STATE, "Routematic screen detected · Waiting for a readable arrival time").apply()
            return
        }

        prefs.edit()
            .putInt(MainActivity.KEY_LAST_ETA, minutes)
            .putLong(MainActivity.KEY_LAST_ETA_AT, now)
            .putString(MainActivity.KEY_MONITOR_STATE, "Arrival countdown detected from Routematic Employee")
            .apply()

        val sentStages = readSentStages(prefs)
        val nextStage = AlertStageEvaluator.nextStage(minutes, sentStages) ?: return
        if (fireAlert(minutes, nextStage)) {
            val updatedStages = sentStages + AlertStageEvaluator.stagesToMarkSent(nextStage)
            recordAlert(prefs, minutes, now, nextStage)
            prefs.edit()
                .putString(KEY_SENT_STAGES, updatedStages.sortedDescending().joinToString(","))
                .putBoolean(MainActivity.KEY_ALERT_SENT, true)
                .putLong(KEY_LAST_ALERT_AT, now)
                .putString(MainActivity.KEY_MONITOR_STATE, "$nextStage-minute alert delivered · Next stages remain armed")
                .apply()
        } else {
            prefs.edit().putString(
                MainActivity.KEY_MONITOR_STATE,
                "ETA is within $nextStage minutes · Notifications are disabled; alert not delivered"
            ).apply()
        }
    }

    private fun readSentStages(prefs: SharedPreferences): Set<Int> =
        prefs.getString(KEY_SENT_STAGES, "").orEmpty()
            .split(",")
            .mapNotNull(String::toIntOrNull)
            .toSet()

    private fun recordAlert(prefs: SharedPreferences, minutes: Int, timestamp: Long, stage: Int) {
        val previous = try {
            JSONArray(prefs.getString(MainActivity.KEY_ALERT_HISTORY, "[]") ?: "[]")
        } catch (_: Exception) {
            JSONArray()
        }
        val updated = JSONArray()
        updated.put(JSONObject().put("minutes", minutes).put("stage", stage).put("timestamp", timestamp))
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

    private fun fireAlert(minutesLeft: Int, stage: Int): Boolean {
        val notificationManager = getSystemService(NotificationManager::class.java)
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Cab Arrival Alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Staged alerts when Routematic displays a readable cab arrival ETA"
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

        val title = when (stage) {
            15 -> "Cab approaching · 15-minute alert"
            5 -> "Get ready · 5-minute alert"
            3 -> "Cab close · 3-minute alert"
            else -> "Boarding soon · 1-minute alert"
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText("Routematic currently shows approximately $minutesLeft minute(s) to arrival.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Your Routematic Employee screen currently shows approximately $minutesLeft minute(s) to arrival at the displayed pickup. Verify that this ETA is for your actual boarding point."))
            .setSmallIcon(R.drawable.ic_cab_alert_notification)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()
        return try {
            notificationManager.notify(NOTIFICATION_BASE_ID + stage, notification)
            @Suppress("DEPRECATION")
            val vibrator = getSystemService(VIBRATOR_SERVICE) as? Vibrator
            vibrator?.let {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) it.vibrate(VibrationEffect.createOneShot(700, VibrationEffect.DEFAULT_AMPLITUDE))
                else it.vibrate(700)
            }
            true
        } catch (_: SecurityException) {
            false
        }
    }

    override fun onInterrupt() {
        // Routematic screen text is processed locally and is not uploaded.
    }

    companion object {
        private const val EMPLOYEE_PACKAGE = "com.routematic.employee"
        private const val CHANNEL_ID = "cab_alert_channel"
        private const val NOTIFICATION_BASE_ID = 1001
        private const val MAX_SCREEN_TEXT_LENGTH = 12000
        private const val KEY_LAST_ALERT_AT = "last_alert_at"
        private const val KEY_SENT_STAGES = "sent_alert_stages"
        private val END_OF_TRIP_MARKERS = listOf("trip completed", "ride completed", "trip cancelled", "ride cancelled", "drop completed")
    }
}
