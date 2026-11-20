package com.example.inventary.ui.sales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventary.data.dao.DetalleVentaConProducto
import com.example.inventary.data.entity.Producto
import com.example.inventary.data.entity.ProductoConStock
import com.example.inventary.data.entity.Venta
import com.example.inventary.data.repository.SalesRepository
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
    private val salesRepository: SalesRepository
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

    // Productos activos con existencias para vender en el negocio activo
    val availableProducts: StateFlow<List<ProductoConStock>> = activeNegocioId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList<ProductoConStock>())
        else salesRepository.getAvailableProducts(id)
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
            val result = salesRepository.processCheckout(
                itemsToSell = itemsToSell,
                metodoPago = metodoPago,
                montoRecibido = montoRecibido,
                notas = notas
            )
            result.onSuccess { receipt ->
                _saleSuccessReceipt.value = receipt
                clearCart()
                _isProcessingSale.value = false
                onComplete(true, null)
            }.onFailure { e ->
                _isProcessingSale.value = false
                onComplete(false, e.localizedMessage ?: "Error desconocido al procesar la venta")
            }
        }
    }
}

class SalesViewModelFactory(
    private val salesRepository: SalesRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SalesViewModel::class.java)) {
            return SalesViewModel(salesRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
