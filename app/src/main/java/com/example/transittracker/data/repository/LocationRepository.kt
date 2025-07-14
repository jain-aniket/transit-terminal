package com.example.transittracker.data.repository

import com.example.transittracker.data.local.LocationDao
import com.example.transittracker.data.model.LocationData
import com.example.transittracker.data.remote.ApiService
import timber.log.Timber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class LocationRepository(
    private val locationDao: LocationDao,
    private val apiService: ApiService
) {

    suspend fun saveLocationData(locationData: LocationData) {
        withContext(Dispatchers.IO) {
            try {
                locationDao.insertLocationData(locationData)
                Timber.d("Location data saved locally: ${locationData.id}")
            } catch (e: Exception) {
                Timber.e(e, "Error saving location data locally")
            }
        }
    }

    suspend fun sendLocationDataToServer(locationData: LocationData): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                Timber.d("Attempting to send location data to server: ${locationData.id}")
                val response = apiService.sendLocationData(locationData)
                if (response.isSuccessful) {
                    Timber.i("Location data sent successfully: ${locationData.id}")
                    // Mark as sent or delete from local cache after successful send
                    val updatedData = locationData.copy(isSent = true)
                    locationDao.updateLocationData(updatedData)
                    // Or locationDao.deleteLocationDataById(locationData.id) // if we don't need to keep sent items
                    true
                } else {
                    Timber.w("Failed to send location data: ${response.code()} - ${response.message()}")
                    // Log error details: response.errorBody()?.string()
                    false
                }
            } catch (e: Exception) {
                Timber.e(e, "Error sending location data to server")
                false
            }
        }
    }

    suspend fun getUnsentLocationData(): List<LocationData> {
        return withContext(Dispatchers.IO) {
            locationDao.getUnsentLocationData()
        }
    }

    suspend fun getLatestLocationData(): LocationData? {
        return withContext(Dispatchers.IO) {
            locationDao.getLatestLocationData()
        }
    }

    suspend fun getUnsentLocationDataCount(): Int {
        return withContext(Dispatchers.IO) {
            locationDao.getUnsentLocationDataCount()
        }
    }

    suspend fun clearAllLocationData() {
        withContext(Dispatchers.IO) {
            try {
                locationDao.clearAllLocationData()
                Timber.i("All location data cleared from database")
            } catch (e: Exception) {
                Timber.e(e, "Error clearing location data")
            }
        }
    }

    // Example of how you might handle batch sending
    suspend fun sendBatchLocationDataToServer(dataList: List<LocationData>): Boolean {
        if (dataList.isEmpty()) return true
        return withContext(Dispatchers.IO) {
            try {
                Timber.d("Attempting to send batch of ${dataList.size} location data points to server")
                val response = apiService.sendLocationDataBatch(dataList)
                if (response.isSuccessful) {
                    Timber.i("Batch location data sent successfully")
                    dataList.forEach {
                        val updatedData = it.copy(isSent = true)
                        locationDao.updateLocationData(updatedData)
                    }
                    true
                } else {
                    Timber.w("Failed to send batch location data: ${response.code()} - ${response.message()}")
                    false
                }
            } catch (e: Exception) {
                Timber.e(e, "Error sending batch location data to server")
                false
            }
        }
    }

    // Flow for observing latest location for UI (optional)
    fun getLatestLocationFlow(): Flow<LocationData?> = flow {
        // This could be more sophisticated, e.g., using Room's Flow support directly
        emit(getLatestLocationData())
    }.flowOn(Dispatchers.IO)
} 