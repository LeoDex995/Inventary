package com.example.inventary.ui.inventory

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.canhub.cropper.CropImageContract
import com.canhub.cropper.CropImageContractOptions
import com.example.inventary.ui.util.ImageUploadHelper
import com.example.inventary.ui.util.LocalCurrency
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProductScreen(
    viewModel: InventoryViewModel,
    productoId: Long,
    scannedBarcode: String? = null,
    onNavigateToScanner: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val productos by viewModel.baseProductosConStock.collectAsStateWithLifecycle()
    val productoConStock = productos.find { it.producto.id_producto == productoId }
    val operationError by viewModel.operationError.collectAsStateWithLifecycle()
    val currency = LocalCurrency.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clearError()
        }
    }

    var nombre by rememberSaveable { mutableStateOf(productoConStock?.producto?.nombre ?: "") }
    var categoria by rememberSaveable { mutableStateOf(productoConStock?.producto?.categoria ?: "") }
    var codigoBarras by rememberSaveable { mutableStateOf(productoConStock?.producto?.codigo_barras ?: "") }
    var precioVenta by rememberSaveable { mutableStateOf(productoConStock?.producto?.precio_venta?.toString() ?: "") }
    var tipoItem by rememberSaveable { mutableStateOf(productoConStock?.producto?.tipo_item ?: "PRODUCTO") }
    var controlarStock by rememberSaveable { mutableStateOf(productoConStock?.producto?.controlar_stock ?: true) }
    var currentImageUrl by rememberSaveable { mutableStateOf(productoConStock?.producto?.imagen_url) }
    var isUploadingImage by remember { mutableStateOf(false) }

    val cropProductImageLauncher = rememberLauncherForActivityResult(CropImageContract()) { result ->
        if (result.isSuccessful) {
            val uri = result.uriContent
            if (uri != null) {
                isUploadingImage = true
                scope.launch {
                    try {
                        val bytes = ImageUploadHelper.compressToWebp(context, uri, maxWidth = 512, maxHeight = 512)
                        viewModel.uploadProductImage(productoId, bytes) { success, newUrl ->
                            isUploadingImage = false
                            if (success && newUrl != null) {
                                currentImageUrl = newUrl
                                Toast.makeText(context, "Foto de producto actualizada", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } catch (e: Exception) {
                        isUploadingImage = false
                        Toast.makeText(context, "Error procesando imagen: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    } finally {
                        ImageUploadHelper.clearCropCache(context)
                    }
                }
            }
        } else {
            ImageUploadHelper.clearCropCache(context)
            val isCancelled = result.error?.message?.contains("cancelled", ignoreCase = true) == true
            if (result.error != null && !isCancelled) {
                Toast.makeText(context, "Error de recorte: ${result.error?.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            if (!ImageUploadHelper.isWithinSizeLimit(context, uri)) {
                Toast.makeText(context, "La imagen supera el límite de 5 MB", Toast.LENGTH_SHORT).show()
            } else {
                val options = ImageUploadHelper.buildCropOptions(
                    context = context,
                    aspectRatioX = 1,
                    aspectRatioY = 1,
                    title = "Recortar Foto de Producto"
                )
                cropProductImageLauncher.launch(CropImageContractOptions(uri, options))
            }
        }
    }

    LaunchedEffect(scannedBarcode) {
        if (!scannedBarcode.isNullOrBlank()) {
            codigoBarras = scannedBarcode
        }
    }

    LaunchedEffect(productoConStock) {
        if (productoConStock != null) {
            if (nombre.isEmpty()) {
                nombre = productoConStock.producto.nombre
            }
            if (categoria.isEmpty()) {
                categoria = productoConStock.producto.categoria
            }
            if (codigoBarras.isEmpty()) {
                codigoBarras = productoConStock.producto.codigo_barras
            }
            if (precioVenta.isEmpty()) {
                precioVenta = productoConStock.producto.precio_venta.toString()
            }
            if (currentImageUrl == null && productoConStock.producto.imagen_url != null) {
                currentImageUrl = productoConStock.producto.imagen_url
            }
            tipoItem = productoConStock.producto.tipo_item
            controlarStock = productoConStock.producto.controlar_stock
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Editar Producto", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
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
            // Sección de Foto de Producto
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
                    if (isUploadingImage) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Text("Subiendo foto...", style = MaterialTheme.typography.bodyMedium)
                    } else if (!currentImageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = currentImageUrl,
                            contentDescription = "Foto del producto",
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Foto del producto", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("Cambiar", style = MaterialTheme.typography.labelMedium)
                                }
                                TextButton(
                                    onClick = {
                                        viewModel.removeProductImage(productoId) { success, _ ->
                                            if (success) {
                                                currentImageUrl = null
                                                Toast.makeText(context, "Foto eliminada", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    contentPadding = PaddingValues(0.dp),
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text("Quitar", style = MaterialTheme.typography.labelMedium)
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
                            Text("Foto del producto", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Opcional (1:1, máx 5 MB)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Subir Foto")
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
                                contentDescription = "Cerrar",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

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
                    label = { Text("Producto Físico") },
                    leadingIcon = { Icon(Icons.Filled.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                )
                FilterChip(
                    selected = tipoItem == "SERVICIO",
                    onClick = {
                        tipoItem = "SERVICIO"
                        controlarStock = false
                    },
                    label = { Text("Servicio / Intangible") },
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Controlar inventario y lotes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Monitorea stock, compras y vencimientos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = controlarStock,
                            onCheckedChange = { controlarStock = it }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = nombre,
                onValueChange = { nombre = it },
                label = { Text("Nombre del Producto *") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Filled.Inventory2, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = categoria,
                onValueChange = { categoria = it },
                label = { Text("Categoría *") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Filled.Category, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = precioVenta,
                onValueChange = { precioVenta = it },
                label = { Text(if (tipoItem == "SERVICIO") "Precio Sugerido (${currency.simbolo})" else "Precio de Venta Sugerido (${currency.simbolo}) *") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Filled.Paid, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                supportingText = { Text(if (tipoItem == "SERVICIO") "Opcional (dejar vacío o 0 para fijar precio en cada venta)" else "Precio unitario para venta al público (POS)") }
            )

            OutlinedTextField(
                value = codigoBarras,
                onValueChange = { codigoBarras = it },
                label = { Text("Código de Barras") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Filled.QrCode, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = onNavigateToScanner) {
                        Icon(Icons.Filled.PhotoCamera, contentDescription = "Escanear con cámara", tint = MaterialTheme.colorScheme.primary)
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.weight(1f))

            val pVenta = precioVenta.toDoubleOrNull() ?: 0.0
            val isFormValid = nombre.isNotBlank() && categoria.isNotBlank() && (tipoItem == "SERVICIO" || (precioVenta.toDoubleOrNull() != null && pVenta >= 0.0)) && !isUploadingImage
            Button(
                onClick = {
                    viewModel.updateProducto(
                        idProducto = productoId,
                        codigoBarras = codigoBarras,
                        nombre = nombre,
                        categoria = categoria,
                        precioVenta = pVenta,
                        tipoItem = tipoItem,
                        controlarStock = if (tipoItem == "SERVICIO") false else controlarStock,
                        onSuccess = onNavigateBack
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                enabled = isFormValid
            ) {
                Icon(Icons.Filled.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Guardar Cambios", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
