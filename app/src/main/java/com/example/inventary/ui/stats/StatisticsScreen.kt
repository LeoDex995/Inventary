package com.example.inventary.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.inventary.data.dao.ReporteProductoSalida
import com.example.inventary.data.entity.Venta
import com.example.inventary.ui.sales.components.VentaDetailDialog
import com.example.inventary.ui.theme.*
import com.example.inventary.ui.util.AppCurrencyFormatter
import com.example.inventary.ui.util.LocalCurrency
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel,
    onOpenDrawer: () -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToHome: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedTicketDetails by viewModel.selectedTicketDetails.collectAsStateWithLifecycle()
    val currentCurrency = LocalCurrency.current
    val currencyFormat = remember(currentCurrency) { AppCurrencyFormatter(currentCurrency) }
    val shortDateFormat = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    val dateTimeFormat = remember { SimpleDateFormat("dd/MM/yyyy • hh:mm a", Locale.getDefault()) }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0: Salida de Productos, 1: Ventas / Tickets
    var showStartDatePicker by rememberSaveable { mutableStateOf(false) }
    var showEndDatePicker by rememberSaveable { mutableStateOf(false) }
    var tempStartMillis by rememberSaveable { mutableLongStateOf(uiState.filter.startMillis) }

    if (showStartDatePicker) {
        val startPickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.filter.startMillis
        )
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        tempStartMillis = startPickerState.selectedDateMillis ?: uiState.filter.startMillis
                        showStartDatePicker = false
                        showEndDatePicker = true
                    }
                ) {
                    Text("Siguiente (Fecha Fin)")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            Column {
                Text(
                    text = "Paso 1: Selecciona la Fecha de Inicio",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                )
                DatePicker(state = startPickerState)
            }
        }
    }

    if (showEndDatePicker) {
        val endPickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.filter.endMillis
        )
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val endMillis = endPickerState.selectedDateMillis ?: uiState.filter.endMillis
                        viewModel.setCustomDateRange(tempStartMillis, endMillis)
                        showEndDatePicker = false
                    }
                ) {
                    Text("Aplicar Rango")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            Column {
                Text(
                    text = "Paso 2: Selecciona la Fecha de Fin",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                )
                DatePicker(state = endPickerState)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Reporte de Ventas y Salidas",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Rendimiento por día, semana, mes o rango",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                    }
                },
                actions = {
                    IconButton(onClick = { showStartDatePicker = true }) {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = "Ajustar rango de fechas",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = "Abrir Menú")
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
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Selector de Periodo (Día, Semana, Mes, Rango)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportPeriod.entries.forEach { period ->
                        val isSelected = uiState.filter.period == period
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (period == ReportPeriod.CUSTOM) {
                                    showStartDatePicker = true
                                } else {
                                    viewModel.selectPeriod(period)
                                }
                            },
                            label = {
                                Text(
                                    text = period.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Barra de navegación temporal y ajuste de fechas
                OutlinedCard(
                    onClick = { showStartDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { viewModel.shiftPeriod(-1) }) {
                            Icon(Icons.Filled.ChevronLeft, contentDescription = "Periodo anterior")
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            val startStr = shortDateFormat.format(Date(uiState.filter.startMillis))
                            val endStr = shortDateFormat.format(Date(uiState.filter.endMillis))
                            val rangeText = if (startStr == endStr) startStr else "$startStr  –  $endStr"

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = rangeText,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "Toca para ajustar rango de fechas",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(onClick = { viewModel.shiftPeriod(1) }) {
                            Icon(Icons.Filled.ChevronRight, contentDescription = "Periodo siguiente")
                        }
                    }
                }
            }

            // 2. KPIs Financieros y de Salida de Mercancía
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReportKpiCard(
                        title = "Ventas Totales",
                        value = currencyFormat.format(uiState.ingresosTotales),
                        subtitle = "${uiState.cantidadVentas} tickets emitidos",
                        icon = Icons.Filled.PointOfSale,
                        iconColor = MaterialTheme.colorScheme.primary,
                        iconBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.weight(1f)
                    )
                    ReportKpiCard(
                        title = "Ganancia Neta",
                        value = currencyFormat.format(uiState.utilidadNeta),
                        subtitle = String.format(Locale.getDefault(), "Margen: %.1f%%", uiState.margenPorcentaje),
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        iconColor = StockGood,
                        iconBg = StockGoodBg,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReportKpiCard(
                        title = "Unidades Salientes",
                        value = "${uiState.totalUnidadesSalientes} uds",
                        subtitle = "${uiState.productosSalientes.size} productos distintos",
                        icon = Icons.Filled.Outbox,
                        iconColor = TealSecondaryLight,
                        iconBg = TealSecondaryContainerLight.copy(alpha = 0.6f),
                        modifier = Modifier.weight(1f)
                    )
                    ReportKpiCard(
                        title = "Costo FEFO",
                        value = currencyFormat.format(uiState.costosTotales),
                        subtitle = "Costo de lo vendido",
                        icon = Icons.Filled.Inventory,
                        iconColor = AmberTertiaryLight,
                        iconBg = AmberTertiaryContainerLight.copy(alpha = 0.6f),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 3. Desglose por Método de Pago (si hay ventas)
            if (uiState.ingresosPorMetodoPago.isNotEmpty()) {
                item {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Ingresos por Método de Pago",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "EFECTIVO" to "Efectivo",
                                    "TARJETA" to "Tarjeta",
                                    "TRANSFERENCIA" to "Transf.",
                                    "BILLETERA_DIGITAL" to "Billetera"
                                ).forEach { (metodo, label) ->
                                    val monto = uiState.ingresosPorMetodoPago[metodo] ?: 0.0
                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = currencyFormat.format(monto),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Pestañas de Detalle: Salida de Productos vs Tickets Emitidos
            item {
                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp))
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Text("Salida de Productos (${uiState.productosSalientes.size})")
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text("Tickets (${uiState.ventasEnRango.size})")
                        }
                    )
                }
            }

            if (selectedTab == 0) {
                if (uiState.productosSalientes.isEmpty()) {
                    item {
                        EmptyReportBox(
                            message = "No se registraron salidas de productos en las fechas seleccionadas."
                        )
                    }
                } else {
                    itemsIndexed(
                        items = uiState.productosSalientes,
                        key = { _, item -> item.id_producto }
                    ) { index, item ->
                        ProductOutputReportCard(
                            rank = index + 1,
                            item = item,
                            currencyFormat = currencyFormat
                        )
                    }
                }
            } else {
                if (uiState.ventasEnRango.isEmpty()) {
                    item {
                        EmptyReportBox(
                            message = "No hay tickets de venta registrados en este periodo."
                        )
                    }
                } else {
                    items(
                        items = uiState.ventasEnRango,
                        key = { it.id_venta }
                    ) { venta ->
                        SaleReportTicketRow(
                            venta = venta,
                            currencyFormat = currencyFormat,
                            dateTimeFormat = dateTimeFormat,
                            onClick = { viewModel.loadTicketDetails(venta) }
                        )
                    }
                }
            }
        }
    }

    selectedTicketDetails?.let { (venta, detalles) ->
        VentaDetailDialog(
            venta = venta,
            detalles = detalles,
            onDismiss = { viewModel.dismissTicketDetails() }
        )
    }
}

