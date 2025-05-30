package com.example.transittracker.receivers

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import timber.log.Timber

class AppDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        Timber.i("Device Admin: Enabled")
        Toast.makeText(context, "TransitTracker Device Admin: Enabled", Toast.LENGTH_SHORT).show()
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        Timber.w("Device Admin: Disabled")
        Toast.makeText(context, "TransitTracker Device Admin: Disabled", Toast.LENGTH_SHORT).show()
    }

    // You can override other callbacks like onPasswordChanged, onPasswordFailed, etc.
    // if your app needs to respond to those policy events.
} 