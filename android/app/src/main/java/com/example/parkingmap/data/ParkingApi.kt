package com.example.parkingmap.data

import com.example.parkingmap.model.ParkingZonesResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface ParkingApi {
    @GET("v1/parking/zones")
    suspend fun getZones(@Query("category") category: String? = null): ParkingZonesResponse
}