@Composable
private fun ReportKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    iconColor: Color,
    iconBg: Color,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(20.dp)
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
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProductOutputReportCard(
    rank: Int,
    item: ReporteProductoSalida,
    currencyFormat: AppCurrencyFormatter
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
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
                    text = buildString {
                        append(item.categoria)
                        if (item.codigo_barras.isNotBlank()) {
                            append(" • #${item.codigo_barras}")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = TealSecondaryContainerLight.copy(alpha = 0.6f)
                    ) {
                        Text(
                            text = "${item.unidades_vendidas} uds vendidas",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = TealSecondaryLight,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = StockGoodBg
                    ) {
                        Text(
                            text = "+${currencyFormat.format(item.ganancia_neta)} utilidad",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = StockGood,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = currencyFormat.format(item.ingresos_generados),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Costo: ${currencyFormat.format(item.costo_total)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SaleReportTicketRow(
    venta: Venta,
    currencyFormat: AppCurrencyFormatter,
    dateTimeFormat: SimpleDateFormat,
    onClick: () -> Unit
) {
    val ganancia = venta.total_venta - venta.costo_total
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val metodoLabel = when (venta.metodo_pago) {
                    "EFECTIVO" -> "Efectivo"
                    "TARJETA" -> "Tarjeta"
                    "TRANSFERENCIA" -> "Transferencia"
                    "BILLETERA_DIGITAL" -> "Billetera Digital"
                    else -> venta.metodo_pago
                }
                Text(
                    text = "Venta #${venta.numero_venta} • $metodoLabel",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = dateTimeFormat.format(Date(venta.fecha_venta)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!venta.notas.isNullOrBlank()) {
                    Text(
                        text = "Nota: ${venta.notas}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = currencyFormat.format(venta.total_venta),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "+${currencyFormat.format(ganancia)} gan.",
                    style = MaterialTheme.typography.labelSmall,
                    color = StockGood,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun EmptyReportBox(message: String) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.outline
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
