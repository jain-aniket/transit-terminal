package com.example.transittracker

import android.app.Application
import android.util.Log
import timber.log.Timber

class TransitTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        
        // Set up crash logging before anything else
        setupCrashLogging()
        
        // Apply saved theme
        com.example.transittracker.utils.ThemeManager.applyTheme(this)
        
        try {
            if (BuildConfig.DEBUG) {
                Timber.plant(Timber.DebugTree())
            }
            // In a real app, for release builds, you might plant a tree that logs to a file or a remote server.
            // Timber.plant(ReleaseTree())
            Timber.d("TransitTrackerApp initialized")
        } catch (e: Exception) {
            Log.e("TransitTrackerApp", "Error initializing Timber: ${e.message}", e)
        }
    }
    
    private fun setupCrashLogging() {
        // Set up uncaught exception handler
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("TransitTrackerApp", "Uncaught exception in thread ${thread.name}: ${throwable.message}", throwable)
            throwable.printStackTrace()
        }
        
        // Log basic app info
        Log.i("TransitTrackerApp", "App starting - Package: ${packageName}")
        Log.i("TransitTrackerApp", "Android version: ${android.os.Build.VERSION.SDK_INT}")
        Log.i("TransitTrackerApp", "Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
    }
} 