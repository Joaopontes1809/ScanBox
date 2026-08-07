package com.example.app.utils

import com.example.app.data.Address
import com.example.app.data.Route
import com.example.app.data.RoutePoint
import com.google.android.gms.maps.model.LatLng
import kotlin.math.*

/**
 * Objeto responsável por otimizar rotas de entrega.
 * Faz geocodificação "manual" de moradas (sem chamar a API do Google),
 * calcula distâncias entre pontos e monta a rota mais eficiente
 * usando o algoritmo do "vizinho mais próximo" (nearest neighbour).
 */
object RouteOptimizer {

    /**
     * Converte uma morada (Address) numa coordenada geográfica (LatLng).
     * Como não há uma API de geocodificação real ligada, isto é uma
     * aproximação baseada em tabelas fixas de códigos postais para
     * Lisboa, Porto e Coimbra.
     */
    fun geocodeAddress(address: Address): LatLng {
        val postalCode = address.postalCode
        val city = address.city.lowercase()

        // Tabela de coordenadas aproximadas para códigos postais de Lisboa (1000-1700)
        val lisboaPostalCodes = mapOf(
            "1000" to LatLng(38.7223, -9.1393),
            "1100" to LatLng(38.7169, -9.1399),
            "1200" to LatLng(38.7139, -9.1364),
            "1300" to LatLng(38.7282, -9.1436),
            "1400" to LatLng(38.7258, -9.1568),
            "1500" to LatLng(38.7369, -9.1549),
            "1600" to LatLng(38.7469, -9.1649),
            "1700" to LatLng(38.7569, -9.1449)
        )

        // Tabela de coordenadas aproximadas para códigos postais do Porto (4000-4500)
        val portoPostalCodes = mapOf(
            "4000" to LatLng(41.1579, -8.6291),
            "4100" to LatLng(41.1496, -8.6109),
            "4200" to LatLng(41.1621, -8.6530),
            "4300" to LatLng(41.1789, -8.5959),
            "4400" to LatLng(41.1889, -8.6059),
            "4500" to LatLng(41.1689, -8.6359)
        )

        // Tabela de coordenadas aproximadas para códigos postais de Coimbra (3000-3040)
        val coimbraPostalCodes = mapOf(
            "3000" to LatLng(40.2033, -8.4103),
            "3030" to LatLng(40.2133, -8.4203),
            "3040" to LatLng(40.1933, -8.4003)
        )

        // Junta as três tabelas numa só, para facilitar a pesquisa
        val allPostalCodes = lisboaPostalCodes + portoPostalCodes + coimbraPostalCodes

        // Usa só os primeiros 4 dígitos do código postal (ex: "1000-123" -> "1000")
        val prefix = postalCode.take(4)

        // Tenta encontrar o código postal exato na tabela.
        // Se não encontrar, tenta adivinhar pela cidade (fallback).
        // Se também não souber a cidade, assume Lisboa como default.
        return allPostalCodes[prefix] ?: when {
            city.contains("lisboa") -> LatLng(38.7223, -9.1393)
            city.contains("porto") -> LatLng(41.1579, -8.6291)
            city.contains("coimbra") -> LatLng(40.2033, -8.4103)
            city.contains("braga") -> LatLng(41.5454, -8.4265)
            city.contains("faro") -> LatLng(37.0194, -7.9322)
            city.contains("aveiro") -> LatLng(40.6443, -8.6455)
            else -> LatLng(38.7223, -9.1393)
        }.let { baseLatLng ->
            // Adiciona um pequeno "desvio" às coordenadas base, calculado a partir
            // do hashCode do código postal. Isto serve para que moradas diferentes
            // dentro da mesma cidade/código postal não fiquem todas exatamente
            // sobrepostas no mapa (é uma aproximação, não é geocodificação real).
            val random = (postalCode.hashCode() % 1000) / 10000.0
            LatLng(baseLatLng.latitude + random, baseLatLng.longitude + random)
        }
    }

    /**
     * Calcula a distância em metros entre dois pontos geográficos,
     * usando a fórmula de Haversine (tem em conta a curvatura da Terra).
     */
    fun calculateDistance(point1: LatLng, point2: LatLng): Double {
        val earthRadius = 6371000.0 // raio médio da Terra em metros

        // Converte as latitudes/longitudes de graus para radianos
        val lat1Rad = Math.toRadians(point1.latitude)
        val lat2Rad = Math.toRadians(point2.latitude)
        val deltaLat = Math.toRadians(point2.latitude - point1.latitude)
        val deltaLon = Math.toRadians(point2.longitude - point1.longitude)

        // Fórmula de Haversine
        val a = sin(deltaLat / 2).pow(2) +
                cos(lat1Rad) * cos(lat2Rad) *
                sin(deltaLon / 2).pow(2)

        val c = 2 * atan2(sqrt(a), sqrt(1 - a))

        // Distância final = raio da Terra * ângulo central (em radianos)
        return earthRadius * c
    }

