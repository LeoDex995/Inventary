package com.example.inventary.ui.inventory

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.inventary.ui.theme.*
import com.example.inventary.ui.util.LocalCurrency
import com.example.inventary.ui.util.formatMoney
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: InventoryViewModel,
    onOpenDrawer: () -> Unit,
    onNavigateToInventory: () -> Unit,
    onNavigateToLotes: () -> Unit,
    onNavigateToAddProduct: () -> Unit,
    onNavigateToAddLote: () -> Unit,
    onNavigateToSales: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToScanner: () -> Unit,
    onNavigateToProductDetail: (Long) -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val activeNegocioNombre by viewModel.activeNegocioNombre.collectAsStateWithLifecycle()
    val totalProductos by viewModel.totalProductosCount.collectAsStateWithLifecycle()
    val totalStock by viewModel.totalStockUnidades.collectAsStateWithLifecycle()
    val valorInventario by viewModel.valorTotalInventario.collectAsStateWithLifecycle()
    val productosAgotados by viewModel.productosAgotados.collectAsStateWithLifecycle()
    val productosBajoStock by viewModel.productosBajoStock.collectAsStateWithLifecycle()
    val lotesPorVencer by viewModel.lotesPorVencer.collectAsStateWithLifecycle()
    val lotesRecientes by viewModel.lotesRecientes.collectAsStateWithLifecycle()

    val now = System.currentTimeMillis()
    val totalAlertas = productosAgotados.size + productosBajoStock.size + lotesPorVencer.size
    val hasCritical = productosAgotados.isNotEmpty() || lotesPorVencer.any { it.lote.fecha_vencimiento != null && it.lote.fecha_vencimiento!! < now }

    val currency = LocalCurrency.current
    val dateFormat = SimpleDateFormat("EEEE, d 'de' MMMM", Locale.forLanguageTag("es-ES"))
    val todayFormatted = dateFormat.format(Date()).replaceFirstChar { it.uppercase() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Hola, ${currentUser?.nombre_usuario ?: "Usuario"} 👋",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!activeNegocioNombre.isNullOrBlank()) {
                                Text(
                                    text = activeNegocioNombre ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = " • ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = todayFormatted,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = "Menú Principal")
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToScanner) {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = "Escanear Código",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onNavigateToStatistics) {
                        Icon(
                            imageVector = Icons.Filled.Insights,
                            contentDescription = "Estadísticas",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Tarjetas de Métricas Principales (KPIs)
            item {
                Text(
                    text = "Resumen Operativo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiCard(
                        title = "Productos",
                        value = totalProductos.toString(),
                        caption = "Catálogo activo",
                        icon = Icons.Filled.Inventory2,
                        iconColor = MaterialTheme.colorScheme.primary,
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToInventory
                    )
                    KpiCard(
                        title = "Stock Total",
                        value = "$totalStock uds",
                        caption = "Existencias",
                        icon = Icons.Filled.Layers,
                        iconColor = TealSecondaryLight,
                        backgroundColor = TealSecondaryContainerLight.copy(alpha = 0.6f),
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToInventory
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiCard(
                        title = "Inversión en Lotes",
                        value = formatMoney(valorInventario, currency),
                        caption = "Valoración total",
                        icon = Icons.Filled.Paid,
                        iconColor = AmberTertiaryLight,
                        backgroundColor = AmberTertiaryContainerLight.copy(alpha = 0.6f),
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToLotes
                    )
                    KpiCard(
                        title = "Atención",
                        value = "$totalAlertas alertas",
                        caption = "Stock y FEFO",
                        icon = if (hasCritical) Icons.Filled.Warning else if (totalAlertas > 0) Icons.Filled.HourglassBottom else Icons.Filled.CheckCircle,
                        iconColor = if (hasCritical) StockEmpty else if (totalAlertas > 0) StockLow else StockGood,
                        backgroundColor = if (hasCritical) StockEmptyBg else if (totalAlertas > 0) StockLowBg else StockGoodBg,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToInventory
                    )
                }
            }

            // 2. Accesos Rápidos
            item {
                Text(
                    text = "Acciones Rápidas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    QuickActionButton(
                        icon = Icons.Filled.ShoppingCartCheckout,
                        label = "Vender / POS",
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = onNavigateToSales
                    )
                    QuickActionButton(
                        icon = Icons.Filled.AddBox,
                        label = "Nuevo Producto",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = onNavigateToAddProduct
                    )
                    QuickActionButton(
                        icon = Icons.Filled.MoveToInbox,
                        label = "Entrada Lote",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = onNavigateToAddLote
                    )
                    QuickActionButton(
                        icon = Icons.Filled.BarChart,
                        label = "Estadísticas",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = onNavigateToStatistics
                    )
                }
            }

            // 3. Alertas de Inventario Crítico y Caducidad
            if (productosAgotados.isNotEmpty() || productosBajoStock.isNotEmpty() || lotesPorVencer.isNotEmpty()) {
                item {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationImportant,
                                    contentDescription = null,
                                    tint = if (hasCritical) StockEmpty else StockLow
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Atención Requerida (Stock & Caducidad)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasCritical) StockEmpty else StockLow
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            if (productosAgotados.isNotEmpty()) {
                                Text(
                                    text = "🔴 ${productosAgotados.size} productos agotados (0 unidades)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            if (productosBajoStock.isNotEmpty()) {
                                Text(
                                    text = "🟠 ${productosBajoStock.size} productos con stock bajo (≤ 5 unidades)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StockLow
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            if (lotesPorVencer.isNotEmpty()) {
                                Text(
                                    text = "⏳ ${lotesPorVencer.size} lotes próximos a vencer o vencidos",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AmberTertiaryLight,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                if (lotesPorVencer.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = onNavigateToLotes,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Ver Lotes")
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                FilledTonalButton(
                                    onClick = onNavigateToInventory,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Revisar Catálogo")
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            // 4. Últimos Lotes Ingresados
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Últimos Lotes Abastecidos",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onNavigateToLotes) {
                        Text("Ver todos")
                    }
                }
            }

            if (lotesRecientes.isEmpty()) {
                item {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Aún no hay lotes registrados.\nUsa 'Entrada Lote' para iniciar el abastecimiento.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(lotesRecientes) { item ->
                    val lotDateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                    val fecha = lotDateFormat.format(Date(item.lote.fecha_adquisicion))

                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToLotes() },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Inbox,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.producto_nombre,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Ingreso: $fecha",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${item.lote.cantidad_actual} uds",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (item.lote.cantidad_actual > 0) StockGood else StockEmpty,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${formatMoney(item.lote.costo_unitario, currency)}/u",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KpiCard(
    title: String,
    value: String,
    caption: String,
    icon: ImageVector,
    iconColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ElevatedCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(backgroundColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun QuickActionButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(80.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(containerColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
