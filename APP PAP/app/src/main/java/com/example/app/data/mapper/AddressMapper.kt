package com.example.app.data.mapper

import com.example.app.data.Address
import com.example.app.data.DeliveryStatus
import com.example.app.data.entity.AddressEntity

// ✅ Caso algum lugar te devolva Address, isso não quebra
fun Address.toAddress(): Address = this

// ✅ Room Entity -> Model da UI
fun AddressEntity.toAddress(): Address {
    val statusEnum = runCatching { DeliveryStatus.valueOf(status) }
        .getOrDefault(DeliveryStatus.PENDING)

    return Address(
        id = id,
        name = name,
        street = street,
        postalCode = postalCode,
        city = city,
        order = order,
        cxNumber = cxNumber,
        phone = phone ?: "",
        email = email ?: "",
        extractedFrom = extractedFrom ?: "",
        lat = lat,
        lng = lng,
        status = statusEnum,

        // ⚠️ AddressEntity não tem wazeLink no teu schema, então fica vazio e o app regenera
        wazeLink = "",

        failReason = null,
        failNote = null,
        syncedToServer = false,
        serverId = null
    )
}

// ✅ Model da UI -> Room Entity
fun Address.toEntity(): AddressEntity {
    return AddressEntity(
        id = id,
        cxNumber = cxNumber,
        name = name,
        street = street,
        postalCode = postalCode,
        city = city,
        phone = phone.ifBlank { null },
        email = email.ifBlank { null },
        lat = lat,
        lng = lng,
        status = status.name,
        order = order,
        extractedFrom = extractedFrom.ifBlank { null },
        deliveryDate = null
        // createdAt tem default no Entity
    )
}
