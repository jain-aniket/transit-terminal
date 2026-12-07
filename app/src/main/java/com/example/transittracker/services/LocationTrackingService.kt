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
                Timber.i("onLocationResult received. Has lastLocation: ${locationResult.lastLocation != null}")
                locationResult.lastLocation?.let { location ->
                    Timber.v("New location: ${location.latitude}, ${location.longitude}, Accuracy: ${location.accuracy}m, Provider: ${location.provider}, Speed: ${location.speed}, Bearing: ${location.bearing}")
                    _lastLocation.postValue(location)
                    val newStatus = "Fix Acquired: Accuracy ${location.accuracy}m"
                    _gpsStatus.postValue(newStatus)
                    Timber.i("GPS Status updated to: $newStatus")
                    processNewLocation(location)
                } ?: run {
                    Timber.w("onLocationResult received but lastLocation is null. Locations in result: ${locationResult.locations.map { "Acc: ${it.accuracy}, Time: ${it.time}" }}")
                }
            }

            override fun onLocationAvailability(availability: LocationAvailability) {
                Timber.i("onLocationAvailability received. isLocationAvailable: ${availability.isLocationAvailable}")
                if (!availability.isLocationAvailable) {
                    Timber.w("Location is NOT available according to onLocationAvailability.")
                    _gpsStatus.postValue("Signal Lost / Unavailable")
                    Timber.i("GPS Status updated to: Signal Lost / Unavailable")
                } else {
                    Timber.i("Location IS available according to onLocationAvailability. Waiting for onLocationResult.")
                    // If status is "Starting...", it means we are still waiting for the first fix.
                    // We don't want to overwrite "Fix Acquired..." if it was already set.
                    if (_gpsStatus.value == "Starting..." || _gpsStatus.value == null) {
                        // It's okay to leave it as "Starting..." or let onLocationResult update it.
                    }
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
        Timber.d("startForegroundTracking called. Current _isTracking value: ${_isTracking.value}")
        if (_isTracking.value == true) {
            Timber.d("Tracking already in progress. Skipping requestLocationUpdates.")
            return
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            Timber.e("Location permission not granted. Cannot start tracking.")
            _gpsStatus.postValue("Permission Denied")
            _isTracking.postValue(false) // Ensure tracking state is false
            stopSelf()
            return
        }

        try {
            _gpsStatus.postValue("Starting...")
            Timber.i("GPS Status set to 'Starting...'")
            startForeground(Constants.NOTIFICATION_ID, NotificationUtils.buildForegroundNotification(this))
            Timber.i("requestLocationUpdates about to be called. LocationRequest: interval=${locationRequest.interval}, fastestInterval=${locationRequest.fastestInterval}, priority=${locationRequest.priority}")
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper())
            _isTracking.postValue(true) // Set tracking to true AFTER successful request initiation
            Timber.i("Location tracking successfully initiated and _isTracking set to true.")
        } catch (secEx: SecurityException) {
            Timber.e(secEx, "SecurityException during startForegroundTracking (lost location permission?).")
            _isTracking.postValue(false)
            _gpsStatus.postValue("Permission Error")
            stopSelf()
        } catch (ex: Exception) {
            Timber.e(ex, "Generic Exception during startForegroundTracking.")
            _isTracking.postValue(false)
            _gpsStatus.postValue("Error: ${ex.javaClass.simpleName}")
            stopSelf() // Stop if there's an error starting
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
        // Skip saving if ConfigurationActivity is visible
        if (com.example.transittracker.utils.AppForegroundState.isConfigActivityVisible) {
            Timber.i("Skipping location save: ConfigurationActivity is visible.")
            return
        }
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
        // val unsentData = locationRepository.getUnsentLocationData()
        // if (unsentData.isNotEmpty()) {
        //     Timber.i("Found ${unsentData.size} unsent data points. Attempting to send.")
        //     // Attempt to send one by one, or batch if API supports
        //     var allSuccessful = true
        //     for (dataPoint in unsentData) {
        //         val success = locationRepository.sendLocationDataToServer(dataPoint)
        //         if (success) {
        //             _lastSyncTime.postValue(System.currentTimeMillis())
        //         } else {
        //             allSuccessful = false
        //             Timber.w("Failed to send a data point (ID: ${dataPoint.id}). Will retry later.")
        //             break // Stop trying if one fails to avoid spamming and preserve order
        //         }
        //     }
        //      _networkStatus.postValue(if(allSuccessful && unsentData.isNotEmpty()) "Sync Complete" else if (!allSuccessful) "Sync Failed" else "No data to sync")
        val latestData = locationRepository.getLatestLocationData()
        if (latestData != null) {
            Timber.i("Attempting to send only the most recent data point (ID: ${latestData.id}).")
            val success = locationRepository.sendLocationDataToServer(latestData)
            if (success) {
                _lastSyncTime.postValue(System.currentTimeMillis())
                Timber.i("Most recent data point sent successfully. Clearing all cached data.")
                _networkStatus.postValue("Sync Complete (Latest Only)")
            } else {
                Timber.w("Failed to send the most recent data point (ID: ${latestData.id}). Will still clear cache.")
                _networkStatus.postValue("Sync Failed (Latest Only)")
            }
            // Clear all cached data regardless of send success
            locationRepository.clearAllLocationData()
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
                Timber.d("onDestroy: Removing location updates as service is destroying and was tracking.")
                fusedLocationClient.removeLocationUpdates(locationCallback)
            } catch (ex: Exception) {
                Timber.w(ex, "Error trying to remove location updates on destroy")
            }
        }
        _isTracking.postValue(false) // Ensure tracking state is reset
    }
} 