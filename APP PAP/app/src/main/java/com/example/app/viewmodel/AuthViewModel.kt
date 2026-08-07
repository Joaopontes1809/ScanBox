package com.example.app.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.app.auth.AuthRepository
import com.example.app.auth.SessionManager
import com.example.app.data.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(context: Context) : ViewModel() {
    
    private val authRepository = AuthRepository()
    private val sessionManager = SessionManager(context)
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    
    private val _isLoggedIn = sessionManager.isLoggedIn
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn
    
    private val _currentUser = sessionManager.currentUser
    val currentUser: StateFlow<String?> = _currentUser
    
    private val _loginSuccess = MutableStateFlow(false)
    val loginSuccess: StateFlow<Boolean> = _loginSuccess.asStateFlow()
    
    fun login(email: String, password: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            try {
                val result = authRepository.login(email, password)
                
                if (result.isSuccess) {
                    val user = result.getOrNull()
                    user?.let {
                        val token = "token_${System.currentTimeMillis()}"
                        sessionManager.login(it.email, token)
                        _loginSuccess.value = true
                    }
                } else {
                    _error.value = result.exceptionOrNull()?.message ?: "Erro ao fazer login"
                }
            } catch (e: Exception) {
                _error.value = e.message ?: "Erro desconhecido"
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun register(email: String, name: String, password: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            try {
                val result = authRepository.register(email, name, password)
                
                if (result.isSuccess) {
                    val user = result.getOrNull()
                    user?.let {
                        val token = "token_${System.currentTimeMillis()}"
                        sessionManager.login(it.email, token)
                        _loginSuccess.value = true
                    }
                } else {
                    _error.value = result.exceptionOrNull()?.message ?: "Erro ao registar"
                }
            } catch (e: Exception) {
                _error.value = e.message ?: "Erro desconhecido"
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun logout() {
        sessionManager.logout()
        _loginSuccess.value = false
    }
    
    fun clearError() {
        _error.value = null
    }
    
    fun resetLoginSuccess() {
        _loginSuccess.value = false
    }
}

class AuthViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AuthViewModel(context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}