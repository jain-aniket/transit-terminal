package com.example.transittracker.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "location_data_table")
data class LocationData(
    @PrimaryKey(autoGenerate = true)
    var id: Long = 0, // Primary key for Room
    val busId: String,
    val latitude: Double,
    val longitude: Double,
    val speed: Float,      // Meters/second
    val heading: Float,    // Degrees
    val timestamp: Long,   // Epoch milliseconds
    val accuracy: Float,   // Meters
    var isSent: Boolean = false // To track if this specific point has been sent
) 