package com.giriraj.cabalert

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

/**
 * All Cab Alert documents live below cabAlertUsers/{authenticatedUid}.
 * No Apni Library collection is read or written by this class.
 */
object CabAlertCloudSync {
    private const val ROOT = "cabAlertUsers"
    private const val LOCATIONS = "locations"
    private const val SETTINGS = "settings"
    private const val PREFERENCES = "preferences"

    fun syncFromCloud(context: Context, onComplete: (Boolean, String) -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid.isNullOrBlank()) {
            onComplete(false, "Sign in to sync your Cab Alert data.")
            return
        }
        val prefs = context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
        FirebaseFirestore.getInstance()
            .collection(ROOT).document(uid).collection(LOCATIONS).get()
            .addOnSuccessListener { snapshot ->
                val editor = prefs.edit()
                for (document in snapshot.documents) {
                    val key = document.id
                    if (key !in listOf("home", "routematic", "boarding")) continue
                    document.getString("label")?.let { editor.putString("place_${key}_label", it) }
                    document.getDouble("latitude")?.let { editor.putString("place_${key}_lat", it.toString()) }
                    document.getDouble("longitude")?.let { editor.putString("place_${key}_lon", it.toString()) }
                    document.getString("source")?.let { editor.putString("place_${key}_source", it) }
                    document.getDouble("accuracyMeters")?.let { editor.putString("place_${key}_accuracy_m", it.toString()) }
                    document.getTimestamp("updatedAt")?.let { editor.putLong("place_${key}_updated_at", it.toDate().time) }
                }
                FirebaseFirestore.getInstance()
                    .collection(ROOT).document(uid).collection(SETTINGS).document(PREFERENCES).get()
                    .addOnSuccessListener { settings ->
                        settings.get("pickupSequence")?.let { value ->
                            val lines = (value as? List<*>)?.filterIsInstance<String>()
                            if (!lines.isNullOrEmpty()) editor.putString(MainActivity.KEY_PICKUP_SEQUENCE, lines.joinToString("\n"))
                        }
                        editor.apply()
                        prefs.edit().putString(KEY_STATUS, "Synced with your Firebase account").apply()
                        onComplete(true, "Cab Alert data synced.")
                    }
                    .addOnFailureListener { error ->
                        prefs.edit().putString(KEY_STATUS, "Cloud settings unavailable · local data retained").apply()
                        onComplete(false, friendly(error))
                    }
            }
            .addOnFailureListener { error ->
                prefs.edit().putString(KEY_STATUS, "Cloud sync unavailable · local data retained").apply()
                onComplete(false, friendly(error))
            }
    }

    fun saveLocation(
        context: Context,
        key: String,
        label: String,
        latitude: Double,
        longitude: Double,
        source: String,
        accuracyMeters: Double?,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid.isNullOrBlank()) {
            onComplete(false, "Not signed in")
            return
        }
        if (key !in listOf("home", "routematic", "boarding") ||
            latitude !in -90.0..90.0 || longitude !in -180.0..180.0
        ) {
            onComplete(false, "Invalid saved place")
            return
        }
        val data = hashMapOf<String, Any>(
            "uid" to uid,
            "label" to label.take(80),
            "latitude" to latitude,
            "longitude" to longitude,
            "source" to source,
            "accuracyMeters" to (accuracyMeters ?: 0.0),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        FirebaseFirestore.getInstance()
            .collection(ROOT).document(uid).collection(LOCATIONS).document(key)
            .set(data)
            .addOnSuccessListener {
                context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
                    .edit().putString(KEY_STATUS, "Synced with your Firebase account").apply()
                onComplete(true, "Place synced.")
            }
            .addOnFailureListener { error ->
                context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
                    .edit().putString(KEY_STATUS, "Cloud sync pending · local data retained").apply()
                onComplete(false, friendly(error))
            }
    }

    fun savePickupSequence(context: Context, lines: List<String>, onComplete: (Boolean, String) -> Unit = { _, _ -> }) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid.isNullOrBlank()) {
            onComplete(false, "Not signed in")
            return
        }
        val data = hashMapOf<String, Any>(
            "uid" to uid,
            "pickupSequence" to lines.take(20).map { it.take(180) },
            "alertStages" to listOf(15, 5, 3, 1),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        FirebaseFirestore.getInstance()
            .collection(ROOT).document(uid).collection(SETTINGS).document(PREFERENCES)
            .set(data)
            .addOnSuccessListener {
                context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
                    .edit().putString(KEY_STATUS, "Synced with your Firebase account").apply()
                onComplete(true, "Pickup sequence synced.")
            }
            .addOnFailureListener { error ->
                context.getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
                    .edit().putString(KEY_STATUS, "Cloud sync pending · local data retained").apply()
                onComplete(false, friendly(error))
            }
    }

    private fun friendly(error: Exception): String =
        if (error.message?.contains("PERMISSION_DENIED", true) == true) {
            "Firebase sign-in works, but Cab Alert Firestore rules still need the separate user-only Cab Alert paths. Local changes are safe."
        } else {
            error.localizedMessage ?: "Cloud sync failed. Local changes are safe."
        }

    const val KEY_STATUS = "cloud_sync_status"
}
