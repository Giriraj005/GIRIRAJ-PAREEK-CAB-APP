package com.giriraj.cabalert

import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.regex.Pattern

class CabAccessibilityService : AccessibilityService() {

    private val etaPatterns = listOf(
        Pattern.compile("\\b(?:cab|vehicle|driver|pickup)?\\s*(?:arriving|arrives|reaching|reaches)\\s+in\\s+(\\d{1,2})\\s*(?:mins?|minutes?)\\b", Pattern.CASE_INSENSITIVE),
        Pattern.compile("\\beta\\s*[:：-]?\\s*(\\d{1,2})\\s*(?:mins?|minutes?)\\b", Pattern.CASE_INSENSITIVE),
        Pattern.compile("\\b(\\d{1,2})\\s*(?:mins?|minutes?)\\s*(?:away|remaining)\\b", Pattern.CASE_INSENSITIVE),
        Pattern.compile("\\bin\\s+(\\d{1,2})\\s*(?:mins?|minutes?)\\b", Pattern.CASE_INSENSITIVE)
    )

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

        val minutes = findEtaMinutes(screenText)
        if (minutes == null) {
            prefs.edit().putString(MainActivity.KEY_MONITOR_STATE, "Routematic screen detected · Waiting for a readable ETA").apply()
            return
        }

        prefs.edit().putInt(MainActivity.KEY_LAST_ETA, minutes)
            .putLong(MainActivity.KEY_LAST_ETA_AT, now)
            .putString(MainActivity.KEY_MONITOR_STATE, "ETA detected from Routematic Employee").apply()

        val threshold = prefs.getInt(MainActivity.KEY_THRESHOLD, MainActivity.DEFAULT_THRESHOLD_MINUTES).coerceIn(1, 60)
        if (minutes <= threshold && !prefs.getBoolean(MainActivity.KEY_ALERT_SENT, false)) {
            fireAlert(minutes)
            prefs.edit().putBoolean(MainActivity.KEY_ALERT_SENT, true)
                .putLong(KEY_LAST_ALERT_AT, now)
                .putString(MainActivity.KEY_MONITOR_STATE, "Approaching alert sent").apply()
        }
    }

    private fun findEtaMinutes(text: String): Int? {
        val hasArrivalContext = listOf("eta", "cab", "vehicle", "driver", "pickup", "arriv", "approach")
            .any { keyword -> text.contains(keyword) }
        for ((index, pattern) in etaPatterns.withIndex()) {
            // Generic "X minutes away" and "in X minutes" phrases are accepted only
            // when the screen also contains transport/arrival context.
            if (index >= 2 && !hasArrivalContext) continue
            val matcher = pattern.matcher(text)
            if (matcher.find()) return matcher.group(1)?.toIntOrNull()?.takeIf { it in 0..180 }
        }
        return null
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

    private fun fireAlert(minutesLeft: Int) {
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

        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            Toast.makeText(this, "Cab is arriving in about $minutesLeft minutes. Enable notifications for future alerts.", Toast.LENGTH_LONG).show()
            return
        }

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Your cab is approaching")
            .setContentText("Routematic shows approximately $minutesLeft minute(s) to arrival.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Your Routematic Employee screen shows approximately $minutesLeft minute(s) to arrival. Please get ready."))
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(NOTIFICATION_ID, notification)

        @Suppress("DEPRECATION")
        val vibrator = getSystemService(VIBRATOR_SERVICE) as? Vibrator
        vibrator?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) it.vibrate(VibrationEffect.createOneShot(700, VibrationEffect.DEFAULT_AMPLITUDE))
            else it.vibrate(700)
        }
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
        private val END_OF_TRIP_MARKERS = listOf("trip completed", "ride completed", "trip cancelled", "ride cancelled", "drop completed", "you have reached")
    }
}