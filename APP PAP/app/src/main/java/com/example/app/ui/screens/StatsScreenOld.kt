package com.example.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.app.data.DeliveryStatus
import com.example.app.ui.components.StatCard
import com.example.app.viewmodel.AddressViewModel
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    viewModel: AddressViewModel,
    modifier: Modifier = Modifier
) {
    val addresses by viewModel.addresses.collectAsState()

    val total = addresses.size
    val delivered = addresses.count { it.status == DeliveryStatus.DELIVERED }
    val failed = addresses.count { it.status == DeliveryStatus.FAILED }
    val pending = addresses.count { it.status == DeliveryStatus.PENDING }

    val done = delivered + failed
    val successRate = if (done == 0) 0 else ((delivered.toDouble() / done.toDouble()) * 100.0).roundToInt()

    val byCity = remember(addresses) {
        addresses
            .map { it.city.trim() }
            .filter { it.isNotBlank() }
            .groupBy { it }
            
            .map { (city, list) -> city to list.size }
            .sortedByDescending { it.second }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Estatísticas",
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Resumo baseado no estado atual (Pendente / Entregue / Não entregue).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "Total",
                    value = total.toString(),
                    icon = Icons.Default.FormatListNumbered,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Concluídos",
                    value = done.toString(),
                    icon = Icons.Default.DoneAll,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "Entregues",
                    value = delivered.toString(),
                    icon = Icons.Default.CheckCircle,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Não entregues",
                    value = failed.toString(),
                    icon = Icons.Default.Cancel,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "Pendentes",
                    value = pending.toString(),
                    icon = Icons.Default.Schedule,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Taxa de sucesso",
                    value = "$successRate%",
                    icon = Icons.Default.TrendingUp,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Top cidades",
                style = MaterialTheme.typography.titleLarge
            )
        }

        if (byCity.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                ) {
                    Row(Modifier.padding(16.dp)) {
                        Icon(Icons.Default.Info, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text("Nenhuma cidade preenchida nos endereços.")
                    }
                }
            }
        } else {
            items(byCity.take(12)) { (city, count) ->
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(city, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "$count",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
