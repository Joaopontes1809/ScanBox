package com.example.app.auth

import com.example.app.data.User
import kotlinx.coroutines.delay

class AuthRepository {
    
    private val mockUsers = mutableListOf(
        User(
            id = "1",
            email = "admin@wise.com",
            name = "Admin",
            password = "admin123"
        ),
        User(
            id = "2",
            email = "user@wise.com",
            name = "user",
            password = "user123"
        )
    )
    
    suspend fun login(email: String, password: String): Result<User> {
        delay(1000)
        
        if (email.isBlank() || password.isBlank()) {
            return Result.failure(Exception("Email e password são obrigatórios"))
        }
        
        val user = mockUsers.find { 
            it.email.equals(email, ignoreCase = true) && it.password == password 
        }
        
        return if (user != null) {
            Result.success(user)
        } else {
            Result.failure(Exception("Email ou password incorretos"))
        }
    }
    
    suspend fun register(email: String, name: String, password: String): Result<User> {
        delay(1000)
        
        if (email.isBlank() || name.isBlank() || password.isBlank()) {
            return Result.failure(Exception("Todos os campos são obrigatórios"))
        }
        
        if (!isValidEmail(email)) {
            return Result.failure(Exception("Email inválido"))
        }
        
        if (password.length < 6) {
            return Result.failure(Exception("Password deve ter no mínimo 6 caracteres"))
        }
        
        val existingUser = mockUsers.find { it.email.equals(email, ignoreCase = true) }
        if (existingUser != null) {
            return Result.failure(Exception("Email já registado"))
        }
        
        val newUser = User(
            id = (mockUsers.size + 1).toString(),
            email = email,
            name = name,
            password = password
        )
        
        mockUsers.add(newUser)
        
        return Result.success(newUser)
    }
    
    private fun isValidEmail(email: String): Boolean {
        val emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$".toRegex()
        return email.matches(emailRegex)
    }
}