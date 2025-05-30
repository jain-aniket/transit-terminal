package com.example.transittracker.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.transittracker.data.local.SharedPreferencesManager
import timber.log.Timber

class ConfigurationViewModel(application: Application) : AndroidViewModel(application) {

    private val sharedPrefsManager = SharedPreferencesManager(application.applicationContext)

    private val _busIdSaveStatus = MutableLiveData<Pair<Boolean, String?>>() // Boolean for success, String for message
    val busIdSaveStatus: LiveData<Pair<Boolean, String?>> = _busIdSaveStatus

    private val _currentBusId = MutableLiveData<String?>()
    val currentBusId: LiveData<String?> = _currentBusId

    init {
        loadCurrentBusId()
        // If no admin PIN is set, set the default one.
        if (!sharedPrefsManager.isPinConfigured()) {
            Timber.i("No admin PIN configured. Setting default PIN.")
            sharedPrefsManager.saveAdminPin(com.example.transittracker.utils.Constants.DEFAULT_ADMIN_PIN)
        }
    }

    private fun loadCurrentBusId() {
        _currentBusId.value = sharedPrefsManager.getBusId()
    }

    fun saveBusId(busId: String) {
        if (busId.isBlank()) {
            _busIdSaveStatus.value = Pair(false, "Bus ID cannot be empty.")
            return
        }
        try {
            sharedPrefsManager.saveBusId(busId)
            _busIdSaveStatus.value = Pair(true, "Bus ID saved successfully.")
            _currentBusId.value = busId // Update current Bus ID
            Timber.i("Bus ID saved: $busId")
        } catch (e: Exception) {
            Timber.e(e, "Error saving Bus ID")
            _busIdSaveStatus.value = Pair(false, "Error saving Bus ID: ${e.message}")
        }
    }

    fun checkAdminPin(pin: String): Boolean {
        return sharedPrefsManager.checkAdminPin(pin)
    }

    // Optional: If you want to allow changing the PIN from this screen
    private val _pinUpdateStatus = MutableLiveData<Pair<Boolean, String?>>()
    val pinUpdateStatus: LiveData<Pair<Boolean, String?>> = _pinUpdateStatus

    fun updateAdminPin(oldPin: String, newPin: String) {
        if (!sharedPrefsManager.checkAdminPin(oldPin)) {
            _pinUpdateStatus.value = Pair(false, "Old PIN is incorrect.")
            return
        }
        if (newPin.length < 4) { // Example validation
            _pinUpdateStatus.value = Pair(false, "New PIN must be at least 4 digits.")
            return
        }
        try {
            sharedPrefsManager.saveAdminPin(newPin)
            _pinUpdateStatus.value = Pair(true, "Admin PIN updated successfully.")
            Timber.i("Admin PIN updated.")
        } catch (e: Exception) {
            Timber.e(e, "Error updating Admin PIN")
            _pinUpdateStatus.value = Pair(false, "Error updating PIN: ${e.message}")
        }
    }
} 