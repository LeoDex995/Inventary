package com.example.inventary.ui.inventory

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import com.canhub.cropper.CropImageContract
import com.canhub.cropper.CropImageContractOptions
import com.example.inventary.ui.components.ProductThumbnail
import com.example.inventary.ui.util.ImageUploadHelper
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.inventary.R
import com.example.inventary.data.entity.Producto
import com.example.inventary.ui.theme.StockEmpty
import com.example.inventary.ui.theme.StockEmptyBg
import com.example.inventary.ui.theme.StockGood
import com.example.inventary.ui.theme.StockGoodBg
import com.example.inventary.ui.theme.StockLow
import com.example.inventary.ui.theme.StockLowBg
import com.example.inventary.ui.util.LocalCurrency
import com.example.inventary.ui.util.formatMoney
import java.text.Normalizer
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    viewModel: InventoryViewModel,
    onNavigateToAddProduct: () -> Unit,
    onNavigateToProductDetail: (Long) -> Unit,
    onNavigateToScanner: () -> Unit,
    onOpenDrawer: () -> Unit
) {
    val productos by viewModel.productosConStock.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQueryProductos.collectAsStateWithLifecycle()
    val activeFilter by viewModel.productFilter.collectAsStateWithLifecycle()
    val baseList by viewModel.baseProductosConStock.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.products_catalog_title), fontWeight = FontWeight.Bold) },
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
                    onClick = onNavigateToAddProduct,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.new_product)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            // Buscador con botón para escanear y limpiar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.searchQueryProductos.value = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                placeholder = { Text(stringResource(R.string.search_products_placeholder)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search)) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.searchQueryProductos.value = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear))
                            }
                        }
                        IconButton(onClick = onNavigateToScanner) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = stringResource(R.string.scan_camera_cd), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            // Chips de filtrado rápido por estado de stock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProductStockFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        ProductStockFilter.ALL -> baseList.size
                        ProductStockFilter.IN_STOCK -> baseList.count { it.stockTotal > 5 }
                        ProductStockFilter.LOW_STOCK -> baseList.count { it.stockTotal in 1..5 }
                        ProductStockFilter.OUT_OF_STOCK -> baseList.count { it.stockTotal == 0 }
                    }
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { viewModel.productFilter.value = filter },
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
                if (productos.isEmpty()) {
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
                                        imageVector = Icons.Filled.Inventory2,
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = if (searchQuery.isBlank()) stringResource(R.string.no_products_filter) else stringResource(R.string.no_matches),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (searchQuery.isBlank()) stringResource(R.string.no_products_hint) else stringResource(R.string.try_another_search),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
                items(productos, key = { it.producto.id_producto }) { item ->
                    val stock = item.stockTotal
                    val (badgeBg, badgeColor, badgeLabel) = when {
                        item.producto.tipo_item == "SERVICIO" -> Triple(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, stringResource(R.string.item_type_service))
                        !item.producto.controlar_stock -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, stringResource(R.string.item_no_stock_short))
                        stock > 5 -> Triple(StockGoodBg, StockGood, stringResource(R.string.uds_format, stock))
                        stock in 1..5 -> Triple(StockLowBg, StockLow, stringResource(R.string.uds_format, stock))
                        else -> Triple(StockEmptyBg, StockEmpty, stringResource(R.string.stock_out_badge))
                    }

                    ElevatedCard(
                        onClick = { onNavigateToProductDetail(item.producto.id_producto) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProductThumbnail(
                                imageUrl = item.producto.imagen_url,
                                nombre = item.producto.nombre,
                                size = 48.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.producto.nombre,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val currency = LocalCurrency.current
                                    Text(
                                        text = "${formatMoney(item.producto.precio_venta, currency)} • ${item.producto.categoria}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (item.producto.codigo_barras.isNotBlank()) {
                                        Text(
                                            text = " • #${item.producto.codigo_barras}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(badgeBg)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor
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
fun AddProductScreen(
    viewModel: InventoryViewModel,
    scannedBarcode: String? = null,
    onNavigateToScanner: () -> Unit,
    onNavigateToAddLote: (Long) -> Unit = {},
    onNavigateBack: () -> Unit
) {
    var nombre by rememberSaveable { mutableStateOf("") }
    var categoria by rememberSaveable { mutableStateOf("") }
    var codigoBarras by rememberSaveable { mutableStateOf("") }
    var precioVenta by rememberSaveable { mutableStateOf("") }
    var tipoItem by rememberSaveable { mutableStateOf("PRODUCTO") }
    var controlarStock by rememberSaveable { mutableStateOf(true) }
    var agregarStockInicial by rememberSaveable { mutableStateOf(false) }
    var imageBytes by remember { mutableStateOf<ByteArray?>(null) }
    var imagePreviewUri by remember { mutableStateOf<Uri?>(null) }
    val operationError by viewModel.operationError.collectAsStateWithLifecycle()
    val currency = LocalCurrency.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val cropProductImageLauncher = rememberLauncherForActivityResult(CropImageContract()) { result ->
        if (result.isSuccessful) {
            val uri = result.uriContent
            if (uri != null) {
                scope.launch {
                    try {
                        val bytes = ImageUploadHelper.compressToWebp(context, uri, maxWidth = 512, maxHeight = 512)
                        imageBytes = bytes
                        imagePreviewUri = uri
                    } catch (e: Exception) {
                        Toast.makeText(context, context.getString(R.string.process_image_error, e.localizedMessage ?: ""), Toast.LENGTH_SHORT).show()
                    } finally {
                        ImageUploadHelper.clearCropCache(context)
                    }
                }
            }
        } else {
            ImageUploadHelper.clearCropCache(context)
            val isCancelled = result.error?.message?.contains("cancelled", ignoreCase = true) == true
            if (result.error != null && !isCancelled) {
                Toast.makeText(context, context.getString(R.string.crop_error_msg, result.error?.message ?: ""), Toast.LENGTH_SHORT).show()
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            if (!ImageUploadHelper.isWithinSizeLimit(context, uri)) {
                Toast.makeText(context, context.getString(R.string.image_limit_error), Toast.LENGTH_SHORT).show()
            } else {
                val options = ImageUploadHelper.buildCropOptions(
                    context = context,
                    aspectRatioX = 1,
                    aspectRatioY = 1,
                    title = context.getString(R.string.crop_product_title)
                )
                cropProductImageLauncher.launch(CropImageContractOptions(uri, options))
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clearError()
        }
    }

    LaunchedEffect(scannedBarcode) {
        if (!scannedBarcode.isNullOrBlank()) {
            codigoBarras = scannedBarcode
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.new_product), fontWeight = FontWeight.Bold) },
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
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.add_product_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Start)
            )

            // Selector Tipo de Ítem: Producto vs Servicio
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = tipoItem == "PRODUCTO",
                    onClick = {
                        tipoItem = "PRODUCTO"
                        controlarStock = true
                    },
                    label = { Text(stringResource(R.string.physical_product)) },
                    leadingIcon = { Icon(Icons.Filled.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                )
                FilterChip(
                    selected = tipoItem == "SERVICIO",
                    onClick = {
                        tipoItem = "SERVICIO"
                        controlarStock = false
                        agregarStockInicial = false
                    },
                    label = { Text(stringResource(R.string.service_intangible)) },
                    leadingIcon = { Icon(Icons.Filled.DesignServices, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                )
            }

            if (tipoItem == "PRODUCTO") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.control_inventory_lots), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(stringResource(R.string.control_inventory_lots_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = controlarStock,
                                onCheckedChange = {
                                    controlarStock = it
                                    if (!it) agregarStockInicial = false
                                }
                            )
                        }

                        if (controlarStock) {
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { agregarStockInicial = !agregarStockInicial }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = agregarStockInicial,
                                    onCheckedChange = { agregarStockInicial = it }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.add_initial_stock_lote),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Selector opcional de foto de producto
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (imagePreviewUri != null) {
                        AsyncImage(
                            model = imagePreviewUri,
                            contentDescription = stringResource(R.string.product_photo),
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.photo_selected), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text(stringResource(R.string.change), style = MaterialTheme.typography.labelMedium)
                                }
                                TextButton(
                                    onClick = {
                                        imageBytes = null
                                        imagePreviewUri = null
                                    },
                                    contentPadding = PaddingValues(0.dp),
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text(stringResource(R.string.remove), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.AddPhotoAlternate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.product_photo), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.photo_optional_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(stringResource(R.string.select))
                        }
                    }
                }
            }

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
                value = nombre,
                onValueChange = { nombre = it },
                label = { Text(stringResource(R.string.product_name_label)) },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Filled.Inventory2, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = categoria,
                onValueChange = { categoria = it },
                label = { Text(stringResource(R.string.category_hint_label)) },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Filled.Category, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = precioVenta,
                onValueChange = { precioVenta = it },
                label = {
                    Text(
                        if (tipoItem == "SERVICIO") stringResource(R.string.suggested_price_service, currency.simbolo)
                        else stringResource(R.string.suggested_price_product, currency.simbolo)
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Filled.Paid, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                supportingText = {
                    Text(
                        if (tipoItem == "SERVICIO") stringResource(R.string.service_price_support)
                        else stringResource(R.string.product_price_support)
                    )
                }
            )

            OutlinedTextField(
                value = codigoBarras,
                onValueChange = { codigoBarras = it },
                label = { Text(stringResource(R.string.barcode_label)) },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Filled.QrCode, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = onNavigateToScanner) {
                        Icon(Icons.Filled.PhotoCamera, contentDescription = stringResource(R.string.scan_camera_cd), tint = MaterialTheme.colorScheme.primary)
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(12.dp),
                supportingText = { Text(stringResource(R.string.barcode_support)) }
            )

            Spacer(modifier = Modifier.weight(1f))

            val pVenta = precioVenta.toDoubleOrNull() ?: 0.0
            val isFormValid = nombre.isNotBlank() && categoria.isNotBlank() && (tipoItem == "SERVICIO" || (precioVenta.toDoubleOrNull() != null && pVenta >= 0.0))
            Button(
                onClick = {
                    viewModel.addProducto(
                        codigoBarras = codigoBarras,
                        nombre = nombre,
                        categoria = categoria,
                        precioVenta = pVenta,
                        tipoItem = tipoItem,
                        controlarStock = if (tipoItem == "SERVICIO") false else controlarStock,
                        imageBytes = imageBytes
                    ) { newId ->
                        if (tipoItem == "PRODUCTO" && controlarStock && agregarStockInicial) {
                            onNavigateToAddLote(newId)
                        } else {
                            onNavigateBack()
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                enabled = isFormValid
            ) {
                Icon(Icons.Filled.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (tipoItem == "PRODUCTO" && controlarStock && agregarStockInicial) stringResource(R.string.continue_to_lote1) else stringResource(R.string.save_product),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddLoteScreen(
    viewModel: InventoryViewModel,
    preselectedProductoId: Long? = null,
    onNavigateBack: () -> Unit
) {
    val productos by viewModel.baseProductosConStock.collectAsStateWithLifecycle()
    val operationError by viewModel.operationError.collectAsStateWithLifecycle()
    val canViewFinancialCosts by viewModel.canViewFinancialCosts.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clearError()
        }
    }

    var expanded by remember { mutableStateOf(false) }
    var productoQuery by rememberSaveable { mutableStateOf("") }
    var selectedProducto by remember { mutableStateOf<Producto?>(null) }

    LaunchedEffect(preselectedProductoId, productos) {
        if (preselectedProductoId != null && selectedProducto == null && productos.isNotEmpty()) {
            val found = productos.find { it.producto.id_producto == preselectedProductoId }
            if (found != null && found.producto.controlar_stock) {
                selectedProducto = found.producto
                productoQuery = found.producto.nombre
            }
        }
    }

    val defaultReason = stringResource(R.string.lote_default_reason)
    var cantidad by rememberSaveable { mutableStateOf("") }
    var costoTotalLote by rememberSaveable { mutableStateOf("") }
    var motivo by rememberSaveable { mutableStateOf(defaultReason) }

    // Estado del selector de fecha de vencimiento (M3 DatePicker en UTC)
    var selectedFechaVencimiento by rememberSaveable { mutableStateOf<Long?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState()

    val currency = LocalCurrency.current
    val dateFormat = remember {
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    val qty = cantidad.toIntOrNull() ?: 0
    val totalCost = costoTotalLote.toDoubleOrNull() ?: 0.0
    val unitCostCalculated = if (qty > 0) totalCost / qty else 0.0

    val normalizedQuery = remember(productoQuery) {
        Normalizer.normalize(productoQuery.trim(), Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
            .lowercase()
    }
    val filteredProducts = remember(productos, normalizedQuery) {
        val stockControlled = productos.filter { it.producto.controlar_stock }
        if (normalizedQuery.length >= 3) {
            stockControlled.filter { item ->
                val normNombre = Normalizer.normalize(item.producto.nombre, Normalizer.Form.NFD)
                    .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
                    .lowercase()
                val normCode = item.producto.codigo_barras.lowercase()
                normNombre.contains(normalizedQuery) || normCode.contains(normalizedQuery)
            }
        } else {
            emptyList()
        }
    }
    val isQueryTooShort = productoQuery.trim().isNotEmpty() && productoQuery.trim().length < 3
    val shouldShowMenu = expanded && productoQuery.trim().length >= 3 && selectedProducto == null && filteredProducts.isNotEmpty()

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
                title = { Text(stringResource(R.string.add_lote_title), fontWeight = FontWeight.Bold) },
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

            ExposedDropdownMenuBox(
                expanded = shouldShowMenu,
                onExpandedChange = { expanded = it }
            ) {
                OutlinedTextField(
                    value = productoQuery,
                    onValueChange = { newText ->
                        productoQuery = newText
                        if (selectedProducto != null && selectedProducto?.nombre != newText) {
                            selectedProducto = null
                        }
                        expanded = true
                    },
                    label = { Text(stringResource(R.string.lote_product_to_stock)) },
                    placeholder = { Text(stringResource(R.string.lote_search_min_chars)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (selectedProducto != null) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = stringResource(R.string.currency_selected_cd), tint = MaterialTheme.colorScheme.primary)
                        } else {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = shouldShowMenu)
                        }
                    },
                    supportingText = {
                        if (selectedProducto != null) {
                            Text(stringResource(R.string.lote_search_selected), color = MaterialTheme.colorScheme.primary)
                        } else if (isQueryTooShort) {
                            Text(stringResource(R.string.lote_search_min_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else if (productoQuery.trim().length >= 3 && filteredProducts.isEmpty()) {
                            Text(stringResource(R.string.lote_search_none, productoQuery), color = MaterialTheme.colorScheme.error)
                        } else if (productoQuery.trim().length >= 3) {
                            Text(stringResource(R.string.lote_search_matches, filteredProducts.size), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                ExposedDropdownMenu(
                    expanded = shouldShowMenu,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.heightIn(max = 240.dp)
                ) {
                    filteredProducts.forEach { item ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(item.producto.nombre, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = stringResource(R.string.lote_barcode_stock_fmt, item.producto.codigo_barras.ifBlank { "S/C" }, item.stockTotal),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = {
                                selectedProducto = item.producto
                                productoQuery = item.producto.nombre
                                expanded = false
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = cantidad,
                    onValueChange = { cantidad = it },
                    label = { Text(stringResource(R.string.lote_qty_label)) },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = { Icon(Icons.Filled.Paid, contentDescription = null) }
                    )
                }
            }

            // Selector interactivo de Fecha de Vencimiento (Regla FEFO)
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
                            text = stringResource(R.string.lote_exp_date_fefo),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = selectedFechaVencimiento?.let { dateFormat.format(Date(it)) } ?: stringResource(R.string.lote_no_expiry_nonperishable),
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
                label = { Text(stringResource(R.string.lote_reason_supplier)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null) }
            )

            if (canViewFinancialCosts) {
                // Tarjeta de Cálculo Dinámico de Costo Unitario e Inversión
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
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
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (qty > 0) stringResource(R.string.lote_calc_per_unit, formatMoney(unitCostCalculated, currency), qty) else stringResource(R.string.lote_calc_prompt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = formatMoney(totalCost, currency),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            val effectiveTotalCost = if (canViewFinancialCosts) totalCost else 0.0
            Button(
                onClick = {
                    val prodId = selectedProducto?.id_producto ?: return@Button
                    viewModel.addLote(
                        idProducto = prodId,
                        cantidad = qty,
                        costoTotalLote = effectiveTotalCost,
                        fechaVencimiento = selectedFechaVencimiento,
                        motivo = motivo,
                        onSuccess = onNavigateBack
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                enabled = selectedProducto != null && qty > 0 && effectiveTotalCost >= 0.0
            ) {
                Icon(Icons.Filled.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.lote_save_btn), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
