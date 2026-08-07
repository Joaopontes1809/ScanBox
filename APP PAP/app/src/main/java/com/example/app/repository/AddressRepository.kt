package com.example.app.repository

import android.content.Context
import android.location.Geocoder
import android.net.Uri
import android.util.Log
import com.example.app.data.Address
import com.example.app.data.AppDatabase
import com.example.app.data.DeliveryStatus
import com.example.app.data.mapper.toAddress
import com.example.app.data.mapper.toEntity
import com.example.app.excel.ExcelExtractor
import com.example.app.ocr.OCRProcessor
import com.example.app.parser.AddressParser
import com.example.app.pdf.PDFExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class AddressRepository(private val context: Context) {

    companion object {
        private const val TAG = "AddressRepository"
    }

    private val database = AppDatabase.getDatabase(context)
    private val addressDao = database.addressDao()

    private val _addresses = MutableStateFlow<List<Address>>(emptyList())
    val addresses: StateFlow<List<Address>> = _addresses.asStateFlow()

    private val _sortMode = MutableStateFlow(SortMode.FILE_ORDER)
    val sortMode: StateFlow<SortMode> = _sortMode.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        CoroutineScope(Dispatchers.IO).launch { loadFromDatabase() }
    }

    private suspend fun loadFromDatabase() {
        try {
            val entities = addressDao.getAll()
            _addresses.value = entities.map { it.toAddress() }
            Log.d(TAG, "Carregados ${entities.size} endereços do banco de dados")
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao carregar do banco de dados", e)
        }
    }

    private suspend fun saveToDatabase(addresses: List<Address>) {
        try {
            val entities = addresses.map { it.toEntity() }
            addressDao.insertAll(entities)
            Log.d(TAG, "Salvos ${entities.size} endereços no banco de dados")
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao salvar no banco de dados", e)
        }
    }

    fun clearError() {
        _error.value = null
    }

    // ========================================
    // EXTRAÇÃO DE ENDEREÇOS
    // ========================================

    suspend fun extractAddressesFromPDF(uri: Uri, fileName: String) {
        _isLoading.value = true
        _error.value = null
        try {
            val extractor = PDFExtractor(context)
            val result = extractor.extractAddresses(uri, sourceName = fileName)

            result.onSuccess { rawList ->
                val currentCount = _addresses.value.size
                val addressList: List<Address> = rawList.map { it.toAddress() }

                val numberedAddresses: List<Address> = addressList.mapIndexed { index, address ->
                    val base = address.copy(
                        cxNumber = currentCount + index + 1,
                        extractedFrom = fileName,
                        lat = null,
                        lng = null
                    )
                    base.copy(wazeLink = base.wazeLink.ifBlank { base.generateWazeLink() })
                }

                _addresses.value = (_addresses.value + numberedAddresses).sortedBy { it.cxNumber }
                saveToDatabase(_addresses.value)

                geocodeAllMissingAsync()
            }.onFailure { e ->
                _error.value = e.message ?: "Erro ao extrair PDF"
            }
        } catch (e: Exception) {
            Log.e(TAG, "extractAddressesFromPDF failed", e)
            _error.value = e.message ?: "Erro desconhecido"
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun extractAddressesFromExcel(uri: Uri, fileName: String) {
        _isLoading.value = true
        _error.value = null
        try {
            val extractor = ExcelExtractor(context)
            val result = extractor.extractAddresses(uri, sourceName = fileName)

            result.onSuccess { rawList ->
                val currentCount = _addresses.value.size
                val addressList: List<Address> = rawList.map { it.toAddress() }

                val numberedAddresses: List<Address> = addressList.mapIndexed { index, address ->
                    val base = address.copy(
                        cxNumber = currentCount + index + 1,
                        extractedFrom = fileName
                    )
                    base.copy(wazeLink = base.wazeLink.ifBlank { base.generateWazeLink() })
                }

                _addresses.value = (_addresses.value + numberedAddresses).sortedBy { it.cxNumber }
                saveToDatabase(_addresses.value)

                geocodeAllMissingAsync()
            }.onFailure { e ->
                _error.value = e.message ?: "Erro ao extrair Excel"
            }
        } catch (e: Exception) {
            Log.e(TAG, "extractAddressesFromExcel failed", e)
            _error.value = e.message ?: "Erro desconhecido"
        } finally {
            _isLoading.value = false
        }
    }

    // ✅ EXTRAÇÃO A PARTIR DE FOTO/IMAGEM (OCR + Parser)
    suspend fun extractAddressesFromImage(uri: Uri, fileName: String) {
        _isLoading.value = true
        _error.value = null

        try {
            // 1) OCR
            val ocr = OCRProcessor(context)
            val ocrResult = withContext(Dispatchers.IO) { ocr.extractTextFromUri(uri) }
            ocr.close()

            if (ocrResult.isFailure) {
                _error.value = "OCR falhou: ${ocrResult.exceptionOrNull()?.message}"
                return
            }

            val text = ocrResult.getOrNull().orEmpty()

            // ✅ LOG DE DIAGNÓSTICO — ver o que o OCR leu
            Log.d(TAG, "=== OCR RAW TEXT ===\n$text\n===================")

            if (text.isBlank()) {
                _error.value = "Não consegui ler texto da foto. Tenta aproximar, focar e evitar reflexo."
                return
            }

            Log.d(TAG, "OCR OK (len=${text.length}). A parsear...")

            // 2) Parse
            val parser = AddressParser()
            val parsedList: List<Address> = withContext(Dispatchers.Default) {
                parser.parseAddresses(text, source = fileName)
            }

            Log.d(TAG, "Parser encontrou ${parsedList.size} endereço(s)")

            if (parsedList.isEmpty()) {
                _error.value =
                    "Li a foto, mas não encontrei um endereço válido (preciso de um código postal tipo 0000-000)."
                return
            }

            // 3) Numerar / completar campos iguais PDF/Excel
            val currentCount = _addresses.value.size
            val numbered: List<Address> = parsedList.mapIndexed { index, address ->
                val base = address.copy(
                    cxNumber = currentCount + index + 1,
                    extractedFrom = fileName,
                    lat = address.lat,
                    lng = address.lng
                )
                base.copy(wazeLink = base.wazeLink.ifBlank { base.generateWazeLink() })
            }

            _addresses.value = (_addresses.value + numbered).sortedBy { it.cxNumber }
            saveToDatabase(_addresses.value)

            geocodeAllMissingAsync()
        } catch (e: Exception) {
            Log.e(TAG, "extractAddressesFromImage failed", e)
            _error.value = e.message ?: "Erro ao processar imagem"
        } finally {
            _isLoading.value = false
        }
    }

    // ========================================
    // EDIÇÃO MANUAL
    // ========================================

    fun updateAddressManual(
        id: String,
        name: String,
        street: String,
        postalCode: String,
        city: String,
        lat: Double?,
        lng: Double?
    ) {
        _addresses.value = _addresses.value.map { a ->
            if (a.id == id) {
                val updated = a.copy(
                    name = name,
                    street = street,
                    postalCode = postalCode,
                    city = city,
                    lat = lat,
                    lng = lng,
                    syncedToServer = false
                )
                updated.copy(wazeLink = updated.wazeLink.ifBlank { updated.generateWazeLink() })
            } else a
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                addressDao.updateManual(id, name, street, postalCode, city, lat, lng)
            } catch (e: Exception) {
                Log.e(TAG, "updateAddressManual failed", e)
            }
        }
    }

    // ========================================
    // STATUS
    // ========================================

    fun updateAddressStatus(
        address: Address,
        newStatus: DeliveryStatus,
        failReason: String? = null,
        failNote: String? = null
    ) {
        val updated = address.copy(
            status = newStatus,
            failReason = failReason,
            failNote = failNote,
            syncedToServer = false
        )

        _addresses.value = _addresses.value.map {
            if (it.id == address.id) updated else it
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                addressDao.updateStatus(address.id, newStatus.name)
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao atualizar status no banco", e)
            }
        }
    }

    fun markAsDelivered(address: Address) = updateAddressStatus(address, DeliveryStatus.DELIVERED)
    fun markAsFailed(address: Address, reason: String?, note: String?) =
        updateAddressStatus(address, DeliveryStatus.FAILED, reason, note)

    fun markAsPending(address: Address) = updateAddressStatus(address, DeliveryStatus.PENDING)

    // ========================================
    // ORDENAÇÃO
    // ========================================

    fun setSortMode(mode: SortMode) {
        _sortMode.value = mode
        applySorting()
    }

    private fun applySorting() {
        _addresses.value = when (_sortMode.value) {
            SortMode.FILE_ORDER -> _addresses.value.sortedBy { it.order }
            SortMode.ALPHABETICAL -> _addresses.value.sortedBy { it.name }
            SortMode.POSTAL_CODE -> _addresses.value.sortedBy { it.postalCode }
            SortMode.CITY -> _addresses.value.sortedBy { it.city }
            SortMode.CX_NUMBER -> _addresses.value.sortedBy { it.cxNumber }
            SortMode.PENDING_FIRST -> _addresses.value.sortedWith(
                compareBy({ it.status != DeliveryStatus.PENDING }, { it.cxNumber })
            )
        }
    }

    // ========================================
    // GEOCODING
    // ========================================

    private suspend fun geocodeRealAddress(address: Address): Address = withContext(Dispatchers.IO) {
        if (address.lat != null && address.lng != null) return@withContext address

        try {
            val geocoder = Geocoder(context, Locale.getDefault())

            val queries = listOf(
                "${address.street}, ${address.postalCode} ${address.city}, Portugal",
                "${address.street}, ${address.city}, Portugal",
                "${address.postalCode} ${address.city}, Portugal"
            )

            for (query in queries) {
                Log.d(TAG, "🔍 Geocoding CX${address.cxNumber}: $query")
                val results = geocoder.getFromLocationName(query, 3)
                if (!results.isNullOrEmpty()) {
                    val location = results[0]
                    return@withContext address.copy(lat = location.latitude, lng = location.longitude)
                }
            }

            return@withContext geocodeAddressApproximate(address)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Geocoding falhou para CX${address.cxNumber}", e)
            return@withContext geocodeAddressApproximate(address)
        }
    }

    private fun geocodeAddressApproximate(address: Address): Address {
        if (address.lat != null && address.lng != null) return address

        val postalCode = address.postalCode.take(4)
        val approxCoords = when {
            postalCode.startsWith("1") -> Pair(38.7223, -9.1393)
            postalCode.startsWith("2") -> Pair(39.3999, -8.2245)
            postalCode.startsWith("3") -> Pair(40.2033, -8.4103)
            postalCode.startsWith("4") -> Pair(41.1579, -8.6291)
            postalCode.startsWith("5") -> Pair(39.7436, -8.8071)
            postalCode.startsWith("6") -> Pair(39.5580, -7.9097)
            postalCode.startsWith("7") -> Pair(38.5681, -7.9089)
            postalCode.startsWith("8") -> Pair(37.0179, -7.9304)
            postalCode.startsWith("9") -> Pair(38.5243, -8.8926)
            else -> Pair(38.7223, -9.1393)
        }

        val hash = address.id.hashCode()
        val randomLatOffset = ((hash % 2000) - 1000) / 100000.0
        val randomLngOffset = ((hash / 2 % 2000) - 1000) / 100000.0

        return address.copy(
            lat = approxCoords.first + randomLatOffset,
            lng = approxCoords.second + randomLngOffset
        )
    }

    private suspend fun geocodeIfNeeded(address: Address): Address = withContext(Dispatchers.IO) {
        if (address.lat != null && address.lng != null) return@withContext address
        return@withContext geocodeRealAddress(address)
    }

    suspend fun geocodeAllMissing() = withContext(Dispatchers.IO) {
        try {
            _addresses.value = _addresses.value.map { geocodeIfNeeded(it) }
        } catch (e: Exception) {
            Log.e(TAG, "geocodeAllMissing failed", e)
        }
    }

    private fun geocodeAllMissingAsync() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val updated = _addresses.value.map { geocodeIfNeeded(it) }
                withContext(Dispatchers.Main) { _addresses.value = updated }
                withContext(Dispatchers.IO) { saveToDatabase(_addresses.value) }
            } catch (e: Exception) {
                Log.e(TAG, "geocodeAllMissingAsync failed", e)
            }
        }
    }

    fun forceReGeocodeAll() {
        _addresses.value = _addresses.value.map { it.copy(lat = null, lng = null) }
        CoroutineScope(Dispatchers.IO).launch {
            saveToDatabase(_addresses.value)
            geocodeAllMissingAsync()
        }
    }

    // ========================================
    // LISTA
    // ========================================

    fun deleteAddress(address: Address) {
        _addresses.value = _addresses.value.filter { it.id != address.id }
        renumberAddresses()
        CoroutineScope(Dispatchers.IO).launch {
            addressDao.delete(address.toEntity())
        }
    }

    fun clearAddresses() {
        _addresses.value = emptyList()
        CoroutineScope(Dispatchers.IO).launch { addressDao.deleteAll() }
    }

    private fun renumberAddresses() {
        _addresses.value = _addresses.value.mapIndexed { index, address ->
            address.copy(cxNumber = index + 1)
        }
    }

    // ========================================
    // ESTATÍSTICAS
    // ========================================

    fun getStatistics(): DeliveryStatistics {
        val all = _addresses.value
        return DeliveryStatistics(
            total = all.size,
            delivered = all.count { it.status == DeliveryStatus.DELIVERED },
            failed = all.count { it.status == DeliveryStatus.FAILED },
            pending = all.count { it.status == DeliveryStatus.PENDING },
            successRate = if (all.isNotEmpty())
                (all.count { it.status == DeliveryStatus.DELIVERED }.toFloat() / all.size * 100f)
            else 0f
        )
    }

    // ========================================
    // SINCRONIZAÇÃO
    // ========================================

    fun markAsSynced(address: Address, serverId: Int) {
        _addresses.value = _addresses.value.map { addr ->
            if (addr.id == address.id) addr.copy(syncedToServer = true, serverId = serverId) else addr
        }
    }

    fun getUnsyncedAddresses(): List<Address> = _addresses.value.filter { !it.syncedToServer }
}

data class DeliveryStatistics(
    val total: Int,
    val delivered: Int,
    val failed: Int,
    val pending: Int,
    val successRate: Float
)