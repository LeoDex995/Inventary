package com.example.inventary.ui.sales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.example.inventary.data.InventaryDatabase
import com.example.inventary.data.dao.DetalleVentaConProducto
import com.example.inventary.data.dao.LoteDao
import com.example.inventary.data.dao.MovimientoDao
import com.example.inventary.data.dao.ProductoDao
import com.example.inventary.data.dao.VentaDao
import com.example.inventary.data.entity.DetalleVenta
import com.example.inventary.data.entity.Movimiento
import com.example.inventary.data.entity.Producto
import com.example.inventary.data.entity.ProductoConStock
import com.example.inventary.data.entity.TipoMovimiento
import com.example.inventary.data.entity.Venta
import com.example.inventary.data.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CartItem(
    val producto: Producto,
    val cantidad: Int,
    val precioUnitario: Double,
    val stockDisponible: Int
) {
    val subtotal: Double
        get() = cantidad * precioUnitario
}

data class ReceiptItem(
    val productoNombre: String,
    val cantidad: Int,
    val precioUnitario: Double,
    val subtotal: Double
)

data class VentaReceipt(
    val idVenta: Long,
    val fecha: Long,
    val items: List<ReceiptItem>,
    val totalVenta: Double,
    val costoTotal: Double,
    val metodoPago: String,
    val montoRecibido: Double?,
    val cambio: Double?,
    val notas: String?
)

