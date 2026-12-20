package com.giriraj.cabalert

import android.Manifest
import android.app.NotificationManager
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import org.json.JSONArray
import java.text.DateFormat
import java.util.Date

class MainActivity : AppCompatActivity() {

    private val prefs by lazy { getSharedPreferences(PREFS_NAME, MODE_PRIVATE) }
    private lateinit var pageBody: LinearLayout
    private var selectedPage = "home"
    private var darkModeEnabled = false
    private var pendingLocationFields: Pair<EditText, EditText>? = null

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            ) requestCurrentLocation()
            else toast("Location permission is needed only when you capture a saved place.")
        }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            toast(if (granted) "Notifications enabled." else "Enable notifications in Android settings to receive alerts.")
            renderPage()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        darkModeEnabled = prefs.getBoolean(KEY_DARK_MODE, false)
        applyNightMode()
        setContentView(buildShell())
        requestNotificationPermissionIfNeeded()
        renderPage()
        CabAlertCloudSync.syncFromCloud(this) { success, message ->
            if (!success) prefs.edit().putString(CabAlertCloudSync.KEY_STATUS, message).apply()
            runOnUiThread { renderPage() }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::pageBody.isInitialized) renderPage()
    }

    private fun buildShell(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(canvasColor)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(16))
            setBackgroundColor(surfaceColor)
        }
        val brand = TextView(this).apply {
            text = "CAB ALERT"
            textSize = 19f
            setTextColor(primaryTextColor)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
        }
        val subtitle = TextView(this).apply {
            text = "  EMPLOYEE COMPANION"
            textSize = 9f
            setTextColor(secondaryTextColor)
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
            setBackgroundColor(surfaceColor)
        }
        listOf(
            "home" to "⌂\nHome",
            "trips" to "▣\nTrips",
            "locations" to "⌖\nPlaces",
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
            item.isFocusable = true
            item.isClickable = true
            item.contentDescription = "$page tab"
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
            "locations" -> renderLocations()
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
        addCard("CAB ARRIVAL · ROUTEMATIC ETA", if (eta < 0) "Waiting for a readable arrival time" else "$eta min") {
            addStatusLine("Last detected", etaText)
            addStatusLine("Monitoring", prefs.getString(KEY_MONITOR_STATE, "Waiting for Routematic") ?: "Waiting for Routematic")
            addStatusLine("Alert stages", "15 → 5 → 3 → 1 minutes")
        }
        addCard("ARRIVAL MONITORING", etaText + "\n" + (prefs.getString(KEY_MONITOR_STATE, "Monitoring is waiting for Routematic") ?: "Monitoring is waiting for Routematic")) {
            addStatusLine("Alert stages", "15 → 5 → 3 → 1 minutes")
            addStatusLine("Alert this trip", if (prefs.getBoolean(KEY_ALERT_SENT, false)) "Already sent" else "Not sent")
        }
        addCard("MANUAL ARRIVAL ETA", "Open Routematic and check the ETA shown for your actual boarding point. Enter the current minutes here. Cab Alert will schedule the 15, 5, 3 and 1 minute reminders on this phone.") {
            val etaInput = EditText(this@MainActivity).apply {
                hint = "Current ETA in minutes"
                inputType = android.text.InputType.TYPE_CLASS_NUMBER
                setSingleLine(true)
                contentDescription = "Current cab arrival ETA in minutes"
                setText(if (prefs.getInt(KEY_LAST_ETA, -1) >= 0) prefs.getInt(KEY_LAST_ETA, -1).toString() else "")
            }
            addView(etaInput, LinearLayout.LayoutParams(-1, dp(54)))
            addActionButton("Start / update arrival alerts") {
                val minutes = etaInput.text.toString().toIntOrNull()
                if (minutes == null || minutes !in 0..240) {
                    etaInput.error = "Enter an ETA from 0 to 240 minutes"
                } else {
                    startManualEtaAlerts(minutes)
                }
            }
            addActionButton("Reset alerts for next trip", secondary = true) { resetManualAlerts() }
            addStatusLine("ETA source", "Manual entry · not live tracking")
            addStatusLine("Scheduled stages", "15 → 5 → 3 → 1 minutes")
        }
        addCard("MONITORING READINESS", "Routematic Employee: ${if (isRoutematicInstalled()) "Installed" else "Not detected"}\nNotifications: ${if (notificationsEnabled()) "Allowed" else "Blocked"}") {
            if (isRoutematicInstalled()) addActionButton("Open Routematic Employee") { openRoutematic() }
            if (!notificationsEnabled()) addActionButton("Enable notifications", secondary = true) { requestNotificationPermissionIfNeeded() }
        }
        addCard("LIVE VEHICLE LOCATION", "Not connected. Vehicle GPS needs an authorized cab-location feed. Your phone's GPS is not the cab's GPS.")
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


    private fun renderLocations() {
        addLabel("PERSONAL PICKUP CONFIGURATION")
        addHeading("My Places")
        addParagraph("Home, Routematic configured pickup and actual boarding point are separate saved places. Capture phone GPS only when you are physically at the place.")
        addLocationEditor("HOME", "home", "Home gate", "26.9726425", "75.7464516")
        addLocationEditor("ROUTEMATIC PICKUP PIN", "routematic", "Configured Routematic pin", "26.973020", "75.750520")
        addLocationEditor("ACTUAL CAB BOARDING", "boarding", "Where you actually board", "26.9722573", "75.7511029")
        addCard("THREE-POINT WALKING MAP", "Compare the route from Home to the Routematic configured pin and then to your actual boarding point. The map opens in Google Maps using your currently saved coordinates.") {
            addActionButton("Open all three points on map") {
                val homeLat = prefs.getString("place_home_lat", "26.9726425")
                val homeLon = prefs.getString("place_home_lon", "75.7464516")
                val routeLat = prefs.getString("place_routematic_lat", "26.973020")
                val routeLon = prefs.getString("place_routematic_lon", "75.750520")
                val boardLat = prefs.getString("place_boarding_lat", "26.9722573")
                val boardLon = prefs.getString("place_boarding_lon", "75.7511029")
                val url = "https://www.google.com/maps/dir/?api=1&origin=$homeLat,$homeLon&destination=$boardLat,$boardLon&waypoints=$routeLat,$routeLon&travelmode=walking"
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
        addCard("PICKUP SEQUENCE", "Edit the order manually whenever the roster changes. Keep one stop per line in route order. This is your saved preferred sequence, not a live verified Routematic roster.") {
            val defaults = listOf(
                "1 | First pickup | 26.980555,75.746079",
                "2 | Actual boarding point | 26.9722573,75.7511029",
                "3 | Third pickup | 26.952550,75.737577",
                "4 | Fourth pickup | 26.949091,75.743525",
                "5 | Fifth pickup | 26.934391,75.743704",
                "6 | Sixth pickup | 26.908957,75.776154",
                "7 | Company | 26.854994,75.806073"
            ).joinToString("\n")
            val sequence = EditText(this@MainActivity).apply {
                setText(prefs.getString(KEY_PICKUP_SEQUENCE, defaults))
                minLines = 7
                gravity = Gravity.TOP
                textSize = 13f
                hint = "One stop per line"
                contentDescription = "Editable pickup sequence"
            }
            addView(sequence, LinearLayout.LayoutParams(-1, dp(210)))
            addActionButton("Save pickup order") {
                val lines = sequence.text.toString().lines().map(String::trim).filter(String::isNotBlank)
                if (lines.size < 2) sequence.error = "Enter at least two ordered stops"
                else {
                    prefs.edit().putString(KEY_PICKUP_SEQUENCE, lines.joinToString("\n")).apply()
                    CabAlertCloudSync.savePickupSequence(this@MainActivity, lines) { _, message -> runOnUiThread { toast(message) } }
                    toast("Pickup order saved on this device.")
                }
            }
        }
        addCard("LOCATION SOURCE", "Phone GPS is used only to capture a saved place after you tap the button. It is not cab GPS and is never used to pretend that the vehicle is live-tracked.")
    }

    private fun addLocationEditor(section: String, key: String, defaultLabel: String, defaultLat: String, defaultLon: String) {
        val label = EditText(this@MainActivity).apply {
            setText(prefs.getString("place_${key}_label", defaultLabel))
            hint = "Place name"
            setSingleLine(true)
            contentDescription = "$section label"
        }
        val lat = EditText(this@MainActivity).apply {
            setText(prefs.getString("place_${key}_lat", defaultLat))
            hint = "Latitude"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
            setSingleLine(true)
            contentDescription = "$key latitude"
        }
        val lon = EditText(this@MainActivity).apply {
            setText(prefs.getString("place_${key}_lon", defaultLon))
            hint = "Longitude"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
            setSingleLine(true)
            contentDescription = "$key longitude"
        }
        addCard(section, "Edit coordinates and save each place independently.") {
            addView(label, LinearLayout.LayoutParams(-1, dp(52)))
            addView(lat, LinearLayout.LayoutParams(-1, dp(52)))
            addView(lon, LinearLayout.LayoutParams(-1, dp(52)))
            addActionButton("Save $section") {
                val latitude = lat.text.toString().toDoubleOrNull()
                val longitude = lon.text.toString().toDoubleOrNull()
                if (latitude == null || latitude !in -90.0..90.0) lat.error = "Enter latitude from -90 to 90"
                else if (longitude == null || longitude !in -180.0..180.0) lon.error = "Enter longitude from -180 to 180"
                else {
                    val placeLabel = label.text.toString().trim().ifBlank { defaultLabel }
                    val source = prefs.getString("place_${key}_source", "manual") ?: "manual"
                    val accuracy = prefs.getString("place_${key}_accuracy_m", null)?.toDoubleOrNull()
                    prefs.edit()
                        .putString("place_${key}_label", placeLabel)
                        .putString("place_${key}_lat", latitude.toString())
                        .putString("place_${key}_lon", longitude.toString())
                        .putLong("place_${key}_updated_at", System.currentTimeMillis())
                        .apply()
                    CabAlertCloudSync.saveLocation(this@MainActivity, key, placeLabel, latitude, longitude, source, accuracy) { _, message -> runOnUiThread { toast(message) } }
                    toast("$section saved locally.")
                }
            }
            addActionButton("Capture current phone location", secondary = true) {
                pendingLocationFields = lat to lon
                val fine = ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                val coarse = ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                if (fine || coarse) requestCurrentLocation()
                else locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
            addActionButton("View point on map", secondary = true) {
                val latitude = lat.text.toString().toDoubleOrNull()
                val longitude = lon.text.toString().toDoubleOrNull()
                if (latitude == null || longitude == null) toast("Enter valid coordinates first.")
                else startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude(${Uri.encode(label.text.toString())})")))
            }
            addStatusLine("Saved source", prefs.getString("place_${key}_source", "preset") ?: "preset")
            val accuracy = prefs.getString("place_${key}_accuracy_m", null)
            if (accuracy != null) addStatusLine("Last GPS accuracy", "$accuracy metres")
        }
    }

    @Suppress("DEPRECATION")
    private fun requestCurrentLocation() {
        val fields = pendingLocationFields ?: return
        val manager = getSystemService(LOCATION_SERVICE) as LocationManager
        val provider = when {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> null
        }
        if (provider == null) {
            toast("Turn on device location, then try again.")
            return
        }
        try {
            manager.requestSingleUpdate(provider, object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    fields.first.setText(location.latitude.toString())
                    fields.second.setText(location.longitude.toString())
                    val key = fields.first.contentDescription.toString().substringBefore(" latitude")
                    prefs.edit()
                        .putString("place_${key}_source", "phone_gps")
                        .putString("place_${key}_accuracy_m", location.accuracy.toString())
                        .putLong("place_${key}_updated_at", location.time)
                        .apply()
                    toast("Phone location captured. Review the pin and tap Save.")
                    pendingLocationFields = null
                }
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
                @Deprecated("Deprecated in platform")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            }, mainLooper)
            toast("Getting a current location fix…")
        } catch (_: SecurityException) {
            toast("Location permission was not granted.")
        }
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
        addCard("ALERT RULES", "Staged alerts: 15 → 5 → 3 → 1 minutes.\nEach stage is sent once per trip session. If monitoring starts late, only the most urgent due stage is sent.\nGPS proximity: unavailable until an authorized vehicle feed is connected.")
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
                .putString("sent_alert_stages", "")
                .putString(KEY_MONITOR_STATE, "Alert stages manually reset · Ready for next trip").apply()
            toast("Alert state reset.")
            renderPage()
        }
    }

    private fun renderSettings() {
        addLabel("PERSONAL CONTROLS")
        addHeading("Preferences")
        addParagraph("Configure alerts and check device permissions.")
        addCard("APPEARANCE", "Choose the colour mode that is comfortable for you.") {
            val toggle = Switch(this@MainActivity).apply {
                text = "Dark mode"
                setTextColor(primaryTextColor)
                isChecked = darkModeEnabled
                setOnCheckedChangeListener { _, checked ->
                    darkModeEnabled = checked
                    prefs.edit().putBoolean(KEY_DARK_MODE, checked).apply()
                    applyNightMode()
                }
            }
            addView(toggle, LinearLayout.LayoutParams(-1, dp(48)))
        }
        addCard("STAGED ARRIVAL ALERTS", "Your alert schedule is 15 minutes first, then 5, 3 and 1 minute before the displayed arrival. Each stage is protected against duplicates. If monitoring starts late, only the most urgent due stage is sent.") {
            addStatusLine("15 minutes", "First heads-up")
            addStatusLine("5 minutes", "Get ready")
            addStatusLine("3 minutes", "Cab close")
            addStatusLine("1 minute", "Boarding soon")
        }
        val readiness = "Routematic Employee: ${if (isRoutematicInstalled()) "Installed" else "Not detected"}" +
            "\nNotifications: ${if (notificationsEnabled()) "Allowed" else "Blocked"}"
        addCard("DEVICE READINESS", readiness)
        addCard("CLOUD SYNC", prefs.getString(CabAlertCloudSync.KEY_STATUS, "Waiting for Firebase sync") ?: "Waiting for Firebase sync")
        if (!notificationsEnabled()) pageBody.addActionButton("Enable notifications") { requestNotificationPermissionIfNeeded() }
        val signedInEmail = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email ?: "Signed in"
        addCard("CAB ALERT ACCOUNT", signedInEmail) {
            addActionButton("Sign out", secondary = true) {
                com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
                startActivity(Intent(this@MainActivity, AuthActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                finish()
            }
        }
        addCard("PRIVACY", "ETA is entered manually from the Routematic screen. Cab Alert does not read Routematic screen content or need your Routematic password. Live GPS remains disabled until a permitted vehicle-location source is verified.")
    }

    private fun addLabel(text: String) {
        pageBody.addView(TextView(this).apply {
            this.text = text
            textSize = 10f
            setTextColor(accentColor)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.14f
        }, marginParams(bottom = 6))
    }

    private fun addHeading(text: String) {
        pageBody.addView(TextView(this).apply {
            this.text = text
            textSize = 27f
            setTextColor(primaryTextColor)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }, marginParams(bottom = 5))
    }

    private fun addParagraph(text: String) {
        pageBody.addView(TextView(this).apply {
            this.text = text
            textSize = 13f
            setTextColor(secondaryTextColor)
        }, marginParams(bottom = 18))
    }

    private fun addCard(title: String, body: String, extra: (LinearLayout.() -> Unit)? = null) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(16), dp(17), dp(16))
            background = rounded(surfaceColor, dp(17), borderColor)
        }
        card.addView(TextView(this).apply {
            text = title
            textSize = 10f
            setTextColor(secondaryTextColor)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.1f
        }, marginParams(bottom = 9))
        card.addView(TextView(this).apply {
            text = body
            textSize = 14f
            setTextColor(primaryTextColor)
            setLineSpacing(dp(3).toFloat(), 1f)
        })
        extra?.invoke(card)
        pageBody.addView(card, marginParams(bottom = 13))
    }

    private fun LinearLayout.addStatusLine(label: String, value: String) {
        addView(TextView(this@MainActivity).apply {
            text = "$label  ·  $value"
            textSize = 12f
            setTextColor(secondaryTextColor)
        }, marginParams(top = 7))
    }

    private fun LinearLayout.addActionButton(label: String, secondary: Boolean = false, action: () -> Unit) {
        val button = Button(this@MainActivity).apply {
            text = label
            isAllCaps = false
            textSize = 13f
            setTextColor(if (secondary) accentColor else surfaceColor)
            background = rounded(if (secondary) paleAccentColor else accentColor, dp(12), null)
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
            item.isSelected = active
            item.setTextColor(if (active) accentColor else secondaryTextColor)
            item.background = rounded(if (active) paleAccentColor else surfaceColor, dp(10), null)
            item.typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
    }

    private fun startManualEtaAlerts(minutes: Int) {
        cancelScheduledAlerts()
        val now = System.currentTimeMillis()
        val stages = listOf(15, 5, 3, 1)
        prefs.edit()
            .putInt(KEY_LAST_ETA, minutes)
            .putLong(KEY_LAST_ETA_AT, now)
            .putBoolean(KEY_ALERT_SENT, false)
            .putString(KEY_MONITOR_STATE, "Manual ETA set to $minutes minutes · staged reminders scheduled")
            .putString(KEY_SENT_STAGES, "")
            .apply()
        val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
        var scheduled = 0
        for (stage in stages) {
            if (minutes < stage) continue
            val triggerAt = now + (minutes - stage).coerceAtLeast(0) * 60_000L
            val intent = Intent(this, EtaReminderReceiver::class.java)
                .putExtra(EtaReminderReceiver.EXTRA_STAGE, stage)
                .putExtra(EtaReminderReceiver.EXTRA_ETA, stage)
            val pending = PendingIntent.getBroadcast(
                this, stage, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            scheduled++
        }
        toast("$scheduled staged reminders scheduled. Android may deliver background alarms a little late.")
        renderPage()
    }

    private fun cancelScheduledAlerts() {
        val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
        for (stage in listOf(15, 5, 3, 1)) {
            val intent = Intent(this, EtaReminderReceiver::class.java)
            val pending = PendingIntent.getBroadcast(
                this, stage, intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }
    }

    private fun resetManualAlerts() {
        cancelScheduledAlerts()
        prefs.edit()
            .putBoolean(KEY_ALERT_SENT, false)
            .putString(KEY_SENT_STAGES, "")
            .putInt(KEY_LAST_ETA, -1)
            .putLong(KEY_LAST_ETA_AT, 0L)
            .putString(KEY_MONITOR_STATE, "Alert schedule reset · ready for next trip")
            .apply()
        toast("Scheduled alerts cancelled and reset.")
        renderPage()
    }

    private fun openRoutematic() {
        val intent = packageManager.getLaunchIntentForPackage(EMPLOYEE_PACKAGE)
        if (intent != null) startActivity(intent)
        else toast("Routematic Employee is not installed on this device.")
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

    private fun notificationsEnabled(): Boolean {
        val runtimePermissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val appNotificationsEnabled = NotificationManagerCompat.from(this).areNotificationsEnabled()
        val channelEnabled = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            getSystemService(NotificationManager::class.java)
                .getNotificationChannel("cab_alert_channel")?.importance != NotificationManager.IMPORTANCE_NONE
        return runtimePermissionGranted && appNotificationsEnabled && channelEnabled
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsEnabled()) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun applyNightMode() {
        AppCompatDelegate.setDefaultNightMode(
            if (darkModeEnabled) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
    }

    private val canvasColor: Int get() = if (darkModeEnabled) DARK_CANVAS else LIGHT_CANVAS
    private val surfaceColor: Int get() = if (darkModeEnabled) DARK_SURFACE else LIGHT_SURFACE
    private val primaryTextColor: Int get() = if (darkModeEnabled) DARK_TEXT else LIGHT_TEXT
    private val secondaryTextColor: Int get() = if (darkModeEnabled) DARK_MUTED else LIGHT_MUTED
    private val accentColor: Int get() = if (darkModeEnabled) DARK_BLUE else LIGHT_BLUE
    private val paleAccentColor: Int get() = if (darkModeEnabled) DARK_PALE_BLUE else LIGHT_PALE_BLUE
    private val borderColor: Int get() = if (darkModeEnabled) DARK_BORDER else LIGHT_BORDER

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
        const val KEY_PICKUP_SEQUENCE = "pickup_sequence"
        const val KEY_ALERT_SENT = "alert_sent_for_trip"
        const val KEY_LAST_ETA = "last_eta_minutes"
        const val KEY_LAST_ETA_AT = "last_eta_detected_at"
        const val KEY_MONITOR_STATE = "monitor_state"
        const val KEY_ALERT_HISTORY = "alert_history"
        const val KEY_SENT_STAGES = "sent_alert_stages"
        const val KEY_DARK_MODE = "dark_mode"

        private const val LIGHT_CANVAS = 0xFFF3F6FB.toInt()
        private const val DARK_CANVAS = 0xFF0D1523.toInt()
        private const val LIGHT_SURFACE = 0xFFFFFFFF.toInt()
        private const val DARK_SURFACE = 0xFF142033.toInt()
        private const val LIGHT_TEXT = 0xFF172235.toInt()
        private const val DARK_TEXT = 0xFFEAF0F8.toInt()
        private const val LIGHT_MUTED = 0xFF5F6B7A.toInt()
        private const val DARK_MUTED = 0xFF9BAAC0.toInt()
        private const val LIGHT_BLUE = 0xFF2852D6.toInt()
        private const val DARK_BLUE = 0xFF88A0FF.toInt()
        private const val LIGHT_PALE_BLUE = 0xFFEAF0FF.toInt()
        private const val DARK_PALE_BLUE = 0xFF202E4C.toInt()
        private const val LIGHT_BORDER = 0xFFE5EAF1.toInt()
        private const val DARK_BORDER = 0xFF2A3A51.toInt()
    }
}
