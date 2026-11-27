package com.example.inventary.ui.stats

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.TrendingDown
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.inventary.R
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
    val canViewFinancialCosts by viewModel.canViewFinancialCosts.collectAsStateWithLifecycle()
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
                        Text(stringResource(R.string.accept))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showStartDatePicker = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.stats_pick_day_title),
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
                        Text(stringResource(R.string.stats_next_week_btn))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showStartDatePicker = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.stats_step1_week),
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
                        Text(stringResource(R.string.stats_next_end_btn))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showStartDatePicker = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.stats_step1_start),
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
                title = { Text(stringResource(R.string.stats_step2_week_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = stringResource(R.string.stats_step2_week_desc, anchorDateStr),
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
                            Text(stringResource(R.string.stats_week_backward, prevWeekStartStr, anchorDateStr))
                        }
                        Button(
                            onClick = {
                                viewModel.setWeekRange(tempStartMillis, tempStartMillis + 6 * 86400000L)
                                showEndDatePicker = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(stringResource(R.string.stats_week_forward, anchorDateStr, nextWeekEndStr))
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { showEndDatePicker = false }) {
                        Text(stringResource(R.string.cancel))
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
                        Text(stringResource(R.string.stats_apply_range))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEndDatePicker = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.stats_step2_end),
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
                            text = stringResource(R.string.stats_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.stats_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_cd))
                    }
                },
                actions = {
                    IconButton(onClick = { showStartDatePicker = true }) {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = stringResource(R.string.stats_adjust_dates_cd),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.drawer_open_cd))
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
                                    text = stringResource(period.labelRes),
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
                            Icon(Icons.Filled.ChevronLeft, contentDescription = stringResource(R.string.stats_prev_period_cd))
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
                                text = stringResource(R.string.stats_tap_to_adjust),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(onClick = { viewModel.shiftPeriod(1) }) {
                            Icon(Icons.Filled.ChevronRight, contentDescription = stringResource(R.string.stats_next_period_cd))
                        }
                    }
                }
            }

            // 2. KPIs Financieros y Operativos
            item {
                val cantidadPerdidas = remember(uiState.salidasCombinadas) {
                    uiState.salidasCombinadas.count { it.tipo == TipoSalidaItem.MERMA || it.tipo == TipoSalidaItem.ELIMINACION_LOTE }
                }

                if (canViewFinancialCosts) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ReportKpiCard(
                            title = stringResource(R.string.stats_total_sales),
                            value = currencyFormat.format(uiState.ingresosTotales),
                            subtitle = stringResource(R.string.stats_tickets_issued, uiState.cantidadVentas),
                            icon = Icons.Filled.PointOfSale,
                            iconColor = MaterialTheme.colorScheme.primary,
                            iconBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        ReportKpiCard(
                            title = stringResource(R.string.stats_fefo_cost),
                            value = currencyFormat.format(uiState.costosTotales),
                            subtitle = stringResource(R.string.stats_cost_of_goods),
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
                            title = stringResource(R.string.stats_outgoing_units),
                            value = stringResource(R.string.uds_format, uiState.unidadesSalientesTotales),
                            subtitle = stringResource(
                                R.string.stats_outgoing_sub,
                                uiState.unidadesVendidas,
                                uiState.unidadesMermadas,
                                uiState.unidadesLotesEliminados
                            ),
                            icon = Icons.Filled.Outbox,
                            iconColor = TealSecondaryLight,
                            iconBg = TealSecondaryContainerLight.copy(alpha = 0.6f),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        ReportKpiCard(
                            title = stringResource(R.string.stats_expenses_losses),
                            value = currencyFormat.format(uiState.totalEgresosYPerdidas),
                            subtitle = stringResource(R.string.stats_expenses_losses_sub, uiState.cantidadGastos, cantidadPerdidas),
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
                                    imageVector = if (isPositiveBalance) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                    contentDescription = null,
                                    tint = if (isPositiveBalance) StockGood else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.stats_net_balance),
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
                                    text = stringResource(
                                        R.string.stats_gross_margin,
                                        currencyFormat.format(uiState.gananciaBrutaVentas),
                                        uiState.margenPorcentaje
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    // Vista operativa para VENDEDOR / VISITANTE (RBAC-01: sin costos ni márgenes)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ReportKpiCard(
                            title = stringResource(R.string.stats_total_sales),
                            value = currencyFormat.format(uiState.ingresosTotales),
                            subtitle = stringResource(R.string.stats_tickets_issued, uiState.cantidadVentas),
                            icon = Icons.Filled.PointOfSale,
                            iconColor = MaterialTheme.colorScheme.primary,
                            iconBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        ReportKpiCard(
                            title = stringResource(R.string.stats_outgoing_units),
                            value = stringResource(R.string.uds_format, uiState.unidadesSalientesTotales),
                            subtitle = stringResource(
                                R.string.stats_outgoing_sub,
                                uiState.unidadesVendidas,
                                uiState.unidadesMermadas,
                                uiState.unidadesLotesEliminados
                            ),
                            icon = Icons.Filled.Outbox,
                            iconColor = TealSecondaryLight,
                            iconBg = TealSecondaryContainerLight.copy(alpha = 0.6f),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }

            // 3. Desglose por Método de Pago (Interactivo / REP-03)
            if (uiState.ingresosPorMetodoPago.isNotEmpty()) {
                item {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.stats_payment_methods_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (uiState.selectedPaymentMethodFilter != null) {
                                    TextButton(
                                        onClick = { viewModel.clearPaymentMethodFilter() },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text(stringResource(R.string.stats_clear_filter), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "EFECTIVO" to R.string.pay_cash,
                                    "TARJETA" to R.string.pay_card,
                                    "TRANSFERENCIA" to R.string.pay_transfer_short,
                                    "BILLETERA_DIGITAL" to R.string.pay_wallet_short
                                ).forEach { (metodo, labelRes) ->
                                    val monto = uiState.ingresosPorMetodoPago[metodo] ?: 0.0
                                    val isSelected = uiState.selectedPaymentMethodFilter == metodo
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                val wasSelected = isSelected
                                                viewModel.togglePaymentMethodFilter(metodo)
                                                if (!wasSelected && selectedTab != 1) {
                                                    selectedTab = 1
                                                }
                                            },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = stringResource(labelRes),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = currencyFormat.format(monto),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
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
                            Text(stringResource(R.string.stats_tab_outputs, uiState.salidasCombinadas.size))
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text(stringResource(R.string.stats_tab_tickets, uiState.ventasFiltradas.size))
                        }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = {
                            Text(stringResource(R.string.stats_tab_expenses, uiState.gastosEnRango.size))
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
                                message = stringResource(R.string.stats_empty_outputs)
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = uiState.salidasCombinadas,
                            key = { _, item -> item.id }
                        ) { index, item ->
                            SalidaReportCard(
                                item = item,
                                canViewFinancialCosts = canViewFinancialCosts,
                                currencyFormat = currencyFormat,
                                dateTimeFormat = dateTimeFormat
                            )
                        }
                    }
                }
                1 -> {
                    // PESTAÑA 1: TICKETS
                    if (uiState.selectedPaymentMethodFilter != null) {
                        item {
                            val methodLabel = when (uiState.selectedPaymentMethodFilter) {
                                "EFECTIVO" -> stringResource(R.string.pay_cash)
                                "TARJETA" -> stringResource(R.string.pay_card)
                                "TRANSFERENCIA" -> stringResource(R.string.pay_transfer)
                                "BILLETERA_DIGITAL" -> stringResource(R.string.pay_wallet)
                                else -> uiState.selectedPaymentMethodFilter ?: ""
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.stats_filter_banner, methodLabel, uiState.ventasFiltradas.size),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    TextButton(
                                        onClick = { viewModel.clearPaymentMethodFilter() },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text(stringResource(R.string.stats_clear_filter))
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.ventasFiltradas.isEmpty()) {
                        item {
                            EmptyReportBox(
                                message = if (uiState.selectedPaymentMethodFilter != null)
                                    stringResource(R.string.stats_empty_tickets_filter)
                                else
                                    stringResource(R.string.stats_empty_tickets)
                            )
                        }
                    } else {
                        items(
                            items = uiState.ventasFiltradas,
                            key = { it.id_venta }
                        ) { venta ->
                            SaleReportTicketRow(
                                venta = venta,
                                canViewFinancialCosts = canViewFinancialCosts,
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
                                message = stringResource(R.string.stats_empty_expenses)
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
                                        text = stringResource(R.string.stats_total_expenses_label),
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
            canViewFinancialCosts = canViewFinancialCosts,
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
    canViewFinancialCosts: Boolean,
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
                TipoSalidaItem.VENTA -> Triple(stringResource(R.string.stats_badge_sale), TealSecondaryContainerLight.copy(alpha = 0.6f), TealSecondaryLight)
                TipoSalidaItem.MERMA -> Triple(stringResource(R.string.stats_badge_merma), AmberTertiaryContainerLight.copy(alpha = 0.6f), AmberTertiaryLight)
                TipoSalidaItem.ELIMINACION_LOTE -> Triple(stringResource(R.string.stats_badge_lot_deleted), MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f), MaterialTheme.colorScheme.error)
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
                        text = stringResource(R.string.lote_reason_prefix, item.motivo),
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
                    text = stringResource(R.string.uds_format, item.unidades),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                if (item.tipo == TipoSalidaItem.VENTA) {
                    Text(
                        text = "+${currencyFormat.format(item.montoOPerdida)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = StockGood
                    )
                } else if (canViewFinancialCosts) {
                    Text(
                        text = "-${currencyFormat.format(item.montoOPerdida)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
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
    canViewFinancialCosts: Boolean,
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
                    "EFECTIVO" -> stringResource(R.string.pay_cash)
                    "TARJETA" -> stringResource(R.string.pay_card)
                    "TRANSFERENCIA" -> stringResource(R.string.pay_transfer)
                    "BILLETERA_DIGITAL" -> stringResource(R.string.pay_wallet)
                    else -> venta.metodo_pago
                }
                Text(
                    text = stringResource(R.string.stats_sale_method_header, venta.numero_venta, metodoLabel),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(
                        R.string.pos_sale_date_seller,
                        dateTimeFormat.format(Date(venta.fecha_venta)),
                        venta.nombre_vendedor.ifBlank { stringResource(R.string.default_user) }
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!venta.notas.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.receipt_note, venta.notas),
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
                if (canViewFinancialCosts) {
                    Text(
                        text = stringResource(R.string.home_profit_badge, currencyFormat.format(ganancia)),
                        style = MaterialTheme.typography.labelSmall,
                        color = StockGood,
                        fontWeight = FontWeight.SemiBold
                    )
                }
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
