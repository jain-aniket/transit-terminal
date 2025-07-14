package com.example.transittracker.activities

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.transittracker.R
import com.example.transittracker.data.local.AppDatabase
import com.example.transittracker.data.local.SharedPreferencesManager
import com.example.transittracker.receivers.AppDeviceAdminReceiver
import com.google.android.gms.common.GoogleApiAvailability
import kotlinx.coroutines.launch

class DiagnosticActivity : AppCompatActivity() {

    private lateinit var logTextView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_diagnostic)
        
        logTextView = findViewById(R.id.tvDiagnosticLog)
        
        findViewById<android.widget.Button>(R.id.btnTestMainActivity).setOnClickListener {
            try {
                val intent = android.content.Intent(this, MainActivity::class.java)
                startActivity(intent)
            } catch (e: Exception) {
                logTextView.append("✗ Error launching MainActivity: ${e.message}\n")
                Log.e("DiagnosticActivity", "Error launching MainActivity", e)
            }
        }
        
        // Add button to clear database
        findViewById<android.widget.Button>(R.id.btnClearDatabase)?.setOnClickListener {
            clearDatabase()
        }
        
        runDiagnostics()
    }
    
    private fun clearDatabase() {
        lifecycleScope.launch {
            try {
                val db = AppDatabase.getDatabase(this@DiagnosticActivity)
                val locationDao = db.locationDao()
                locationDao.clearAllLocationData()
                
                val sharedPrefs = SharedPreferencesManager(this@DiagnosticActivity)
                sharedPrefs.markDatabaseCleared()
                
                logTextView.append("✓ Database cleared successfully\n")
                Log.i("DiagnosticActivity", "Database cleared manually")
            } catch (e: Exception) {
                logTextView.append("✗ Error clearing database: ${e.message}\n")
                Log.e("DiagnosticActivity", "Error clearing database", e)
            }
        }
    }
    
    private fun runDiagnostics() {
        val log = StringBuilder()
        
        try {
            log.append("=== DIAGNOSTIC START ===\n")
            
            // Test 1: Basic app info
            log.append("✓ App package: ${packageName}\n")
            log.append("✓ Android version: ${android.os.Build.VERSION.SDK_INT}\n")
            log.append("✓ Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n")
            
            // Test 2: Google Play Services
            try {
                val googleApiAvailability = GoogleApiAvailability.getInstance()
                val resultCode = googleApiAvailability.isGooglePlayServicesAvailable(this)
                if (resultCode == com.google.android.gms.common.ConnectionResult.SUCCESS) {
                    log.append("✓ Google Play Services: Available\n")
                } else {
                    log.append("✗ Google Play Services: Not available (Code: $resultCode)\n")
                }
            } catch (e: Exception) {
                log.append("✗ Google Play Services: Error - ${e.message}\n")
            }
            
            // Test 3: SharedPreferences
            try {
                val sharedPrefs = SharedPreferencesManager(this)
                log.append("✓ SharedPreferences: Initialized successfully\n")
            } catch (e: Exception) {
                log.append("✗ SharedPreferences: Error - ${e.message}\n")
            }
            
            // Test 4: Device Policy Manager
            try {
                val devicePolicyManager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
                val adminComponentName = ComponentName(this, AppDeviceAdminReceiver::class.java)
                log.append("✓ Device Policy Manager: Initialized successfully\n")
                log.append("  - Is device owner: ${devicePolicyManager.isDeviceOwnerApp(packageName)}\n")
            } catch (e: Exception) {
                log.append("✗ Device Policy Manager: Error - ${e.message}\n")
            }
            
            // Test 5: Database
            try {
                val db = AppDatabase.getDatabase(this)
                log.append("✓ Database: Initialized successfully\n")
                
                // Check database contents
                lifecycleScope.launch {
                    try {
                        val unsentCount = db.locationDao().getUnsentLocationDataCount()
                        log.append("  - Unsent location points: $unsentCount\n")
                        logTextView.text = log.toString()
                    } catch (e: Exception) {
                        log.append("  - Error checking database contents: ${e.message}\n")
                        logTextView.text = log.toString()
                    }
                }
            } catch (e: Exception) {
                log.append("✗ Database: Error - ${e.message}\n")
            }
            
            log.append("=== DIAGNOSTIC COMPLETE ===\n")
            
        } catch (e: Exception) {
            log.append("✗ Critical error during diagnostics: ${e.message}\n")
            e.printStackTrace()
        }
        
        logTextView.text = log.toString()
        Log.i("DiagnosticActivity", log.toString())
    }
} 