    /**
     * Estima o tempo de viagem (em minutos) com base na distância percorrida.
     * Assume uma velocidade média de 30 km/h (contexto urbano/entregas)
     * e soma 5 minutos fixos por paragem (tempo de entrega no local).
     */
    fun estimateTime(distanceInMeters: Double): Int {
        val averageSpeedKmh = 30.0
        val distanceInKm = distanceInMeters / 1000.0
        val timeInHours = distanceInKm / averageSpeedKmh
        val timeInMinutes = (timeInHours * 60).toInt()
        val stopTime = 5 // minutos extra por cada paragem/entrega
        return timeInMinutes + stopTime
    }

    /**
     * Recebe uma lista de moradas e devolve uma Route otimizada,
     * ou seja, com a ordem das paragens organizada para minimizar
     * a distância total percorrida.
     *
     * Algoritmo usado: "Vizinho mais próximo" (Nearest Neighbour) —
     * em cada passo, escolhe sempre a morada mais próxima da posição atual.
     * Não é o algoritmo ótimo (isso seria o problema do caixeiro-viajante,
     * que é muito mais pesado computacionalmente), mas dá um bom resultado
     * prático e rápido de calcular.
     *
     * @param addresses lista de moradas a visitar
     * @param startPoint ponto de partida (ex: localização do estafeta).
     *                    Se não for indicado, usa a primeira morada da lista.
     */
    fun optimizeRoute(addresses: List<Address>, startPoint: LatLng? = null): Route {
        // Caso não haja moradas, devolve uma rota vazia (evita erros mais à frente)
        if (addresses.isEmpty()) {
            return Route(
                id = "route_${System.currentTimeMillis()}",
                name = "Rota Vazia",
                addresses = emptyList()
            )
        }

        // Converte cada morada num RoutePoint com a sua posição geocodificada.
        // "order = 0" é só um valor inicial, vai ser recalculado a seguir.
        val points = addresses.map { address ->
            RoutePoint(
                address = address,
                position = geocodeAddress(address),
                order = 0
            )
        }.toMutableList()

        val optimizedPoints = mutableListOf<RoutePoint>()

        // Ponto de partida: ou o indicado pelo utilizador, ou a primeira morada
        var currentPosition = startPoint ?: points.first().position

        // Vai retirando o ponto mais próximo da posição atual, um a um,
        // até a lista de pontos por visitar ficar vazia
        while (points.isNotEmpty()) {
            // Procura, entre os pontos que faltam, o mais próximo da posição atual
            val nearest = points.minByOrNull { point ->
                calculateDistance(currentPosition, point.position)
            }!!

            val distance = calculateDistance(currentPosition, nearest.position)
            val time = estimateTime(distance)

            // Adiciona o ponto escolhido à lista final, já com a ordem correta
            // e com a distância/tempo desde a paragem anterior
            optimizedPoints.add(
                nearest.copy(
                    order = optimizedPoints.size + 1,
                    distanceFromPrevious = distance,
                    estimatedTimeFromPrevious = time
                )
            )

            // Atualiza a posição atual para a do ponto que acabámos de visitar,
            // e remove esse ponto da lista de pendentes
            currentPosition = nearest.position
            points.remove(nearest)
        }

        // Soma as distâncias e tempos de todas as paragens para obter os totais da rota
        val totalDistance = optimizedPoints.sumOf { it.distanceFromPrevious }
        val totalTime = optimizedPoints.sumOf { it.estimatedTimeFromPrevious }

        return Route(
            id = "route_${System.currentTimeMillis()}",
            name = "Rota Otimizada",
            addresses = optimizedPoints.map { it.address },
            totalDistance = totalDistance,
            estimatedTime = totalTime,
            optimized = true
        )
    }

    /**
     * Recebe um mapa onde a chave é o ID de uma "caixa" (box) de entregas
     * e o valor é a lista de moradas dessa caixa. Gera uma rota otimizada
     * separada para cada caixa, já com o nome formatado
     * (ex: "Rota - Caixa 3").
     */
    fun createRoutesByBox(addressesByBox: Map<String, List<Address>>): List<Route> {
        return addressesByBox.map { (boxId, addresses) ->
            optimizeRoute(addresses).copy(
                name = "Rota - Caixa $boxId"
            )
        }
    }

    /**
     * Calcula os limites (bounding box) de uma lista de pontos,
     * devolvendo o canto inferior-esquerdo (min lat/lng) e o
     * canto superior-direito (max lat/lng). Útil para ajustar
     * o zoom/enquadramento do mapa de forma a mostrar todos os pontos.
     */
    fun getBounds(points: List<LatLng>): Pair<LatLng, LatLng> {
        // Se não houver pontos, devolve Lisboa como valor por defeito
        if (points.isEmpty()) {
            return Pair(LatLng(38.7223, -9.1393), LatLng(38.7223, -9.1393))
        }

        val minLat = points.minOf { it.latitude }
        val maxLat = points.maxOf { it.latitude }
        val minLng = points.minOf { it.longitude }
        val maxLng = points.maxOf { it.longitude }

        return Pair(LatLng(minLat, minLng), LatLng(maxLat, maxLng))
    }
}
 