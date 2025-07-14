package com.example.transittracker.utils

import android.app.Activity
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import com.example.transittracker.R
import com.example.transittracker.data.local.SharedPreferencesManager

object ThemeManager {

    /**
     * Apply theme based on saved preference
     */
    fun applyTheme(context: Context) {
        val sharedPrefsManager = SharedPreferencesManager(context)
        val themeMode = sharedPrefsManager.getThemeMode()
        
        when (themeMode) {
            Constants.THEME_MODE_LIGHT -> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            }
            Constants.THEME_MODE_DARK -> {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            }
        }
    }

    /**
     * Apply theme to activity immediately
     */
    fun applyThemeToActivity(activity: Activity) {
        val sharedPrefsManager = SharedPreferencesManager(activity)
        val themeMode = sharedPrefsManager.getThemeMode()
        
        when (themeMode) {
            Constants.THEME_MODE_LIGHT -> {
                activity.setTheme(R.style.Theme_TransitTracker_Light)
            }
            Constants.THEME_MODE_DARK -> {
                activity.setTheme(R.style.Theme_TransitTracker_Dark)
            }
        }
    }

    /**
     * Toggle theme and apply it
     */
    fun toggleTheme(context: Context): String {
        val sharedPrefsManager = SharedPreferencesManager(context)
        val newTheme = sharedPrefsManager.toggleTheme()
        applyTheme(context)
        return newTheme
    }

    /**
     * Get current theme mode
     */
    fun getCurrentTheme(context: Context): String {
        val sharedPrefsManager = SharedPreferencesManager(context)
        return sharedPrefsManager.getThemeMode()
    }

    /**
     * Check if current theme is dark
     */
    fun isDarkTheme(context: Context): Boolean {
        val sharedPrefsManager = SharedPreferencesManager(context)
        return sharedPrefsManager.isDarkTheme()
    }

    /**
     * Get theme-appropriate card background color
     */
    fun getCardBackgroundColor(context: Context): Int {
        return if (isDarkTheme(context)) {
            R.color.card_background_dark
        } else {
            R.color.card_background_light
        }
    }

    /**
     * Get theme-appropriate surface color
     */
    fun getSurfaceColor(context: Context): Int {
        return if (isDarkTheme(context)) {
            R.color.surface_dark
        } else {
            R.color.surface_light
        }
    }

    /**
     * Get theme-appropriate primary text color
     */
    fun getPrimaryTextColor(context: Context): Int {
        return if (isDarkTheme(context)) {
            R.color.text_primary_dark
        } else {
            R.color.text_primary_light
        }
    }

    /**
     * Get theme-appropriate secondary text color
     */
    fun getSecondaryTextColor(context: Context): Int {
        return if (isDarkTheme(context)) {
            R.color.text_secondary_dark
        } else {
            R.color.text_secondary_light
        }
    }

    /**
     * Get theme-appropriate icon for theme toggle
     */
    fun getThemeToggleIcon(context: Context): Int {
        return if (isDarkTheme(context)) {
            R.drawable.ic_light_mode  // Show light mode icon when in dark theme
        } else {
            R.drawable.ic_light_mode  // We'll need a dark mode icon for light theme
        }
    }

    /**
     * Get theme-appropriate secondary button background
     */
    fun getSecondaryButtonBackground(context: Context): Int {
        return if (isDarkTheme(context)) {
            R.drawable.bg_button_secondary_dark
        } else {
            R.drawable.bg_button_secondary
        }
    }
} 