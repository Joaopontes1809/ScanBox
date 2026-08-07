package com.example.app.directions

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object DirectionsClient {

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl("https://maps.googleapis.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val api: DirectionsApiService by lazy {
        retrofit.create(DirectionsApiService::class.java)
    }
}