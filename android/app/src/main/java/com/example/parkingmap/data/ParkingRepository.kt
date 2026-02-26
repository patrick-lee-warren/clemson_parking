package com.example.parkingmap.data

import com.example.parkingmap.BuildConfig
import com.example.parkingmap.model.ParkingZonesResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class ParkingRepository {
    private val api: ParkingApi by lazy {
        val moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()

        Retrofit.Builder()
            .baseUrl(BuildConfig.PARKING_API_BASE_URL)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ParkingApi::class.java)
    }

    suspend fun fetchZones(category: String?): ParkingZonesResponse = api.getZones(category)
}
