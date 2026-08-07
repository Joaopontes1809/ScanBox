package com.example.app.overlay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.example.app.data.Address
import com.example.app.data.DeliveryStatus

object OverlayManager {

    private const val TAG = "OverlayManager"

    fun hasOverlayPermission(context: Context): Boolean {
        val hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else true

        Log.d(TAG, "Permissão de overlay: $hasPermission")
        return hasPermission
    }

    fun requestOverlayPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            context.startActivity(intent)
            Log.d(TAG, "Solicitada permissão de overlay")
        }
    }

    /**
     * ✅ Mantém compatibilidade com teu código antigo:
     * showOverlay(context, address)
     *
     * Agora ele cria uma RouteSession só com pendentes com coordenadas
     * e define "address" como alvo atual.
     */
    fun showOverlay(
        context: Context,
        address: Address,
        allAddresses: List<Address>? = null
    ) {
        if (!hasOverlayPermission(context)) {
            Log.w(TAG, "❌ Sem permissão de overlay! Solicitando...")
            requestOverlayPermission(context)
            return
        }

        if (address.lat == null || address.lng == null) {
            Log.w(TAG, "❌ Endereço sem coordenadas, não dá pra sequência por proximidade.")
            return
        }

        // Se você não passar allAddresses, ele faz sessão só com o endereço atual
        val baseList = allAddresses ?: listOf(address)

        val pendingWithCoords = baseList
            .filter { it.status == DeliveryStatus.PENDING && it.lat != null && it.lng != null }

        val stops = pendingWithCoords.map {
            RouteSession.Stop(
                id = it.id,
                cxNumber = it.cxNumber,
                companyName = it.name,
                address = it.street,
                postalCode = it.postalCode,
                city = it.city,
                lat = it.lat!!,
                lng = it.lng!!
            )
        }

        if (stops.isEmpty()) {
            Log.w(TAG, "❌ Não há pendentes com coordenadas para iniciar RouteSession.")
            return
        }

        Log.d(TAG, "✅ RouteSession criada com ${stops.size} stops. Atual = ${address.id}")
        RouteSession.setStops(stops, startStopId = address.id)

        val intent = Intent(context, OverlayService::class.java).apply {
            action = OverlayService.ACTION_SHOW
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
                Log.d(TAG, "OverlayService iniciado (Foreground)")
            } else {
                context.startService(intent)
                Log.d(TAG, "OverlayService iniciado")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao iniciar OverlayService", e)
        }
    }

    fun hideOverlay(context: Context) {
        Log.d(TAG, "Fechando overlay")
        val intent = Intent(context, OverlayService::class.java).apply {
            action = OverlayService.ACTION_CLOSE
        }
        try {
            context.startService(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao fechar overlay", e)
        }
    }
}