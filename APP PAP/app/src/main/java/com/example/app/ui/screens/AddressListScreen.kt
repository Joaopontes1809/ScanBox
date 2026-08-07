package com.example.app.ui.screens

import android.Manifest
import android.content.Intent
import android.location.Location
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.app.data.Address
import com.example.app.data.DeliveryStatus
import com.example.app.overlay.OverlayService
import com.example.app.overlay.RouteSession
import com.example.app.repository.SortMode
import com.example.app.ui.theme.*
import com.example.app.viewmodel.AddressViewModel
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AddressListScreen(
    viewModel: AddressViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val addresses by viewModel.addresses.collectAsState()
    val sortMode by viewModel.sortMode.collectAsState()

    var selectedAddress by remember { mutableStateOf<Address?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    var query by remember { mutableStateOf("") }
    var showDelivered by remember { mutableStateOf(true) }
    var showFailed by remember { mutableStateOf(true) }
    var showSortMenu by remember { mutableStateOf(false) }

    var sequenceOn by remember { mutableStateOf(false) }
    var sequenceCurrentId by remember { mutableStateOf<String?>(null) }
    var lastRouteLat by remember { mutableStateOf<Double?>(null) }
    var lastRouteLng by remember { mutableStateOf<Double?>(null) }

    var showFailDialog by remember { mutableStateOf(false) }
    var failTarget by remember { mutableStateOf<Address?>(null) }
    var selectedReason by remember { mutableStateOf("Recusado") }
    var failNote by remember { mutableStateOf("") }

    // ✅ EDIÇÃO NA LISTA
    var showEditDialog by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<Address?>(null) }

    val reasons = listOf(
        "Recusado",
        "Cliente ausente",
        "Morada errada",
        "Sem acesso / Portão fechado",
        "Telefone não atende",
        "Outro"
    )

    val fused = remember { LocationServices.getFusedLocationProviderClient(context) }
    var hasLocationPermission by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocationPermission = granted
    }

    fun openWaze(address: Address) {
        val aLat = address.lat
        val aLng = address.lng
        if (aLat == null || aLng == null) return

        // lista de pendentes com coords (pra próxima mais próxima)
        val stops = addresses
            .filter { it.status == DeliveryStatus.PENDING && it.lat != null && it.lng != null }
            .map {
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

        RouteSession.setStops(stops, startStopId = address.id)

        // mostra overlay
        context.startService(Intent(context, OverlayService::class.java).apply {
            action = OverlayService.ACTION_SHOW
        })

        // abre waze
        val link = address.wazeLink.ifBlank { address.generateWazeLink() }
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))

        // atualiza âncora
        lastRouteLat = aLat
        lastRouteLng = aLng
    }

    fun pendingSortedAll(): List<Address> =
        addresses.filter { it.status == DeliveryStatus.PENDING }.sortedBy { it.cxNumber }

    fun stopSequence() {
        sequenceOn = false
        sequenceCurrentId = null
    }

    fun startSequenceFileOrder() {
        val next = pendingSortedAll().firstOrNull()
        if (next != null) {
            sequenceOn = true
            sequenceCurrentId = next.id
            openWaze(next)
        }
    }

    fun openNextInSequenceFileOrder() {
        val pending = pendingSortedAll()
        if (pending.isEmpty()) {
            stopSequence()
            return
        }
        val currentId = sequenceCurrentId
        val idx = pending.indexOfFirst { it.id == currentId }
        val next = if (idx >= 0 && idx + 1 < pending.size) pending[idx + 1] else pending.firstOrNull()
        if (next == null) stopSequence() else {
            sequenceCurrentId = next.id
            openWaze(next)
        }
    }

    fun startOptimizedSequence() {
        if (!hasLocationPermission) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            return
        }

        try {
            fused.lastLocation.addOnSuccessListener { loc: Location? ->
                if (loc == null) return@addOnSuccessListener

                scope.launch {
                    val next = viewModel.getNextPendingByProximity(loc.latitude, loc.longitude)
                    if (next != null) {
                        sequenceOn = true
                        sequenceCurrentId = next.id
                        lastRouteLat = loc.latitude
                        lastRouteLng = loc.longitude
                        openWaze(next)
                    }
                }
            }
        } catch (e: SecurityException) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun openNextInSequenceOptimized() {
        val lat = lastRouteLat
        val lng = lastRouteLng
        if (lat == null || lng == null) {
            openNextInSequenceFileOrder()
            return
        }

        val next = viewModel.getNextPendingByProximity(lat, lng)
        if (next == null) {
            stopSequence()
        } else {
            sequenceCurrentId = next.id
            openWaze(next)
        }
    }

    val filteredAddresses = addresses.filter { address ->
        val matchesQuery =
            address.name.contains(query, ignoreCase = true) ||
                    address.city.contains(query, ignoreCase = true) ||
                    address.postalCode.contains(query, ignoreCase = true) ||
                    address.street.contains(query, ignoreCase = true)

        val matchesStatus = when (address.status) {
            DeliveryStatus.DELIVERED -> showDelivered
            DeliveryStatus.FAILED -> showFailed
            DeliveryStatus.PENDING -> true
        }

        matchesQuery && matchesStatus
    }

    // ✅ Dialog editar
    if (showEditDialog && editTarget != null) {
        EditAddressListDialog(
            address = editTarget!!,
            onDismiss = {
                showEditDialog = false
                editTarget = null
            },
            onSave = { name, street, postal, city, lat, lng ->
                viewModel.updateAddressManual(
                    id = editTarget!!.id,
                    name = name,
                    street = street,
                    postalCode = postal,
                    city = city,
                    lat = lat,
                    lng = lng
                )
                showEditDialog = false
                editTarget = null
            }
        )
    }

    // Dialog falha
    if (showFailDialog && failTarget != null) {
        AlertDialog(
            onDismissRequest = { showFailDialog = false },
            title = { Text("Motivo da Falha") },
            text = {
                Column {
                    reasons.forEach { reason ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedReason = reason }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedReason == reason,
                                onClick = { selectedReason = reason }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(reason)
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = failNote,
                        onValueChange = { failNote = it },
                        label = { Text("Observações (opcional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.markFailed(failTarget!!, selectedReason, failNote.ifBlank { null })
                        showFailDialog = false
                        failTarget = null
                        failNote = ""
                    }
                ) {
                    Text("Confirmar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFailDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Dialog delete
    if (showDeleteDialog && selectedAddress != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Eliminar Encomenda") },
            text = { Text("Tem certeza que deseja eliminar CX${selectedAddress!!.cxNumber}?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAddress(selectedAddress!!)
                        showDeleteDialog = false
                        selectedAddress = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Encomendas (${addresses.size})") },
                actions = {
                    IconButton(onClick = { showSortMenu = !showSortMenu }) {
                        Icon(Icons.Default.Sort, contentDescription = "Ordenar")
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Ordem CX") },
                            onClick = {
                                viewModel.setSortMode(SortMode.CX_NUMBER)
                                showSortMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Alfabética") },
                            onClick = {
                                viewModel.setSortMode(SortMode.ALPHABETICAL)
                                showSortMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Código Postal") },
                            onClick = {
                                viewModel.setSortMode(SortMode.POSTAL_CODE)
                                showSortMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Cidade") },
                            onClick = {
                                viewModel.setSortMode(SortMode.CITY)
                                showSortMenu = false
                            }
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (sequenceOn) {
                    FloatingActionButton(
                        onClick = { stopSequence() },
                        containerColor = Color.Red,
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Parar Sequência")
                    }
                    FloatingActionButton(
                        onClick = { openNextInSequenceOptimized() },
                        containerColor = AccentGreen,
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Icon(Icons.Default.NavigateNext, contentDescription = "Próximo")
                    }
                } else {
                    FloatingActionButton(
                        onClick = { startOptimizedSequence() },
                        containerColor = PrimaryBlue
                    ) {
                        Icon(Icons.Default.Route, contentDescription = "Iniciar Rota")
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Pesquisar") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = showDelivered,
                    onClick = { showDelivered = !showDelivered },
                    label = { Text("Entregues") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
                FilterChip(
                    selected = showFailed,
                    onClick = { showFailed = !showFailed },
                    label = { Text("Falhadas") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Cancel,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filteredAddresses.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Inbox,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = Color.Gray
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Nenhuma encomenda encontrada",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.Gray
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredAddresses, key = { it.id }) { address ->
                        AddressCard(
                            address = address,
                            onWazeClick = { openWaze(address) },
                            onDelivered = { viewModel.markDelivered(address) },
                            onFailed = {
                                failTarget = address
                                showFailDialog = true
                            },
                            onDelete = {
                                selectedAddress = address
                                showDeleteDialog = true
                            },
                            onEdit = {
                                editTarget = address
                                showEditDialog = true
                            },
                            isInSequence = sequenceOn && sequenceCurrentId == address.id
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddressCard(
    address: Address,
    onWazeClick: () -> Unit,
    onDelivered: () -> Unit,
    onFailed: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    isInSequence: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isInSequence -> Color(0xFFFFF9C4)
                address.status == DeliveryStatus.DELIVERED -> Color(0xFFE8F5E9)
                address.status == DeliveryStatus.FAILED -> Color(0xFFFFEBEE)
                else -> Color.White
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {

            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        address.name,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(address.street, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${address.postalCode} ${address.city}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar")
                    }
                }
            }

            if (address.status == DeliveryStatus.PENDING) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onWazeClick,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00BFA5))
                    ) {
                        Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Waze")
                    }
                    Button(
                        onClick = onDelivered,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("OK")
                    }
                    IconButton(
                        onClick = onFailed,
                        colors = IconButtonDefaults.iconButtonColors(containerColor = Color(0xFFF44336))
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Falhou", tint = Color.White)
                    }
                }
            }

            if (address.status == DeliveryStatus.FAILED && address.failReason != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = Color(0xFFFFCDD2),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        "Motivo: ${address.failReason}",
                        modifier = Modifier.padding(8.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}