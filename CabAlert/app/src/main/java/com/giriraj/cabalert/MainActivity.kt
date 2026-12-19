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

        packageInput.setText(prefs.getString("target_package", "com.routematic.driver"))
        thresholdInput.setText(prefs.getInt("threshold_minutes", 3).toString())

        saveButton.setOnClickListener {
            val pkg = packageInput.text.toString().trim()
            val threshold = thresholdInput.text.toString().trim().toIntOrNull()

            if (!PACKAGE_NAME.matches(pkg)) {
                packageInput.error = "Enter the Routematic app package name"
                return@setOnClickListener
            }
            if (threshold == null || threshold !in 1..60) {
                thresholdInput.error = "Enter a value from 1 to 60"
                return@setOnClickListener
            }

            prefs.edit()
                .putString("target_package", pkg)
                .putInt("threshold_minutes", threshold)
                .apply()
            Toast.makeText(
                this,
                "Settings saved. Alert when cab is $threshold minutes away.",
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
        private val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
    }
}
