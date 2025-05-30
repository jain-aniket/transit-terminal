package com.example.transittracker.data.remote

import com.example.transittracker.data.model.LocationData
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface ApiService {
    @POST("api/location") // Example endpoint, replace with your actual endpoint
    suspend fun sendLocationData(@Body locationData: LocationData): Response<Unit> // Using Unit for empty successful response

    @POST("api/locations") // Example endpoint for batch sending
    suspend fun sendLocationDataBatch(@Body locationDataList: List<LocationData>): Response<Unit>
} 