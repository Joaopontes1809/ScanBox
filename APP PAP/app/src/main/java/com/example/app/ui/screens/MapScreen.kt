package com.example.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.app.BuildConfig
import com.example.app.data.Address
import com.example.app.data.DeliveryStatus
import com.example.app.directions.DirectionsClient
import com.example.app.directions.PolylineDecoder
import com.example.app.overlay.OverlayService
import com.example.app.overlay.RouteSession
import com.example.app.viewmodel.AddressViewModel
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.*
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private enum class RouteMode {
    MY_LOCATION,
    SELECTED_ADDRESS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    viewModel: AddressViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fused = remember { LocationServices.getFusedLocationProviderClient(context) }
    val scope = rememberCoroutineScope()

    val addresses by viewModel.addresses.collectAsState()

    var selectedAddress by remember { mutableStateOf<Address?>(null) }
    var showDelivered by remember { mutableStateOf(false) }
    var legendExpanded by remember { mutableStateOf(false) }

    // ✅ edição
    var editingAddress by remember { mutableStateOf<Address?>(null) }
    var pickPointMode by remember { mutableStateOf(false) }
    var pickedLatLng by remember { mutableStateOf<LatLng?>(null) }

    // ✅ modo rota
    var routeMode by remember { mutableStateOf(RouteMode.MY_LOCATION) }

    // ✅ sequência (rota em andamento)
    var sequenceOn by remember { mutableStateOf(false) }
    var sequenceCurrentId by remember { mutableStateOf<String?>(null) }
    var lastAnchorLatLng by remember { mutableStateOf<LatLng?>(null) }

    val visibleAddresses = remember(addresses, showDelivered) {
        addresses.filter { showDelivered || it.status != DeliveryStatus.DELIVERED }
    }

    val addressesWithCoordinates = remember(visibleAddresses) {
        visibleAddresses.filter { it.lat != null && it.lng != null }
    }

    val pendingWithCoordinates = remember(addressesWithCoordinates) {
        addressesWithCoordinates.filter { it.status == DeliveryStatus.PENDING }
    }

    // =========================
    // ✅ LOCALIZAÇÃO DO UTILIZADOR
    // =========================
    var userLatLng by remember { mutableStateOf<LatLng?>(null) }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = (result[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
                (result[Manifest.permission.ACCESS_COARSE_LOCATION] == true)

        if (granted) {
            try {
                fused.lastLocation.addOnSuccessListener { loc ->
                    if (loc != null) userLatLng = LatLng(loc.latitude, loc.longitude)
                }
            } catch (_: SecurityException) {}
        }
    }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission()) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            try {
                fused.lastLocation.addOnSuccessListener { loc ->
                    if (loc != null) userLatLng = LatLng(loc.latitude, loc.longitude)
                }
            } catch (_: SecurityException) {}
        }
    }

    // =========================
    // ✅ ÂNCORA DO MODO SELECIONADO
    // =========================
    val selectedLatLngForMode = remember(selectedAddress) {
        val a = selectedAddress
        if (a?.lat != null && a.lng != null) LatLng(a.lat!!, a.lng!!) else null
    }

    // âncora atual (para desenhar rota no mapa)
    val routeAnchor = remember(routeMode, userLatLng, selectedLatLngForMode) {
        when (routeMode) {
            RouteMode.MY_LOCATION -> userLatLng
            RouteMode.SELECTED_ADDRESS -> selectedLatLngForMode
        }
    }

    // =========================
    // ✅ ORDEM DA ROTA (âncora -> mais perto -> mais perto...)
    // =========================
    val orderedStops = remember(routeAnchor, addressesWithCoordinates) {
        val boxes = addressesWithCoordinates.map { LatLng(it.lat!!, it.lng!!) }
        val start = routeAnchor
        if (start == null || boxes.isEmpty()) emptyList()
        else buildRouteFromStart(start, boxes)
    }

    // =========================
    // ✅ ROTA REAL SEGUINDO RUAS (Directions API)
    // =========================
    var roadRoutePoints by remember { mutableStateOf<List<LatLng>>(emptyList()) }

    LaunchedEffect(orderedStops) {
        roadRoutePoints = emptyList()
        if (orderedStops.size < 2) return@LaunchedEffect

        val apiKey = BuildConfig.MAPS_API_KEY
        if (apiKey.isBlank()) return@LaunchedEffect

        try {
            val all = mutableListOf<LatLng>()

            for (i in 0 until orderedStops.size - 1) {
                val a = orderedStops[i]
                val b = orderedStops[i + 1]

                val origin = "${a.latitude},${a.longitude}"
                val dest = "${b.latitude},${b.longitude}"

                val resp = DirectionsClient.api.getDirections(
                    origin = origin,
                    destination = dest,
                    mode = "driving",
                    apiKey = apiKey
                )

                if (!resp.isSuccessful) break

                val body = resp.body()
                val encoded = body?.routes?.firstOrNull()?.overview_polyline?.points
                if (encoded.isNullOrBlank()) break

                val segment = PolylineDecoder.decode(encoded)
                if (segment.isEmpty()) break

                if (all.isEmpty()) all.addAll(segment) else all.addAll(segment.drop(1))
            }

            roadRoutePoints = all
        } catch (_: Exception) {
            roadRoutePoints = emptyList()
        }
    }

    // default caso não tenha GPS
    val defaultPosition = userLatLng ?: LatLng(38.7223, -9.1393)

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultPosition, 13f)
    }

    // enquadrar mapa entre âncora + caixas
    LaunchedEffect(routeAnchor, addressesWithCoordinates) {
        if (addressesWithCoordinates.isEmpty() && routeAnchor == null) return@LaunchedEffect

        val builder = LatLngBounds.Builder()
        routeAnchor?.let { builder.include(it) }
        addressesWithCoordinates.forEach { a ->
            builder.include(LatLng(a.lat!!, a.lng!!))
        }

        val bounds = builder.build()
        cameraPositionState.animate(
            update = CameraUpdateFactory.newLatLngBounds(bounds, 140),
            durationMs = 700
        )
    }

    // =========================
    // ✅ helpers: abrir Waze / sequência / próximo
    // =========================
    fun openWaze(address: Address) {
        val aLat = address.lat
        val aLng = address.lng
        if (aLat == null || aLng == null) {
            Toast.makeText(context, "Este endereço não tem coordenadas.", Toast.LENGTH_SHORT).show()
            return
        }

        // 1) cria lista de stops pendentes com coordenadas (para "próxima mais próxima")
        val stops = pendingWithCoordinates.mapNotNull { a ->
            val lat = a.lat
            val lng = a.lng
            if (lat == null || lng == null) return@mapNotNull null
            RouteSession.Stop(
                id = a.id,
                cxNumber = a.cxNumber,
                companyName = a.name,
                address = a.street,
                postalCode = a.postalCode,
                city = a.city,
                lat = lat,
                lng = lng
            )
        }

        // 2) seta a rota e define a parada atual como a que você abriu
        RouteSession.setStops(stops, startStopId = address.id)

        // 3) mostra overlay — não fecha o app
        context.startService(Intent(context, OverlayService::class.java).apply {
            action = OverlayService.ACTION_SHOW
        })

        // 4) abre o Waze
        val link = address.wazeLink.ifBlank { address.generateWazeLink() }
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
        } catch (_: Exception) {
            Toast.makeText(context, "Não consegui abrir o Waze.", Toast.LENGTH_SHORT).show()
        }
    }

    fun stopSequence() {
        sequenceOn = false
        sequenceCurrentId = null
        lastAnchorLatLng = null
    }

    fun startSequenceFromAnchor(anchor: LatLng) {
        val next = viewModel.getNextPendingByProximity(anchor.latitude, anchor.longitude)
        if (next == null) {
            Toast.makeText(context, "Sem pendentes com coordenadas.", Toast.LENGTH_SHORT).show()
            return
        }
        sequenceOn = true
        sequenceCurrentId = next.id
        lastAnchorLatLng = LatLng(next.lat ?: anchor.latitude, next.lng ?: anchor.longitude)
        openWaze(next)
    }

    fun startFromMyLocation() {
        if (!hasLocationPermission()) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            return
        }

        try {
            fused.lastLocation.addOnSuccessListener { loc: Location? ->
                if (loc == null) {
                    Toast.makeText(context, "Localização indisponível.", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }
                if (sequenceOn) stopSequence()
                routeMode = RouteMode.MY_LOCATION
                startSequenceFromAnchor(LatLng(loc.latitude, loc.longitude))
            }
        } catch (_: SecurityException) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    fun startFromSelected() {
        val a = selectedLatLngForMode
        if (a == null) {
            Toast.makeText(context, "Seleciona um endereço com coordenadas.", Toast.LENGTH_SHORT).show()
            return
        }
        if (sequenceOn) stopSequence()
        routeMode = RouteMode.SELECTED_ADDRESS
        startSequenceFromAnchor(a)
    }

    fun openNextFromLastAnchor() {
        val anchor = lastAnchorLatLng
        if (anchor == null) {
            Toast.makeText(context, "Sem âncora da rota.", Toast.LENGTH_SHORT).show()
            return
        }

        val next = viewModel.getNextPendingByProximity(anchor.latitude, anchor.longitude)
        if (next == null) {
            Toast.makeText(context, "Sequência finalizada!", Toast.LENGTH_SHORT).show()
            stopSequence()
        } else {
            sequenceCurrentId = next.id
            lastAnchorLatLng = LatLng(next.lat ?: anchor.latitude, next.lng ?: anchor.longitude)
            openWaze(next)
        }
    }

    // =========================
    // ✅ dialogs
    // =========================
    selectedAddress?.let { address ->
        DeliveryDetailDialog(
            address = address,
            onDismiss = { selectedAddress = null },
            onStatusChange = { newStatus ->
                when (newStatus) {
                    DeliveryStatus.DELIVERED -> viewModel.markDelivered(address)
                    DeliveryStatus.FAILED -> viewModel.markFailed(address, "Não entregue", null)
                    DeliveryStatus.PENDING -> viewModel.markPending(address)
                }
            },
            onEdit = {
                editingAddress = address
                pickedLatLng =
                    if (address.lat != null && address.lng != null) LatLng(address.lat!!, address.lng!!)
                    else null
                pickPointMode = false
                selectedAddress = null
            },
            onStartRouteFromThis = {
                if (address.lat != null && address.lng != null) {
                    startSequenceFromAnchor(LatLng(address.lat!!, address.lng!!))
                }
            }
        )
    }

    editingAddress?.let { addr ->
        EditAddressDialog(
            address = addr,
            pickedLatLng = pickedLatLng,
            pickPointMode = pickPointMode,
            onTogglePickPoint = { pickPointMode = it },
            onDismiss = {
                editingAddress = null
                pickPointMode = false
                pickedLatLng = null
            },
            onSave = { name, street, postal, city, lat, lng ->
                viewModel.updateAddressManual(
                    id = addr.id,
                    name = name,
                    street = street,
                    postalCode = postal,
                    city = city,
                    lat = lat,
                    lng = lng
                )
                editingAddress = null
                pickPointMode = false
                pickedLatLng = null
            }
        )
    }

    // =========================
    // ✅ UI principal
    // =========================
    Scaffold(
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {

                if (sequenceOn) {
                    FloatingActionButton(
                        onClick = { openNextFromLastAnchor() },
                        containerColor = Color(0xFF4CAF50),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        Icon(Icons.Default.NavigateNext, contentDescription = "Próximo")
                    }

                    FloatingActionButton(
                        onClick = { stopSequence() },
                        containerColor = Color(0xFFF44336)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Parar")
                    }
                } else {
                    FloatingActionButton(
                        onClick = { startFromMyLocation() },
                        containerColor = Color(0xFF2196F3),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        Icon(Icons.Default.Route, contentDescription = "Começar perto de mim")
                    }

                    val canStartSelected = selectedLatLngForMode != null

                    FloatingActionButton(
                        onClick = {
                            if (canStartSelected) startFromSelected()
                        },
                        containerColor = if (canStartSelected) Color(0xFFF57C00) else Color(0xFFBDBDBD),
                        modifier = Modifier
                            .size(52.dp)
                            .alpha(if (canStartSelected) 1f else 0.55f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "Começar do selecionado",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(modifier = modifier.fillMaxSize().padding(padding)) {

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.6f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(enabled = legendExpanded) { legendExpanded = false }
                ) {
                    GoogleMap(
                        modifier = Modifier.fillMaxSize(),
                        cameraPositionState = cameraPositionState,
                        properties = MapProperties(
                            isMyLocationEnabled = hasLocationPermission()
                        ),
                        uiSettings = MapUiSettings(
                            zoomControlsEnabled = true,
                            myLocationButtonEnabled = true,
                            compassEnabled = true
                        ),
                        onMapLongClick = { latLng ->
                            if (pickPointMode && editingAddress != null) {
                                pickedLatLng = latLng
                            }
                        }
                    ) {
                        // âncora
                        routeAnchor?.let { anchor ->
                            MarkerComposable(
                                state = remember { MarkerState(position = anchor) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF111111)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (routeMode == RouteMode.MY_LOCATION) "EU" else "A",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (roadRoutePoints.size >= 2) {
                            Polyline(points = roadRoutePoints, width = 10f)
                        } else {
                            if (orderedStops.size >= 2) {
                                Polyline(points = orderedStops, width = 10f)
                            }
                        }

                        // pins
                        addressesWithCoordinates.forEach { address ->

                            val pinColor = when (address.status) {
                                DeliveryStatus.DELIVERED -> Color(0xFF4CAF50)
                                DeliveryStatus.FAILED -> Color(0xFFF44336)
                                DeliveryStatus.PENDING -> Color(0xFF2196F3)
                            }

                            val isCurrentTarget = sequenceOn && sequenceCurrentId == address.id

                            val initialPos = remember(address.id, address.lat, address.lng) {
                                LatLng(address.lat!!, address.lng!!)
                            }

                            val markerState = remember(address.id) {
                                MarkerState(position = initialPos)
                            }

                            LaunchedEffect(initialPos) {
                                markerState.position = initialPos
                            }

                            LaunchedEffect(address.id) {
                                snapshotFlow { markerState.position }
                                    .map { p -> Pair(p.latitude, p.longitude) }
                                    .distinctUntilChanged()
                                    .collect { (lat, lng) ->
                                        if (address.lat == lat && address.lng == lng) return@collect

                                        viewModel.updateAddressManual(
                                            id = address.id,
                                            name = address.name,
                                            street = address.street,
                                            postalCode = address.postalCode,
                                            city = address.city,
                                            lat = lat,
                                            lng = lng
                                        )
                                    }
                            }

                            MarkerComposable(
                                state = markerState,
                                draggable = true,
                                onClick = {
                                    selectedAddress = address
                                    routeMode = RouteMode.SELECTED_ADDRESS

                                    scope.launch {
                                        cameraPositionState.animate(
                                            update = CameraUpdateFactory.newLatLngZoom(
                                                LatLng(address.lat!!, address.lng!!),
                                                16f
                                            ),
                                            durationMs = 450
                                        )
                                    }
                                    true
                                }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Box(
                                        modifier = Modifier
                                            .size(if (isCurrentTarget) 52.dp else 42.dp)
                                            .clip(CircleShape)
                                            .background(if (isCurrentTarget) Color(0xFFFFD54F) else pinColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = address.cxNumber.toString(),
                                            color = if (isCurrentTarget) Color.Black else Color.White,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }

                        // pin laranja (edição)
                        if (pickPointMode && pickedLatLng != null) {
                            val orangeState = remember { MarkerState(position = pickedLatLng!!) }

                            LaunchedEffect(pickedLatLng) {
                                if (pickedLatLng != null) orangeState.position = pickedLatLng!!
                            }

                            LaunchedEffect(Unit) {
                                snapshotFlow { orangeState.position }
                                    .map { p -> Pair(p.latitude, p.longitude) }
                                    .distinctUntilChanged()
                                    .collect { (lat, lng) ->
                                        pickedLatLng = LatLng(lat, lng)
                                    }
                            }

                            MarkerComposable(state = orangeState, draggable = true) {
                                Box(contentAlignment = Alignment.Center) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFF57C00)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Place,
                                            contentDescription = null,
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // chip modo
                AssistChip(
                    onClick = {
                        if (sequenceOn) stopSequence()
                        routeMode = if (routeMode == RouteMode.MY_LOCATION) RouteMode.SELECTED_ADDRESS else RouteMode.MY_LOCATION
                        Toast.makeText(
                            context,
                            if (routeMode == RouteMode.MY_LOCATION) "Modo: GPS" else "Modo: Selecionado",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    label = {
                        Text(
                            text = if (routeMode == RouteMode.MY_LOCATION) "Modo: GPS" else "Modo: Selecionado",
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (routeMode == RouteMode.MY_LOCATION) Icons.Default.MyLocation else Icons.Default.Place,
                            contentDescription = null
                        )
                    },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    colors = AssistChipDefaults.assistChipColors(containerColor = Color.White.copy(alpha = 0.95f))
                )

                if (!legendExpanded) {
                    FilledTonalIconButton(
                        onClick = { legendExpanded = true },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = "Legenda")
                    }
                }

                if (pickPointMode) {
                    Card(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 58.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.95f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Place, contentDescription = null, tint = Color(0xFFF57C00))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Modo ponto: SEGURA no mapa ou ARRASTA o pin laranja",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (legendExpanded) {
                    Card(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .widthIn(max = 280.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.95f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Legenda",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { legendExpanded = false }) {
                                    Icon(Icons.Default.Close, contentDescription = "Fechar")
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            LegendItem(color = Color(0xFF4CAF50), label = "Entregue")
                            LegendItem(color = Color(0xFFF44336), label = "Falhado")
                            LegendItem(color = Color(0xFF2196F3), label = "Pendente")
                            LegendItem(color = Color(0xFFF57C00), label = "Ponto novo (edição)")
                            LegendItem(color = Color(0xFFFFD54F), label = "Alvo atual (sequência)")

                            Spacer(modifier = Modifier.height(10.dp))
                            Divider()
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = showDelivered,
                                    onCheckedChange = { showDelivered = it }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Mostrar entregues", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            Divider()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.4f)
            ) {
                if (visibleAddresses.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = Color.Gray
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Nada pendente 🎉",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.Gray
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(visibleAddresses) { address ->
                            AddressMapCard(
                                address = address,
                                onClick = {
                                    selectedAddress = address
                                    routeMode = RouteMode.SELECTED_ADDRESS

                                    val lat = address.lat
                                    val lng = address.lng
                                    if (lat != null && lng != null) {
                                        scope.launch {
                                            cameraPositionState.animate(
                                                update = CameraUpdateFactory.newLatLngZoom(
                                                    LatLng(lat, lng), 16f
                                                ),
                                                durationMs = 500
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Monta a rota começando no START (âncora),
 * depois pega sempre o próximo ponto mais perto.
 * Retorna uma lista já incluindo o START como primeiro ponto.
 */
private fun buildRouteFromStart(start: LatLng, points: List<LatLng>): List<LatLng> {
    if (points.isEmpty()) return listOf(start)

    val remaining = points.toMutableList()
    val route = mutableListOf<LatLng>()
    route.add(start)

    var current = start
    while (remaining.isNotEmpty()) {
        val nextIndex = remaining.indices.minByOrNull { i ->
            distanceSquared(current, remaining[i])
        } ?: 0
        val next = remaining.removeAt(nextIndex)
        route.add(next)
        current = next
    }
    return route
}

private fun distanceSquared(a: LatLng, b: LatLng): Double {
    val dx = a.latitude - b.latitude
    val dy = a.longitude - b.longitude
    return dx * dx + dy * dy
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun AddressMapCard(
    address: Address,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = when (address.status) {
                DeliveryStatus.DELIVERED -> Color(0xFFE8F5E9)
                DeliveryStatus.FAILED -> Color(0xFFFFEBEE)
                DeliveryStatus.PENDING -> Color.White
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        when (address.status) {
                            DeliveryStatus.DELIVERED -> Color(0xFF4CAF50)
                            DeliveryStatus.FAILED -> Color(0xFFF44336)
                            DeliveryStatus.PENDING -> Color(0xFF2196F3)
                        },
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "CX${address.cxNumber}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    address.street,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "${address.postalCode} ${address.city}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }

            Icon(
                imageVector = when (address.status) {
                    DeliveryStatus.DELIVERED -> Icons.Default.CheckCircle
                    DeliveryStatus.FAILED -> Icons.Default.Cancel
                    DeliveryStatus.PENDING -> Icons.Default.Schedule
                },
                contentDescription = null,
                tint = when (address.status) {
                    DeliveryStatus.DELIVERED -> Color(0xFF4CAF50)
                    DeliveryStatus.FAILED -> Color(0xFFF44336)
                    DeliveryStatus.PENDING -> Color(0xFF2196F3)
                },
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeliveryDetailDialog(
    address: Address,
    onDismiss: () -> Unit,
    onStatusChange: (DeliveryStatus) -> Unit,
    onEdit: () -> Unit,
    onStartRouteFromThis: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("CX${address.cxNumber}") },
        text = {
            Column {
                Text(address.name, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(address.street)
                Text("${address.postalCode} ${address.city}", color = Color.Gray)
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Editar")
                    }

                    OutlinedButton(
                        onClick = onStartRouteFromThis,
                        enabled = address.lat != null && address.lng != null
                    ) {
                        Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Começar daqui")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (address.status != DeliveryStatus.DELIVERED) {
                        Button(
                            onClick = {
                                onStatusChange(DeliveryStatus.DELIVERED)
                                onDismiss()
                            }
                        ) { Text("Entregue") }
                    }
                    if (address.status != DeliveryStatus.FAILED) {
                        Button(
                            onClick = {
                                onStatusChange(DeliveryStatus.FAILED)
                                onDismiss()
                            }
                        ) { Text("Falhou") }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fechar") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditAddressDialog(
    address: Address,
    pickedLatLng: LatLng?,
    pickPointMode: Boolean,
    onTogglePickPoint: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSave: (name: String, street: String, postal: String, city: String, lat: Double?, lng: Double?) -> Unit
) {
    var name by remember(address.id) { mutableStateOf(address.name) }
    var street by remember(address.id) { mutableStateOf(address.street) }
    var postal by remember(address.id) { mutableStateOf(address.postalCode) }
    var city by remember(address.id) { mutableStateOf(address.city) }

    var latText by remember(address.id) {
        mutableStateOf(
            pickedLatLng?.latitude?.toString()
                ?: address.lat?.toString().orEmpty()
        )
    }
    var lngText by remember(address.id) {
        mutableStateOf(
            pickedLatLng?.longitude?.toString()
                ?: address.lng?.toString().orEmpty()
        )
    }

    LaunchedEffect(pickedLatLng) {
        if (pickedLatLng != null) {
            latText = pickedLatLng.latitude.toString()
            lngText = pickedLatLng.longitude.toString()
        }
    }

    var error by remember { mutableStateOf<String?>(null) }

    fun parseDoubleOrNull(t: String): Double? =
        t.trim().takeIf { it.isNotBlank() }?.replace(',', '.')?.toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar CX${address.cxNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = street,
                    onValueChange = { street = it },
                    label = { Text("Endereço") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = postal,
                        onValueChange = { postal = it },
                        label = { Text("Código Postal") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("Cidade") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text("Lat") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = { lngText = it },
                        label = { Text("Lng") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = pickPointMode,
                        onCheckedChange = { onTogglePickPoint(it) }
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Escolher ponto no mapa (segurar)")
                }

                Text(
                    "Ativa e SEGURA no mapa para marcar. Também podes ARRASTAR o pin laranja.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val st = street.trim()
                val pc = postal.trim()
                if (st.isBlank() || pc.isBlank()) {
                    error = "Endereço e Código Postal são obrigatórios."
                    return@Button
                }

                val lat = parseDoubleOrNull(latText)
                val lng = parseDoubleOrNull(lngText)

                if (lat != null && lat !in -90.0..90.0) { error = "Latitude inválida."; return@Button }
                if (lng != null && lng !in -180.0..180.0) { error = "Longitude inválido."; return@Button }

                onSave(
                    name.trim().ifBlank { address.name },
                    st,
                    pc,
                    city.trim(),
                    lat,
                    lng
                )
            }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = {
                onTogglePickPoint(false)
                onDismiss()
            }) { Text("Cancelar") }
        }
    )
}