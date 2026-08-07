package com.example.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.app.data.Address

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditAddressListDialog(
    address: Address,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        street: String,
        postal: String,
        city: String,
        lat: Double?,
        lng: Double?
    ) -> Unit
) {
    var name by remember(address.id) { mutableStateOf(address.name) }
    var street by remember(address.id) { mutableStateOf(address.street) }
    var postal by remember(address.id) { mutableStateOf(address.postalCode) }
    var city by remember(address.id) { mutableStateOf(address.city) }

    var latText by remember(address.id) { mutableStateOf(address.lat?.toString().orEmpty()) }
    var lngText by remember(address.id) { mutableStateOf(address.lng?.toString().orEmpty()) }

    var error by remember { mutableStateOf<String?>(null) }

    fun parseDoubleOrNull(t: String): Double? =
        t.trim().takeIf { it.isNotBlank() }?.replace(',', '.')?.toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar CX${address.cxNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = street,
                    onValueChange = { street = it },
                    label = { Text("Endereço") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = postal,
                        onValueChange = { postal = it },
                        label = { Text("Código Postal") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("Cidade") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text("Lat (opcional)") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = { lngText = it },
                        label = { Text("Lng (opcional)") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val st = street.trim()
                    val pc = postal.trim()

                    if (st.isBlank() || pc.isBlank()) {
                        error = "Endereço e Código Postal são obrigatórios"
                        return@Button
                    }

                    val lat = parseDoubleOrNull(latText)
                    val lng = parseDoubleOrNull(lngText)

                    onSave(
                        name.trim().ifBlank { address.name },
                        st,
                        pc,
                        city.trim(),
                        lat,
                        lng
                    )

                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

