package com.example.app.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.app.R
import com.example.app.notifications.SequenceActionActivity
import com.example.app.utils.WazeIntents
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlin.math.*

class OverlayService : Service() {

    companion object {
        private const val CHANNEL_ID = "overlay_channel"
        private const val NOTIFICATION_ID = 999

        // Ações
        const val ACTION_SHOW = "com.example.app.ACTION_SHOW_OVERLAY"
        const val ACTION_DELIVERED = "com.example.app.ACTION_DELIVERED"
        const val ACTION_FAILED = "com.example.app.ACTION_FAILED"
        const val ACTION_CLOSE = "com.example.app.ACTION_CLOSE"
        const val ACTION_BACK = "com.example.app.ACTION_BACK_TO_APP"
    }

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var lastLocation: Location? = null

    private val fused by lazy { LocationServices.getFusedLocationProviderClient(this) }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            lastLocation = result.lastLocation
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startLocationUpdates()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) return START_STICKY

        when (intent.action) {
            ACTION_DELIVERED -> {
                handleDelivered()
                return START_STICKY
            }
            ACTION_FAILED -> {
                handleFailed()
                return START_STICKY
            }
            ACTION_BACK -> {
                WazeIntents.bringAppToFront(this)
                return START_STICKY
            }
            ACTION_CLOSE -> {
                removeOverlay()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SHOW, null -> {
                startForeground(NOTIFICATION_ID, createNotification())
                showOrRefreshOverlay()
                return START_STICKY
            }
            else -> {
                startForeground(NOTIFICATION_ID, createNotification())
                showOrRefreshOverlay()
                return START_STICKY
            }
        }
    }

    // ---------------- Notification ----------------

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Overlay de Entrega",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notificação para overlay de entrega"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Entrega em Curso")
            .setContentText("Overlay ativo")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    // ---------------- Overlay UI ----------------

    private fun showOrRefreshOverlay() {
        if (windowManager == null) {
            windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        }

        val current = RouteSession.getCurrent()

        if (overlayView == null) {
            val layoutParams = WindowManager.LayoutParams().apply {
                width = WindowManager.LayoutParams.MATCH_PARENT
                height = WindowManager.LayoutParams.WRAP_CONTENT
                type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }
                flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                format = PixelFormat.TRANSLUCENT
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = 100
            }

            overlayView = LayoutInflater.from(this).inflate(R.layout.overlay_delivery, null)

            // arrastar overlay
            overlayView?.setOnTouchListener(DragTouchListener(layoutParams, windowManager!!))

            // cliques
            overlayView?.findViewById<Button>(R.id.btnDelivered)?.setOnClickListener { handleDelivered() }
            overlayView?.findViewById<Button>(R.id.btnFailed)?.setOnClickListener { handleFailed() }
            overlayView?.findViewById<ImageButton>(R.id.btnClose)?.setOnClickListener {
                removeOverlay()
                stopSelf()
            }
            overlayView?.findViewById<ImageButton>(R.id.btnBack)?.setOnClickListener {
                WazeIntents.bringAppToFront(this)
            }

            try {
                windowManager?.addView(overlayView, layoutParams)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Atualiza textos
        overlayView?.apply {
            findViewById<TextView>(R.id.tvCxNumber)?.text =
                if (current != null) "CX${current.cxNumber}" else "Sem parada"

            findViewById<TextView>(R.id.tvCompanyName)?.text = current?.companyName ?: ""
            findViewById<TextView>(R.id.tvAddress)?.text = current?.address ?: ""
            findViewById<TextView>(R.id.tvPostalCity)?.text =
                if (current != null) "${current.postalCode} ${current.city}" else ""
        }
    }

    private fun removeOverlay() {
        overlayView?.let {
            try {
                windowManager?.removeView(it)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        overlayView = null
    }

    // ---------------- Actions ----------------

    private fun handleDelivered() {
        val current = RouteSession.getCurrent() ?: run {
            showOrRefreshOverlay()
            return
        }

        // Atualiza no teu fluxo atual
        startActivity(Intent(this, SequenceActionActivity::class.java).apply {
            action = SequenceActionActivity.ACTION_DELIVERED
            putExtra(SequenceActionActivity.EXTRA_ADDRESS_ID, current.id)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })

        // Marca e segue
        RouteSession.markDelivered(current.id)
        goNextNearestAndNavigate()
    }

    private fun handleFailed() {
        val current = RouteSession.getCurrent() ?: run {
            showOrRefreshOverlay()
            return
        }

        // Atualiza no teu fluxo atual
        startActivity(Intent(this, SequenceActionActivity::class.java).apply {
            action = SequenceActionActivity.ACTION_FAILED
            putExtra(SequenceActionActivity.EXTRA_ADDRESS_ID, current.id)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })

        // Marca e segue
        RouteSession.markFailed(current.id)
        goNextNearestAndNavigate()
    }

    private fun goNextNearestAndNavigate() {
        val pending = RouteSession.getPending()

        if (pending.isEmpty()) {
            RouteSession.setCurrent(null)
            showOrRefreshOverlay()
            return
        }

        val loc = lastLocation

        val next = if (loc == null) {
            pending.first()
        } else {
            pending.minByOrNull { distanceMeters(loc.latitude, loc.longitude, it.lat, it.lng) } ?: pending.first()
        }

        RouteSession.setCurrent(next.id)
        showOrRefreshOverlay()
        WazeIntents.openWazeToLatLng(this, next.lat, next.lng)
    }

    private fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        val c = 2 * asin(min(1.0, sqrt(a)))
        return r * c
    }

    // ---------------- Location Updates ----------------

    private fun startLocationUpdates() {
        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
            .setMinUpdateIntervalMillis(1500L)
            .build()

        try {
            fused.requestLocationUpdates(req, locationCallback, mainLooper)
        } catch (_: SecurityException) {
            // sem permissão
        }
    }

    private fun stopLocationUpdates() {
        fused.removeLocationUpdates(locationCallback)
    }

    override fun onDestroy() {
        stopLocationUpdates()
        removeOverlay()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

/** Arrastar o overlay */
private class DragTouchListener(
    private val params: WindowManager.LayoutParams,
    private val wm: WindowManager
) : View.OnTouchListener {

    private var startX = 0
    private var startY = 0
    private var touchX = 0f
    private var touchY = 0f

    override fun onTouch(v: View, event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                startX = params.x
                startY = params.y
                touchX = event.rawX
                touchY = event.rawY
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                params.x = startX + (event.rawX - touchX).toInt()
                params.y = startY + (event.rawY - touchY).toInt()
                wm.updateViewLayout(v, params)
                return true
            }
        }
        return false
    }
}