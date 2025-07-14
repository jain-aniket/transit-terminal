package com.example.transittracker.utils

object Constants {
    // SharedPreferences Keys
    const val SHARED_PREFS_NAME = "TransitTrackerPrefs"
    const val KEY_BUS_ID = "bus_id"
    const val KEY_ADMIN_PIN_HASH = "admin_pin_hash"
    const val KEY_THEME_MODE = "theme_mode"
    const val DEFAULT_ADMIN_PIN = "1234" // Store a hashed version of this

    // Theme modes
    const val THEME_MODE_DARK = "dark"
    const val THEME_MODE_LIGHT = "light"

    // Network
    const val BASE_URL = "http://10.0.0.27:4004" // Replace with your actual backend URL
    const val NETWORK_TIMEOUT_SECONDS = 30L

    // Location Tracking
    const val LOCATION_UPDATE_INTERVAL_MS = 10000L // 10 seconds for GPS updates
    const val FASTEST_LOCATION_INTERVAL_MS = 10000L // 5 seconds if available sooner
    const val DATA_TRANSMISSION_INTERVAL_SECONDS = 10L // Send data every 30 seconds

    // Foreground Service
    const val NOTIFICATION_CHANNEL_ID = "LocationTrackingChannel"
    const val NOTIFICATION_ID = 101

    // Room Database
    const val DATABASE_NAME = "transit_tracker_db"

    // Kiosk Mode
    // No specific constants here yet, but could be added (e.g. for button press timings)
} 