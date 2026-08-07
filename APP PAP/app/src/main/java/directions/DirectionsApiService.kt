package com.example.app.directions

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface DirectionsApiService {

    @GET("maps/api/directions/json")
    suspend fun getDirections(
        @Query("origin") origin: String,          // "lat,lng"
        @Query("destination") destination: String, // "lat,lng"
        @Query("mode") mode: String = "driving",
        @Query("key") apiKey: String
    ): Response<DirectionsResponse>
}

data class DirectionsResponse(
    val status: String? = null,
    val routes: List<DirectionsRoute>? = null,
    val error_message: String? = null
)

data class DirectionsRoute(
    val overview_polyline: OverviewPolyline? = null
)

data class OverviewPolyline(
    val points: String? = null
)