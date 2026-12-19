package com.giriraj.cabalert

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import org.json.JSONArray
import java.text.DateFormat
import java.util.Date

class MainActivity : AppCompatActivity() {

    private val prefs by lazy { getSharedPreferences(PREFS_NAME, MODE_PRIVATE) }
    private lateinit var pageBody: LinearLayout
    private var selectedPage = "home"

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            toast(if (granted) "Notifications enabled." else "Enable notifications in Android settings to receive alerts.")
            renderPage()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildShell())
        requestNotificationPermissionIfNeeded()
        renderPage()
    }

    override fun onResume() {
        super.onResume()
        if (::pageBody.isInitialized) renderPage()
    }

    private fun buildShell(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(CANVAS)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(16))
            setBackgroundColor(WHITE)
        }
        val brand = TextView(this).apply {
            text = "CAB ALERT"
            textSize = 19f
            setTextColor(NAVY)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
        }
        val subtitle = TextView(this).apply {
            text = "  EMPLOYEE COMPANION"
            textSize = 9f
            setTextColor(MUTED)
            typeface = Typeface.DEFAULT_BOLD
        }
        header.addView(brand)
        header.addView(subtitle)
        root.addView(header, LinearLayout.LayoutParams(-1, dp(62)))

        val scroll = ScrollView(this).apply { isFillViewport = true }
        pageBody = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(22))
        }
        scroll.addView(pageBody)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(7), dp(4), dp(7))
            setBackgroundColor(WHITE)
        }
        listOf(
            "home" to "⌂\nHome",
            "trips" to "▣\nTrips",
            "roster" to "▦\nRoster",
            "alerts" to "♧\nAlerts",
            "settings" to "⚙\nSettings"
        ).forEach { (page, label) ->
            val item = TextView(this).apply {
                text = label
                gravity = Gravity.CENTER
                textSize = 11f
                setPadding(dp(3), dp(5), dp(3), dp(5))
                setOnClickListener {
                    selectedPage = page
                    renderPage()
                }
            }
            item.tag = "nav:$page"
            nav.addView(item, LinearLayout.LayoutParams(0, dp(52), 1f))
        }
        root.addView(nav, LinearLayout.LayoutParams(-1, dp(66)))
        return root
    }

    private fun renderPage() {
        if (!::pageBody.isInitialized) return
        pageBody.removeAllViews()
        when (selectedPage) {
            "home" -> renderHome()
            "trips" -> renderTrips()
            "roster" -> renderRoster()
            "alerts" -> renderAlerts()
            else -> renderSettings()
        }
        updateNavigation()
    }

    private fun renderHome() {
        addLabel("EMPLOYEE TRAVEL")
        addHeading("Your commute, organised.")
        addParagraph("A companion for your Routematic Employee journeys.")
        addCard("NEXT JOURNEY", "No live trip is connected yet. Open Routematic Employee to view your assigned journey. Cab Alert does not invent pickup times or vehicle details.") {
            addActionButton("Open Routematic Employee") { openRoutematic() }
        }
        val eta = prefs.getInt(KEY_LAST_ETA, -1)
        val etaAt = prefs.getLong(KEY_LAST_ETA_AT, 0L)
        val etaText = if (eta < 0) "Waiting for a readable arrival ETA" else {
            val time = if (etaAt > 0L) DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(etaAt)) else "time unavailable"
            val freshness = when {
                etaAt <= 0L -> "time unavailable"
                System.currentTimeMillis() - etaAt > 120_000L -> "STALE · last updated at $time"
                else -> "Updated at $time"
            }
            "Last detected ETA: $eta min · $freshness"
        }
        addCard("ARRIVAL MONITORING", etaText + "\n" + (prefs.getString(KEY_MONITOR_STATE, "Monitoring is waiting for Routematic") ?: "Monitoring is waiting for Routematic")) {
            addStatusLine("First alert threshold", "${prefs.getInt(KEY_THRESHOLD, DEFAULT_THRESHOLD_MINUTES)} minutes")
            addStatusLine("Alert this trip", if (prefs.getBoolean(KEY_ALERT_SENT, false)) "Already sent" else "Not sent")
        }
        val monitoringSummary = "Accessibility: ${if (isAccessibilityServiceEnabled()) "Enabled" else "Needs setup"}" +
            "\nRoutematic Employee: ${if (isRoutematicInstalled()) "Installed" else "Not detected"}" +
            "\nNotifications: ${if (notificationsEnabled()) "Allowed" else "Blocked"}"
        addCard("MONITORING READINESS", monitoringSummary) {
            if (!isAccessibilityServiceEnabled()) addActionButton("Enable monitoring") { openAccessibilitySettings() }
            if (isRoutematicInstalled()) addActionButton("Open Routematic Employee", secondary = true) { openRoutematic() }
        }
        addCard("LIVE VEHICLE LOCATION", "Not connected. Vehicle GPS needs an authorized cab-location feed. Your phone's GPS is not the cab's GPS.")
        addCard("GET STARTED", "Enable monitoring, then open the Routematic Employee trip screen. ETA detection works only when supported trip text is visible to Android Accessibility.") {
            addActionButton("Enable monitoring") { openAccessibilitySettings() }
            addActionButton("Open Routematic Employee", secondary = true) { openRoutematic() }
        }
    }

    private fun renderTrips() {
        addLabel("YOUR JOURNEYS")
        addHeading("My Trips")
        addParagraph("Current, upcoming and previous employee journeys.")
        addCard("TRIP DATA NOT CONNECTED", "Cab Alert has not received a verified trip feed. Your real trip list, pickup point, drop location, vehicle and driver details will appear here only after an authorized integration is available.") {
            addActionButton("Open Routematic Employee") { openRoutematic() }
        }
        addCard("WHAT WILL APPEAR HERE", "• Active journey and trip status\n• Pickup and drop details\n• Assigned vehicle and driver, when supplied\n• Previous journey history")
    }

    private fun renderRoster() {
        addLabel("SHIFT PLANNING")
        addHeading("My Roster")
        addParagraph("Your employee shift and commute schedule.")
        addCard("ROSTER DATA NOT CONNECTED", "No roster information is available to Cab Alert yet. We need a documented, authorized employee roster source before displaying shifts or scheduling trip reminders.")
        addCard("PLANNED CAPABILITIES", "• Upcoming shifts\n• Pickup schedule\n• Shift changes and travel notices\n• Reminder before scheduled pickup")
    }

    private fun renderAlerts() {
        addLabel("NOTIFICATION CENTRE")
        addHeading("Alert Centre")
        addParagraph("Arrival alerts and monitoring activity.")
        val sent = prefs.getBoolean(KEY_ALERT_SENT, false)
        val eta = prefs.getInt(KEY_LAST_ETA, -1)
        val etaAt = prefs.getLong(KEY_LAST_ETA_AT, 0L)
        val last = if (eta < 0) "No ETA has been captured yet." else {
            val time = if (etaAt > 0L) DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(etaAt)) else "unknown time"
            val freshness = if (etaAt > 0L && System.currentTimeMillis() - etaAt > 120_000L) "STALE" else "Freshness not verified"
            "Last captured ETA: $eta minutes at $time · $freshness."
        }
        addCard("CURRENT TRIP ALERT", if (sent) "Approaching alert has already been sent for this trip session.\n$last" else "No approaching alert has been sent in this trip session.\n$last")
        addCard("ALERT RULES", "First alert: ${prefs.getInt(KEY_THRESHOLD, DEFAULT_THRESHOLD_MINUTES)} minutes or less.\nDuplicate protection: one alert per current session.\nGPS proximity: unavailable until an authorized vehicle feed is connected.")
        val history = try {
            JSONArray(prefs.getString(KEY_ALERT_HISTORY, "[]") ?: "[]")
        } catch (_: Exception) {
            JSONArray()
        }
        if (history.length() == 0) {
            addCard("RECENT ALERT HISTORY", "No approaching alerts have been recorded on this device yet.")
        } else {
            addLabel("RECENT ALERT HISTORY")
            for (index in 0 until minOf(history.length(), 20)) {
                val item = history.optJSONObject(index) ?: continue
                val minutes = item.optInt("minutes", -1)
                val timestamp = item.optLong("timestamp", 0L)
                val time = if (timestamp > 0L) DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(timestamp)) else "Time unavailable"
                addCard("CAB APPROACHING ALERT", "ETA at alert: ${minutes.coerceAtLeast(0)} min\n$time")
            }
        }
        pageBody.addActionButton("Reset alert state for next trip", secondary = true) {
            prefs.edit().putBoolean(KEY_ALERT_SENT, false)
                .putString(KEY_MONITOR_STATE, "Alert state manually reset · Ready for next trip").apply()
            toast("Alert state reset.")
            renderPage()
        }
    }

    private fun renderSettings() {
        addLabel("PERSONAL CONTROLS")
        addHeading("Preferences")
        addParagraph("Configure alerts and check device permissions.")
        addCard("FIRST APPROACHING ALERT", "Default is 5 minutes. Choose when Cab Alert should notify you.") {
            val input = EditText(this@MainActivity).apply {
                inputType = android.text.InputType.TYPE_CLASS_NUMBER
                setSingleLine(true)
                setText(prefs.getInt(KEY_THRESHOLD, DEFAULT_THRESHOLD_MINUTES).toString())
                hint = "Minutes (1–60)"
            }
            addView(input, LinearLayout.LayoutParams(-1, dp(54)))
            addActionButton("Save threshold") {
                val value = input.text.toString().toIntOrNull()
                if (value == null || value !in 1..60) {
                    input.error = "Enter a value from 1 to 60"
                } else {
                    prefs.edit().putInt(KEY_THRESHOLD, value).apply()
                    toast("First alert set to $value minutes.")
                    renderPage()
                }
            }
        }
        val readiness = "Accessibility monitoring: ${if (isAccessibilityServiceEnabled()) "Enabled" else "Needs setup"}" +
            "\nRoutematic Employee: ${if (isRoutematicInstalled()) "Installed" else "Not detected"}" +
            "\nNotifications: ${if (notificationsEnabled()) "Allowed" else "Blocked"}"
        addCard("DEVICE READINESS", readiness)
        pageBody.addActionButton("Open Accessibility settings") { openAccessibilitySettings() }
        if (!notificationsEnabled()) pageBody.addActionButton("Enable notifications") { requestNotificationPermissionIfNeeded() }
        addCard("PRIVACY", "Visible ETA text is processed locally on this device. Cab Alert does not need your Routematic password. Live GPS remains disabled until a permitted vehicle-location source is verified.")
    }

    private fun addLabel(text: String) {
        pageBody.addView(TextView(this).apply {
            this.text = text
            textSize = 10f
            setTextColor(BLUE)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.14f
        }, marginParams(bottom = 6))
    }

    private fun addHeading(text: String) {
        pageBody.addView(TextView(this).apply {
            this.text = text
            textSize = 27f
            setTextColor(NAVY)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }, marginParams(bottom = 5))
    }

    private fun addParagraph(text: String) {
        pageBody.addView(TextView(this).apply {
            this.text = text
            textSize = 13f
            setTextColor(MUTED)
        }, marginParams(bottom = 18))
    }

    private fun addCard(title: String, body: String, extra: (LinearLayout.() -> Unit)? = null) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(16), dp(17), dp(16))
            background = rounded(WHITE, dp(17), BORDER)
        }
        card.addView(TextView(this).apply {
            text = title
            textSize = 10f
            setTextColor(MUTED)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.1f
        }, marginParams(bottom = 9))
        card.addView(TextView(this).apply {
            text = body
            textSize = 14f
            setTextColor(NAVY)
            setLineSpacing(dp(3).toFloat(), 1f)
        })
        extra?.invoke(card)
        pageBody.addView(card, marginParams(bottom = 13))
    }

    private fun LinearLayout.addStatusLine(label: String, value: String) {
        addView(TextView(this@MainActivity).apply {
            text = "$label  ·  $value"
            textSize = 12f
            setTextColor(MUTED)
        }, marginParams(top = 7))
    }

    private fun LinearLayout.addActionButton(label: String, secondary: Boolean = false, action: () -> Unit) {
        val button = Button(this@MainActivity).apply {
            text = label
            isAllCaps = false
            textSize = 13f
            setTextColor(if (secondary) BLUE else WHITE)
            background = rounded(if (secondary) PALE_BLUE else BLUE, dp(12), null)
            setPadding(dp(12), dp(4), dp(12), dp(4))
            setOnClickListener { action() }
        }
        addView(button, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(11) })
    }

    private fun updateNavigation() {
        val nav = (pageBody.parent as? ScrollView)?.parent as? LinearLayout ?: return
        val bar = nav.getChildAt(nav.childCount - 1) as? LinearLayout ?: return
        for (i in 0 until bar.childCount) {
            val item = bar.getChildAt(i) as? TextView ?: continue
            val page = (item.tag as? String)?.removePrefix("nav:") ?: continue
            val active = page == selectedPage
            item.setTextColor(if (active) BLUE else MUTED)
            item.typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
    }

    private fun openRoutematic() {
        val intent = packageManager.getLaunchIntentForPackage(EMPLOYEE_PACKAGE)
        if (intent != null) startActivity(intent)
        else toast("Routematic Employee is not installed on this device.")
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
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

    private fun notificationsEnabled(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsEnabled()) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun marginParams(top: Int = 0, bottom: Int = 0, height: Int = -2) =
        LinearLayout.LayoutParams(-1, height).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
        }

    private fun rounded(color: Int, radius: Int, stroke: Int?) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    companion object {
        const val EMPLOYEE_PACKAGE = "com.routematic.employee"
        const val DEFAULT_THRESHOLD_MINUTES = 5
        const val PREFS_NAME = "cab_alert_prefs"
        const val KEY_THRESHOLD = "threshold_minutes"
        const val KEY_ALERT_SENT = "alert_sent_for_trip"
        const val KEY_LAST_ETA = "last_eta_minutes"
        const val KEY_LAST_ETA_AT = "last_eta_detected_at"
        const val KEY_MONITOR_STATE = "monitor_state"
        const val KEY_ALERT_HISTORY = "alert_history"

        private const val CANVAS = 0xFFF3F6FB.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val NAVY = 0xFF172235.toInt()
        private const val MUTED = 0xFF718096.toInt()
        private const val BLUE = 0xFF315EFB.toInt()
        private const val PALE_BLUE = 0xFFEAF0FF.toInt()
        private const val BORDER = 0xFFE5EAF1.toInt()
    }
}
