package com.example.app.data

data class Contact(
    val phone: String = "",
    val email: String = "",
    val website: String = ""
) {
    fun isValid(): Boolean {
        return phone.isNotEmpty() || email.isNotEmpty()
    }
}
