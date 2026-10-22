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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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

    @OptIn(ExperimentalCoroutinesApi::class)
    val productosConStock: StateFlow<List<ProductoConStock>> = sessionManager.loggedInUserId
        .filterNotNull()
        .flatMapLatest { userId -> productoDao.getProductosConStock(userId) }
        .combine(searchQueryProductos) { list, query ->
            if (query.isBlank()) list else list.filter { it.producto.nombre.contains(query, ignoreCase = true) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val lotesConProducto: StateFlow<List<LoteConProducto>> = sessionManager.loggedInUserId
        .filterNotNull()
        .flatMapLatest { userId -> loteDao.getLotesConProductoPorUsuario(userId) }
        .combine(searchQueryLotes) { list, query ->
            if (query.isBlank()) list else list.filter { it.producto_nombre.contains(query, ignoreCase = true) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addProducto(codigoBarras: String, nombre: String, categoria: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val userId = sessionManager.loggedInUserId.first() ?: return@launch
            
            val producto = Producto(
                id_usuario = userId,
                codigo_barras = codigoBarras,
                nombre = nombre,
                categoria = categoria,
                ruta_imagen = null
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
                motivo_ingreso = motivo
            )
            loteDao.insertLote(lote)
            onSuccess()
        }
    }

    fun updateProducto(idProducto: Long, codigoBarras: String, nombre: String, categoria: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val existing = productoDao.getProductoById(idProducto) ?: return@launch
            val updated = existing.copy(
                codigo_barras = codigoBarras,
                nombre = nombre,
                categoria = categoria
            )
            productoDao.updateProducto(updated)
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
                motivo_ingreso = motivo
            )
            loteDao.updateLote(updated)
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
