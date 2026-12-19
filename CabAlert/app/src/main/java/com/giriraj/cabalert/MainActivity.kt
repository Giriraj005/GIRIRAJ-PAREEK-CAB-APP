package com.giriraj.cabalert

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: SharedPreferences

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val message = if (granted) {
                "Notifications enabled."
            } else {
                "Notifications are disabled. Enable them in Android App settings to receive cab alerts."
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("cab_alert_prefs", MODE_PRIVATE)

        val packageInput = findViewById<EditText>(R.id.packageInput)
        val thresholdInput = findViewById<EditText>(R.id.thresholdInput)
        val saveButton = findViewById<Button>(R.id.saveButton)
        val openAccessibilityButton = findViewById<Button>(R.id.openAccessibilityButton)

        // This utility is intentionally restricted to the Employee app.
        packageInput.setText(EMPLOYEE_PACKAGE)
        packageInput.isEnabled = false
        prefs.edit().putString("target_package", EMPLOYEE_PACKAGE).apply()

        thresholdInput.setText(prefs.getInt("threshold_minutes", DEFAULT_THRESHOLD_MINUTES).coerceIn(1, 60).toString())

        saveButton.setOnClickListener {
            val threshold = thresholdInput.text.toString().trim().toIntOrNull()
            if (threshold == null || threshold !in 1..60) {
                thresholdInput.error = "Enter a value from 1 to 60"
                return@setOnClickListener
            }

            prefs.edit()
                .putString("target_package", EMPLOYEE_PACKAGE)
                .putInt("threshold_minutes", threshold)
                .apply()
            Toast.makeText(
                this,
                "Settings saved. Employee app alerts start at $threshold minutes.",
                Toast.LENGTH_LONG
            ).show()
        }

        openAccessibilityButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        requestNotificationPermissionIfNeeded()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    companion object {
        const val EMPLOYEE_PACKAGE = "com.routematic.employee"
        const val DEFAULT_THRESHOLD_MINUTES = 5
    }
}
