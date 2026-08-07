package com.example.app.data

import java.util.UUID

data class Address(

    val id: String = UUID.randomUUID().toString(),

    val name: String = "",
    val street: String = "",
    val postalCode: String = "",
    val city: String = "",

    val order: Int = 0,

    // CX = número da caixa
    val cxNumber: Int = 0,

    val phone: String = "",
    val email: String = "",

    val extractedFrom: String = "",

    val lat: Double? = null,
    val lng: Double? = null,

    val status: DeliveryStatus = DeliveryStatus.PENDING,

    val wazeLink: String = "",

    val failReason: String? = null,
    val failNote: String? = null,

    val syncedToServer: Boolean = false,
    val serverId: Int? = null
) {

    fun generateWazeLink(): String {

        val q = listOf(street, postalCode, city)
            .filter { it.isNotBlank() }
            .joinToString(", ")

        return "https://waze.com/ul?q=${q.replace(" ", "%20")}&navigate=yes"
    }

    val isValid: Boolean
        get() = street.isNotBlank() ||
                postalCode.isNotBlank() ||
                city.isNotBlank()
}