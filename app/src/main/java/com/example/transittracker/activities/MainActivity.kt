package com.example.transittracker.activities

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.transittracker.R
import com.example.transittracker.databinding.ActivityMainBinding
import com.example.transittracker.dialogs.PinEntryDialogFragment
import com.example.transittracker.receivers.AppDeviceAdminReceiver
import com.example.transittracker.services.LocationTrackingService
import com.example.transittracker.utils.PermissionUtils
import com.example.transittracker.viewmodel.MainViewModel
import com.google.android.gms.common.GoogleApiAvailability
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()

    private lateinit var devicePolicyManager: DevicePolicyManager
    private lateinit var adminComponentName: ComponentName

    private val requestLocationPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            Timber.i("Fine location permission granted.")
            checkAndRequestBackgroundLocationPermission()
        } else {
            Timber.w("Fine location permission denied.")
            PermissionUtils.showAppSettingsDialog(this, getString(R.string.location_permission_denied_message))
        }
    }

    private val requestBackgroundLocationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            Timber.i("Background location permission granted.")
            startLocationServiceAndKiosk()
        } else {
            Timber.w("Background location permission denied.")
            PermissionUtils.showAppSettingsDialog(this, getString(R.string.background_location_permission_denied_message))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        try {
            super.onCreate(savedInstanceState)
            
            // Apply theme before setting content view
            com.example.transittracker.utils.ThemeManager.applyThemeToActivity(this)
            
            Log.i("MainActivity", "onCreate started")
            
            binding = ActivityMainBinding.inflate(layoutInflater)
            setContentView(binding.root)
            setTitle(R.string.app_name)
            Log.i("MainActivity", "Layout inflated successfully")

            // Check Google Play Services availability
            val googleApiAvailability = GoogleApiAvailability.getInstance()
            val resultCode = googleApiAvailability.isGooglePlayServicesAvailable(this)
            if (resultCode != com.google.android.gms.common.ConnectionResult.SUCCESS) {
                Log.w("MainActivity", "Google Play Services not available: $resultCode")
                Toast.makeText(this, "Google Play Services not available. Some features may not work.", Toast.LENGTH_LONG).show()
            } else {
                Log.i("MainActivity", "Google Play Services available")
            }

            devicePolicyManager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            adminComponentName = ComponentName(this, AppDeviceAdminReceiver::class.java)
            Log.i("MainActivity", "Device policy manager initialized")

            setupObservers()
            setupClickListeners()
            Log.i("MainActivity", "Observers and click listeners setup complete")

            viewModel.isBusIdConfigured.observe(this) { isConfigured ->
                try {
                    if (isConfigured) {
                        Timber.d("Bus ID is configured.")
                        checkPermissionsAndProceed()
                    } else {
                        Timber.d("Bus ID not configured. Launching ConfigurationActivity.")
                        startActivity(ConfigurationActivity.newIntent(this))
                    }
                } catch (e: Exception) {
                    Log.e("MainActivity", "Error in bus ID observer: ${e.message}", e)
                }
            }
            // Initial load
            viewModel.loadInitialData()
            Log.i("MainActivity", "onCreate completed successfully")
        } catch (e: Exception) {
            Log.e("MainActivity", "Critical error in onCreate: ${e.message}", e)
            // Show a simple error message to user
            Toast.makeText(this, "App initialization failed. Please restart.", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh data when activity resumes, e.g. after returning from ConfigurationActivity
        viewModel.loadInitialData()
        viewModel.checkKioskModeStatus() // Update kiosk status
    }

    private fun setupObservers() {
        viewModel.busId.observe(this) {
            binding.tvBusIdValue.text = it ?: getString(R.string.bus_id_default)
        }
        viewModel.gpsStatus.observe(this) {
            binding.tvGpsStatusValue.text = it ?: getString(R.string.gps_status_default)
        }
        viewModel.networkStatus.observe(this) {
            binding.tvNetworkStatusValue.text = it ?: getString(R.string.network_status_default)
        }
        // Last sync time removed from UI design
        // viewModel.lastSyncTime.observe(this) { ... }
        viewModel.unsentPointsCount.observe(this) {
            binding.tvUnsentDataValue.text = it?.toString() ?: "0"
        }

        viewModel.isKioskModeActive.observe(this) { isActive ->
            binding.btnExitKiosk.visibility = if (isActive) View.VISIBLE else View.GONE
            if (isActive) {
                tryToStartLockTask()
            } else {
                tryToStopLockTask()
            }
        }
    }

    private fun setupClickListeners() {
        binding.btnConfigure.setOnClickListener {
            // Always require PIN to re-configure
            showPinDialogForConfiguration()
        }
        binding.btnExitKiosk.setOnClickListener {
            showPinDialogForKioskExit()
        }
        
        // Theme toggle listener
        binding.ivThemeToggle.setOnClickListener {
            com.example.transittracker.utils.ThemeManager.toggleTheme(this)
            // Recreate activity to apply new theme
            recreate()
        }
    }

    private fun checkPermissionsAndProceed() {
        if (!PermissionUtils.hasLocationPermissions(this)) {
            PermissionUtils.requestLocationPermissions(requestLocationPermissionsLauncher)
        } else if (!PermissionUtils.hasBackgroundLocationPermission(this)) {
            checkAndRequestBackgroundLocationPermission()
        } else {
            startLocationServiceAndKiosk()
        }
    }

    private fun checkAndRequestBackgroundLocationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) {
                PermissionUtils.showPermissionRationaleDialog(this,
                    getString(R.string.background_location_permission_denied_message)) {
                    PermissionUtils.requestBackgroundLocationPermission(requestBackgroundLocationPermissionLauncher)
                }
            } else {
                PermissionUtils.requestBackgroundLocationPermission(requestBackgroundLocationPermissionLauncher)
            }
        } else {
            // No background permission needed for pre-Q, already have fine location
            startLocationServiceAndKiosk()
        }
    }

    private fun startLocationServiceAndKiosk() {
        Timber.d("All permissions granted. Starting service and Kiosk mode.")
        // Start LocationTrackingService
        Intent(this, LocationTrackingService::class.java).also {
            it.action = LocationTrackingService.ACTION_START_TRACKING
            ContextCompat.startForegroundService(this, it)
        }
        // Attempt to start Kiosk Mode if app is device owner
        if (viewModel.isDeviceOwner()) {
             viewModel.startKioskMode() // ViewModel will update LiveData, observer will call tryToStartLockTask()
        } else {
            Timber.w("App is not device owner. Cannot programmatically start Kiosk Mode. Manual setup required via ADB or EMM.")
            Toast.makeText(this, "App is not device owner. Kiosk mode needs manual setup.", Toast.LENGTH_LONG).show()
        }
    }

    private fun tryToStartLockTask() {
        if (viewModel.isDeviceOwner() && devicePolicyManager.isLockTaskPermitted(packageName)) {
            if (isInLockTaskModeCompat()) return // Already in lock task
            try {
                startLockTask()
                Timber.i("Lock Task Mode started successfully.")
            } catch (e: Exception) {
                Timber.e(e, "Error starting Lock Task Mode")
            }
        } else {
             Timber.w("Conditions not met to start lock task: isDeviceOwner=${viewModel.isDeviceOwner()}, isLockTaskPermitted=${devicePolicyManager.isLockTaskPermitted(packageName)}")
        }
    }

    private fun tryToStopLockTask() {
        if (isInLockTaskModeCompat()) {
            try {
                stopLockTask()
                Timber.i("Lock Task Mode stopped successfully.")
            } catch (e: Exception) {
                Timber.e(e, "Error stopping Lock Task Mode")
            }
        }
    }

    private fun isInLockTaskModeCompat(): Boolean {
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        return activityManager.lockTaskModeState != android.app.ActivityManager.LOCK_TASK_MODE_NONE
    }

    private fun showPinDialogForConfiguration() {
        PinEntryDialogFragment { pin ->
            if (viewModel.checkAdminPin(pin)) {
                startActivity(ConfigurationActivity.newIntent(this))
            } else {
                Toast.makeText(this, getString(R.string.invalid_pin_toast), Toast.LENGTH_SHORT).show()
            }
        }.show(supportFragmentManager, PinEntryDialogFragment.TAG)
    }

    private fun showPinDialogForKioskExit() {
        PinEntryDialogFragment { pin ->
            if (viewModel.checkAdminPin(pin)) {
                Timber.i("Correct PIN entered. Attempting to stop Kiosk mode.")
                viewModel.stopKioskMode() // ViewModel will update LiveData, observer will call tryToStopLockTask()
                // Optionally, navigate to configuration after exiting Kiosk, or just allow free use
                // For now, just exits kiosk mode if it was active.
            } else {
                Toast.makeText(this, getString(R.string.invalid_pin_toast), Toast.LENGTH_SHORT).show()
            }
        }.show(supportFragmentManager, PinEntryDialogFragment.TAG)
    }

    // Optional: Intercept back press when in Kiosk Mode
    override fun onBackPressed() {
        if (viewModel.isKioskModeActive.value == true && isInLockTaskModeCompat()) {
            // In Kiosk mode, typically do nothing or show a toast
            Toast.makeText(this, "App is in Kiosk Mode.", Toast.LENGTH_SHORT).show()
            return
        }
        super.onBackPressed()
    }
} 