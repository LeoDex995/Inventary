package com.example.inventary.ui.sales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventary.data.dao.DetalleVentaConProducto
import com.example.inventary.data.entity.Producto
import com.example.inventary.data.entity.ProductoConStock
import com.example.inventary.data.entity.Venta
import com.example.inventary.data.remote.dto.CartPresenceItem
import com.example.inventary.data.remote.dto.PosPresencePayload
import com.example.inventary.data.repository.SalesRepository
import com.example.inventary.data.repository.SyncRepository
import com.example.inventary.ui.util.ErrorMessageParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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

data class ValidatedCartItem(
    val cartItem: CartItem,
    val liveStockDisponible: Int,
    val isOverStock: Boolean
) {
    val subtotal: Double
        get() = cartItem.subtotal
}

data class ReceiptItem(
    val productoNombre: String,
    val cantidad: Int,
    val precioUnitario: Double,
    val subtotal: Double
)

data class VentaReceipt(
    val idVenta: Long,
    val numeroVenta: Int = 1,
    val fecha: Long,
    val items: List<ReceiptItem>,
    val totalVenta: Double,
    val costoTotal: Double,
    val metodoPago: String,
    val montoRecibido: Double?,
    val cambio: Double?,
    val notas: String?,
    val nombreVendedor: String = "Usuario"
)

