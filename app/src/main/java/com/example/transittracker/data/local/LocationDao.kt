package com.example.transittracker.data.local

import androidx.room.*
import com.example.transittracker.data.model.LocationData

@Dao
interface LocationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocationData(locationData: LocationData): Long

    @Query("SELECT * FROM location_data_table WHERE isSent = 0 ORDER BY timestamp ASC")
    suspend fun getUnsentLocationData(): List<LocationData>

    @Query("SELECT * FROM location_data_table ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestLocationData(): LocationData?

    @Update
    suspend fun updateLocationData(locationData: LocationData)

    @Query("DELETE FROM location_data_table WHERE id = :id")
    suspend fun deleteLocationDataById(id: Long)

    @Query("DELETE FROM location_data_table WHERE isSent = 1")
    suspend fun deleteAllSentLocationData()

    @Query("SELECT COUNT(*) FROM location_data_table WHERE isSent = 0")
    suspend fun getUnsentLocationDataCount(): Int

    @Query("DELETE FROM location_data_table")
    suspend fun clearAllLocationData()
} 