package com.example.inventary.ui.inventory

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventary.R
import com.example.inventary.data.entity.Gasto
import com.example.inventary.data.entity.LoteConProducto
import com.example.inventary.data.entity.ProductoConStock
import com.example.inventary.data.entity.Usuario
import com.example.inventary.data.entity.Venta
import com.example.inventary.data.repository.InventoryRepository
import com.example.inventary.ui.util.ErrorMessageParser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class DailyCashFlow(
    val dayStartMillis: Long,
    val flujoNeto: Double
)

enum class ProductStockFilter(@param:StringRes val labelRes: Int) {
    ALL(R.string.filter_all),
    IN_STOCK(R.string.filter_in_stock),
    LOW_STOCK(R.string.filter_low_stock),
    OUT_OF_STOCK(R.string.filter_out_of_stock)
}

enum class LoteStatusFilter(@param:StringRes val labelRes: Int) {
    ALL(R.string.filter_all),
    AVAILABLE(R.string.lote_filter_available),
    EXPIRING_SOON(R.string.lote_filter_expiring),
    EXPIRED(R.string.lote_filter_expired),
    EMPTY(R.string.filter_out_of_stock)
}

class InventoryViewModel(
    private val repository: InventoryRepository
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentUser: StateFlow<Usuario?> = repository.loggedInUserId
        .filterNotNull()
        .flatMapLatest { userId -> repository.getUsuarioByIdFlow(userId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeNegocioNombre: StateFlow<String?> = repository.activeNegocioNombre
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeNegocioRol: StateFlow<String?> = repository.activeNegocioRol
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val canManageDestructiveActions: StateFlow<Boolean> = activeNegocioRol
        .map { r ->
            val role = r?.uppercase()
            role == "PROPIETARIO" || role == "ADMIN"
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val canModifyStock: StateFlow<Boolean> = activeNegocioRol
        .map { r -> r?.uppercase() != "VISITANTE" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val canViewFinancialCosts: StateFlow<Boolean> = activeNegocioRol
        .map { r ->
            val role = r?.uppercase()
            role == "PROPIETARIO" || role == "ADMIN"
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val searchQueryProductos = MutableStateFlow("")
    val searchQueryLotes = MutableStateFlow("")

    val productFilter = MutableStateFlow(ProductStockFilter.ALL)
    val loteFilter = MutableStateFlow(LoteStatusFilter.ALL)

    // Flujo base sin filtrar para métricas y KPIs
    @OptIn(ExperimentalCoroutinesApi::class)
    val baseProductosConStock: StateFlow<List<ProductoConStock>> = repository.activeNegocioId
        .filterNotNull()
        .flatMapLatest { negocioId -> repository.getProductosConStock(negocioId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val baseLotesConProducto: StateFlow<List<LoteConProducto>> = repository.activeNegocioId
        .filterNotNull()
        .flatMapLatest { negocioId -> repository.getLotesConProductoFEFO(negocioId) }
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
                ProductStockFilter.IN_STOCK -> !item.producto.controlar_stock || item.stockTotal > 5
                ProductStockFilter.LOW_STOCK -> item.producto.controlar_stock && item.stockTotal in 1..5
                ProductStockFilter.OUT_OF_STOCK -> item.producto.controlar_stock && item.stockTotal == 0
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
        .map { list -> list.filter { it.producto.controlar_stock && it.stockTotal in 1..5 } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val productosAgotados: StateFlow<List<ProductoConStock>> = baseProductosConStock
        .map { list -> list.filter { it.producto.controlar_stock && it.stockTotal == 0 } }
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

    @OptIn(ExperimentalCoroutinesApi::class)
    val ventasHoy: StateFlow<List<com.example.inventary.data.entity.Venta>> = repository.activeNegocioId
        .filterNotNull()
        .flatMapLatest { negocioId -> repository.getVentasDelDiaFlow(negocioId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ingresosHoy: StateFlow<Double> = ventasHoy
        .map { list -> list.sumOf { it.total_venta } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val cantidadVentasHoy: StateFlow<Int> = ventasHoy
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val gananciaHoy: StateFlow<Double> = ventasHoy
        .map { list -> list.sumOf { (it.total_venta - it.costo_total).coerceAtLeast(0.0) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val ventasDelNegocio: StateFlow<List<Venta>> = repository.activeNegocioId
        .flatMapLatest { negocioId ->
            if (negocioId == null) flowOf(emptyList())
            else repository.getVentasPorNegocioFlow(negocioId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val gastosDelNegocio: StateFlow<List<Gasto>> = repository.activeNegocioUid
        .flatMapLatest { negocioUid ->
            if (negocioUid.isNullOrBlank()) flowOf(emptyList())
            else repository.getGastosPorNegocioFlow(negocioUid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * DASH-01: Flujo de caja neto diario (ingresos por ventas - gastos operativos)
     * para los últimos 7 días con actividad registrada.
     */
    val ultimosDiasBalance: StateFlow<List<DailyCashFlow>> = combine(
        ventasDelNegocio,
        gastosDelNegocio
    ) { ventas, gastos ->
        val ventasPorDia = ventas
            .groupBy { normalizeToStartOfDay(it.fecha_venta) }
            .mapValues { (_, list) -> list.sumOf { it.total_venta } }
        val gastosPorDia = gastos
            .groupBy { normalizeToStartOfDay(it.fecha_gasto) }
            .mapValues { (_, list) -> list.sumOf { it.monto } }

        (ventasPorDia.keys + gastosPorDia.keys)
            .sortedDescending()
            .take(7)
            .map { dayStart ->
                DailyCashFlow(
                    dayStartMillis = dayStart,
                    flujoNeto = (ventasPorDia[dayStart] ?: 0.0) - (gastosPorDia[dayStart] ?: 0.0)
                )
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun normalizeToStartOfDay(timestampMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timestampMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private val _operationError = MutableStateFlow<String?>(null)
    val operationError: StateFlow<String?> = _operationError.asStateFlow()

    fun clearError() {
        _operationError.value = null
    }

    fun addProducto(
        codigoBarras: String,
        nombre: String,
        categoria: String,
        precioVenta: Double = 0.0,
        tipoItem: String = "PRODUCTO",
        controlarStock: Boolean = true,
        imageBytes: ByteArray? = null,
        onSuccess: (Long) -> Unit
    ) {
        viewModelScope.launch {
            _operationError.value = null
            val result = repository.addProducto(codigoBarras, nombre, categoria, precioVenta, tipoItem, controlarStock, imageBytes)
            result.onSuccess { newId ->
                onSuccess(newId)
            }.onFailure { e ->
                _operationError.value = ErrorMessageParser.parse(e, "Error al guardar el producto")
            }
        }
    }

    fun uploadProductImage(productoId: Long, imageBytes: ByteArray, onComplete: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val result = repository.uploadProductImage(productoId, imageBytes)
            result.onSuccess { url ->
                onComplete(true, url)
            }.onFailure { e ->
                val msg = ErrorMessageParser.parse(e, "Error al subir imagen del producto")
                _operationError.value = msg
                onComplete(false, msg)
            }
        }
    }

    fun removeProductImage(productoId: Long, onComplete: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val result = repository.removeProductImage(productoId)
            result.onSuccess {
                onComplete(true, null)
            }.onFailure { e ->
                val msg = ErrorMessageParser.parse(e, "Error al eliminar imagen del producto")
                _operationError.value = msg
                onComplete(false, msg)
            }
        }
    }

    fun addLote(
        idProducto: Long,
        cantidad: Int,
        costoTotalLote: Double,
        fechaVencimiento: Long?,
        motivo: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _operationError.value = null
            val result = repository.addLote(idProducto, cantidad, costoTotalLote, fechaVencimiento, motivo)
            result.onSuccess {
                onSuccess()
            }.onFailure { e ->
                _operationError.value = ErrorMessageParser.parse(e, "Error al registrar el lote")
            }
        }
    }

    fun updateProducto(
        idProducto: Long,
        codigoBarras: String,
        nombre: String,
        categoria: String,
        precioVenta: Double = 0.0,
        tipoItem: String = "PRODUCTO",
        controlarStock: Boolean = true,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _operationError.value = null
            val result = repository.updateProducto(idProducto, codigoBarras, nombre, categoria, precioVenta, tipoItem, controlarStock)
            result.onSuccess {
                onSuccess()
            }.onFailure { e ->
                _operationError.value = ErrorMessageParser.parse(e, "Error al actualizar el producto")
            }
        }
    }

    fun deleteProducto(idProducto: Long, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _operationError.value = null
            if (!canManageDestructiveActions.value) {
                _operationError.value = "Permiso denegado: solo el Propietario o un Administrador pueden eliminar productos."
                return@launch
            }
            val result = repository.deleteProducto(idProducto)
            result.onSuccess {
                onSuccess()
            }.onFailure { e ->
                _operationError.value = ErrorMessageParser.parse(e, "Error al eliminar el producto")
            }
        }
    }

    fun updateLote(
        idLote: Long,
        cantidadActual: Int,
        costoTotalLote: Double,
        fechaVencimiento: Long?,
        motivo: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _operationError.value = null
            val result = repository.updateLote(idLote, cantidadActual, costoTotalLote, fechaVencimiento, motivo)
            result.onSuccess {
                onSuccess()
            }.onFailure { e ->
                _operationError.value = ErrorMessageParser.parse(e, "Error al actualizar el lote")
            }
        }
    }

    fun deleteLote(idLote: Long, motivo: String = "Eliminación de lote", onSuccess: () -> Unit) {
        viewModelScope.launch {
            _operationError.value = null
            if (!canManageDestructiveActions.value) {
                _operationError.value = "Permiso denegado: solo el Propietario o un Administrador pueden eliminar lotes."
                return@launch
            }
            val result = repository.deleteLote(idLote, motivo)
            result.onSuccess {
                onSuccess()
            }.onFailure { e ->
                _operationError.value = ErrorMessageParser.parse(e, "Error al eliminar el lote")
            }
        }
    }
}

class InventoryViewModelFactory(
    private val repository: InventoryRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(InventoryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return InventoryViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
