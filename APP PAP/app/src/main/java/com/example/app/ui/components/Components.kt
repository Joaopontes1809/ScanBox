package com.example.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.app.data.Address
import com.example.app.data.DeliveryBox
import com.example.app.ui.theme.*

@Composable
fun GradientCard(
    modifier: Modifier = Modifier,
    gradient: List<Color> = listOf(PrimaryBlue, PrimaryBlueDark),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val clickableModifier = if (onClick != null) {
        modifier.clickable { onClick() }
    } else {
        modifier
    }

    Card(
        modifier = clickableModifier,
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .background(Brush.horizontalGradient(gradient))
                .padding(16.dp)
        ) {
            content()
        }
    }
}

@Composable
fun AddressCard(
    address: Address,
    modifier: Modifier = Modifier,
    onAssign: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onOpenWaze: (() -> Unit)? = null,

    // ✅ novos callbacks
    onMarkDelivered: (() -> Unit)? = null,
    onMarkFailed: (() -> Unit)? = null,
    onMarkPending: (() -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }

    val containerColor = when (address.status) {
        com.example.app.data.DeliveryStatus.DELIVERED -> AccentGreen.copy(alpha = 0.12f)
        com.example.app.data.DeliveryStatus.FAILED -> MaterialTheme.colorScheme.error.copy(alpha = 0.10f)
        else -> MaterialTheme.colorScheme.surface
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier
                .clickable { expanded = !expanded }
                .padding(16.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val boxColor = when (address.status) {
                            com.example.app.data.DeliveryStatus.DELIVERED -> Color(0xFF4CAF50)
                            com.example.app.data.DeliveryStatus.FAILED -> Color(0xFFF44336)
                            com.example.app.data.DeliveryStatus.PENDING -> Color(0xFF2196F3)
                        }
                        Text(
                            "CX${address.cxNumber}",
                            style = MaterialTheme.typography.labelMedium,
                            color = boxColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(boxColor.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (address.name.isNotBlank()) address.name else "(Sem nome)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = address.street,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (expanded) Int.MAX_VALUE else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // ✅ STATUS + BOTÃO WAZE
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val statusText = when (address.status) {
                    com.example.app.data.DeliveryStatus.PENDING -> "Pendente"
                    com.example.app.data.DeliveryStatus.DELIVERED -> "Entregue"
                    com.example.app.data.DeliveryStatus.FAILED -> "Não entregue"
                }

                AssistChip(
                    onClick = { /* só informativo */ },
                    label = { Text(statusText) },
                    leadingIcon = {
                        Icon(
                            imageVector = when (address.status) {
                                com.example.app.data.DeliveryStatus.PENDING -> Icons.Default.Schedule
                                com.example.app.data.DeliveryStatus.DELIVERED -> Icons.Default.CheckCircle
                                com.example.app.data.DeliveryStatus.FAILED -> Icons.Default.Close
                            },
                            contentDescription = null
                        )
                    }
                )

                FilledTonalButton(
                    onClick = { onOpenWaze?.invoke() },
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = SecondaryOrange)
                ) {
                    Icon(imageVector = Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Waze")
                }
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(12.dp))
                Divider()
                Spacer(modifier = Modifier.height(12.dp))

                InfoRow(icon = Icons.Default.LocationOn, text = "${address.postalCode} ${address.city}".trim())
                if (address.phone.isNotEmpty()) InfoRow(icon = Icons.Default.Phone, text = address.phone)
                if (address.email.isNotEmpty()) InfoRow(icon = Icons.Default.Email, text = address.email)

                if (address.status == com.example.app.data.DeliveryStatus.FAILED) {
                    val reason = address.failReason?.takeIf { it.isNotBlank() } ?: "Sem motivo"
                    val note = address.failNote?.takeIf { it.isNotBlank() } ?: ""

                    InfoRow(
                        icon = Icons.Default.Warning,
                        text = "Motivo: $reason",
                        color = MaterialTheme.colorScheme.error
                    )
                    if (note.isNotBlank()) {
                        InfoRow(icon = Icons.Default.Info, text = "Obs: $note")
                    }
                }


                Spacer(modifier = Modifier.height(12.dp))

                // ✅ Botões de estado
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onMarkPending?.invoke() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Pendente")
                    }

                    Button(
                        onClick = { onMarkDelivered?.invoke() },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen)
                    ) {
                        Text("Entregue")
                    }

                    Button(
                        onClick = { onMarkFailed?.invoke() },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Não entregue")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    onDelete?.let {
                        IconButton(onClick = it) {
                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Deletar", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    onAssign?.let {
                        FilledTonalButton(
                            onClick = it,
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = SecondaryOrange)
                        ) {
                            Icon(imageVector = Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Atribuir")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InfoRow(
    icon: ImageVector,
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = color
        )
    }
}

@Composable
fun DeliveryBoxCard(
    deliveryBox: DeliveryBox,
    addressCount: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val boxColors = listOf(
        listOf(Color(0xFF6366F1), Color(0xFF4F46E5)),
        listOf(Color(0xFFEC4899), Color(0xFFDB2777)),
        listOf(Color(0xFF10B981), Color(0xFF059669)),
        listOf(Color(0xFFF59E0B), Color(0xFFD97706)),
        listOf(Color(0xFF8B5CF6), Color(0xFF7C3AED))
    )

    val colorIndex = deliveryBox.id.last().digitToIntOrNull()?.rem(5) ?: 0
    val gradient = boxColors[colorIndex]

    GradientCard(
        modifier = modifier,
        gradient = gradient,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = deliveryBox.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "$addressCount endereços",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }

            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(32.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ShoppingCart,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = color.copy(alpha = 0.1f)
        )
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
            }

            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(40.dp)
            )
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(80.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
    }
}

@Composable
fun LoadingIndicator(
    message: String = "Carregando...",
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(48.dp),
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

