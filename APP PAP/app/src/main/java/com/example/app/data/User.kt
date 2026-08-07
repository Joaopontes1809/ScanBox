package com.example.app.data

data class User(
    val id: String = "",
    val email: String = "",
    val name: String = "",
    val password: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class LoginRequest(
    val email: String,
    val password: String
)

data class LoginResponse(
    val success: Boolean,
    val message: String,
    val user: User? = null,
    val token: String? = null
)