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

    // Supports common Routematic ETA variants such as "Arriving in 3 min",
    // "Arriving in 2 minutes", and "4 min away".
    private val etaPatterns = listOf(
        Pattern.compile(
            "(?:arriving\\s+in|arrives?\\s+in)\\s*(\\d{1,2})\\s*(?:mins?|minutes?)",
            Pattern.CASE_INSENSITIVE
        ),
        Pattern.compile(
            "\\b(\\d{1,2})\\s*(?:mins?|minutes?)\\s*(?:away|remaining)\\b",
            Pattern.CASE_INSENSITIVE
        )
    )

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val prefs = getSharedPreferences("cab_alert_prefs", Context.MODE_PRIVATE)
        val targetPackage = prefs.getString("target_package", DEFAULT_TARGET_PACKAGE) ?: DEFAULT_TARGET_PACKAGE
        val threshold = prefs.getInt("threshold_minutes", 3).coerceIn(1, 60)

        if (event.packageName?.toString() != targetPackage) return

        val root = rootInActiveWindow ?: return
        val screenText = try {
            collectText(root)
        } finally {
            root.recycle()
        }

        val minutes = findEtaMinutes(screenText)
        if (minutes == null) return

        if (minutes > threshold) {
            // A new approach cycle can alert again after the ETA moves outside
            // the configured alert window.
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
                return matcher.group(1)?.toIntOrNull()
            }
        }
        return null
    }

    private fun collectText(node: AccessibilityNodeInfo, builder: StringBuilder = StringBuilder()): String {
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
        val channelId = "cab_alert_channel"
        val notificationManager = getSystemService(NotificationManager::class.java)

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val channel = NotificationChannel(
            channelId,
            "Cab Arrival Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when your Routematic cab is close"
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
        // No persistent screen content is stored or transmitted.
    }

    companion object {
        private const val DEFAULT_TARGET_PACKAGE = "com.routematic.driver"
        private const val NOTIFICATION_ID = 1001
    }
}
