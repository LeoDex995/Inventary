package com.example.inventary.ui.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventary.data.SessionManager
import com.example.inventary.data.dao.LoteDao
import com.example.inventary.data.dao.ProductoDao
import com.example.inventary.data.dao.UsuarioDao
import com.example.inventary.data.entity.Lote
import com.example.inventary.data.entity.LoteConProducto
import com.example.inventary.data.entity.Producto
import com.example.inventary.data.entity.ProductoConStock
import com.example.inventary.data.entity.Usuario
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ProductStockFilter(val label: String) {
    ALL("Todos"),
    IN_STOCK("En Stock"),
    LOW_STOCK("Stock Bajo (≤5)"),
    OUT_OF_STOCK("Agotados")
}

enum class LoteStatusFilter(val label: String) {
    ALL("Todos"),
    AVAILABLE("Disponibles"),
    EXPIRING_SOON("Por Vencer (≤30d)"),
    EXPIRED("Vencidos"),
    EMPTY("Agotados")
}

class InventoryViewModel(
    private val productoDao: ProductoDao,
    private val loteDao: LoteDao,
    private val usuarioDao: UsuarioDao,
    private val sessionManager: SessionManager
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentUser: StateFlow<Usuario?> = sessionManager.loggedInUserId
        .filterNotNull()
        .flatMapLatest { userId -> usuarioDao.getUsuarioByIdFlow(userId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val searchQueryProductos = MutableStateFlow("")
    val searchQueryLotes = MutableStateFlow("")

    val productFilter = MutableStateFlow(ProductStockFilter.ALL)
    val loteFilter = MutableStateFlow(LoteStatusFilter.ALL)

    // Flujo base sin filtrar para métricas y KPIs
    @OptIn(ExperimentalCoroutinesApi::class)
    val baseProductosConStock: StateFlow<List<ProductoConStock>> = sessionManager.loggedInUserId
        .filterNotNull()
        .flatMapLatest { userId -> productoDao.getProductosConStock(userId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val baseLotesConProducto: StateFlow<List<LoteConProducto>> = sessionManager.loggedInUserId
        .filterNotNull()
        .flatMapLatest { userId -> loteDao.getLotesConProductoFEFO(userId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Flujo reactivo filtrado de Productos (Búsqueda + Chip Filter)
    val productosConStock: StateFlow<List<ProductoConStock>> = combine(
        baseProductosConStock,
        searchQueryProductos,
        productFilter
    ) { list, query, filter ->
        list.filter { item ->
            val matchesQuery = query.isBlank() ||
                item.producto.nombre.contains(query, ignoreCase = true) ||
                item.producto.categoria.contains(query, ignoreCase = true) ||
                item.producto.codigo_barras.contains(query, ignoreCase = true)

            val matchesFilter = when (filter) {
                ProductStockFilter.ALL -> true
                ProductStockFilter.IN_STOCK -> item.stockTotal > 5
                ProductStockFilter.LOW_STOCK -> item.stockTotal in 1..5
                ProductStockFilter.OUT_OF_STOCK -> item.stockTotal == 0
            }

            matchesQuery && matchesFilter
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Flujo reactivo filtrado de Lotes (Búsqueda + FEFO + Chip Filter)
    val lotesConProducto: StateFlow<List<LoteConProducto>> = combine(
        baseLotesConProducto,
        searchQueryLotes,
        loteFilter
    ) { list, query, filter ->
        val now = System.currentTimeMillis()
        val thirtyDaysMillis = 30L * 24 * 60 * 60 * 1000

        list.filter { item ->
            val matchesQuery = query.isBlank() ||
                item.producto_nombre.contains(query, ignoreCase = true) ||
                item.lote.motivo_ingreso.contains(query, ignoreCase = true)

            val matchesFilter = when (filter) {
                LoteStatusFilter.ALL -> true
                LoteStatusFilter.AVAILABLE -> item.lote.cantidad_actual > 0
                LoteStatusFilter.EXPIRING_SOON -> {
                    val venc = item.lote.fecha_vencimiento
                    venc != null && venc > now && venc <= (now + thirtyDaysMillis) && item.lote.cantidad_actual > 0
                }
                LoteStatusFilter.EXPIRED -> {
                    val venc = item.lote.fecha_vencimiento
                    venc != null && venc <= now && item.lote.cantidad_actual > 0
                }
                LoteStatusFilter.EMPTY -> item.lote.cantidad_actual == 0
            }

            matchesQuery && matchesFilter
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Métricas del Dashboard (KPIs en tiempo real)
    val totalProductosCount: StateFlow<Int> = baseProductosConStock
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalStockUnidades: StateFlow<Int> = baseProductosConStock
        .map { list -> list.sumOf { it.stockTotal } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val productosBajoStock: StateFlow<List<ProductoConStock>> = baseProductosConStock
        .map { list -> list.filter { it.stockTotal in 1..5 } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val productosAgotados: StateFlow<List<ProductoConStock>> = baseProductosConStock
        .map { list -> list.filter { it.stockTotal == 0 } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val valorTotalInventario: StateFlow<Double> = baseLotesConProducto
        .map { list -> list.sumOf { it.lote.cantidad_actual * it.lote.costo_unitario } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val lotesRecientes: StateFlow<List<LoteConProducto>> = baseLotesConProducto
        .map { list -> list.take(5) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lotesPorVencer: StateFlow<List<LoteConProducto>> = baseLotesConProducto
        .map { list ->
            val now = System.currentTimeMillis()
            val thirtyDaysMillis = 30L * 24 * 60 * 60 * 1000
            list.filter {
                it.lote.cantidad_actual > 0 &&
                it.lote.fecha_vencimiento != null &&
                it.lote.fecha_vencimiento!! <= (now + thirtyDaysMillis)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addProducto(codigoBarras: String, nombre: String, categoria: String, precioVenta: Double = 0.0, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val userId = sessionManager.loggedInUserId.first() ?: return@launch
            
            val producto = Producto(
                id_usuario = userId,
                codigo_barras = codigoBarras.trim(),
                nombre = nombre.trim(),
                categoria = categoria.trim(),
                precio_venta = precioVenta,
                ruta_imagen = null,
                activo = true
            )
            productoDao.insertProducto(producto)
            onSuccess()
        }
    }

    fun addLote(
        idProducto: Long,
        cantidad: Int,
        costoUnitario: Double,
        fechaVencimiento: Long?,
        motivo: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val lote = Lote(
                id_producto = idProducto,
                cantidad_inicial = cantidad,
                cantidad_actual = cantidad,
                costo_unitario = costoUnitario,
                fecha_adquisicion = System.currentTimeMillis(),
                fecha_vencimiento = fechaVencimiento,
                motivo_ingreso = motivo.trim().ifEmpty { "Abastecimiento" }
            )
            loteDao.insertLote(lote)
            onSuccess()
        }
    }

    fun updateProducto(idProducto: Long, codigoBarras: String, nombre: String, categoria: String, precioVenta: Double = 0.0, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val existing = productoDao.getProductoById(idProducto) ?: return@launch
            val updated = existing.copy(
                codigo_barras = codigoBarras.trim(),
                nombre = nombre.trim(),
                categoria = categoria.trim(),
                precio_venta = precioVenta
            )
            productoDao.updateProducto(updated)
            onSuccess()
        }
    }

    fun deleteProducto(idProducto: Long, onSuccess: () -> Unit) {
        viewModelScope.launch {
            productoDao.deactivateProducto(idProducto)
            onSuccess()
        }
    }

    fun updateLote(idLote: Long, cantidadActual: Int, costoUnitario: Double, fechaVencimiento: Long?, motivo: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val existing = loteDao.getLoteById(idLote) ?: return@launch
            val updated = existing.copy(
                cantidad_actual = cantidadActual,
                costo_unitario = costoUnitario,
                fecha_vencimiento = fechaVencimiento,
                motivo_ingreso = motivo.trim()
            )
            loteDao.updateLote(updated)
            onSuccess()
        }
    }

    fun deleteLote(idLote: Long, onSuccess: () -> Unit) {
        viewModelScope.launch {
            loteDao.deleteLoteById(idLote)
            onSuccess()
        }
    }
}

class InventoryViewModelFactory(
    private val productoDao: ProductoDao,
    private val loteDao: LoteDao,
    private val usuarioDao: UsuarioDao,
    private val sessionManager: SessionManager
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(InventoryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return InventoryViewModel(productoDao, loteDao, usuarioDao, sessionManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
