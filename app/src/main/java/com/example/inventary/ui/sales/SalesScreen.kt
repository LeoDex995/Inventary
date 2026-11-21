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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.inventary.data.dao.DetalleVentaConProducto
import com.example.inventary.data.entity.ProductoConStock
import com.example.inventary.data.entity.Venta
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
import java.text.NumberFormat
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
    canModifyStock: Boolean = true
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
    val scope = rememberCoroutineScope()
    val currentCurrency = LocalCurrency.current
    val currencyFormat = remember(currentCurrency) { AppCurrencyFormatter(currentCurrency) }

    var selectedTab by rememberSaveable { mutableIntStateOf(if (canModifyStock) 0 else 2) } // 0: Carrito, 1: Merma, 2: Historial
    var showCatalogSheet by rememberSaveable { mutableStateOf(false) }
    var showCheckoutDialog by rememberSaveable { mutableStateOf(false) }
    var showClearCartConfirm by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(canModifyStock) {
        if (!canModifyStock && selectedTab != 2) {
            selectedTab = 2
        }
    }

    // Manejo de código de barras recibido del escáner
    LaunchedEffect(scannedBarcode) {
        if (!scannedBarcode.isNullOrBlank()) {
            val code = scannedBarcode.trim()
            if (selectedTab == 1) {
                val found = salesViewModel.allProductsWithStock.value.find {
                    it.producto.codigo_barras.trim().equals(code, ignoreCase = true)
                }
                if (found != null) {
                    salesViewModel.seleccionarProductoMerma(found)
                    scope.launch {
                        snackbarHostState.showSnackbar("Seleccionado para merma: ${found.producto.nombre}")
                    }
                } else {
                    scope.launch {
                        snackbarHostState.showSnackbar("No se encontró producto con código '$code'")
                    }
                }
            } else {
                salesViewModel.addByBarcode(code) { success, message ->
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            message = message,
                            duration = SnackbarDuration.Short
                        )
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
                            text = "Punto de Venta (POS)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when (selectedTab) {
                                0 -> "Carrito de Salidas"
                                1 -> "Control de Mermas"
                                else -> "Historial de Ventas"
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
                    if (selectedTab == 0 && canModifyStock) {
                        IconButton(onClick = onNavigateToScanner) {
                            Icon(
                                Icons.Filled.QrCodeScanner,
                                contentDescription = "Escanear Código de Barras",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { showCatalogSheet = true }) {
                            Icon(
                                Icons.Filled.AddShoppingCart,
                                contentDescription = "Catálogo de Productos"
                            )
                        }
                        if (cartItems.isNotEmpty()) {
                            IconButton(onClick = { showClearCartConfirm = true }) {
                                Icon(
                                    Icons.Filled.DeleteSweep,
                                    contentDescription = "Vaciar Carrito",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    } else if (selectedTab == 1 && canModifyStock) {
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
                                    text = "$totalArticulos artículo${if (totalArticulos != 1) "s" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Total a Cobrar:",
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
                                            text = "Stock insuficiente en el carrito",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    TextButton(
                                        onClick = { salesViewModel.adjustCartToAvailableStock() }
                                    ) {
                                        Text(
                                            "Ajustar",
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
                                text = if (hasStockConflict) "Stock Insuficiente" else "Cobrar  •  ${currencyFormat.format(totalImporte)}",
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
            // Pestañas principales (Carrito vs Merma vs Historial)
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
                                Text("Carrito")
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
                Tab(
                    selected = selectedTab == 2 || !canModifyStock,
                    onClick = { selectedTab = 2 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.AutoMirrored.Filled.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Historial")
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
                // TAB 1: CARRITO DE SALIDAS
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
                                    Text("Escanear", style = MaterialTheme.typography.bodyMedium)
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
                                    Text("Añadir", style = MaterialTheme.typography.bodyMedium)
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
            } else if (canModifyStock && selectedTab == 1) {
                // TAB 2: MERMA (1 PRODUCTO A LA VEZ + LOTE OPCIONAL / FEFO)
                MermaTabContent(
                    salesViewModel = salesViewModel,
                    availableProducts = availableProducts,
                    currencyFormat = currencyFormat,
                    onNavigateToScanner = onNavigateToScanner,
                    snackbarHostState = snackbarHostState
                )
            } else {
                // TAB 3: HISTORIAL DE VENTAS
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
            title = { Text("¿Vaciar Carrito?") },
            text = { Text("Se eliminarán todos los artículos agregados al carrito de ventas actual.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        salesViewModel.clearCart()
                        showClearCartConfirm = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Vaciar Carrito")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCartConfirm = false }) {
                    Text("Cancelar")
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
                val added = salesViewModel.addToCart(
                    productoConStock.producto,
                    productoConStock.stockTotal,
                    1
                )
                if (added) {
                    scope.launch {
                        snackbarHostState.showSnackbar("Añadido: ${productoConStock.producto.nombre}")
                    }
                }
            },
            onNavigateToScanner = {
                showCatalogSheet = false
                onNavigateToScanner()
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
                // Icono / Avatar del producto
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            if (isConflict) MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.producto.nombre.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isConflict) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }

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
                        Text(
                            text = "Stock: ${validatedItem.liveStockDisponible}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isConflict || item.cantidad >= validatedItem.liveStockDisponible) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            fontWeight = if (isConflict || item.cantidad >= validatedItem.liveStockDisponible) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${currencyFormat.format(item.precioUnitario)} c/u",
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
                                contentDescription = "Disminuir",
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

                        IconButton(
                            onClick = onIncrement,
                            enabled = item.cantidad < validatedItem.liveStockDisponible,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Aumentar",
                                modifier = Modifier.size(16.dp),
                                tint = if (item.cantidad < validatedItem.liveStockDisponible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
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
                        text = "Excede existencias reales (${validatedItem.liveStockDisponible} disp.)",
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
                        text = "Otro vendedor tiene $otherSellersCount en su carrito",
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
            text = "Carrito de Salidas Vacío",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Escanea el código de barras de un producto con la cámara o selecciónalo del catálogo para registrar una salida o venta.",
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
                Text("Escanear Código")
            }
            Button(
                onClick = onOpenCatalog,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Filled.Inventory2, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Ver Catálogo")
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
            text = "Sin Ventas Registradas",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Las transacciones completadas aparecerán aquí con su detalle y cálculo de ganancia.",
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
                    text = "Venta #${venta.numero_venta}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = dateFormat.format(Date(venta.fecha_venta)),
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
                            text = venta.metodo_pago,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (gananciaEstimada > 0) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = StockGoodBg
                        ) {
                            Text(
                                text = "+${currencyFormat.format(gananciaEstimada)} ganancia",
                                style = MaterialTheme.typography.labelSmall,
                                color = StockGood,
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
                    text = "Catálogo de Productos",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onNavigateToScanner) {
                    Icon(
                        Icons.Filled.QrCodeScanner,
                        contentDescription = "Escanear",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Buscar por nombre, código o categoría...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Limpiar")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            val availableOnly = products.filter { it.stockTotal > 0 }

            if (availableOnly.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) "No hay productos con existencias disponibles" else "No se encontraron resultados para '$searchQuery'",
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
                        val isFullyInCart = currentQtyInCart >= item.stockTotal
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
                                        Text(
                                            text = "Stock: ${item.stockTotal}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (item.stockTotal <= 5) StockLow else StockGood,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (currentQtyInCart > 0) {
                                            Badge(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                                                Text("$currentQtyInCart en carrito")
                                            }
                                        }
                                        if (otherQtyInCart > 0) {
                                            Badge(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                                                Text("+$otherQtyInCart otros")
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
                                            contentDescription = "Añadir",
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
                text = "Confirmar Cobro / Salida",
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
                                text = "SUBTOTAL: ${currencyFormat.format(totalImporte)}  •  DESCUENTO: -${currencyFormat.format(descuento)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                        }
                        Text(
                            text = "TOTAL A COBRAR",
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
                    text = "Método de Pago",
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
                            label = { Text("Efectivo") },
                            leadingIcon = { Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = metodoPago == "TARJETA",
                            onClick = { metodoPago = "TARJETA" },
                            label = { Text("Tarjeta") },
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
                            label = { Text("Transf.") },
                            leadingIcon = { Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = metodoPago == "BILLETERA_DIGITAL",
                            onClick = { metodoPago = "BILLETERA_DIGITAL" },
                            label = { Text("Billetera") },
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
                            label = { Text("Monto Recibido del Cliente") },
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
                                Text("Exacto", style = MaterialTheme.typography.labelSmall)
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
                                    text = "Cambio / Vuelto:",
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
                    label = { Text("Descuento (${currencyFormat.currency.simbolo})") },
                    placeholder = { Text("0.00") },
                    prefix = { Text("${currencyFormat.currency.simbolo} ") },
                    isError = !esDescuentoValido,
                    supportingText = {
                        if (!esDescuentoValido) {
                            Text("El descuento no puede superar el subtotal (${currencyFormat.format(totalImporte)})", color = MaterialTheme.colorScheme.error)
                        } else {
                            Text("Descuento opcional sobre el subtotal")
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
                    label = { Text("Notas de venta (Opcional)") },
                    placeholder = { Text("Ej: Cliente frecuente, Mesa 3...") },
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
                    Text("Procesando...")
                } else {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Confirmar Cobro")
                }
            }
        },
        dismissButton = {
            if (!isProcessing) {
                TextButton(onClick = onDismiss) {
                    Text("Cancelar")
                }
            }
        }
    )
}

// ==========================================
// PESTAÑA MERMA: PRODUCTO ÚNICO + LOTE OPCIONAL / FEFO
// ==========================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MermaTabContent(
    salesViewModel: SalesViewModel,
    availableProducts: List<ProductoConStock>,
    currencyFormat: AppCurrencyFormatter,
    onNavigateToScanner: () -> Unit,
    snackbarHostState: SnackbarHostState
) {
    val selectedProduct by salesViewModel.mermaProductoSeleccionado.collectAsStateWithLifecycle()
    val cantidad by salesViewModel.mermaCantidad.collectAsStateWithLifecycle()
    val selectedLote by salesViewModel.mermaLoteSeleccionado.collectAsStateWithLifecycle()
    val motivo by salesViewModel.mermaMotivo.collectAsStateWithLifecycle()
    val availableLots by salesViewModel.mermaLotesDisponibles.collectAsStateWithLifecycle()
    val isProcessing by salesViewModel.isProcessingMerma.collectAsStateWithLifecycle()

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
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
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
                        IconButton(onClick = { salesViewModel.deseleccionarProductoMerma() }) {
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
                        onClick = { expandedLoteMenu = true },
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
                                salesViewModel.setMermaLote(null)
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
                                    salesViewModel.setMermaLote(lote)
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
                        onClick = { salesViewModel.setMermaCantidad(cantidad - 1) },
                        enabled = cantidad > 1
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Menos")
                    }

                    OutlinedTextField(
                        value = cantidad.toString(),
                        onValueChange = { input ->
                            val parsed = input.toIntOrNull() ?: 1
                            salesViewModel.setMermaCantidad(parsed)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(90.dp),
                        shape = RoundedCornerShape(10.dp)
                    )

                    FilledIconButton(
                        onClick = { salesViewModel.setMermaCantidad(cantidad + 1) },
                        enabled = cantidad < maxStock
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
                            onClick = { salesViewModel.setMermaMotivo(chip) },
                            label = { Text(chip) },
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = motivo,
                    onValueChange = { salesViewModel.setMermaMotivo(it) },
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
                        salesViewModel.registrarMerma { success, message ->
                            scope.launch {
                                snackbarHostState.showSnackbar(message ?: "")
                            }
                        }
                    },
                    enabled = motivo.isNotBlank() && cantidad in 1..maxStock && !isProcessing,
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
        val filtered = remember(availableProducts, productSearchQuery) {
            if (productSearchQuery.isBlank()) availableProducts.filter { it.stockTotal > 0 }
            else availableProducts.filter {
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
                                    salesViewModel.seleccionarProductoMerma(item)
                                    showProductPickerSheet = false
                                    productSearchQuery = ""
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.producto.nombre, fontWeight = FontWeight.Bold)
                                    Text("${item.producto.categoria} • ${currencyFormat.format(item.producto.precio_venta)}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text("${item.stockTotal} uds", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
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
                text = "¡Venta Completada!",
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
                    text = "Ticket de Venta #${receipt.numeroVenta}",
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
                    Text("Total Cobrado:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                        Text("Efectivo recibido:", style = MaterialTheme.typography.bodySmall)
                        Text(currencyFormat.format(receipt.montoRecibido), style = MaterialTheme.typography.bodySmall)
                    }
                    receipt.cambio?.let { cambio ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Cambio entregado:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = StockGood)
                            Text(currencyFormat.format(cambio), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = StockGood)
                        }
                    }
                }

                receipt.notas?.let {
                    Text(
                        text = "Nota: $it",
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
                Text("Listo / Nueva Venta")
            }
        }
    )
}
