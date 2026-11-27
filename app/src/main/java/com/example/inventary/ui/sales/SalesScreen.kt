package com.example.inventary.ui.sales

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.inventary.R
import com.example.inventary.data.dao.DetalleVentaConProducto
import com.example.inventary.data.entity.ProductoConStock
import com.example.inventary.data.entity.Venta
import com.example.inventary.ui.components.ProductThumbnail
import com.example.inventary.ui.sales.components.VentaDetailDialog
import com.example.inventary.ui.theme.StockEmpty
import com.example.inventary.ui.theme.StockEmptyBg
import com.example.inventary.ui.theme.StockGood
import com.example.inventary.ui.theme.StockGoodBg
import com.example.inventary.ui.theme.StockLow
import com.example.inventary.ui.theme.StockLowBg
import com.example.inventary.ui.util.AppCurrencyFormatter
import com.example.inventary.ui.util.LocalCurrency
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(
    salesViewModel: SalesViewModel,
    onOpenDrawer: () -> Unit,
    onNavigateToScanner: () -> Unit,
    onNavigateToInventory: () -> Unit,
    scannedBarcode: String? = null,
    onClearScannedBarcode: () -> Unit = {},
    canModifyStock: Boolean = true,
    canViewFinancialCosts: Boolean = false
) {
    val cartItems by salesViewModel.cartItems.collectAsStateWithLifecycle()
    val validatedCartItems by salesViewModel.validatedCartItems.collectAsStateWithLifecycle()
    val hasStockConflict by salesViewModel.hasStockConflict.collectAsStateWithLifecycle()
    val otherSellersCartItems by salesViewModel.otherSellersCartItems.collectAsStateWithLifecycle()
    val totalArticulos by salesViewModel.totalArticulos.collectAsStateWithLifecycle()
    val totalImporte by salesViewModel.totalImporte.collectAsStateWithLifecycle()
    val availableProducts by salesViewModel.availableProducts.collectAsStateWithLifecycle()
    val salesHistory by salesViewModel.salesHistory.collectAsStateWithLifecycle()
    val isProcessing by salesViewModel.isProcessingSale.collectAsStateWithLifecycle()
    val successReceipt by salesViewModel.saleSuccessReceipt.collectAsStateWithLifecycle()
    val selectedHistoricalSale by salesViewModel.selectedHistoricalSaleDetails.collectAsStateWithLifecycle()
    val catalogQuery by salesViewModel.catalogSearchQuery.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentCurrency = LocalCurrency.current
    val currencyFormat = remember(currentCurrency) { AppCurrencyFormatter(currentCurrency) }

    var selectedTab by rememberSaveable { mutableIntStateOf(if (canModifyStock) 0 else 1) } // 0: Carrito, 1: Historial de Hoy
    var showCatalogSheet by rememberSaveable { mutableStateOf(false) }
    var showCheckoutDialog by rememberSaveable { mutableStateOf(false) }
    var showClearCartConfirm by rememberSaveable { mutableStateOf(false) }
    var serviceToPrompt by remember { mutableStateOf<ProductoConStock?>(null) }
    var serviceAmountInput by remember { mutableStateOf("") }

    LaunchedEffect(canModifyStock) {
        if (!canModifyStock && selectedTab != 1) {
            selectedTab = 1
        }
    }

    // Manejo de código de barras recibido del escáner
    LaunchedEffect(scannedBarcode) {
        if (!scannedBarcode.isNullOrBlank()) {
            val code = scannedBarcode.trim()
            salesViewModel.addByBarcode(code) { success, message ->
                scope.launch {
                    snackbarHostState.showSnackbar(
                        message = message,
                        duration = SnackbarDuration.Short
                    )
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
                            text = stringResource(R.string.pos_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when (selectedTab) {
                                0 -> stringResource(R.string.pos_cart_subtitle)
                                else -> stringResource(R.string.pos_history_subtitle)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.drawer_menu_cd))
                    }
                },
                actions = {
                    if (selectedTab == 0 && canModifyStock) {
                        IconButton(onClick = onNavigateToScanner) {
                            Icon(
                                Icons.Filled.QrCodeScanner,
                                contentDescription = stringResource(R.string.pos_scan_barcode_cd),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { showCatalogSheet = true }) {
                            Icon(
                                Icons.Filled.AddShoppingCart,
                                contentDescription = stringResource(R.string.products_catalog_title)
                            )
                        }
                        if (cartItems.isNotEmpty()) {
                            IconButton(onClick = { showClearCartConfirm = true }) {
                                Icon(
                                    Icons.Filled.DeleteSweep,
                                    contentDescription = stringResource(R.string.pos_clear_cart_cd),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        bottomBar = {
            if (canModifyStock && selectedTab == 0 && cartItems.isNotEmpty()) {
                Surface(
                    tonalElevation = 8.dp,
                    shadowElevation = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (totalArticulos == 1) stringResource(R.string.pos_items_singular, totalArticulos) else stringResource(R.string.pos_items_plural, totalArticulos),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = stringResource(R.string.pos_total_to_charge),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = currencyFormat.format(totalImporte),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (hasStockConflict) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.Warning,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.pos_insufficient_cart_stock),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    TextButton(
                                        onClick = { salesViewModel.adjustCartToAvailableStock() }
                                    ) {
                                        Text(
                                            stringResource(R.string.pos_adjust_btn),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { showCheckoutDialog = true },
                            enabled = !hasStockConflict && !isProcessing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(Icons.Filled.ShoppingCartCheckout, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (hasStockConflict) stringResource(R.string.pos_insufficient_stock_btn) else stringResource(R.string.pos_charge_btn, currencyFormat.format(totalImporte)),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Pestañas principales (Carrito vs Historial de Hoy)
            PrimaryTabRow(
                selectedTabIndex = if (canModifyStock) selectedTab else 0,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                if (canModifyStock) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.ShoppingCart,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.pos_tab_cart))
                                if (cartItems.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text("$totalArticulos")
                                    }
                                }
                            }
                        }
                    )
                }
                Tab(
                    selected = selectedTab == 1 || !canModifyStock,
                    onClick = { selectedTab = 1 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.AutoMirrored.Filled.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.pos_tab_history))
                            if (salesHistory.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ) {
                                    Text("${salesHistory.size}")
                                }
                            }
                        }
                    }
                )
            }

            if (canModifyStock && selectedTab == 0) {
                // TAB 0: CARRITO DE SALIDAS
                if (cartItems.isEmpty()) {
                    EmptyCartView(
                        onNavigateToScanner = onNavigateToScanner,
                        onOpenCatalog = { showCatalogSheet = true }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            // Barra de acciones rápidas
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onNavigateToScanner,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.QrCodeScanner,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.home_action_scan), style = MaterialTheme.typography.bodyMedium)
                                }
                                Button(
                                    onClick = { showCatalogSheet = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.pos_add_btn), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }

                        items(validatedCartItems, key = { it.cartItem.producto.id_producto }) { validatedItem ->
                            CartItemCard(
                                validatedItem = validatedItem,
                                otherSellersCount = otherSellersCartItems[validatedItem.cartItem.producto.supabase_id] ?: 0,
                                currencyFormat = currencyFormat,
                                onIncrement = {
                                    salesViewModel.updateQuantity(
                                        validatedItem.cartItem.producto.id_producto,
                                        validatedItem.cartItem.cantidad + 1
                                    )
                                },
                                onDecrement = {
                                    salesViewModel.updateQuantity(
                                        validatedItem.cartItem.producto.id_producto,
                                        validatedItem.cartItem.cantidad - 1
                                    )
                                },
                                onRemove = {
                                    salesViewModel.removeFromCart(validatedItem.cartItem.producto.id_producto)
                                }
                            )
                        }

                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
            } else {
                // TAB 1: HISTORIAL DE VENTAS DE HOY
                if (salesHistory.isEmpty()) {
                    EmptyHistoryView()
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(salesHistory, key = { it.id_venta }) { venta ->
                            SaleHistoryCard(
                                venta = venta,
                                currencyFormat = currencyFormat,
                                canViewFinancialCosts = canViewFinancialCosts,
                                onClick = { salesViewModel.loadHistoricalSaleDetails(venta) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal para vaciar carrito
    if (showClearCartConfirm) {
        AlertDialog(
            onDismissRequest = { showClearCartConfirm = false },
            icon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.pos_clear_cart_title)) },
            text = { Text(stringResource(R.string.pos_clear_cart_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        salesViewModel.clearCart()
                        showClearCartConfirm = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.pos_clear_cart_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCartConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Modal Catálogo Rápido
    if (showCatalogSheet) {
        CatalogModalSheet(
            products = availableProducts,
            cartItems = cartItems,
            otherSellersItems = otherSellersCartItems,
            searchQuery = catalogQuery,
            onSearchQueryChange = { salesViewModel.catalogSearchQuery.value = it },
            currencyFormat = currencyFormat,
            onDismiss = { showCatalogSheet = false },
            onProductSelected = { productoConStock ->
                if (productoConStock.producto.tipo_item == "SERVICIO" || productoConStock.producto.precio_venta == 0.0) {
                    serviceToPrompt = productoConStock
                    serviceAmountInput = if (productoConStock.producto.precio_venta > 0.0) productoConStock.producto.precio_venta.toString() else ""
                } else {
                    val added = salesViewModel.addToCart(
                        productoConStock.producto,
                        productoConStock.stockTotal,
                        1
                    )
                    if (added) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.pos_added_snackbar, productoConStock.producto.nombre)
                            )
                        }
                    }
                }
            },
            onNavigateToScanner = {
                showCatalogSheet = false
                onNavigateToScanner()
            }
        )
    }

    // Diálogo rápido para ingresar monto de servicio o ítem con precio variable
    serviceToPrompt?.let { prodConStock ->
        AlertDialog(
            onDismissRequest = { serviceToPrompt = null },
            icon = { Icon(Icons.Filled.DesignServices, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = {
                Text(
                    if (prodConStock.producto.tipo_item == "SERVICIO") stringResource(R.string.pos_service_amount_title)
                    else stringResource(R.string.pos_enter_price_title)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.pos_service_amount_desc, prodConStock.producto.nombre),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = serviceAmountInput,
                        onValueChange = { serviceAmountInput = it },
                        label = { Text(stringResource(R.string.pos_amount_price_label, currentCurrency.simbolo)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = { Icon(Icons.Filled.Paid, contentDescription = null) }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = serviceAmountInput.toDoubleOrNull()
                        if (parsed != null && parsed >= 0.0) {
                            salesViewModel.addToCart(
                                prodConStock.producto,
                                prodConStock.stockTotal,
                                1,
                                customPrice = parsed
                            )
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.pos_added_snackbar, prodConStock.producto.nombre)
                                )
                            }
                            serviceToPrompt = null
                        }
                    },
                    enabled = serviceAmountInput.toDoubleOrNull() != null && (serviceAmountInput.toDoubleOrNull() ?: 0.0) >= 0.0
                ) {
                    Text(stringResource(R.string.pos_add_to_cart))
                }
            },
            dismissButton = {
                TextButton(onClick = { serviceToPrompt = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Modal de Cobro / Checkout
    if (showCheckoutDialog) {
        CheckoutDialog(
            totalImporte = totalImporte,
            currencyFormat = currencyFormat,
            isProcessing = isProcessing,
            onDismiss = { if (!isProcessing) showCheckoutDialog = false },
            onConfirmCheckout = { metodoPago, montoRecibido, notas, descuento ->
                salesViewModel.processCheckout(
                    metodoPago = metodoPago,
                    montoRecibido = montoRecibido,
                    notas = notas,
                    descuento = descuento
                ) { success, errorMsg ->
                    if (success) {
                        showCheckoutDialog = false
                    } else if (errorMsg != null) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                message = errorMsg,
                                duration = SnackbarDuration.Long
                            )
                        }
                    }
                }
            }
        )
    }

    // Modal de Recibo Digital Exitoso
    successReceipt?.let { receipt ->
        ReceiptDialog(
            receipt = receipt,
            currencyFormat = currencyFormat,
            onDismiss = { salesViewModel.dismissReceipt() }
        )
    }

    // Modal de Detalle de Venta Histórica (Unificado v6.2)
    selectedHistoricalSale?.let { (venta, detalles) ->
        VentaDetailDialog(
            venta = venta,
            detalles = detalles,
            canViewFinancialCosts = canViewFinancialCosts,
            onDismiss = { salesViewModel.dismissHistoricalSaleDetails() }
        )
    }
}

// ==========================================
// COMPONENTES AUXILIARES
// ==========================================

@Composable
fun CartItemCard(
    validatedItem: ValidatedCartItem,
    currencyFormat: AppCurrencyFormatter,
    otherSellersCount: Int = 0,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onRemove: () -> Unit
) {
    val item = validatedItem.cartItem
    val isConflict = validatedItem.isOverStock

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isConflict) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        border = if (isConflict) BorderStroke(1.5.dp, MaterialTheme.colorScheme.error) else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Icono / Thumbnail del producto
                ProductThumbnail(
                    imageUrl = item.producto.imagen_url,
                    nombre = item.producto.nombre,
                    size = 46.dp,
                    shape = CircleShape,
                    showInitialFallback = true,
                    backgroundColor = if (isConflict) MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    iconColor = if (isConflict) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.producto.categoria,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                        if (item.producto.controlar_stock) {
                            Text(
                                text = stringResource(R.string.pos_stock_label, validatedItem.liveStockDisponible),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isConflict || item.cantidad >= validatedItem.liveStockDisponible) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                fontWeight = if (isConflict || item.cantidad >= validatedItem.liveStockDisponible) FontWeight.Bold else FontWeight.Normal
                            )
                        } else {
                            Text(
                                text = if (item.producto.tipo_item == "SERVICIO") stringResource(R.string.item_type_service) else stringResource(R.string.pos_no_stock_ctrl),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.pos_price_each, currencyFormat.format(item.precioUnitario)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Selector de cantidad y Subtotal
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = currencyFormat.format(item.subtotal),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isConflict) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                    ) {
                        IconButton(
                            onClick = onDecrement,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (item.cantidad == 1) Icons.Filled.Delete else Icons.Filled.Remove,
                                contentDescription = stringResource(R.string.pos_decrease_cd),
                                modifier = Modifier.size(16.dp),
                                tint = if (item.cantidad == 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Text(
                            text = "${item.cantidad}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )

                        val canIncrement = !item.producto.controlar_stock || item.cantidad < validatedItem.liveStockDisponible
                        IconButton(
                            onClick = onIncrement,
                            enabled = canIncrement,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.pos_increase_cd),
                                modifier = Modifier.size(16.dp),
                                tint = if (canIncrement) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            }

            // Badges informativos de concurrencia y conflicto
            if (isConflict) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Warning,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.pos_exceeds_stock, validatedItem.liveStockDisponible),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else if (otherSellersCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.ShoppingCart,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.pos_other_seller_cart, otherSellersCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyCartView(
    onNavigateToScanner: () -> Unit,
    onOpenCatalog: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.ShoppingCartCheckout,
                contentDescription = null,
                modifier = Modifier.size(52.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.pos_empty_cart_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.pos_empty_cart_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(28.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onNavigateToScanner,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.pos_scan_code_btn))
            }
            Button(
                onClick = onOpenCatalog,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Filled.Inventory2, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.pos_view_catalog_btn))
            }
        }
    }
}

@Composable
fun EmptyHistoryView() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.outline
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.pos_empty_history_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.pos_empty_history_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun SaleHistoryCard(
    venta: Venta,
    currencyFormat: AppCurrencyFormatter,
    canViewFinancialCosts: Boolean = false,
    onClick: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy • hh:mm a", Locale.getDefault()) }
    val gananciaEstimada = venta.total_venta - venta.costo_total

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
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
                    .background(
                        when (venta.metodo_pago) {
                            "EFECTIVO" -> StockGoodBg
                            "TARJETA" -> MaterialTheme.colorScheme.primaryContainer
                            "BILLETERA_DIGITAL" -> MaterialTheme.colorScheme.tertiaryContainer
                            else -> MaterialTheme.colorScheme.secondaryContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (venta.metodo_pago) {
                        "EFECTIVO" -> Icons.Filled.Payments
                        "TARJETA" -> Icons.Filled.CreditCard
                        "BILLETERA_DIGITAL" -> Icons.Filled.QrCode2
                        else -> Icons.Filled.AccountBalance
                    },
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = when (venta.metodo_pago) {
                        "EFECTIVO" -> StockGood
                        "TARJETA" -> MaterialTheme.colorScheme.primary
                        "BILLETERA_DIGITAL" -> MaterialTheme.colorScheme.onTertiaryContainer
                        else -> MaterialTheme.colorScheme.secondary
                    }
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.pos_sale_number, venta.numero_venta),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(
                        R.string.pos_sale_date_seller,
                        dateFormat.format(Date(venta.fecha_venta)),
                        venta.nombre_vendedor.ifBlank { stringResource(R.string.default_user) }
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Text(
                            text = when (venta.metodo_pago.uppercase()) {
                                "BILLETERA_DIGITAL" -> stringResource(R.string.pay_wallet)
                                "EFECTIVO" -> stringResource(R.string.pay_cash)
                                "TARJETA" -> stringResource(R.string.pay_card)
                                "TRANSFERENCIA" -> stringResource(R.string.pay_transfer)
                                else -> venta.metodo_pago
                            },
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (canViewFinancialCosts && gananciaEstimada > 0) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = StockGoodBg
                        ) {
                            Text(
                                text = stringResource(R.string.pos_profit_badge, currencyFormat.format(gananciaEstimada)),
                                style = MaterialTheme.typography.labelSmall,
                                color = StockGood,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = currencyFormat.format(venta.total_venta),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

// ==========================================
// MODAL DE CATÁLOGO RÁPIDO
// ==========================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogModalSheet(
    products: List<ProductoConStock>,
    cartItems: List<CartItem>,
    otherSellersItems: Map<String, Int> = emptyMap(),
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    currencyFormat: AppCurrencyFormatter,
    onDismiss: () -> Unit,
    onProductSelected: (ProductoConStock) -> Unit,
    onNavigateToScanner: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.products_catalog_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onNavigateToScanner) {
                    Icon(
                        Icons.Filled.QrCodeScanner,
                        contentDescription = stringResource(R.string.home_action_scan),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.search_products_placeholder)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.clear))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            val availableOnly = products.filter { !it.producto.controlar_stock || it.stockTotal > 0 }

            if (availableOnly.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) stringResource(R.string.pos_no_available_items) else stringResource(R.string.pos_no_results_for, searchQuery),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(availableOnly, key = { it.producto.id_producto }) { item ->
                        val inCart = cartItems.find { it.producto.id_producto == item.producto.id_producto }
                        val currentQtyInCart = inCart?.cantidad ?: 0
                        val isFullyInCart = if (item.producto.controlar_stock) currentQtyInCart >= item.stockTotal else false
                        val otherQtyInCart = otherSellersItems[item.producto.supabase_id] ?: 0

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isFullyInCart) {
                                    onProductSelected(item)
                                }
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
                                    size = 44.dp,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.producto.nombre,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.producto.categoria,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (item.producto.tipo_item == "SERVICIO") {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = MaterialTheme.colorScheme.tertiaryContainer
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.item_type_service),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else if (!item.producto.controlar_stock) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.item_no_stock_short),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = stringResource(R.string.pos_stock_label, item.stockTotal),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (item.stockTotal <= 5) StockLow else StockGood,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        if (currentQtyInCart > 0) {
                                            Badge(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                                                Text(stringResource(R.string.pos_in_cart_badge, currentQtyInCart))
                                            }
                                        }
                                        if (otherQtyInCart > 0) {
                                            Badge(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                                                Text(stringResource(R.string.pos_others_badge, otherQtyInCart))
                                            }
                                        }
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = currencyFormat.format(item.producto.precio_venta),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    IconButton(
                                        onClick = { onProductSelected(item) },
                                        enabled = !isFullyInCart,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.AddCircle,
                                            contentDescription = stringResource(R.string.pos_add_btn),
                                            tint = if (isFullyInCart) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary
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

// ==========================================
// MODAL DE COBRO / FINALIZAR VENTA (CON DESCUENTO)
// ==========================================

@Composable
fun CheckoutDialog(
    totalImporte: Double,
    currencyFormat: AppCurrencyFormatter,
    isProcessing: Boolean,
    onDismiss: () -> Unit,
    onConfirmCheckout: (metodoPago: String, montoRecibido: Double?, notas: String?, descuento: Double) -> Unit
) {
    var metodoPago by rememberSaveable { mutableStateOf("EFECTIVO") }
    var montoRecibidoStr by rememberSaveable { mutableStateOf("") }
    var descuentoStr by rememberSaveable { mutableStateOf("") }
    var notas by rememberSaveable { mutableStateOf("") }

    val descuento = (descuentoStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val totalCobrar = (totalImporte - descuento).coerceAtLeast(0.0)
    val montoRecibido = montoRecibidoStr.toDoubleOrNull()
    val cambio = if (montoRecibido != null && montoRecibido >= totalCobrar) {
        montoRecibido - totalCobrar
    } else 0.0

    val esDescuentoValido = descuento <= totalImporte
    val esValido = esDescuentoValido && when (metodoPago) {
        "EFECTIVO" -> montoRecibido != null && montoRecibido >= totalCobrar
        else -> true
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.pos_checkout_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Tarjeta de Total a Pagar y Descuento
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (descuento > 0.0) {
                            Text(
                                text = stringResource(
                                    R.string.pos_subtotal_discount_summary,
                                    currencyFormat.format(totalImporte),
                                    currencyFormat.format(descuento)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                        }
                        Text(
                            text = stringResource(R.string.pos_total_upper),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = currencyFormat.format(totalCobrar),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Selector de Método de Pago
                Text(
                    text = stringResource(R.string.pos_payment_method),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = metodoPago == "EFECTIVO",
                            onClick = { metodoPago = "EFECTIVO" },
                            label = { Text(stringResource(R.string.pay_cash)) },
                            leadingIcon = { Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = metodoPago == "TARJETA",
                            onClick = { metodoPago = "TARJETA" },
                            label = { Text(stringResource(R.string.pay_card)) },
                            leadingIcon = { Icon(Icons.Filled.CreditCard, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = metodoPago == "TRANSFERENCIA",
                            onClick = { metodoPago = "TRANSFERENCIA" },
                            label = { Text(stringResource(R.string.pay_transfer_short)) },
                            leadingIcon = { Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = metodoPago == "BILLETERA_DIGITAL",
                            onClick = { metodoPago = "BILLETERA_DIGITAL" },
                            label = { Text(stringResource(R.string.pay_wallet_short)) },
                            leadingIcon = { Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Cálculo de Efectivo y Cambio
                if (metodoPago == "EFECTIVO") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = montoRecibidoStr,
                            onValueChange = { montoRecibidoStr = it.replace(',', '.') },
                            label = { Text(stringResource(R.string.pos_amount_received_label)) },
                            placeholder = { Text("0.00") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )

                        // Botones de monto rápido
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { montoRecibidoStr = totalCobrar.toString() },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                Text(stringResource(R.string.pos_exact_btn), style = MaterialTheme.typography.labelSmall)
                            }
                            val nextTen = kotlin.math.ceil(totalCobrar / 10.0) * 10.0
                            if (nextTen > totalCobrar) {
                                FilledTonalButton(
                                    onClick = { montoRecibidoStr = nextTen.toString() },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                                ) {
                                    Text(currencyFormat.format(nextTen), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        // Indicador de cambio
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (cambio >= 0 && montoRecibido != null && montoRecibido >= totalCobrar) StockGoodBg else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.pos_change_label),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = currencyFormat.format(cambio),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (cambio >= 0 && montoRecibido != null && montoRecibido >= totalCobrar) StockGood else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Descuento en POS (Ubicado inmediatamente encima de Notas de venta)
                OutlinedTextField(
                    value = descuentoStr,
                    onValueChange = { input ->
                        val clean = input.replace(',', '.')
                        if (clean.isBlank() || clean.toDoubleOrNull() != null) {
                            descuentoStr = clean
                        }
                    },
                    label = { Text(stringResource(R.string.pos_discount_label, currencyFormat.currency.simbolo)) },
                    placeholder = { Text("0.00") },
                    prefix = { Text("${currencyFormat.currency.simbolo} ") },
                    isError = !esDescuentoValido,
                    supportingText = {
                        if (!esDescuentoValido) {
                            Text(
                                stringResource(R.string.pos_discount_error, currencyFormat.format(totalImporte)),
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            Text(stringResource(R.string.pos_discount_support))
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                // Notas opcionales
                OutlinedTextField(
                    value = notas,
                    onValueChange = { notas = it },
                    label = { Text(stringResource(R.string.pos_notes_label)) },
                    placeholder = { Text(stringResource(R.string.pos_notes_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmCheckout(metodoPago, montoRecibido, notas, descuento) },
                enabled = esValido && !isProcessing,
                shape = RoundedCornerShape(10.dp)
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.pos_processing))
                } else {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.pos_confirm_charge))
                }
            }
        },
        dismissButton = {
            if (!isProcessing) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    )
}



// ==========================================
// MODAL DE RECIBO DIGITAL
// ==========================================

@Composable
fun ReceiptDialog(
    receipt: VentaReceipt,
    currencyFormat: AppCurrencyFormatter,
    onDismiss: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy • hh:mm a", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(StockGoodBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = StockGood
                )
            }
        },
        title = {
            Text(
                text = stringResource(R.string.receipt_completed_title),
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.receipt_ticket_number, receipt.numeroVenta),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = dateFormat.format(Date(receipt.fecha)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(
                        R.string.receipt_attended_by,
                        receipt.nombreVendedor.ifBlank { stringResource(R.string.default_user) }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                // Lista de productos del ticket
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(receipt.items) { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.productoNombre,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${item.cantidad} x ${currencyFormat.format(item.precioUnitario)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = currencyFormat.format(item.subtotal),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.receipt_total_charged), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = currencyFormat.format(receipt.totalVenta),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (receipt.metodoPago == "EFECTIVO" && receipt.montoRecibido != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.receipt_cash_received), style = MaterialTheme.typography.bodySmall)
                        Text(currencyFormat.format(receipt.montoRecibido), style = MaterialTheme.typography.bodySmall)
                    }
                    receipt.cambio?.let { cambio ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(stringResource(R.string.receipt_change_given), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = StockGood)
                            Text(currencyFormat.format(cambio), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = StockGood)
                        }
                    }
                }

                receipt.notas?.let {
                    Text(
                        text = stringResource(R.string.receipt_note, it),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(stringResource(R.string.receipt_done_btn))
            }
        }
    )
}
