package com.example.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.location.Location
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.app.data.Address
import com.google.android.gms.location.LocationServices

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutePlannerDialog(
    addresses: List<Address>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val fused = remember { LocationServices.getFusedLocationProviderClient(context) }

    // =========================
    // Estado: Origem / Destino
    // =========================
    var useMyLocationAsStart by remember { mutableStateOf(true) }
    var startSelected by remember { mutableStateOf<Address?>(null) }

    var endSelected by remember { mutableStateOf<Address?>(null) }
    var endText by remember { mutableStateOf(TextFieldValue("")) }

    var lastLocation by remember { mutableStateOf<Location?>(null) }
    var isFetchingLocation by remember { mutableStateOf(false) }

    // Dropdowns
    var startExpanded by remember { mutableStateOf(false) }
    var endExpanded by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val fine = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = result[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        if (fine || coarse) {
            fetchLastLocation(context, fused) { loc ->
                lastLocation = loc
                isFetchingLocation = false
            }
        } else {
            isFetchingLocation = false
        }
    }

    fun ensureLocation() {
        if (lastLocation != null) return
        isFetchingLocation = true
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    fun addressToQuery(a: Address): String {
        // Ajusta aqui se teus campos forem diferentes
        val parts = listOf(a.street, a.postalCode, a.city).filter { it.isNotBlank() }
        return parts.joinToString(", ")
    }

    fun openGoogleMaps(origin: String, destination: String) {
        val uri = Uri.parse(
            "https://www.google.com/maps/dir/?api=1" +
                    "&origin=${Uri.encode(origin)}" +
                    "&destination=${Uri.encode(destination)}" +
                    "&travelmode=driving"
        )
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }

    fun startRoute() {
        val destination = when {
            endSelected != null -> addressToQuery(endSelected!!)
            endText.text.trim().isNotBlank() -> endText.text.trim()
            else -> ""
        }
        if (destination.isBlank()) return

        val origin = if (useMyLocationAsStart) {
            val loc = lastLocation ?: return
            "${loc.latitude},${loc.longitude}"
        } else {
            val a = startSelected ?: return
            addressToQuery(a)
        }

        openGoogleMaps(origin = origin, destination = destination)
        onDismiss()
    }

    // Auto: se abriu e está em "minha localização", já tenta pegar
    LaunchedEffect(useMyLocationAsStart) {
        if (useMyLocationAsStart) ensureLocation()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Place, contentDescription = null) },
        title = { Text("Criar Rota") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

                // ===== ORIGEM =====
                Text("Origem", style = MaterialTheme.typography.titleMedium)

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = useMyLocationAsStart,
                        onClick = { useMyLocationAsStart = true },
                        label = { Text("📍 Minha localização") },
                        leadingIcon = { Icon(Icons.Default.MyLocation, contentDescription = null) }
                    )
                    FilterChip(
                        selected = !useMyLocationAsStart,
                        onClick = { useMyLocationAsStart = false },
                        label = { Text("Escolher endereço") }
                    )
                }

                if (useMyLocationAsStart) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val txt = when {
                            isFetchingLocation -> "A obter localização..."
                            lastLocation != null -> "Localização pronta"
                            else -> "Sem localização (permite GPS)"
                        }
                        Text(txt, style = MaterialTheme.typography.bodySmall)

                        TextButton(
                            onClick = { ensureLocation() },
                            enabled = !isFetchingLocation
                        ) { Text("Atualizar") }
                    }
                } else {
                    ExposedDropdownMenuBox(
                        expanded = startExpanded,
                        onExpandedChange = { startExpanded = !startExpanded }
                    ) {
                        OutlinedTextField(
                            value = startSelected?.let { addressToQuery(it) } ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Escolher origem") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = startExpanded,
                            onDismissRequest = { startExpanded = false }
                        ) {
                            addresses.forEach { a ->
                                DropdownMenuItem(
                                    text = { Text(addressToQuery(a)) },
                                    onClick = {
                                        startSelected = a
                                        startExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Divider()

                // ===== DESTINO =====
                Text("Destino", style = MaterialTheme.typography.titleMedium)

                ExposedDropdownMenuBox(
                    expanded = endExpanded,
                    onExpandedChange = { endExpanded = !endExpanded }
                ) {
                    OutlinedTextField(
                        value = endSelected?.let { addressToQuery(it) } ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Escolher destino (opcional)") },
                        supportingText = { Text("Se não escolher, podes escrever manualmente abaixo.") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = endExpanded,
                        onDismissRequest = { endExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("— Nenhum (vou escrever) —") },
                            onClick = {
                                endSelected = null
                                endExpanded = false
                            }
                        )
                        addresses.forEach { a ->
                            DropdownMenuItem(
                                text = { Text(addressToQuery(a)) },
                                onClick = {
                                    endSelected = a
                                    endExpanded = false
                                    endText = TextFieldValue("")
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = endText,
                    onValueChange = {
                        endText = it
                        if (it.text.isNotBlank()) endSelected = null
                    },
                    enabled = endSelected == null,
                    label = { Text("Destino manual (ex: Rua..., Cidade)") },
                    modifier = Modifier.fillMaxWidth()
                )

                // avisos simples
                val canStart = if (useMyLocationAsStart) lastLocation != null else startSelected != null
                val hasDest = endSelected != null || endText.text.trim().isNotBlank()

                if (!canStart) {
                    Text("⚠️ Falta definir a origem.", color = MaterialTheme.colorScheme.error)
                }
                if (!hasDest) {
                    Text("⚠️ Falta definir o destino.", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            val canStart = if (useMyLocationAsStart) lastLocation != null else startSelected != null
            val hasDest = endSelected != null || endText.text.trim().isNotBlank()

            Button(
                onClick = { startRoute() },
                enabled = canStart && hasDest
            ) {
                Text("Iniciar rota")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

private fun fetchLastLocation(
    context: Context,
    fused: com.google.android.gms.location.FusedLocationProviderClient,
    onDone: (Location?) -> Unit
) {
    try {
        fused.lastLocation
            .addOnSuccessListener { loc -> onDone(loc) }
            .addOnFailureListener { onDone(null) }
    } catch (_: SecurityException) {
        onDone(null)
    }
}


