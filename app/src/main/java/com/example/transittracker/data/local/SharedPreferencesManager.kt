package com.example.transittracker.data.local

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.transittracker.utils.Constants
import java.security.MessageDigest

class SharedPreferencesManager(context: Context) {

    private val sharedPreferences: SharedPreferences

    init {
        sharedPreferences = try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            EncryptedSharedPreferences.create(
                context,
                Constants.SHARED_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            Log.w("SharedPreferencesManager", "Failed to create EncryptedSharedPreferences, falling back to regular SharedPreferences: ${e.message}")
            // Fallback to regular SharedPreferences if encryption fails
            context.getSharedPreferences(Constants.SHARED_PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    fun saveBusId(busId: String) {
        sharedPreferences.edit().putString(Constants.KEY_BUS_ID, busId).apply()
    }

    fun getBusId(): String? {
        return sharedPreferences.getString(Constants.KEY_BUS_ID, null)
    }

    fun saveAdminPin(pin: String) {
        val hashedPin = hashString(pin)
        sharedPreferences.edit().putString(Constants.KEY_ADMIN_PIN_HASH, hashedPin).apply()
    }

    fun checkAdminPin(pin: String): Boolean {
        val storedHashedPin = sharedPreferences.getString(Constants.KEY_ADMIN_PIN_HASH, null)
        if (storedHashedPin == null && pin == Constants.DEFAULT_ADMIN_PIN) {
            // First time setup or if no PIN was ever saved, allow default PIN
            saveAdminPin(pin) // Save the default PIN now so it's set for future use
            return true
        }
        return storedHashedPin == hashString(pin)
    }

    fun isBusIdConfigured(): Boolean {
        return getBusId() != null
    }

    fun isPinConfigured(): Boolean {
        return sharedPreferences.contains(Constants.KEY_ADMIN_PIN_HASH)
    }

    private fun hashString(input: String): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray())
            .fold("") { str, it -> str + "%02x".format(it) }
    }

    fun clearAll() {
        sharedPreferences.edit().clear().apply()
    }

    fun isDatabaseCleared(): Boolean {
        return sharedPreferences.getBoolean("database_cleared", false)
    }

    fun markDatabaseCleared() {
        sharedPreferences.edit().putBoolean("database_cleared", true).apply()
    }

    fun resetDatabaseClearedFlag() {
        sharedPreferences.edit().putBoolean("database_cleared", false).apply()
    }

    // Theme management
    fun saveThemeMode(themeMode: String) {
        sharedPreferences.edit().putString(Constants.KEY_THEME_MODE, themeMode).apply()
    }

    fun getThemeMode(): String {
        return sharedPreferences.getString(Constants.KEY_THEME_MODE, Constants.THEME_MODE_DARK) ?: Constants.THEME_MODE_DARK
    }

    fun isDarkTheme(): Boolean {
        return getThemeMode() == Constants.THEME_MODE_DARK
    }

    fun toggleTheme(): String {
        val newTheme = if (isDarkTheme()) Constants.THEME_MODE_LIGHT else Constants.THEME_MODE_DARK
        saveThemeMode(newTheme)
        return newTheme
    }
} 