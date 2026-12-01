package com.example.inventary.ui.inventory

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.inventary.R
import com.example.inventary.ui.components.ProductThumbnail
import com.example.inventary.ui.theme.*
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    viewModel: InventoryViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToProductDetail: (Long) -> Unit,
    onNavigateToLoteDetail: (Long) -> Unit
) {
    val productosAgotados by viewModel.productosAgotados.collectAsStateWithLifecycle()
    val productosBajoStock by viewModel.productosBajoStock.collectAsStateWithLifecycle()
    val lotesPorVencer by viewModel.lotesPorVencer.collectAsStateWithLifecycle()

    val totalAlertas = productosAgotados.size + productosBajoStock.size + lotesPorVencer.size
    val now = remember { System.currentTimeMillis() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.notifications_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.notifications_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd)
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
        if (totalAlertas == 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(StockGoodBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = StockGood,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.notifications_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.notifications_empty_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Sección 1: Productos Agotados
                if (productosAgotados.isNotEmpty()) {
                    item(key = "header_out_of_stock") {
                        AlertSectionHeader(
                            title = stringResource(R.string.notifications_section_out_of_stock, productosAgotados.size),
                            icon = Icons.Filled.ErrorOutline,
                            color = StockEmpty
                        )
                    }
                    items(productosAgotados, key = { "out_${it.producto.id_producto}" }) { item ->
                        OutlinedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToProductDetail(item.producto.id_producto) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProductThumbnail(
                                    imageUrl = item.producto.imagen_url,
                                    nombre = item.producto.nombre,
                                    size = 42.dp,
                                    shape = RoundedCornerShape(10.dp),
                                    backgroundColor = StockEmptyBg,
                                    iconColor = StockEmpty
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.producto.nombre,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.producto.categoria,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = StockEmptyBg
                                ) {
                                    Text(
                                        text = stringResource(R.string.stock_out_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = StockEmpty,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Sección 2: Stock Bajo
                if (productosBajoStock.isNotEmpty()) {
                    item(key = "header_low_stock") {
                        if (productosAgotados.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        AlertSectionHeader(
                            title = stringResource(R.string.notifications_section_low_stock, productosBajoStock.size),
                            icon = Icons.Filled.WarningAmber,
                            color = StockLow
                        )
                    }
                    items(productosBajoStock, key = { "low_${it.producto.id_producto}" }) { item ->
                        OutlinedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToProductDetail(item.producto.id_producto) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProductThumbnail(
                                    imageUrl = item.producto.imagen_url,
                                    nombre = item.producto.nombre,
                                    size = 42.dp,
                                    shape = RoundedCornerShape(10.dp),
                                    backgroundColor = StockLowBg,
                                    iconColor = StockLow
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.producto.nombre,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.producto.categoria,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = StockLowBg
                                ) {
                                    Text(
                                        text = stringResource(R.string.uds_format, item.stockTotal),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = StockLow,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Sección 3: Lotes Próximos a Vencer
                if (lotesPorVencer.isNotEmpty()) {
                    item(key = "header_expiring_lotes") {
                        if (productosAgotados.isNotEmpty() || productosBajoStock.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        AlertSectionHeader(
                            title = stringResource(R.string.notifications_section_expiring_lotes, lotesPorVencer.size),
                            icon = Icons.Filled.HourglassBottom,
                            color = AmberTertiaryLight
                        )
                    }
                    items(lotesPorVencer, key = { "lote_${it.lote.id_lote}" }) { item ->
                        val venc = item.lote.fecha_vencimiento ?: now
                        val isExpired = venc < now
                        val statusText = when {
                            isExpired -> {
                                val daysAgo = TimeUnit.MILLISECONDS.toDays(now - venc).coerceAtLeast(1)
                                stringResource(R.string.lote_expired_days, daysAgo)
                            }
                            else -> {
                                val daysLeft = TimeUnit.MILLISECONDS.toDays(venc - now)
                                if (daysLeft == 0L) {
                                    stringResource(R.string.notifications_lote_expires_today)
                                } else {
                                    stringResource(R.string.lote_expires_in_days, daysLeft)
                                }
                            }
                        }
                        val statusColor = if (isExpired) StockEmpty else StockLow
                        val statusBg = if (isExpired) StockEmptyBg else StockLowBg

                        OutlinedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToLoteDetail(item.lote.id_lote) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(statusBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isExpired) Icons.Filled.Warning else Icons.Filled.Event,
                                        contentDescription = null,
                                        tint = statusColor,
                                        modifier = Modifier.size(22.dp)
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
                                        text = stringResource(R.string.uds_format, item.lote.cantidad_actual),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = statusBg
                                ) {
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun AlertSectionHeader(
    title: String,
    icon: ImageVector,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}
