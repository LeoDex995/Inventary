package com.example.inventary.ui.expenses

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.inventary.data.entity.Gasto
import com.example.inventary.data.entity.ProductoConStock
import com.example.inventary.ui.util.AppCurrencyFormatter
import com.example.inventary.ui.util.LocalCurrency
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(
    viewModel: ExpensesViewModel,
    onOpenDrawer: () -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToScanner: () -> Unit,
    scannedBarcode: String? = null,
    onClearScannedBarcode: () -> Unit = {},
    canModifyStock: Boolean = true,
    userRole: String = "MIEMBRO"
) {
    val titulo by viewModel.tituloGasto.collectAsStateWithLifecycle()
    val monto by viewModel.montoGasto.collectAsStateWithLifecycle()
    val descripcion by viewModel.descripcionGasto.collectAsStateWithLifecycle()
    val isSubmittingGasto by viewModel.isSubmittingGasto.collectAsStateWithLifecycle()
    val gastosDelDia by viewModel.gastosDelDia.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val currentCurrency = LocalCurrency.current
    val currencyFormat = remember(currentCurrency) { AppCurrencyFormatter(currentCurrency) }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0: Registrar Gasto, 1: Merma
    var gastoToDelete by remember { mutableStateOf<Gasto?>(null) }

    // Manejo de código de barras recibido del escáner en la pestaña de Merma
    LaunchedEffect(scannedBarcode) {
        if (!scannedBarcode.isNullOrBlank()) {
            if (selectedTab == 1) {
                viewModel.selectByBarcode(scannedBarcode) { success, message ->
                    scope.launch {
                        snackbarHostState.showSnackbar(message)
                    }
                }
            }
            onClearScannedBarcode()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Gastos y Mermas",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when (selectedTab) {
                                0 -> "Egresos y Gastos Operativos"
                                else -> "Control de Mermas y Bajas"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = "Menú")
                    }
                },
                actions = {
                    if (selectedTab == 1 && canModifyStock) {
                        IconButton(onClick = onNavigateToScanner) {
                            Icon(
                                Icons.Filled.QrCodeScanner,
                                contentDescription = "Escanear Producto para Merma",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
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
                .fillMaxSize()
                .padding(padding)
        ) {
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.AutoMirrored.Filled.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Registrar Gasto")
                            if (gastosDelDia.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ) {
                                    Text("${gastosDelDia.size}")
                                }
                            }
                        }
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.RemoveShoppingCart,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Merma")
                        }
                    }
                )
            }

            if (selectedTab == 0) {
                // TAB 0: REGISTRAR GASTO
                GastosTabContent(
                    titulo = titulo,
                    onTituloChange = { viewModel.tituloGasto.value = it },
                    monto = monto,
                    onMontoChange = { viewModel.montoGasto.value = it },
                    descripcion = descripcion,
                    onDescripcionChange = { viewModel.descripcionGasto.value = it },
                    isSubmitting = isSubmittingGasto,
                    gastos = gastosDelDia,
                    canModify = canModifyStock,
                    canDelete = userRole.uppercase() in listOf("PROPIETARIO", "ADMIN"),
                    currencySimbolo = currentCurrency.simbolo,
                    currencyFormat = currencyFormat,
                    onGuardarGasto = {
                        viewModel.guardarGasto { success, msg ->
                            scope.launch {
                                snackbarHostState.showSnackbar(msg ?: "")
                            }
                        }
                    },
                    onRequestDelete = { gastoToDelete = it }
                )
            } else {
                // TAB 1: MERMA
                MermaTabSection(
                    viewModel = viewModel,
                    currencyFormat = currencyFormat,
                    onNavigateToScanner = onNavigateToScanner,
                    canModify = canModifyStock,
                    snackbarHostState = snackbarHostState
                )
            }
        }
    }

    // Modal de confirmación para eliminar gasto
    gastoToDelete?.let { gasto ->
        AlertDialog(
            onDismissRequest = { gastoToDelete = null },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("¿Eliminar Gasto?") },
            text = { Text("Se eliminará el gasto '${gasto.titulo}' por ${currencyFormat.format(gasto.monto)}. Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.eliminarGasto(gasto.id) { success, msg ->
                            scope.launch {
                                snackbarHostState.showSnackbar(msg ?: "")
                            }
                        }
                        gastoToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { gastoToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun GastosTabContent(
    titulo: String,
    onTituloChange: (String) -> Unit,
    monto: String,
    onMontoChange: (String) -> Unit,
    descripcion: String,
    onDescripcionChange: (String) -> Unit,
    isSubmitting: Boolean,
    gastos: List<Gasto>,
    canModify: Boolean,
    canDelete: Boolean,
    currencySimbolo: String,
    currencyFormat: AppCurrencyFormatter,
    onGuardarGasto: () -> Unit,
    onRequestDelete: (Gasto) -> Unit
) {
    val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val totalGastos = remember(gastos) { gastos.sumOf { it.monto } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!canModify) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Modo Visitante: Solo lectura. No tienes permisos para registrar o eliminar gastos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        } else {
            // Formulario de Registro
            item {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Nuevo Gasto Operativo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedTextField(
                            value = titulo,
                            onValueChange = onTituloChange,
                            label = { Text("Título del gasto *") },
                            placeholder = { Text("Ej. Alquiler, Servicios, Bolsas, Pasajes") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )

                        OutlinedTextField(
                            value = monto,
                            onValueChange = onMontoChange,
                            label = { Text("Precio / Monto *") },
                            placeholder = { Text("0.00") },
                            prefix = { Text("$currencySimbolo ") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )

                        OutlinedTextField(
                            value = descripcion,
                            onValueChange = { if (it.length <= 180) onDescripcionChange(it) },
                            label = { Text("Descripción breve (Opcional)") },
                            placeholder = { Text("Detalle adicional sobre este gasto...") },
                            maxLines = 3,
                            supportingText = {
                                Text(
                                    text = "${descripcion.length}/180",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.End
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )

                        Button(
                            onClick = onGuardarGasto,
                            enabled = titulo.isNotBlank() && (monto.replace(',', '.').toDoubleOrNull() ?: 0.0) > 0.0 && !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Filled.AddCircleOutline, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Guardar Gasto", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Encabezado de Gastos de Hoy
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Gastos de Hoy (${gastos.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (gastos.isNotEmpty()) {
                    Text(
                        text = "Total: ${currencyFormat.format(totalGastos)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        if (gastos.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "No hay gastos registrados hoy",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(gastos, key = { it.id }) { gasto ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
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
                                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.MoneyOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = gasto.titulo,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (!gasto.descripcion.isNullOrBlank()) {
                                Text(
                                    text = gasto.descripcion,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = timeFormat.format(Date(gasto.fecha_gasto)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }

                        Spacer(Modifier.width(8.dp))

                        Text(
                            text = "-${currencyFormat.format(gasto.monto)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.error
                        )

                        if (canDelete) {
                            IconButton(
                                onClick = { onRequestDelete(gasto) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Eliminar gasto",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MermaTabSection(
    viewModel: ExpensesViewModel,
    currencyFormat: AppCurrencyFormatter,
    onNavigateToScanner: () -> Unit,
    canModify: Boolean,
    snackbarHostState: SnackbarHostState
) {
    val selectedProduct by viewModel.mermaProductoSeleccionado.collectAsStateWithLifecycle()
    val cantidad by viewModel.mermaCantidad.collectAsStateWithLifecycle()
    val selectedLote by viewModel.mermaLoteSeleccionado.collectAsStateWithLifecycle()
    val motivo by viewModel.mermaMotivo.collectAsStateWithLifecycle()
    val availableLots by viewModel.mermaLotesDisponibles.collectAsStateWithLifecycle()
    val allProducts by viewModel.allProductsWithStock.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isProcessingMerma.collectAsStateWithLifecycle()

    var showProductPickerSheet by rememberSaveable { mutableStateOf(false) }
    var productSearchQuery by rememberSaveable { mutableStateOf("") }
    var expandedLoteMenu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val maxStock = selectedLote?.cantidad_actual ?: selectedProduct?.stockTotal ?: 0
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!canModify) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Modo Visitante: Solo lectura. No tienes permisos para registrar mermas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        if (selectedProduct == null) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.RemoveShoppingCart,
                                contentDescription = null,
                                modifier = Modifier.size(32.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Registro de Merma (Salida sin Venta)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Afecta el stock por vencimiento, rotura, pérdida o daño sin registrar venta ni alterar ingresos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (canModify) {
                            Spacer(modifier = Modifier.height(20.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = onNavigateToScanner,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Escanear")
                                }
                                Button(
                                    onClick = { showProductPickerSheet = true },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Buscar Producto")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val prod = selectedProduct!!

            // Tarjeta del Producto Seleccionado
            item {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = prod.producto.nombre,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${prod.producto.categoria} • Stock disponible: ${prod.stockTotal} uds",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.deseleccionarProductoMerma() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Quitar producto", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Selector de Lote Específico (Opcional)
            item {
                Text(
                    text = "Lote de Origen (Opcional)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedCard(
                        onClick = { if (canModify) expandedLoteMenu = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                if (selectedLote == null) {
                                    Text(
                                        text = "Automático (FEFO)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Deduce primero los lotes más próximos a vencer",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    val lote = selectedLote!!
                                    val vence = lote.fecha_vencimiento?.let { dateFormat.format(Date(it)) } ?: "Sin caducidad"
                                    Text(
                                        text = "Lote #${lote.id_lote}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Vence: $vence • Stock lote: ${lote.cantidad_actual} uds",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                        }
                    }

                    DropdownMenu(
                        expanded = expandedLoteMenu,
                        onDismissRequest = { expandedLoteMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text("Automático (FEFO)", fontWeight = FontWeight.Bold)
                                    Text("Orden por vencimiento más próximo", style = MaterialTheme.typography.labelSmall)
                                }
                            },
                            onClick = {
                                viewModel.setMermaLote(null)
                                expandedLoteMenu = false
                            }
                        )
                        HorizontalDivider()
                        availableLots.forEach { lote ->
                            val vence = lote.fecha_vencimiento?.let { dateFormat.format(Date(it)) } ?: "Sin caducidad"
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Lote #${lote.id_lote} (${lote.cantidad_actual} uds)", fontWeight = FontWeight.SemiBold)
                                        Text("Vence: $vence", style = MaterialTheme.typography.labelSmall)
                                    }
                                },
                                onClick = {
                                    viewModel.setMermaLote(lote)
                                    expandedLoteMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // Selector de Cantidad
            item {
                Text(
                    text = "Cantidad a Mermar",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FilledIconButton(
                        onClick = { viewModel.setMermaCantidad(cantidad - 1) },
                        enabled = canModify && cantidad > 1
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Menos")
                    }

                    OutlinedTextField(
                        value = cantidad.toString(),
                        onValueChange = { input ->
                            val parsed = input.toIntOrNull() ?: 1
                            viewModel.setMermaCantidad(parsed)
                        },
                        enabled = canModify,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(90.dp),
                        shape = RoundedCornerShape(10.dp)
                    )

                    FilledIconButton(
                        onClick = { viewModel.setMermaCantidad(cantidad + 1) },
                        enabled = canModify && cantidad < maxStock
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Más")
                    }

                    Text(
                        text = "Máx: $maxStock uds",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Motivo Obligatorio de la Merma con Chips
            item {
                Text(
                    text = "Motivo de la Merma *",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))

                val chips = listOf("Vencido", "Dañado", "Rotura", "Pérdida")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    chips.forEach { chip ->
                        FilterChip(
                            selected = motivo.equals(chip, ignoreCase = true),
                            onClick = { if (canModify) viewModel.setMermaMotivo(chip) },
                            label = { Text(chip) },
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = motivo,
                    onValueChange = { viewModel.setMermaMotivo(it) },
                    enabled = canModify,
                    placeholder = { Text("Escribe o selecciona el motivo de la merma...") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
            }

            // Botón Confirmar Merma
            item {
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        viewModel.registrarMerma { success, message ->
                            scope.launch {
                                snackbarHostState.showSnackbar(message ?: "")
                            }
                        }
                    },
                    enabled = canModify && motivo.isNotBlank() && cantidad in 1..maxStock && !isProcessing,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onError)
                    } else {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Registrar Merma ($cantidad uds)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Modal para seleccionar producto si se abre desde Merma
    if (showProductPickerSheet) {
        val filtered = remember(allProducts, productSearchQuery) {
            if (productSearchQuery.isBlank()) allProducts.filter { it.stockTotal > 0 }
            else allProducts.filter {
                it.stockTotal > 0 && (
                    it.producto.nombre.contains(productSearchQuery, ignoreCase = true) ||
                    it.producto.codigo_barras.contains(productSearchQuery, ignoreCase = true) ||
                    it.producto.categoria.contains(productSearchQuery, ignoreCase = true)
                )
            }
        }

        ModalBottomSheet(
            onDismissRequest = {
                showProductPickerSheet = false
                productSearchQuery = ""
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("Seleccionar Producto para Merma", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = productSearchQuery,
                    onValueChange = { productSearchQuery = it },
                    placeholder = { Text("Buscar por nombre o código...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.producto.id_producto }) { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.seleccionarProductoMerma(item)
                                    showProductPickerSheet = false
                                    productSearchQuery = ""
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.producto.nombre, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${item.producto.categoria} • Stock: ${item.stockTotal} uds",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
