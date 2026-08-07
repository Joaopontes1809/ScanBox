package com.example.app.auth

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SessionManager(context: Context) {
    
    private val prefs: SharedPreferences = context.getSharedPreferences(
        "app_session",
        Context.MODE_PRIVATE
    )
    
    private val _isLoggedIn = MutableStateFlow(isUserLoggedIn())
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()
    
    private val _currentUser = MutableStateFlow(getCurrentUserEmail())
    val currentUser: StateFlow<String?> = _currentUser.asStateFlow()
    
    fun login(email: String, token: String) {
        prefs.edit().apply {
            putString(KEY_EMAIL, email)
            putString(KEY_TOKEN, token)
            putBoolean(KEY_IS_LOGGED_IN, true)
            putLong(KEY_LOGIN_TIME, System.currentTimeMillis())
            apply()
        }
        _isLoggedIn.value = true
        _currentUser.value = email
    }
    
    fun logout() {
        prefs.edit().clear().apply()
        _isLoggedIn.value = false
        _currentUser.value = null
    }
    
    fun getToken(): String? {
        return prefs.getString(KEY_TOKEN, null)
    }
    
    private fun isUserLoggedIn(): Boolean {
        return prefs.getBoolean(KEY_IS_LOGGED_IN, false)
    }
    
    private fun getCurrentUserEmail(): String? {
        return prefs.getString(KEY_EMAIL, null)
    }
    
    fun getUserEmail(): String? {
        return prefs.getString(KEY_EMAIL, null)
    }
    
    companion object {
        private const val KEY_EMAIL = "user_email"
        private const val KEY_TOKEN = "auth_token"
        private const val KEY_IS_LOGGED_IN = "is_logged_in"
        private const val KEY_LOGIN_TIME = "login_time"
    }
}