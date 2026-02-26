package com.example.parkingmap.model

data class ParkingZonesResponse(
    val updated_at_epoch_ms: Long,
    val count: Int,
    val categories: List<String>,
    val zones: List<ParkingZone>,
    val active_category: String? = null,
)

data class ParkingZone(
    val zone_id: Int,
    val zone_name: String,
    val marker_name: String?,
    val lat: Double,
    val lng: Double,
    val occupied: Int,
    val vacant: Int,
    val total: Int,
    val status: String,
    val category: String,
    val categories: List<String>,
    val external_map_url: String? = null,
)
