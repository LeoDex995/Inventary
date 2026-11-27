package com.example.inventary.ui.inventory

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.inventary.R
import com.example.inventary.ui.theme.*
import com.example.inventary.ui.util.LocalCurrency
import com.example.inventary.ui.util.formatMoney
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LotesScreen(
    viewModel: InventoryViewModel,
    onNavigateToAddLote: () -> Unit,
    onNavigateToLoteDetail: (Long) -> Unit,
    onOpenDrawer: () -> Unit
) {
    val lotes by viewModel.lotesConProducto.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQueryLotes.collectAsStateWithLifecycle()
    val activeFilter by viewModel.loteFilter.collectAsStateWithLifecycle()
    val baseList by viewModel.baseLotesConProducto.collectAsStateWithLifecycle()
    val canViewFinancialCosts by viewModel.canViewFinancialCosts.collectAsStateWithLifecycle()

    val currency = LocalCurrency.current
    val dateFormat = remember {
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
    }
    val now = System.currentTimeMillis()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.lotes_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.drawer_open_cd))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        floatingActionButton = {
            val canModifyStock by viewModel.canModifyStock.collectAsStateWithLifecycle()
            if (canModifyStock) {
                ExtendedFloatingActionButton(
                    onClick = onNavigateToAddLote,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.new_lote)) },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            // Buscador
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.searchQueryLotes.value = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                placeholder = { Text(stringResource(R.string.search_lotes_placeholder)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.searchQueryLotes.value = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            // Filtros rápidos por estado de lote / regla FEFO
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LoteStatusFilter.entries.forEach { filter ->
                    val thirtyDaysMillis = 30L * 24 * 60 * 60 * 1000
                    val count = when (filter) {
                        LoteStatusFilter.ALL -> baseList.size
                        LoteStatusFilter.AVAILABLE -> baseList.count { it.lote.cantidad_actual > 0 }
                        LoteStatusFilter.EXPIRING_SOON -> baseList.count {
                            val v = it.lote.fecha_vencimiento
                            v != null && v > now && v <= (now + thirtyDaysMillis) && it.lote.cantidad_actual > 0
                        }
                        LoteStatusFilter.EXPIRED -> baseList.count {
                            val v = it.lote.fecha_vencimiento
                            v != null && v <= now && it.lote.cantidad_actual > 0
                        }
                        LoteStatusFilter.EMPTY -> baseList.count { it.lote.cantidad_actual == 0 }
                    }
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { viewModel.loteFilter.value = filter },
                        label = { Text("${stringResource(filter.labelRes)} ($count)") },
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (lotes.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Layers,
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = if (searchQuery.isBlank()) stringResource(R.string.no_lotes_filter) else stringResource(R.string.no_matches),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (searchQuery.isBlank()) stringResource(R.string.no_lotes_filter_hint) else stringResource(R.string.try_another_search),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
                items(lotes, key = { it.lote.id_lote }) { item ->
                    val fechaAdq = dateFormat.format(Date(item.lote.fecha_adquisicion))
                    val isAvailable = item.lote.cantidad_actual > 0

                    // Lógica del Indicador FEFO (Caducidad)
                    val venc = item.lote.fecha_vencimiento
                    val (fefoBg, fefoColor, fefoLabel, fefoIcon) = when {
                        venc == null -> Tuple4(
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.onSurfaceVariant,
                            stringResource(R.string.lote_no_expiry),
                            Icons.Filled.AllInclusive
                        )
                        venc < now -> {
                            val daysAgo = TimeUnit.MILLISECONDS.toDays(now - venc)
                            Tuple4(StockEmptyBg, StockEmpty, stringResource(R.string.lote_expired_days, daysAgo), Icons.Filled.Warning)
                        }
                        venc <= (now + TimeUnit.DAYS.toMillis(15)) -> {
                            val daysLeft = TimeUnit.MILLISECONDS.toDays(venc - now).coerceAtLeast(0)
                            Tuple4(StockLowBg, StockLow, stringResource(R.string.lote_expires_in_days, daysLeft), Icons.Filled.HourglassBottom)
                        }
                        else -> {
                            Tuple4(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                MaterialTheme.colorScheme.primary,
                                stringResource(R.string.lote_expires_on, dateFormat.format(Date(venc))),
                                Icons.Filled.Event
                            )
                        }
                    }

                    ElevatedCard(
                        onClick = { onNavigateToLoteDetail(item.lote.id_lote) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Layers,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.producto_nombre,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = item.lote.motivo_ingreso,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isAvailable) StockGoodBg else StockEmptyBg)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (isAvailable) stringResource(R.string.uds_format, item.lote.cantidad_actual) else stringResource(R.string.stock_out_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAvailable) StockGood else StockEmpty
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Badge de Estado FEFO (Caducidad)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(fefoBg)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = fefoIcon,
                                    contentDescription = null,
                                    tint = fefoColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = fefoLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = fefoColor
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.lote_acquired_on, fechaAdq),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (canViewFinancialCosts) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = stringResource(R.string.lote_total_cost_row, formatMoney(item.lote.costo_total_lote, currency)),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = stringResource(R.string.unit_cost_suffix, formatMoney(item.lote.costo_unitario, currency)),
                                            style = MaterialTheme.typography.labelSmall,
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
    }
}

// Data holder auxiliar para los atributos visuales del indicador FEFO
data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
