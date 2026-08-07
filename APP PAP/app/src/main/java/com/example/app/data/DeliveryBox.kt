// ============================
// FILE: com/example/app/data/DeliveryBox.kt
// ============================
package com.example.app.data

data class DeliveryBox(
    val id: String,          // cx1, cx2, cx3…
    val number: Int,         // 1, 2, 3…
    val name: String,        // Caixa 1
    val lat: Double? = null,
    val lng: Double? = null
)

