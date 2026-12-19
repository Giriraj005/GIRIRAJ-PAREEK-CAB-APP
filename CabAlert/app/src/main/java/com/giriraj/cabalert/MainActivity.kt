package com.giriraj.cabalert

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.text.DateFormat
import java.util.Date

class MainActivity : AppCompatActivity() {

    private val prefs by lazy { getSharedPreferences(PREFS_NAME, MODE_PRIVATE) }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            Toast.makeText(this, if (granted) "Notifications enabled." else "Enable notifications in Android settings to receive alerts.", Toast.LENGTH_LONG).show()
            refreshDashboard()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val thresholdInput = findViewById<EditText>(R.id.thresholdInput)
        thresholdInput.setText(prefs.getInt(KEY_THRESHOLD, DEFAULT_THRESHOLD_MINUTES).coerceIn(1, 60).toString())

        findViewById<Button>(R.id.saveButton).setOnClickListener {
            val threshold = thresholdInput.text.toString().trim().toIntOrNull()
            if (threshold == null || threshold !in 1..60) {
                thresholdInput.error = "Enter a value from 1 to 60"
                return@setOnClickListener
            }
            prefs.edit().putInt(KEY_THRESHOLD, threshold).apply()
            Toast.makeText(this, "First alert set to $threshold minutes.", Toast.LENGTH_SHORT).show()
            refreshDashboard()
        }

        findViewById<Button>(R.id.enableMonitoringButton).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.openRoutematicButton).setOnClickListener {
            val launchIntent = packageManager.getLaunchIntentForPackage(EMPLOYEE_PACKAGE)
            if (launchIntent != null) startActivity(launchIntent)
            else Toast.makeText(this, "Routematic Employee is not installed on this device.", Toast.LENGTH_LONG).show()
        }

        findViewById<Button>(R.id.resetTripButton).setOnClickListener {
            prefs.edit().putBoolean(KEY_ALERT_SENT, false)
                .putString(KEY_MONITOR_STATE, "Ready for the next trip").apply()
            Toast.makeText(this, "Trip alert state reset.", Toast.LENGTH_LONG).show()
            refreshDashboard()
        }

        findViewById<Button>(R.id.refreshButton).setOnClickListener { refreshDashboard() }
        requestNotificationPermissionIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        refreshDashboard()
    }

    private fun refreshDashboard() {
        val monitoringEnabled = isAccessibilityServiceEnabled()
        val routematicInstalled = isRoutematicInstalled()
        val notificationsEnabled = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

        findViewById<TextView>(R.id.monitoringStatusText).text =
            if (monitoringEnabled) "MONITORING ENABLED" else "MONITORING NEEDS SETUP"
        findViewById<TextView>(R.id.monitoringDetailText).text =
            if (monitoringEnabled) "Cab Alert can inspect supported text on Routematic trip screens."
            else "Enable Cab Alert in Android Accessibility settings to detect trip ETA."
        findViewById<TextView>(R.id.routematicStatusText).text =
            if (routematicInstalled) "Routematic Employee is installed" else "Routematic Employee not detected"
        findViewById<TextView>(R.id.notificationStatusText).text =
            if (notificationsEnabled) "Notifications are allowed" else "Notifications are blocked — enable permission"

        val lastEta = prefs.getInt(KEY_LAST_ETA, -1)
        val lastEtaAt = prefs.getLong(KEY_LAST_ETA_AT, 0L)
        val etaText = if (lastEta < 0) {
            "No ETA captured yet"
        } else {
            val timeText = if (lastEtaAt > 0L) DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(lastEtaAt)) else "time unavailable"
            "Last detected ETA: " + lastEta + " min · " + timeText
        }
        findViewById<TextView>(R.id.etaStatusText).text = etaText
        findViewById<TextView>(R.id.engineStatusText).text =
            prefs.getString(KEY_MONITOR_STATE, "Waiting for a Routematic trip screen") ?: "Waiting for a Routematic trip screen"
        findViewById<TextView>(R.id.alertStateText).text =
            if (prefs.getBoolean(KEY_ALERT_SENT, false)) "Approaching alert already sent for this trip session"
            else "No approaching alert sent in this trip session"
        findViewById<TextView>(R.id.gpsStatusText).text =
            "Not connected · Vehicle GPS source has not been verified"
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expected = ComponentName(this, CabAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    private fun isRoutematicInstalled(): Boolean {
        return try {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(EMPLOYEE_PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    companion object {
        const val EMPLOYEE_PACKAGE = "com.routematic.employee"
        const val DEFAULT_THRESHOLD_MINUTES = 5
        const val PREFS_NAME = "cab_alert_prefs"
        const val KEY_THRESHOLD = "threshold_minutes"
        const val KEY_ALERT_SENT = "alert_sent_for_trip"
        const val KEY_LAST_ETA = "last_eta_minutes"
        const val KEY_LAST_ETA_AT = "last_eta_detected_at"
        const val KEY_MONITOR_STATE = "monitor_state"
    }
}