@OptIn(ExperimentalCoroutinesApi::class)
class SalesViewModel(
    private val database: InventaryDatabase,
    private val productoDao: ProductoDao,
    private val loteDao: LoteDao,
    private val ventaDao: VentaDao,
    private val movimientoDao: MovimientoDao,
    private val sessionManager: SessionManager
) : ViewModel() {

    val userId: StateFlow<Long?> = sessionManager.loggedInUserId.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        null
    )

    // Items en el carrito
    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    // Búsqueda y filtrado de catálogo rápido
    val catalogSearchQuery = MutableStateFlow("")
    val catalogSelectedCategory = MutableStateFlow<String?>(null)

    // Productos activos con existencias para vender
    val availableProducts: StateFlow<List<ProductoConStock>> = userId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList<ProductoConStock>())
        else productoDao.getProductosConStock(id)
    }.combine(catalogSearchQuery) { list: List<ProductoConStock>, query: String ->
        list.filter { item ->
            val matchesQuery = query.isBlank() || 
                item.producto.nombre.contains(query, ignoreCase = true) ||
                item.producto.codigo_barras.contains(query, ignoreCase = true) ||
                item.producto.categoria.contains(query, ignoreCase = true)
            matchesQuery
        }
    }.combine(catalogSelectedCategory) { list: List<ProductoConStock>, category: String? ->
        if (category == null) list
        else list.filter { it.producto.categoria.equals(category, ignoreCase = true) }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    // Historial de ventas del usuario
    val salesHistory: StateFlow<List<Venta>> = userId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList<Venta>())
        else ventaDao.getVentasPorUsuario(id)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )


    // Estado de procesamiento y recibo
    private val _isProcessingSale = MutableStateFlow(false)
    val isProcessingSale: StateFlow<Boolean> = _isProcessingSale.asStateFlow()

    private val _saleSuccessReceipt = MutableStateFlow<VentaReceipt?>(null)
    val saleSuccessReceipt: StateFlow<VentaReceipt?> = _saleSuccessReceipt.asStateFlow()

    private val _selectedHistoricalSaleDetails = MutableStateFlow<Pair<Venta, List<DetalleVentaConProducto>>?>(null)
    val selectedHistoricalSaleDetails: StateFlow<Pair<Venta, List<DetalleVentaConProducto>>?> = _selectedHistoricalSaleDetails.asStateFlow()

    // Totales calculados
    val totalArticulos: StateFlow<Int> = _cartItems.combine(flowOf(Unit)) { items, _ ->
        items.sumOf { it.cantidad }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalImporte: StateFlow<Double> = _cartItems.combine(flowOf(Unit)) { items, _ ->
        items.sumOf { it.subtotal }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    fun addToCart(producto: Producto, stockDisponible: Int, quantity: Int = 1): Boolean {
        if (stockDisponible <= 0) return false

        val currentList = _cartItems.value.toMutableList()
        val index = currentList.indexOfFirst { it.producto.id_producto == producto.id_producto }

        if (index >= 0) {
            val existing = currentList[index]
            val newQty = (existing.cantidad + quantity).coerceAtMost(stockDisponible)
            currentList[index] = existing.copy(cantidad = newQty, stockDisponible = stockDisponible)
        } else {
            val initQty = quantity.coerceIn(1, stockDisponible)
            val price = if (producto.precio_venta > 0.0) producto.precio_venta else 0.0
            currentList.add(
                CartItem(
                    producto = producto,
                    cantidad = initQty,
                    precioUnitario = price,
                    stockDisponible = stockDisponible
                )
            )
        }
        _cartItems.value = currentList
        return true
    }

    fun addByBarcode(barcode: String, onResult: (Boolean, String) -> Unit) {
        val cleanBarcode = barcode.trim()
        val products = availableProducts.value
        val found = products.find { it.producto.codigo_barras.trim().equals(cleanBarcode, ignoreCase = true) }

        if (found == null) {
            onResult(false, "No se encontró ningún producto con código '$cleanBarcode'")
            return
        }

        if (found.stockTotal <= 0) {
            onResult(false, "El producto '${found.producto.nombre}' no tiene stock disponible")
            return
        }

        val added = addToCart(found.producto, found.stockTotal, 1)
        if (added) {
            onResult(true, "Añadido: ${found.producto.nombre}")
        } else {
            onResult(false, "No fue posible añadir '${found.producto.nombre}'")
        }
    }

    fun updateQuantity(productoId: Long, newQuantity: Int) {
        val currentList = _cartItems.value.toMutableList()
        val index = currentList.indexOfFirst { it.producto.id_producto == productoId }
        if (index >= 0) {
            if (newQuantity <= 0) {
                currentList.removeAt(index)
            } else {
                val item = currentList[index]
                val safeQty = newQuantity.coerceAtMost(item.stockDisponible)
                currentList[index] = item.copy(cantidad = safeQty)
            }
            _cartItems.value = currentList
        }
    }

    fun updateItemPrice(productoId: Long, newPrice: Double) {
        if (newPrice < 0.0) return
        val currentList = _cartItems.value.toMutableList()
        val index = currentList.indexOfFirst { it.producto.id_producto == productoId }
        if (index >= 0) {
            currentList[index] = currentList[index].copy(precioUnitario = newPrice)
            _cartItems.value = currentList
        }
    }

    fun removeFromCart(productoId: Long) {
        _cartItems.value = _cartItems.value.filter { it.producto.id_producto != productoId }
    }

    fun clearCart() {
        _cartItems.value = emptyList()
    }

    fun dismissReceipt() {
        _saleSuccessReceipt.value = null
    }

    fun loadHistoricalSaleDetails(venta: Venta) {
        viewModelScope.launch(Dispatchers.IO) {
            val details = ventaDao.getDetallesPorVenta(venta.id_venta)
            _selectedHistoricalSaleDetails.value = Pair(venta, details)
        }
    }

    fun dismissHistoricalSaleDetails() {
        _selectedHistoricalSaleDetails.value = null
    }

    /**
     * Motor de Venta FEFO / FIFO Atómico en Room.
     * Descuenta los lotes ordenados por caducidad (los que vencen antes salen primero).
     * Registra Venta, Detalles de Venta, y Movimientos de SALIDA en una única transacción atómica.
     */
    fun processCheckout(
        metodoPago: String,
        montoRecibido: Double?,
        notas: String?,
        onComplete: (Boolean, String?) -> Unit
    ) {
        val currentUserId = userId.value
        if (currentUserId == null) {
            onComplete(false, "No hay sesión de usuario activa")
            return
        }

        val itemsToSell = _cartItems.value
        if (itemsToSell.isEmpty()) {
            onComplete(false, "El carrito de ventas está vacío")
            return
        }

        val totalVenta = itemsToSell.sumOf { it.subtotal }
        if (metodoPago == "EFECTIVO" && montoRecibido != null && montoRecibido < totalVenta) {
            onComplete(false, "El monto recibido no puede ser menor al total de la venta")
            return
        }

        _isProcessingSale.value = true

        viewModelScope.launch(Dispatchers.IO) {
            try {
                var receiptResult: VentaReceipt? = null

                database.withTransaction {
                    // 1. Verificación previa de existencias FEFO para todos los productos
                    for (item in itemsToSell) {
                        val lotesDisponibles = loteDao.getLotesDisponiblesFEFO(item.producto.id_producto)
                        val totalDisponible = lotesDisponibles.sumOf { it.cantidad_actual }
                        if (totalDisponible < item.cantidad) {
                            throw IllegalStateException(
                                "Stock insuficiente para '${item.producto.nombre}'. Disponible: $totalDisponible, Requerido: ${item.cantidad}"
                            )
                        }
                    }

                    val timestamp = System.currentTimeMillis()
                    var costoTotalAcumulado = 0.0
                    val detallesToInsert = mutableListOf<DetalleVenta>()
                    val receiptItems = mutableListOf<ReceiptItem>()

                    // 2. Pre-cálculo de deducciones por lotes FEFO
                    val lotesToUpdate = mutableListOf<com.example.inventary.data.entity.Lote>()
                    val movimientosToInsert = mutableListOf<Movimiento>()

                    for (item in itemsToSell) {
                        var remainingToDeduct = item.cantidad
                        val lotes = loteDao.getLotesDisponiblesFEFO(item.producto.id_producto)

                        for (lote in lotes) {
                            if (remainingToDeduct <= 0) break
                            val take = minOf(remainingToDeduct, lote.cantidad_actual)
                            val updatedLote = lote.copy(cantidad_actual = lote.cantidad_actual - take)
                            lotesToUpdate.add(updatedLote)

                            costoTotalAcumulado += (take * lote.costo_unitario)

                            detallesToInsert.add(
                                DetalleVenta(
                                    id_venta = 0, // se asignará con el id_venta generado
                                    id_producto = item.producto.id_producto,
                                    id_lote = lote.id_lote,
                                    cantidad = take,
                                    precio_unitario = item.precioUnitario,
                                    costo_unitario = lote.costo_unitario,
                                    subtotal = take * item.precioUnitario
                                )
                            )

                            movimientosToInsert.add(
                                Movimiento(
                                    id_lote = lote.id_lote,
                                    id_usuario = currentUserId,
                                    tipo_movimiento = TipoMovimiento.SALIDA,
                                    cantidad = take,
                                    precio_venta_total = take * item.precioUnitario,
                                    motivo = "Venta POS",
                                    fecha_movimiento = timestamp
                                )
                            )

                            remainingToDeduct -= take
                        }

                        receiptItems.add(
                            ReceiptItem(
                                productoNombre = item.producto.nombre,
                                cantidad = item.cantidad,
                                precioUnitario = item.precioUnitario,
                                subtotal = item.subtotal
                            )
                        )
                    }

                    // 3. Insertar la cabecera de la Venta
                    val cambioCalculado = if (metodoPago == "EFECTIVO" && montoRecibido != null) {
                        (montoRecibido - totalVenta).coerceAtLeast(0.0)
                    } else null

                    val ventaEntity = Venta(
                        id_usuario = currentUserId,
                        fecha_venta = timestamp,
                        total_venta = totalVenta,
                        costo_total = costoTotalAcumulado,
                        metodo_pago = metodoPago,
                        monto_recibido = montoRecibido,
                        cambio = cambioCalculado,
                        notas = notas?.ifBlank { null }
                    )
                    val generatedVentaId = ventaDao.insertVenta(ventaEntity)

                    // 4. Actualizar id_venta en los detalles y en los movimientos e insertarlos
                    val finalizedDetalles = detallesToInsert.map { it.copy(id_venta = generatedVentaId) }
                    ventaDao.insertDetalles(finalizedDetalles)

                    for (lote in lotesToUpdate) {
                        loteDao.updateLote(lote)
                    }

                    for (movimiento in movimientosToInsert) {
                        movimientoDao.insertMovimiento(movimiento.copy(motivo = "Venta POS #$generatedVentaId"))
                    }

                    // 5. Preparar el recibo generado
                    receiptResult = VentaReceipt(
                        idVenta = generatedVentaId,
                        fecha = timestamp,
                        items = receiptItems,
                        totalVenta = totalVenta,
                        costoTotal = costoTotalAcumulado,
                        metodoPago = metodoPago,
                        montoRecibido = montoRecibido,
                        cambio = cambioCalculado,
                        notas = notas
                    )
                }

                _saleSuccessReceipt.value = receiptResult
                clearCart()
                _isProcessingSale.value = false
                onComplete(true, null)
            } catch (e: Exception) {
                _isProcessingSale.value = false
                onComplete(false, e.localizedMessage ?: "Error desconocido al procesar la venta")
            }
        }
    }
}

class SalesViewModelFactory(
    private val database: InventaryDatabase,
    private val productoDao: ProductoDao,
    private val loteDao: LoteDao,
    private val ventaDao: VentaDao,
    private val movimientoDao: MovimientoDao,
    private val sessionManager: SessionManager
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SalesViewModel::class.java)) {
            return SalesViewModel(
                database,
                productoDao,
                loteDao,
                ventaDao,
                movimientoDao,
                sessionManager
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
