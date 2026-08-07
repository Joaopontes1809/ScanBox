package com.example.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.app.data.Address

object NotificationHelper {

    private const val CHANNEL_ID = "sequence_channel"
    private const val CHANNEL_NAME = "Sequência de Entregas"
    private const val NOTIF_ID = 7001

    fun showSequenceNotification(context: Context, current: Address) {
        ensureChannel(context)

        val deliveredIntent = Intent(context, SequenceActionActivity::class.java).apply {
            action = SequenceActionActivity.ACTION_DELIVERED
            putExtra(SequenceActionActivity.EXTRA_ADDRESS_ID, current.id)
        }
        val deliveredPending = PendingIntent.getActivity(
            context, 101, deliveredIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val failedIntent = Intent(context, SequenceActionActivity::class.java).apply {
            action = SequenceActionActivity.ACTION_FAILED
            putExtra(SequenceActionActivity.EXTRA_ADDRESS_ID, current.id)
        }
        val failedPending = PendingIntent.getActivity(
            context, 103, failedIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextIntent = Intent(context, SequenceActionActivity::class.java).apply {
            action = SequenceActionActivity.ACTION_NEXT
            putExtra(SequenceActionActivity.EXTRA_ADDRESS_ID, current.id)
        }
        val nextPending = PendingIntent.getActivity(
            context, 102, nextIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = buildString {
            append(current.street)
            val pcCity = listOf(current.postalCode, current.city).filter { it.isNotBlank() }.joinToString(" ")
            if (pcCity.isNotBlank()) append(" — $pcCity")
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle("Sequência ativa")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "✅ Entregue", deliveredPending)
            .addAction(0, "❌ Não entregue", failedPending)
            .addAction(0, "⏭️ Próximo", nextPending)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, notif)
    }

    fun hideSequenceNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ID)
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW)
                )
            }
        }
    }
}
