package com.example.app.data

import com.google.android.gms.maps.model.LatLng

data class Route(
    val id: String,
    val name: String,
    val addresses: List<Address>,
    val totalDistance: Double = 0.0,
    val estimatedTime: Int = 0,
    val optimized: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun getDistanceInKm(): String = String.format("%.2f km", totalDistance / 1000)
    
    fun getEstimatedTimeFormatted(): String {
        val hours = estimatedTime / 60
        val minutes = estimatedTime % 60
        return if (hours > 0) "${hours}h ${minutes}min" else "${minutes}min"
    }
}

data class RoutePoint(
    val address: Address,
    val position: LatLng,
    val order: Int,
    val distanceFromPrevious: Double = 0.0,
    val estimatedTimeFromPrevious: Int = 0
)

data class MapMarker(
    val id: String,
    val position: LatLng,
    val title: String,
    val snippet: String,
    val type: MarkerType,
    val address: Address? = null
)

enum class MarkerType {
    DELIVERY_POINT,
    WAREHOUSE,
    CURRENT_LOCATION
}

data class RouteOptimizationResult(
    val originalRoute: Route,
    val optimizedRoute: Route,
    val distanceSaved: Double,
    val timeSaved: Int
)
