package com.example.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "addresses")
data class AddressEntity(
    @PrimaryKey val id: String,
    val cxNumber: Int,
    val name: String,
    val street: String,
    val postalCode: String,
    val city: String,
    val phone: String?,
    val email: String?,
    val lat: Double?,
    val lng: Double?,
    val status: String,
    val order: Int,
    val extractedFrom: String?,
    val deliveryDate: String?,
    val createdAt: Long = System.currentTimeMillis()
)
