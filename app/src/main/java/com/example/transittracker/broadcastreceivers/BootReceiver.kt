package com.example.transittracker.broadcastreceivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.transittracker.services.LocationTrackingService
import com.example.transittracker.data.local.SharedPreferencesManager
import timber.log.Timber

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Intent.ACTION_BOOT_COMPLETED == intent.action ||
            "android.intent.action.QUICKBOOT_POWERON" == intent.action) {
            Timber.i("Boot completed event received.")

            val prefsManager = SharedPreferencesManager(context)
            if (prefsManager.isBusIdConfigured()) {
                Timber.i("Bus ID is configured, starting LocationTrackingService on boot.")
                Intent(context, LocationTrackingService::class.java).also {
                    it.action = LocationTrackingService.ACTION_START_TRACKING
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(it)
                    } else {
                        context.startService(it)
                    }
                }
            } else {
                Timber.i("Bus ID not configured, service will not start on boot.")
            }
        }
    }
} 