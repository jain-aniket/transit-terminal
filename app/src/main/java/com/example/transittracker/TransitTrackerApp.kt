package com.example.transittracker

import android.app.Application
import timber.log.Timber

class TransitTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        // In a real app, for release builds, you might plant a tree that logs to a file or a remote server.
        // Timber.plant(ReleaseTree())
        Timber.d("TransitTrackerApp initialized")
    }
} 