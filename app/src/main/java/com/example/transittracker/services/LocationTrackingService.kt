package com.example.transittracker.services

import android.Manifest
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.*
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.transittracker.data.local.AppDatabase
import com.example.transittracker.data.local.SharedPreferencesManager
import com.example.transittracker.data.model.LocationData
import com.example.transittracker.data.remote.ApiClient
import com.example.transittracker.data.repository.LocationRepository
import com.example.transittracker.utils.Constants
import com.example.transittracker.utils.NotificationUtils
import com.google.android.gms.location.*
import kotlinx.coroutines.*
import timber.log.Timber
import java.util.concurrent.TimeUnit

class LocationTrackingService : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationRequest: LocationRequest
    private lateinit var locationCallback: LocationCallback

    private lateinit var sharedPrefsManager: SharedPreferencesManager
    private lateinit var locationRepository: LocationRepository

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)

    private var dataTransmissionTimerJob: Job? = null
    private var currentBusId: String? = null

    // LiveData for service status updates to Activities (optional)
    companion object {
        const val ACTION_START_TRACKING = "ACTION_START_TRACKING"
        const val ACTION_STOP_TRACKING = "ACTION_STOP_TRACKING"
        const val ACTION_NETWORK_RESTORED = "ACTION_NETWORK_RESTORED"

        private val _isTracking = MutableLiveData<Boolean>()
        val isTracking: LiveData<Boolean> = _isTracking

        private val _lastLocation = MutableLiveData<Location?>()
        val lastLocation: LiveData<Location?> = _lastLocation

        private val _lastSyncTime = MutableLiveData<Long>()
        val lastSyncTime: LiveData<Long> = _lastSyncTime

        private val _networkStatus = MutableLiveData<String>()
        val networkStatus: LiveData<String> = _networkStatus

        private val _gpsStatus = MutableLiveData<String>()
        val gpsStatus: LiveData<String> = _gpsStatus

         private val _unsentPointsCount = MutableLiveData<Int>()
        val unsentPointsCount: LiveData<Int> = _unsentPointsCount
    }

    override fun onCreate() {
        super.onCreate()
        Timber.d("LocationTrackingService onCreate")
        NotificationUtils.createNotificationChannel(this)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        sharedPrefsManager = SharedPreferencesManager(this)
        val db = AppDatabase.getDatabase(applicationContext)
        locationRepository = LocationRepository(db.locationDao(), ApiClient.instance)

        currentBusId = sharedPrefsManager.getBusId()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                locationResult.lastLocation?.let { location ->
                    Timber.v("New location: ${location.latitude}, ${location.longitude}")
                    _lastLocation.postValue(location)
                    _gpsStatus.postValue("Fix Acquired: Accuracy ${location.accuracy}m")
                    processNewLocation(location)
                }
            }

            override fun onLocationAvailability(availability: LocationAvailability) {
                if (!availability.isLocationAvailable) {
                    Timber.w("Location not available")
                    _gpsStatus.postValue("Signal Lost / Unavailable")
                }
            }
        }
        createLocationRequest()
    }

    private fun createLocationRequest() {
        locationRequest = LocationRequest.create().apply {
            interval = Constants.LOCATION_UPDATE_INTERVAL_MS
            fastestInterval = Constants.FASTEST_LOCATION_INTERVAL_MS
            priority = LocationRequest.PRIORITY_HIGH_ACCURACY
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Timber.d("LocationTrackingService onStartCommand, action: ${intent?.action}")
        when (intent?.action) {
            ACTION_START_TRACKING -> {
                currentBusId = sharedPrefsManager.getBusId()
                if (currentBusId == null) {
                    Timber.e("Bus ID not configured. Stopping service.")
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundTracking()
                startDataTransmissionTimer()
            }
            ACTION_STOP_TRACKING -> {
                stopForegroundTracking()
            }
            ACTION_NETWORK_RESTORED -> {
                 Timber.i("Network restored, attempting to send cached data.")
                // Check if tracking is active before trying to resend
                if (_isTracking.value == true) {
                    serviceScope.launch {
                        sendAllCachedData()
                        updateUnsentPointsCount()
                    }
                }
            }
        }
        return START_STICKY // Keep service running
    }

    private fun startForegroundTracking() {
        if (_isTracking.value == true) {
            Timber.d("Tracking already in progress.")
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            Timber.e("Location permission not granted. Cannot start tracking.")
            _gpsStatus.postValue("Permission Denied")
            stopSelf() // Stop if permissions are missing
            return
        }
        try {
            _isTracking.postValue(true)
            _gpsStatus.postValue("Starting...")
            startForeground(Constants.NOTIFICATION_ID, NotificationUtils.buildForegroundNotification(this))
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper())
            Timber.i("Location tracking started.")
        } catch (unlikely: SecurityException) {
            Timber.e(unlikely, "Lost location permission.")
            _isTracking.postValue(false)
            _gpsStatus.postValue("Permission Error")
            stopSelf()
        }
    }

    private fun stopForegroundTracking() {
        Timber.i("Stopping location tracking.")
        _isTracking.postValue(false)
        _gpsStatus.postValue("Stopped")
        try {
            fusedLocationClient.removeLocationUpdates(locationCallback)
            stopDataTransmissionTimer()
            stopForeground(true) // Remove notification
            stopSelf() // Stop the service itself
        } catch (ex: Exception) {
            Timber.w(ex, "Error trying to stop location updates or foreground service")
        }
    }

    private fun processNewLocation(location: Location) {
        val busId = currentBusId ?: return // Should always have busId if tracking is active

        val locationData = LocationData(
            busId = busId,
            latitude = location.latitude,
            longitude = location.longitude,
            speed = location.speed,
            heading = location.bearing,
            timestamp = System.currentTimeMillis(), // location.time is device GPS time, System.currentTimeMillis is wall clock
            accuracy = location.accuracy
        )
        serviceScope.launch {
            locationRepository.saveLocationData(locationData)
            Timber.d("New location processed and saved locally: ID ${locationData.id}")
            updateUnsentPointsCount()
        }
    }

    private fun startDataTransmissionTimer() {
        if (dataTransmissionTimerJob?.isActive == true) return
        _networkStatus.postValue("Idle")
        dataTransmissionTimerJob = serviceScope.launch {
            while (isActive) {
                delay(TimeUnit.SECONDS.toMillis(Constants.DATA_TRANSMISSION_INTERVAL_SECONDS))
                Timber.d("Data transmission timer triggered.")
                if (com.example.transittracker.broadcastreceivers.ConnectivityReceiver.isNetworkAvailable(applicationContext)){
                    _networkStatus.postValue("Syncing...")
                    sendAllCachedData()
                } else {
                     _networkStatus.postValue("Offline - Caching")
                    Timber.w("Network unavailable, skipping data transmission.")
                }
                 updateUnsentPointsCount()
            }
        }
    }

    private suspend fun sendAllCachedData() {
        val unsentData = locationRepository.getUnsentLocationData()
        if (unsentData.isNotEmpty()) {
            Timber.i("Found ${unsentData.size} unsent data points. Attempting to send.")
            // Attempt to send one by one, or batch if API supports
            var allSuccessful = true
            for (dataPoint in unsentData) {
                val success = locationRepository.sendLocationDataToServer(dataPoint)
                if (success) {
                    _lastSyncTime.postValue(System.currentTimeMillis())
                } else {
                    allSuccessful = false
                    Timber.w("Failed to send a data point (ID: ${dataPoint.id}). Will retry later.")
                    break // Stop trying if one fails to avoid spamming and preserve order
                }
            }
             _networkStatus.postValue(if(allSuccessful && unsentData.isNotEmpty()) "Sync Complete" else if (!allSuccessful) "Sync Failed" else "No data to sync")
        } else {
            Timber.i("No cached data to send.")
            _networkStatus.postValue("No data to sync")
        }
    }

    private suspend fun updateUnsentPointsCount(){
        val count = locationRepository.getUnsentLocationDataCount()
        _unsentPointsCount.postValue(count)
    }

    private fun stopDataTransmissionTimer() {
        dataTransmissionTimerJob?.cancel()
        dataTransmissionTimerJob = null
        Timber.d("Data transmission timer stopped.")
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null // Not a bound service
    }

    override fun onDestroy() {
        super.onDestroy()
        Timber.d("LocationTrackingService onDestroy")
        serviceJob.cancel() // Cancel all coroutines
        stopDataTransmissionTimer()
        if (_isTracking.value == true) { // Ensure updates are removed if service is killed unexpectedly
             try {
                fusedLocationClient.removeLocationUpdates(locationCallback)
            } catch (ex: Exception) {
                Timber.w(ex, "Error trying to remove location updates on destroy")
            }
        }
    }
} 