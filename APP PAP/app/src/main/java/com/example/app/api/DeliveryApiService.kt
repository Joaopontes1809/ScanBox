package com.example.app.api

import com.example.app.data.Address
import retrofit2.Response
import retrofit2.http.*

// ========================================
// DATA CLASSES DE REQUEST/RESPONSE
// ========================================

data class LoginRequest(
    val username: String,
    val password: String
)

data class LoginResponse(
    val success: Boolean,
    val message: String?,
    val user: UserData?,
    val token: String?
)

data class UserData(
    val id: Int,
    val username: String,
    val name: String,
    val email: String?
)

data class SyncDeliveriesRequest(
    val user_id: Int,
    val deliveries: List<DeliveryDTO>
)

data class DeliveryDTO(
    val cx_number: Int,
    val company_name: String,
    val street: String,
    val postal_code: String,
    val city: String,
    val phone: String?,
    val email: String?,
    val lat: Double?,
    val lng: Double?,
    val status: String,
    val fail_reason: String?,
    val fail_note: String?,
    val extracted_from: String?,
    val delivery_date: String
)

data class SyncDeliveriesResponse(
    val success: Boolean,
    val message: String?,
    val inserted: Int?,
    val updated: Int?
)

data class StatisticsResponse(
    val success: Boolean,
    val month: String,
    val stats: MonthlyStats,
    val daily_stats: List<DailyStats>?
)

data class MonthlyStats(
    val total_deliveries: Int,
    val delivered_count: Int,
    val failed_count: Int,
    val pending_count: Int,
    val success_rate: Float
)

data class DailyStats(
    val date: String,
    val total: Int,
    val delivered: Int,
    val failed: Int
)

// ========================================
// API INTERFACE
// ========================================

interface DeliveryApiService {
    
    @POST("api/login.php")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>
    
    @POST("api/deliveries.php")
    suspend fun syncDeliveries(@Body request: SyncDeliveriesRequest): Response<SyncDeliveriesResponse>
    
    @GET("api/deliveries.php")
    suspend fun getDeliveries(
        @Query("user_id") userId: Int,
        @Query("date") date: String
    ): Response<List<DeliveryDTO>>
    
    @GET("api/statistics.php")
    suspend fun getStatistics(
        @Query("user_id") userId: Int,
        @Query("month") month: String
    ): Response<StatisticsResponse>
}
