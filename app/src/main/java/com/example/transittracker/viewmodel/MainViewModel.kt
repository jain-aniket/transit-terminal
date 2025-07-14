package com.example.transittracker.viewmodel

import android.app.Application
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.transittracker.data.local.AppDatabase
import com.example.transittracker.data.local.SharedPreferencesManager
import com.example.transittracker.receivers.AppDeviceAdminReceiver
import com.example.transittracker.services.LocationTrackingService
import kotlinx.coroutines.launch
import timber.log.Timber

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val sharedPrefsManager: SharedPreferencesManager
    private val devicePolicyManager: DevicePolicyManager
    private val adminComponentName: ComponentName
    private val locationRepository: com.example.transittracker.data.repository.LocationRepository

    private val _busId = MutableLiveData<String?>()
    val busId: LiveData<String?> = _busId

    private val _isBusIdConfigured = MutableLiveData<Boolean>()
    val isBusIdConfigured: LiveData<Boolean> = _isBusIdConfigured

    private val _isKioskModeActive = MutableLiveData<Boolean>()
    val isKioskModeActive: LiveData<Boolean> = _isKioskModeActive

    // LiveData from LocationTrackingService (mirrored for easy access by Activity)
    val isTracking: LiveData<Boolean> = LocationTrackingService.isTracking
    val lastLocation: LiveData<android.location.Location?> = LocationTrackingService.lastLocation
    val lastSyncTime: LiveData<Long> = LocationTrackingService.lastSyncTime
    val networkStatus: LiveData<String> = LocationTrackingService.networkStatus
    val gpsStatus: LiveData<String> = LocationTrackingService.gpsStatus
    val unsentPointsCount: LiveData<Int> = LocationTrackingService.unsentPointsCount

    init {
        try {
            Log.i("MainViewModel", "Initializing MainViewModel")
            sharedPrefsManager = SharedPreferencesManager(application.applicationContext)
            devicePolicyManager = application.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            adminComponentName = ComponentName(application, AppDeviceAdminReceiver::class.java)
            
            // Initialize location repository for database operations
            val db = AppDatabase.getDatabase(application.applicationContext)
            locationRepository = com.example.transittracker.data.repository.LocationRepository(db.locationDao(), com.example.transittracker.data.remote.ApiClient.instance)
            
            Log.i("MainViewModel", "MainViewModel initialization completed")
        } catch (e: Exception) {
            Log.e("MainViewModel", "Error initializing MainViewModel: ${e.message}", e)
            throw e
        }
    }

    fun loadInitialData() {
        try {
            Log.i("MainViewModel", "Loading initial data")
            
            // Check if database needs to be cleared (first launch or after update)
            if (!sharedPrefsManager.isDatabaseCleared()) {
                Log.i("MainViewModel", "First launch detected, clearing any existing location data")
                clearDatabaseOnFirstLaunch()
            }
            
            val currentBusId = sharedPrefsManager.getBusId()
            _busId.value = currentBusId
            _isBusIdConfigured.value = sharedPrefsManager.isBusIdConfigured()
            checkKioskModeStatus()
            Log.i("MainViewModel", "Initial data loaded successfully")
        } catch (e: Exception) {
            Log.e("MainViewModel", "Error loading initial data: ${e.message}", e)
            // Set default values to prevent crashes
            _busId.value = null
            _isBusIdConfigured.value = false
            _isKioskModeActive.value = false
        }
    }

    private fun clearDatabaseOnFirstLaunch() {
        viewModelScope.launch {
            try {
                locationRepository.clearAllLocationData()
                sharedPrefsManager.markDatabaseCleared()
                Log.i("MainViewModel", "Database cleared successfully on first launch")
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error clearing database on first launch: ${e.message}", e)
            }
        }
    }

    fun checkAdminPin(pin: String): Boolean {
        return sharedPrefsManager.checkAdminPin(pin)
    }

    fun startKioskMode() {
        if (devicePolicyManager.isDeviceOwnerApp(getApplication<Application>().packageName)) {
            if (!devicePolicyManager.isLockTaskPermitted(getApplication<Application>().packageName)) {
                 // This should not happen if device owner, but as a safeguard:
                devicePolicyManager.setLockTaskPackages(adminComponentName, arrayOf(getApplication<Application>().packageName))
                Timber.i("Lock task package set for the app.")
            }

            if (devicePolicyManager.isLockTaskPermitted(getApplication<Application>().packageName)) {
                // Activity's startLockTask() should be called from the Activity context
                _isKioskModeActive.value = true // ViewModel updates its state
                Timber.i("Kiosk mode should be started by Activity.")
            } else {
                Timber.w("Lock task mode is not permitted for this app, even after setting.")
                _isKioskModeActive.value = false
            }
        } else {
            Timber.w("App is not a device owner. Cannot start Kiosk Mode.")
            _isKioskModeActive.value = false
        }
    }

    fun stopKioskMode() {
        // Activity's stopLockTask() should be called from the Activity context
        _isKioskModeActive.value = false // ViewModel updates its state
        Timber.i("Kiosk mode should be stopped by Activity.")
    }

    fun checkKioskModeStatus() {
        // Android's actual lock task mode status can be checked via ActivityManager.getLockTaskModeState()
        // For simplicity, we assume our _isKioskModeActive reflects the desired state.
        // A more robust check would involve checking system state.
        val activityManager = getApplication<Application>().getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val lockTaskModeState = activityManager.lockTaskModeState
        _isKioskModeActive.postValue(lockTaskModeState != android.app.ActivityManager.LOCK_TASK_MODE_NONE)
        Timber.d("Current LockTaskMode state from system: $lockTaskModeState")
    }

    fun isDeviceOwner(): Boolean {
        return devicePolicyManager.isDeviceOwnerApp(getApplication<Application>().packageName)
    }
} 