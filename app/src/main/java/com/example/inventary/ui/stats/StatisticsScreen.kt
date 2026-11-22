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
import com.example.inventary.data.entity.Gasto
import com.example.inventary.data.entity.Venta
import com.example.inventary.ui.sales.components.VentaDetailDialog
import com.example.inventary.ui.theme.*
import com.example.inventary.ui.util.AppCurrencyFormatter
import com.example.inventary.ui.util.LocalCurrency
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

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0: Salidas, 1: Tickets, 2: Gastos
    var showStartDatePicker by rememberSaveable { mutableStateOf(false) }
    var showEndDatePicker by rememberSaveable { mutableStateOf(false) }
    var tempStartMillis by rememberSaveable { mutableLongStateOf(uiState.filter.startMillis) }

    if (showStartDatePicker) {
        if (uiState.filter.period == ReportPeriod.DAY) {
            val dayPickerState = rememberDatePickerState(
                initialSelectedDateMillis = uiState.filter.startMillis
            )
            DatePickerDialog(
                onDismissRequest = { showStartDatePicker = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val selected = dayPickerState.selectedDateMillis ?: uiState.filter.startMillis
                            viewModel.setSingleDay(selected)
                            showStartDatePicker = false
                        }
                    ) {
                        Text("Aceptar")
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
                        text = "Selecciona el Día del Reporte",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                    )
                    DatePicker(state = dayPickerState)
                }
            }
        } else if (uiState.filter.period == ReportPeriod.WEEK) {
            val anchorPickerState = rememberDatePickerState(
                initialSelectedDateMillis = uiState.filter.startMillis
            )
            DatePickerDialog(
                onDismissRequest = { showStartDatePicker = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            tempStartMillis = anchorPickerState.selectedDateMillis ?: uiState.filter.startMillis
                            showStartDatePicker = false
                            showEndDatePicker = true
                        }
                    ) {
                        Text("Siguiente (Completar Semana)")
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
                        text = "Paso 1: Selecciona un día ancla para la semana",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                    )
                    DatePicker(state = anchorPickerState)
                }
            }
        } else {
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
    }

    if (showEndDatePicker) {
        if (uiState.filter.period == ReportPeriod.WEEK) {
            val anchorDateStr = shortDateFormat.format(Date(tempStartMillis))
            val prevWeekStartStr = shortDateFormat.format(Date(tempStartMillis - 6 * 86400000L))
            val nextWeekEndStr = shortDateFormat.format(Date(tempStartMillis + 6 * 86400000L))

            AlertDialog(
                onDismissRequest = { showEndDatePicker = false },
                icon = { Icon(Icons.Filled.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                title = { Text("Paso 2: Completar Semana (7 días)") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Día ancla seleccionado: $anchorDateStr\nElige el rango de 7 días que deseas analizar:",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        OutlinedButton(
                            onClick = {
                                viewModel.setWeekRange(tempStartMillis - 6 * 86400000L, tempStartMillis)
                                showEndDatePicker = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Semana hacia atrás: $prevWeekStartStr al $anchorDateStr")
                        }
                        Button(
                            onClick = {
                                viewModel.setWeekRange(tempStartMillis, tempStartMillis + 6 * 86400000L)
                                showEndDatePicker = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Semana hacia adelante: $anchorDateStr al $nextWeekEndStr")
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { showEndDatePicker = false }) {
                        Text("Cancelar")
                    }
                }
            )
        } else {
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

            // 2. KPIs Financieros y Operativos
            item {
                val cantidadPerdidas = remember(uiState.salidasCombinadas) {
                    uiState.salidasCombinadas.count { it.tipo == TipoSalidaItem.MERMA || it.tipo == TipoSalidaItem.ELIMINACION_LOTE }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReportKpiCard(
                        title = "Ventas Totales",
                        value = currencyFormat.format(uiState.ingresosTotales),
                        subtitle = "${uiState.cantidadVentas} tickets emitidos",
                        icon = Icons.Filled.PointOfSale,
                        iconColor = MaterialTheme.colorScheme.primary,
                        iconBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    ReportKpiCard(
                        title = "Costo FEFO",
                        value = currencyFormat.format(uiState.costosTotales),
                        subtitle = "Costo de lo vendido",
                        icon = Icons.Filled.Inventory,
                        iconColor = AmberTertiaryLight,
                        iconBg = AmberTertiaryContainerLight.copy(alpha = 0.6f),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReportKpiCard(
                        title = "Unidades Salientes",
                        value = "${uiState.unidadesSalientesTotales} uds",
                        subtitle = "${uiState.unidadesVendidas} vend. · ${uiState.unidadesMermadas} merma · ${uiState.unidadesLotesEliminados} elim.",
                        icon = Icons.Filled.Outbox,
                        iconColor = TealSecondaryLight,
                        iconBg = TealSecondaryContainerLight.copy(alpha = 0.6f),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    ReportKpiCard(
                        title = "Gastos y Pérdidas",
                        value = currencyFormat.format(uiState.totalEgresosYPerdidas),
                        subtitle = "${uiState.cantidadGastos} gastos · $cantidadPerdidas pérd.",
                        icon = Icons.Filled.MoneyOff,
                        iconColor = MaterialTheme.colorScheme.error,
                        iconBg = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Tarjeta de Balance Neto
                val isPositiveBalance = uiState.balanceNetoReal >= 0.0
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isPositiveBalance) StockGoodBg
                                    else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPositiveBalance) Icons.AutoMirrored.Filled.TrendingUp else Icons.Filled.TrendingDown,
                                contentDescription = null,
                                tint = if (isPositiveBalance) StockGood else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Balance Neto Real",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = currencyFormat.format(uiState.balanceNetoReal),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isPositiveBalance) StockGood else MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = String.format(
                                    Locale.getDefault(),
                                    "Ganancia bruta: %s  •  Margen: %.1f%%",
                                    currencyFormat.format(uiState.gananciaBrutaVentas),
                                    uiState.margenPorcentaje
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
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

            // 4. Pestañas de Detalle (3 Pestañas: Salidas, Tickets, Gastos)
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
                            Text("Salidas (${uiState.salidasCombinadas.size})")
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text("Tickets (${uiState.ventasEnRango.size})")
                        }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = {
                            Text("Gastos (${uiState.gastosEnRango.size})")
                        }
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    // PESTAÑA 0: SALIDAS UNIFICADAS
                    if (uiState.salidasCombinadas.isEmpty()) {
                        item {
                            EmptyReportBox(
                                message = "No se registraron salidas de inventario en el periodo seleccionado."
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = uiState.salidasCombinadas,
                            key = { _, item -> item.id }
                        ) { index, item ->
                            SalidaReportCard(
                                item = item,
                                currencyFormat = currencyFormat,
                                dateTimeFormat = dateTimeFormat
                            )
                        }
                    }
                }
                1 -> {
                    // PESTAÑA 1: TICKETS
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
                2 -> {
                    // PESTAÑA 2: GASTOS
                    if (uiState.gastosEnRango.isEmpty()) {
                        item {
                            EmptyReportBox(
                                message = "No se registraron gastos operativos en este periodo."
                            )
                        }
                    } else {
                        item {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Total de Gastos Operativos:",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = currencyFormat.format(uiState.totalGastosOperativos),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        items(
                            items = uiState.gastosEnRango,
                            key = { it.id }
                        ) { gasto ->
                            GastoReportRow(
                                gasto = gasto,
                                currencyFormat = currencyFormat,
                                dateTimeFormat = dateTimeFormat
                            )
                        }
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SalidaReportCard(
    item: SalidaItem,
    currencyFormat: AppCurrencyFormatter,
    dateTimeFormat: SimpleDateFormat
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
            val (badgeLabel, badgeBg, badgeColor) = when (item.tipo) {
                TipoSalidaItem.VENTA -> Triple("Venta", TealSecondaryContainerLight.copy(alpha = 0.6f), TealSecondaryLight)
                TipoSalidaItem.MERMA -> Triple("Merma", AmberTertiaryContainerLight.copy(alpha = 0.6f), AmberTertiaryLight)
                TipoSalidaItem.ELIMINACION_LOTE -> Triple("Lote Elim.", MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f), MaterialTheme.colorScheme.error)
            }

            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (item.tipo) {
                        TipoSalidaItem.VENTA -> Icons.Filled.ShoppingCart
                        TipoSalidaItem.MERMA -> Icons.Filled.RemoveShoppingCart
                        TipoSalidaItem.ELIMINACION_LOTE -> Icons.Filled.DeleteSweep
                    },
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = badgeBg
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = item.titulo,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!item.subtitulo.isNullOrBlank()) {
                    Text(
                        text = item.subtitulo,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!item.motivo.isNullOrBlank()) {
                    Text(
                        text = "Motivo: ${item.motivo}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${item.unidades} uds",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (item.tipo == TipoSalidaItem.VENTA) {
                        "+${currencyFormat.format(item.montoOPerdida)}"
                    } else {
                        "-${currencyFormat.format(item.montoOPerdida)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (item.tipo == TipoSalidaItem.VENTA) StockGood else MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun GastoReportRow(
    gasto: Gasto,
    currencyFormat: AppCurrencyFormatter,
    dateTimeFormat: SimpleDateFormat
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.MoneyOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = gasto.titulo,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (!gasto.descripcion.isNullOrBlank()) {
                    Text(
                        text = gasto.descripcion,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = dateTimeFormat.format(Date(gasto.fecha_gasto)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "-${currencyFormat.format(gasto.monto)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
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
                val metodoLabel = when (venta.metodo_pago.uppercase()) {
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
                    text = "${dateTimeFormat.format(Date(venta.fecha_venta))} • Por: ${venta.nombre_vendedor.ifBlank { "Usuario" }}",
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