@OptIn(ExperimentalCoroutinesApi::class)
class SalesViewModel(
    private val salesRepository: SalesRepository,
    private val syncRepository: SyncRepository
) : ViewModel() {

    val userId: StateFlow<Long?> = salesRepository.loggedInUserId.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        null
    )

    val activeNegocioId: StateFlow<Long?> = salesRepository.activeNegocioId.stateIn(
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

    // Mapa global reactivo sin filtros de existencias (P0: Solución definitiva bug falso Stock: 0)
    val allProductsWithStock: StateFlow<List<ProductoConStock>> = activeNegocioId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList<ProductoConStock>())
        else salesRepository.getAvailableProducts(id)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val stockByProductId: StateFlow<Map<Long, Int>> = allProductsWithStock.map { list ->
        list.associate { it.producto.id_producto to it.stockTotal }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyMap()
    )

    // Productos filtrados exclusivamente para el explorador visual del catálogo rápido
    val availableProducts: StateFlow<List<ProductoConStock>> = combine(
        allProductsWithStock,
        catalogSearchQuery,
        catalogSelectedCategory
    ) { list, query, category ->
        list.filter { item ->
            val matchesQuery = query.isBlank() || 
                item.producto.nombre.contains(query, ignoreCase = true) ||
                item.producto.codigo_barras.contains(query, ignoreCase = true) ||
                item.producto.categoria.contains(query, ignoreCase = true)
            val matchesCategory = category == null || item.producto.categoria.equals(category, ignoreCase = true)
            matchesQuery && matchesCategory
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    // Historial de ventas del negocio activo
    val salesHistory: StateFlow<List<Venta>> = activeNegocioId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList<Venta>())
        else salesRepository.getSalesHistory(id)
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

    // Capa 2: Validación reactiva de stock disponible contra el inventario vivo no filtrado
    val validatedCartItems: StateFlow<List<ValidatedCartItem>> = combine(
        _cartItems,
        stockByProductId
    ) { cartList, stockMap ->
        cartList.map { item ->
            val isControlled = item.producto.controlar_stock
            val liveStock = if (!isControlled) Int.MAX_VALUE else (stockMap[item.producto.id_producto] ?: 0)
            ValidatedCartItem(
                cartItem = item.copy(stockDisponible = liveStock),
                liveStockDisponible = liveStock,
                isOverStock = if (!isControlled) false else item.cantidad > liveStock
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hasStockConflict: StateFlow<Boolean> = validatedCartItems.map { list ->
        list.any { it.isOverStock }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // Capa 3: Monitoreo en tiempo real de productos reservados en carritos de otros vendedores (CON-02)
    val otherSellersCartItems: StateFlow<Map<String, Int>> = syncRepository.otherUsersPresence.map { presenceList ->
        val map = mutableMapOf<String, Int>()
        for (p in presenceList) {
            for (item in p.items) {
                map[item.productoSupabaseId] = (map[item.productoSupabaseId] ?: 0) + item.cantidad
            }
        }
        map
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private fun broadcastCartPresence() {
        viewModelScope.launch {
            val activeUid = salesRepository.activeNegocioUid.first() ?: return@launch
            val currentUid = salesRepository.loggedInSupabaseUid.first() ?: return@launch
            val payload = PosPresencePayload(
                userId = currentUid,
                userName = "Cajero",
                items = _cartItems.value
                    .filter { it.producto.controlar_stock }
                    .map {
                        CartPresenceItem(
                            productoSupabaseId = it.producto.supabase_id,
                            cantidad = it.cantidad
                        )
                    }
            )
            syncRepository.trackPosPresence(activeUid, payload, viewModelScope)
        }
    }

    fun adjustCartToAvailableStock() {
        val currentValidated = validatedCartItems.value
        val adjusted = currentValidated.mapNotNull { item ->
            if (item.cartItem.producto.controlar_stock && item.liveStockDisponible <= 0) {
                null
            } else {
                val adjustedQty = if (item.cartItem.producto.controlar_stock) {
                    item.cartItem.cantidad.coerceAtMost(item.liveStockDisponible)
                } else {
                    item.cartItem.cantidad
                }
                item.cartItem.copy(cantidad = adjustedQty, stockDisponible = item.liveStockDisponible)
            }
        }
        _cartItems.value = adjusted
        broadcastCartPresence()
    }

    fun addToCart(producto: Producto, stockDisponible: Int, quantity: Int = 1, customPrice: Double? = null): Boolean {
        if (producto.controlar_stock && stockDisponible <= 0) return false

        val currentList = _cartItems.value.toMutableList()
        val index = currentList.indexOfFirst { it.producto.id_producto == producto.id_producto }
        val effectiveStock = if (producto.controlar_stock) stockDisponible else Int.MAX_VALUE

        if (index >= 0) {
            val existing = currentList[index]
            val newQty = if (producto.controlar_stock) {
                (existing.cantidad + quantity).coerceAtMost(effectiveStock)
            } else {
                existing.cantidad + quantity
            }
            val price = customPrice ?: existing.precioUnitario
            currentList[index] = existing.copy(cantidad = newQty, precioUnitario = price, stockDisponible = effectiveStock)
        } else {
            val initQty = if (producto.controlar_stock) quantity.coerceIn(1, effectiveStock) else quantity.coerceAtLeast(1)
            val price = customPrice ?: if (producto.precio_venta > 0.0) producto.precio_venta else 0.0
            currentList.add(
                CartItem(
                    producto = producto,
                    cantidad = initQty,
                    precioUnitario = price,
                    stockDisponible = effectiveStock
                )
            )
        }
        _cartItems.value = currentList
        broadcastCartPresence()
        return true
    }

    fun agregarProductoAlCarrito(producto: Producto, cantidad: Int = 1, customPrice: Double? = null, onResult: ((Boolean, String) -> Unit)? = null): Boolean {
        val stock = stockByProductId.value[producto.id_producto] ?: 0
        if (producto.controlar_stock && stock <= 0) {
            onResult?.invoke(false, "El producto '${producto.nombre}' no tiene stock disponible")
            return false
        }
        val added = addToCart(producto, stock, cantidad, customPrice)
        if (added) {
            onResult?.invoke(true, "Añadido: ${producto.nombre}")
        } else {
            onResult?.invoke(false, "No fue posible añadir '${producto.nombre}'")
        }
        return added
    }

    fun addByBarcode(barcode: String, onResult: (Boolean, String) -> Unit) {
        val cleanBarcode = barcode.trim()
        val products = allProductsWithStock.value
        val found = products.find { it.producto.codigo_barras.trim().equals(cleanBarcode, ignoreCase = true) }

        if (found == null) {
            onResult(false, "No se encontró ningún producto con código '$cleanBarcode'")
            return
        }

        if (found.producto.controlar_stock && found.stockTotal <= 0) {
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
                val safeQty = if (item.producto.controlar_stock) {
                    newQuantity.coerceAtMost(item.stockDisponible)
                } else {
                    newQuantity
                }
                currentList[index] = item.copy(cantidad = safeQty)
            }
            _cartItems.value = currentList
            broadcastCartPresence()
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
        broadcastCartPresence()
    }

    fun clearCart() {
        _cartItems.value = emptyList()
        broadcastCartPresence()
        viewModelScope.launch {
            syncRepository.clearPosPresence()
        }
    }

    fun dismissReceipt() {
        _saleSuccessReceipt.value = null
    }

    fun loadHistoricalSaleDetails(venta: Venta) {
        viewModelScope.launch(Dispatchers.IO) {
            val details = salesRepository.getHistoricalSaleDetails(venta.id_venta)
            _selectedHistoricalSaleDetails.value = Pair(venta, details)
        }
    }

    fun dismissHistoricalSaleDetails() {
        _selectedHistoricalSaleDetails.value = null
    }

    fun processCheckout(
        metodoPago: String,
        montoRecibido: Double?,
        notas: String?,
        descuento: Double = 0.0,
        onComplete: (Boolean, String?) -> Unit
    ) {
        val currentUserId = userId.value
        if (currentUserId == null) {
            onComplete(false, "No hay sesión de usuario activa")
            return
        }

        if (hasStockConflict.value) {
            onComplete(false, "No se puede cobrar: algunos productos superan el stock disponible. Ajusta el carrito antes de cobrar.")
            return
        }

        val itemsToSell = _cartItems.value
        if (itemsToSell.isEmpty()) {
            onComplete(false, "El carrito de ventas está vacío")
            return
        }

        val totalVenta = (itemsToSell.sumOf { it.subtotal } - descuento).coerceAtLeast(0.0)
        if (metodoPago == "EFECTIVO" && montoRecibido != null && montoRecibido < totalVenta) {
            onComplete(false, "El monto recibido no puede ser menor al total de la venta")
            return
        }

        _isProcessingSale.value = true

        viewModelScope.launch(Dispatchers.IO) {
            val result = salesRepository.processCheckout(
                itemsToSell = itemsToSell,
                metodoPago = metodoPago,
                montoRecibido = montoRecibido,
                notas = notas,
                descuento = descuento
            )
            result.onSuccess { receipt ->
                _saleSuccessReceipt.value = receipt
                clearCart()
                _isProcessingSale.value = false
                onComplete(true, null)
            }.onFailure { e ->
                _isProcessingSale.value = false
                onComplete(false, ErrorMessageParser.parse(e, "Error desconocido al procesar la venta"))
            }
        }
    }

    // --- GESTIÓN DE MERMAS (1 PRODUCTO A LA VEZ + LOTE OPCIONAL / FEFO) ---
    private val _mermaProductoSeleccionado = MutableStateFlow<ProductoConStock?>(null)
    val mermaProductoSeleccionado: StateFlow<ProductoConStock?> = _mermaProductoSeleccionado.asStateFlow()

    private val _mermaCantidad = MutableStateFlow(1)
    val mermaCantidad: StateFlow<Int> = _mermaCantidad.asStateFlow()

    private val _mermaLoteSeleccionado = MutableStateFlow<com.example.inventary.data.entity.Lote?>(null)
    val mermaLoteSeleccionado: StateFlow<com.example.inventary.data.entity.Lote?> = _mermaLoteSeleccionado.asStateFlow()

    private val _mermaMotivo = MutableStateFlow("")
    val mermaMotivo: StateFlow<String> = _mermaMotivo.asStateFlow()

    val mermaLotesDisponibles: StateFlow<List<com.example.inventary.data.entity.Lote>> = _mermaProductoSeleccionado.flatMapLatest { prod ->
        if (prod == null) flowOf(emptyList())
        else salesRepository.getLotesDisponiblesPorProducto(prod.producto.id_producto)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isProcessingMerma = MutableStateFlow(false)
    val isProcessingMerma: StateFlow<Boolean> = _isProcessingMerma.asStateFlow()

    fun seleccionarProductoMerma(productoConStock: ProductoConStock) {
        _mermaProductoSeleccionado.value = productoConStock
        _mermaCantidad.value = 1
        _mermaLoteSeleccionado.value = null
    }

    fun deseleccionarProductoMerma() {
        _mermaProductoSeleccionado.value = null
        _mermaCantidad.value = 1
        _mermaLoteSeleccionado.value = null
        _mermaMotivo.value = ""
    }

    fun setMermaCantidad(cantidad: Int) {
        val maxStock = _mermaLoteSeleccionado.value?.cantidad_actual ?: _mermaProductoSeleccionado.value?.stockTotal ?: 1
        _mermaCantidad.value = cantidad.coerceIn(1, maxStock.coerceAtLeast(1))
    }

    fun setMermaLote(lote: com.example.inventary.data.entity.Lote?) {
        _mermaLoteSeleccionado.value = lote
        val maxStock = lote?.cantidad_actual ?: _mermaProductoSeleccionado.value?.stockTotal ?: 1
        if (_mermaCantidad.value > maxStock) {
            _mermaCantidad.value = maxStock.coerceAtLeast(1)
        }
    }

    fun setMermaMotivo(motivo: String) {
        _mermaMotivo.value = motivo
    }

    fun registrarMerma(onComplete: (Boolean, String?) -> Unit) {
        val prod = _mermaProductoSeleccionado.value
        if (prod == null) {
            onComplete(false, "Selecciona un producto para registrar la merma")
            return
        }
        val motivo = _mermaMotivo.value.trim()
        if (motivo.isBlank()) {
            onComplete(false, "El motivo de la merma es obligatorio")
            return
        }
        val cantidad = _mermaCantidad.value
        val maxStock = _mermaLoteSeleccionado.value?.cantidad_actual ?: prod.stockTotal
        if (cantidad <= 0 || cantidad > maxStock) {
            onComplete(false, "La cantidad ingresada supera el stock disponible ($maxStock uds)")
            return
        }

        _isProcessingMerma.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val result = salesRepository.registrarMerma(
                productoId = prod.producto.id_producto,
                cantidad = cantidad,
                motivo = motivo,
                loteId = _mermaLoteSeleccionado.value?.id_lote
            )
            result.onSuccess {
                _isProcessingMerma.value = false
                deseleccionarProductoMerma()
                onComplete(true, "Merma de $cantidad uds registrada correctamente")
            }.onFailure { e ->
                _isProcessingMerma.value = false
                onComplete(false, ErrorMessageParser.parse(e, "Error al registrar la merma"))
            }
        }
    }
}

class SalesViewModelFactory(
    private val salesRepository: SalesRepository,
    private val syncRepository: SyncRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SalesViewModel::class.java)) {
            return SalesViewModel(salesRepository, syncRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
