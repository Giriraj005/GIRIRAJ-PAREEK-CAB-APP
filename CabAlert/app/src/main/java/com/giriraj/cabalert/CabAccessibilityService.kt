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

    private var alreadyAlertedForCurrentArrival = false

    private val etaPatterns = listOf(
        Pattern.compile(
            "\\b(?:arriving|arrives?)\\s+in\\s+(\\d{1,2})\\s*(?:mins?|minutes?)\\b",
            Pattern.CASE_INSENSITIVE
        ),
        Pattern.compile(
            "\\b(?:eta\\s*[:：-]?\\s*)?(\\d{1,2})\\s*(?:mins?|minutes?)\\s*(?:away|remaining)\\b",
            Pattern.CASE_INSENSITIVE
        ),
        Pattern.compile(
            "\\b(?:eta\\s*[:：-]?\\s*|in\\s+)(\\d{1,2})\\s*(?:mins?|minutes?)\\b",
            Pattern.CASE_INSENSITIVE
        )
    )

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.packageName?.toString() != EMPLOYEE_PACKAGE) return

        val prefs = getSharedPreferences("cab_alert_prefs", Context.MODE_PRIVATE)
        val threshold = prefs.getInt("threshold_minutes", MainActivity.DEFAULT_THRESHOLD_MINUTES).coerceIn(1, 60)

        val root = rootInActiveWindow ?: return
        val screenText = try {
            collectText(root).lowercase()
        } finally {
            root.recycle()
        }

        // Reset when the current ride is explicitly finished or cancelled.
        if (END_OF_TRIP_MARKERS.any(screenText::contains)) {
            alreadyAlertedForCurrentArrival = false
            return
        }

        val minutes = findEtaMinutes(screenText) ?: return

        if (minutes > threshold) {
            alreadyAlertedForCurrentArrival = false
        } else if (!alreadyAlertedForCurrentArrival) {
            fireAlert(minutes)
            alreadyAlertedForCurrentArrival = true
        }
    }

    private fun findEtaMinutes(text: String): Int? {
        for (pattern in etaPatterns) {
            val matcher = pattern.matcher(text)
            if (matcher.find()) {
                return matcher.group(1)?.toIntOrNull()?.takeIf { it in 0..180 }
            }
        }
        return null
    }

    private fun collectText(
        node: AccessibilityNodeInfo,
        builder: StringBuilder = StringBuilder()
    ): String {
        node.text?.let { builder.append(it).append(' ') }
        node.contentDescription?.let { builder.append(it).append(' ') }

        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            try {
                collectText(child, builder)
            } finally {
                child.recycle()
            }
        }
        return builder.toString()
    }

    private fun fireAlert(minutesLeft: Int) {
        val channelId = CHANNEL_ID
        val notificationManager = getSystemService(NotificationManager::class.java)
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Cab Arrival Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when your Routematic Employee cab is close"
                enableVibration(true)
                setSound(
                    soundUri,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
            notificationManager.createNotificationChannel(channel)
        }

        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            Toast.makeText(
                this,
                "Cab is arriving in about $minutesLeft minutes. Enable notifications for future alerts.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Cab arriving soon!")
            .setContentText("Your Routematic cab is about $minutesLeft min away — get ready.")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)

        @Suppress("DEPRECATION")
        val vibrator = getSystemService(VIBRATOR_SERVICE) as? Vibrator
        vibrator?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                it.vibrate(VibrationEffect.createOneShot(700, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                it.vibrate(700)
            }
        }
    }

    override fun onInterrupt() {
        // Screen content is processed in memory only and is never stored or transmitted.
    }

    companion object {
        private const val EMPLOYEE_PACKAGE = "com.routematic.employee"
        private const val CHANNEL_ID = "cab_alert_channel"
        private const val NOTIFICATION_ID = 1001
        private val END_OF_TRIP_MARKERS = listOf(
            "trip completed",
            "ride completed",
            "trip cancelled",
            "ride cancelled",
            "drop completed",
            "you have reached"
        )
    }
}
