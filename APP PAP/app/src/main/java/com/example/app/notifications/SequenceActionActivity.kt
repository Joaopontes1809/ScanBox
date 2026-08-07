package com.example.app.notifications

import android.os.Bundle
import androidx.activity.ComponentActivity
import com.example.app.data.DeliveryStatus
import com.example.app.repository.AddressRepository

class SequenceActionActivity : ComponentActivity() {

    companion object {
        const val EXTRA_ADDRESS_ID = "extra_address_id"

        const val ACTION_DELIVERED = "action_delivered"
        const val ACTION_NEXT = "action_next"
        const val ACTION_FAILED = "action_failed"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val repo = AddressRepository(applicationContext)
        val id = intent.getStringExtra(EXTRA_ADDRESS_ID)

        if (id != null) {
            val current = repo.addresses.value.firstOrNull { it.id == id }

            when (intent.action) {
                ACTION_DELIVERED -> {
                    if (current != null) repo.markAsDelivered(current)
                }

                ACTION_FAILED -> {
                    if (current != null) repo.markAsFailed(current, "Não entregue", null)
                }

                ACTION_NEXT -> {
                    // aqui não faz nada, quem manda na navegação é o OverlayService
                }
            }
        }

        // Atualiza a notificação para mostrar ainda existe pendente (ou esconder se acabou)
        val nextPending = repo.addresses.value
            .firstOrNull { it.status == DeliveryStatus.PENDING }

        if (nextPending != null) {
            NotificationHelper.showSequenceNotification(this, nextPending)
        } else {
            NotificationHelper.hideSequenceNotification(this)
        }

        finish()
    }
}