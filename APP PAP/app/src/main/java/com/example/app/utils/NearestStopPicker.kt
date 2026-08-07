package com.example.app.utils

import kotlin.math.*

data class LatLngLite(val lat: Double, val lng: Double)

object NearestStopPicker {

    fun pickNearest(
        current: LatLngLite,
        candidates: List<Pair<String, LatLngLite>> // (stopId, latlng)
    ): String? {
        if (candidates.isEmpty()) return null
        return candidates.minByOrNull { (_, ll) -> distanceMeters(current, ll) }?.first
    }

    fun distanceMeters(a: LatLngLite, b: LatLngLite): Double {
        val r = 6371000.0
        val dLat = (b.lat - a.lat) * PI / 180.0
        val dLng = (b.lng - a.lng) * PI / 180.0
        val sa = sin(dLat / 2)
        val sb = sin(dLng / 2)
        val h = sa * sa + cos(a.lat * PI / 180.0) * cos(b.lat * PI / 180.0) * sb * sb
        return 2 * r * asin(min(1.0, sqrt(h)))
    }
}