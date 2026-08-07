package com.example.app.overlay

/**
 * Sessão simples em memória para o Overlay saber:
 * - qual é a parada atual
 * - quais ainda estão pendentes
 */

object RouteSession {

    enum class Status {
        PENDING,
        DELIVERED,
        FAILED
    }

    data class Stop(
        val id: String,
        val cxNumber: Int,
        val companyName: String,
        val address: String,
        val postalCode: String,
        val city: String,
        val lat: Double,
        val lng: Double,
        var status: Status = Status.PENDING
    )

    private val stops = LinkedHashMap<String, Stop>()

    var currentStopId: String? = null
        private set

    /**
     * Define todas as paradas da rota
     */
    fun setStops(list: List<Stop>, startStopId: String? = null) {
        stops.clear()

        list.forEach {
            stops[it.id] = it
        }

        currentStopId = startStopId ?: list.firstOrNull()?.id
    }

    /**
     * Parada atual
     */
    fun getCurrent(): Stop? {
        return currentStopId?.let { stops[it] }
    }

    /**
     * Todas as pendentes
     */
    fun getPending(): List<Stop> {
        return stops.values.filter { it.status == Status.PENDING }
    }

    /**
     * Buscar parada específica
     */
    fun getStop(id: String): Stop? {
        return stops[id]
    }

    /**
     * Marcar como entregue
     */
    fun markDelivered(id: String) {
        stops[id]?.status = Status.DELIVERED
    }

    /**
     * Marcar como falhou
     */
    fun markFailed(id: String) {
        stops[id]?.status = Status.FAILED
    }

    /**
     * Definir parada atual
     */
    fun setCurrent(id: String?) {
        currentStopId = id
    }

    /**
     * Reset total da sessão
     */
    fun clear() {
        stops.clear()
        currentStopId = null
    }

    /**
     * Todas as paradas
     */
    fun getAll(): List<Stop> {
        return stops.values.toList()
    }
}