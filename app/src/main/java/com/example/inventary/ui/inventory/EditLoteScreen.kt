package com.example.inventary.ui.inventory

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.inventary.R
import com.example.inventary.ui.util.LocalCurrency
import com.example.inventary.ui.util.formatMoney
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditLoteScreen(
    viewModel: InventoryViewModel,
    loteId: Long,
    onNavigateBack: () -> Unit
) {
    val lotes by viewModel.baseLotesConProducto.collectAsStateWithLifecycle()
    val loteConProducto = lotes.find { it.lote.id_lote == loteId }
    val operationError by viewModel.operationError.collectAsStateWithLifecycle()
    val canViewFinancialCosts by viewModel.canViewFinancialCosts.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clearError()
        }
    }

    var cantidad by rememberSaveable { mutableStateOf(loteConProducto?.lote?.cantidad_actual?.toString() ?: "") }
    var costoTotalLote by rememberSaveable { mutableStateOf(loteConProducto?.lote?.costo_total_lote?.toString() ?: "") }
    var motivo by rememberSaveable { mutableStateOf(loteConProducto?.lote?.motivo_ingreso ?: "") }
    var selectedFechaVencimiento by rememberSaveable { mutableStateOf<Long?>(loteConProducto?.lote?.fecha_vencimiento) }

    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = loteConProducto?.lote?.fecha_vencimiento ?: System.currentTimeMillis()
    )

    val currency = LocalCurrency.current
    val dateFormat = remember {
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    LaunchedEffect(loteConProducto) {
        if (loteConProducto != null && cantidad.isEmpty()) {
            cantidad = loteConProducto.lote.cantidad_actual.toString()
            costoTotalLote = loteConProducto.lote.costo_total_lote.toString()
            motivo = loteConProducto.lote.motivo_ingreso
            selectedFechaVencimiento = loteConProducto.lote.fecha_vencimiento
        }
    }

    val qty = cantidad.toIntOrNull() ?: 0
    val totalCost = costoTotalLote.toDoubleOrNull() ?: 0.0
    val initQty = loteConProducto?.lote?.cantidad_inicial ?: qty
    val unitCostCalculated = if (initQty > 0) totalCost / initQty else 0.0
    val valorEnStock = qty * unitCostCalculated

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    selectedFechaVencimiento = datePickerState.selectedDateMillis
                    showDatePicker = false
                }) {
                    Text(stringResource(R.string.accept))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.edit_lote_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_cd))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (operationError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = operationError ?: "",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.clearError() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.close_cd),
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = loteConProducto?.producto_nombre ?: "",
                onValueChange = {},
                label = { Text(stringResource(R.string.lote_associated_product)) },
                readOnly = true,
                modifier = Modifier.fillMaxWidth(),
                enabled = false,
                shape = RoundedCornerShape(12.dp),
                leadingIcon = { Icon(Icons.Filled.Inventory2, contentDescription = null) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = cantidad,
                    onValueChange = { cantidad = it },
                    label = { Text(stringResource(R.string.lote_current_qty_label)) },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = { Icon(Icons.Filled.Layers, contentDescription = null) }
                )

                if (canViewFinancialCosts) {
                    OutlinedTextField(
                        value = costoTotalLote,
                        onValueChange = { costoTotalLote = it },
                        label = { Text(stringResource(R.string.lote_total_cost_input, currency.simbolo)) },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = { Icon(Icons.Filled.Paid, contentDescription = null) }
                    )
                }
            }

            // Selector interactivo de Fecha de Vencimiento
            OutlinedCard(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.lote_exp_date),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = selectedFechaVencimiento?.let { dateFormat.format(Date(it)) } ?: stringResource(R.string.lote_no_expiry_short),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (selectedFechaVencimiento != null) {
                        IconButton(onClick = { selectedFechaVencimiento = null }) {
                            Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.remove_date_cd))
                        }
                    } else {
                        FilledTonalButton(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(stringResource(R.string.assign))
                        }
                    }
                }
            }

            OutlinedTextField(
                value = motivo,
                onValueChange = { motivo = it },
                label = { Text(stringResource(R.string.lote_reason_entry)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null) }
            )

            if (canViewFinancialCosts) {
                // Tarjeta de Valoración del Lote
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.lote_calc_unit_cost),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = stringResource(R.string.lote_calc_stock_sub, formatMoney(unitCostCalculated, currency), qty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = formatMoney(valorEnStock, currency),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            val preservedCost = if (canViewFinancialCosts) totalCost else (loteConProducto?.lote?.costo_total_lote ?: 0.0)
            Button(
                onClick = {
                    viewModel.updateLote(
                        idLote = loteId,
                        cantidadActual = qty,
                        costoTotalLote = preservedCost,
                        fechaVencimiento = selectedFechaVencimiento,
                        motivo = motivo,
                        onSuccess = onNavigateBack
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                enabled = qty > 0 && preservedCost >= 0.0
            ) {
                Icon(Icons.Filled.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.save_changes), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
