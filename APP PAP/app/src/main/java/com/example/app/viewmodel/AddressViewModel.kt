package com.example.app.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.app.api.DeliveryDTO
import com.example.app.api.LoginRequest
import com.example.app.api.RetrofitClient
import com.example.app.api.SyncDeliveriesRequest
import com.example.app.data.Address
import com.example.app.data.DeliveryStatus
import com.example.app.repository.AddressRepository
import com.example.app.repository.DeliveryStatistics
import com.example.app.repository.SortMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class AddressViewModel(private val context: Context) : ViewModel() {

    private val repo = AddressRepository(context)
    private val apiService = RetrofitClient.apiService

    val addresses: StateFlow<List<Address>> = repo.addresses
    val sortMode: StateFlow<SortMode> = repo.sortMode
    val isLoading: StateFlow<Boolean> = repo.isLoading
    val error: StateFlow<String?> = repo.error

    private val _currentUser = MutableStateFlow<Int?>(null)
    val currentUser: StateFlow<Int?> = _currentUser.asStateFlow()

    private val _syncStatus = MutableStateFlow<String?>(null)
    val syncStatus: StateFlow<String?> = _syncStatus.asStateFlow()

    private val _statistics = MutableStateFlow<DeliveryStatistics?>(null)
    val statistics: StateFlow<DeliveryStatistics?> = _statistics.asStateFlow()

    fun clearError() = repo.clearError()
    fun clearAddresses() = repo.clearAddresses()
    fun deleteAddress(a: Address) = repo.deleteAddress(a)

    fun setSortMode(mode: SortMode) = repo.setSortMode(mode)

    fun markDelivered(a: Address) {
        repo.markAsDelivered(a)
        updateStatistics()
    }

    fun markPending(a: Address) {
        repo.markAsPending(a)
        updateStatistics()
    }

    fun markFailed(a: Address, reason: String?, note: String?) {
        repo.markAsFailed(a, reason, note)
        updateStatistics()
    }

    fun extractAddressesFromPDF(uri: Uri, fileName: String) {
        viewModelScope.launch {
            repo.extractAddressesFromPDF(uri, fileName)
            updateStatistics()
        }
    }

    fun extractAddressesFromExcel(uri: Uri, fileName: String) {
        viewModelScope.launch {
            repo.extractAddressesFromExcel(uri, fileName)
            updateStatistics()
        }
    }

    // ✅ NOVO: extrair endereços a partir de IMAGEM (foto da etiqueta)
    fun extractAddressesFromImage(uri: Uri, fileName: String) {
        viewModelScope.launch {
            repo.extractAddressesFromImage(uri, fileName)
            updateStatistics()
        }
    }

    fun geocodeAllMissing() {
        viewModelScope.launch {
            repo.geocodeAllMissing()
        }
    }

    fun getNextPendingByProximity(fromLat: Double, fromLng: Double): Address? {
        return addresses.value
            .filter { it.status == DeliveryStatus.PENDING && it.lat != null && it.lng != null }
            .minByOrNull { address ->
                val dLat = address.lat!! - fromLat
                val dLng = address.lng!! - fromLng
                dLat * dLat + dLng * dLng
            }
    }

    private fun updateStatistics() {
        _statistics.value = repo.getStatistics()
    }

    fun updateAddressManual(
        id: String,
        name: String,
        street: String,
        postalCode: String,
        city: String,
        lat: Double?,
        lng: Double?
    ) {
        repo.updateAddressManual(id, name, street, postalCode, city, lat, lng)
        updateStatistics()
    }

    fun login(username: String, password: String) {
        viewModelScope.launch {
            try {
                _syncStatus.value = "Autenticando..."
                val response = apiService.login(LoginRequest(username, password))

                if (response.isSuccessful && response.body()?.success == true) {
                    _currentUser.value = response.body()?.user?.id
                    _syncStatus.value = "Login bem-sucedido!"
                    Log.d("AddressViewModel", "Login OK: userId=${_currentUser.value}")
                } else {
                    _syncStatus.value = "Erro: ${response.body()?.message ?: "Login falhou"}"
                    Log.e("AddressViewModel", "Login failed: ${response.body()?.message}")
                }
            } catch (e: Exception) {
                _syncStatus.value = "Erro de conexão: ${e.message}"
                Log.e("AddressViewModel", "Login exception", e)
            }
        }
    }

    fun syncToServer() {
        val userId = _currentUser.value
        if (userId == null) {
            _syncStatus.value = "Erro: Faça login primeiro"
            return
        }

        viewModelScope.launch {
            try {
                _syncStatus.value = "Sincronizando..."
                val unsyncedAddresses = repo.getUnsyncedAddresses()

                if (unsyncedAddresses.isEmpty()) {
                    _syncStatus.value = "Nada para sincronizar"
                    return@launch
                }

                val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                val deliveryDTOs = unsyncedAddresses.map { addr ->
                    DeliveryDTO(
                        cx_number = addr.cxNumber,
                        company_name = addr.name,
                        street = addr.street,
                        postal_code = addr.postalCode,
                        city = addr.city,
                        phone = addr.phone,
                        email = addr.email,
                        lat = addr.lat,
                        lng = addr.lng,
                        status = addr.status.name.lowercase(),
                        fail_reason = addr.failReason,
                        fail_note = addr.failNote,
                        extracted_from = addr.extractedFrom,
                        delivery_date = dateFormat.format(Date())
                    )
                }

                val request = SyncDeliveriesRequest(userId, deliveryDTOs)
                val response = apiService.syncDeliveries(request)

                if (response.isSuccessful && response.body()?.success == true) {
                    unsyncedAddresses.forEach { addr ->
                        repo.markAsSynced(addr, userId)
                    }
                    _syncStatus.value = "Sincronizado: ${response.body()?.inserted ?: 0} novos"
                    Log.d("AddressViewModel", "Sync OK: ${response.body()}")
                } else {
                    _syncStatus.value = "Erro: ${response.body()?.message ?: "Sync falhou"}"
                    Log.e("AddressViewModel", "Sync failed: ${response.body()?.message}")
                }
            } catch (e: Exception) {
                _syncStatus.value = "Erro de conexão: ${e.message}"
                Log.e("AddressViewModel", "Sync exception", e)
            }
        }
    }

    fun loadMonthlyStatistics(month: String) {
        val userId = _currentUser.value
        if (userId == null) {
            _syncStatus.value = "Erro: Faça login primeiro"
            return
        }

        viewModelScope.launch {
            try {
                val response = apiService.getStatistics(userId, month)

                if (response.isSuccessful && response.body()?.success == true) {
                    val stats = response.body()?.stats
                    if (stats != null) {
                        _statistics.value = DeliveryStatistics(
                            total = stats.total_deliveries,
                            delivered = stats.delivered_count,
                            failed = stats.failed_count,
                            pending = stats.pending_count,
                            successRate = stats.success_rate
                        )
                    }
                    Log.d("AddressViewModel", "Stats loaded for $month")
                } else {
                    _syncStatus.value = "Erro: Stats não encontradas"
                    Log.e("AddressViewModel", "Stats failed: response code ${response.code()}")
                }
            } catch (e: Exception) {
                Log.e("AddressViewModel", "Stats exception", e)
            }
        }
    }

    fun clearSyncStatus() {
        _syncStatus.value = null
    }

    init {
        updateStatistics()
    }
}

class AddressViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return AddressViewModel(context) as T
    }
}