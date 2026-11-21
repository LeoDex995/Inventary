package com.example.inventary.ui.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventary.data.SessionManager
import com.example.inventary.data.entity.Gasto
import com.example.inventary.data.entity.Lote
import com.example.inventary.data.entity.ProductoConStock
import com.example.inventary.data.repository.ExpenseRepository
import com.example.inventary.data.repository.SalesRepository
import com.example.inventary.ui.util.ErrorMessageParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class ExpensesViewModel(
    private val expenseRepository: ExpenseRepository,
    private val salesRepository: SalesRepository,
    private val sessionManager: SessionManager
) : ViewModel() {

    val activeNegocioUid: StateFlow<String?> = sessionManager.activeNegocioUid.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        null
    )

    val activeNegocioId: StateFlow<Long?> = sessionManager.activeNegocioId.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        null
    )

    val userRole: StateFlow<String?> = sessionManager.activeNegocioRol.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        null
    )

    // Formulario de Gasto
    val tituloGasto = MutableStateFlow("")
    val montoGasto = MutableStateFlow("")
    val descripcionGasto = MutableStateFlow("")

    private val _isSubmittingGasto = MutableStateFlow(false)
    val isSubmittingGasto: StateFlow<Boolean> = _isSubmittingGasto.asStateFlow()

    // Límites de tiempo del día actual
    private fun getStartOfDayMs(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun getEndOfDayMs(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    // Listado de Gastos del día actual
    val gastosDelDia: StateFlow<List<Gasto>> = activeNegocioUid.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) {
            flowOf(emptyList())
        } else {
            expenseRepository.getGastosDelDia(uid, getStartOfDayMs(), getEndOfDayMs())
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    fun guardarGasto(onResult: (Boolean, String?) -> Unit) {
        val titulo = tituloGasto.value.trim()
        val montoStr = montoGasto.value.trim().replace(',', '.')
        val monto = montoStr.toDoubleOrNull()
        val descripcion = descripcionGasto.value.trim().ifBlank { null }

        if (titulo.isBlank()) {
            onResult(false, "El título del gasto es obligatorio")
            return
        }
        if (monto == null || monto <= 0.0) {
            onResult(false, "El monto del gasto debe ser mayor a 0")
            return
        }

        val rol = userRole.value?.uppercase()
        if (rol == "VISITANTE") {
            onResult(false, "Modo Visitante: No tienes permisos para registrar gastos")
            return
        }

        _isSubmittingGasto.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val result = expenseRepository.registrarGasto(
                titulo = titulo,
                monto = monto,
                descripcion = descripcion
            )
            result.onSuccess {
                tituloGasto.value = ""
                montoGasto.value = ""
                descripcionGasto.value = ""
                _isSubmittingGasto.value = false
                onResult(true, "Gasto registrado correctamente")
            }.onFailure { e ->
                _isSubmittingGasto.value = false
                onResult(false, ErrorMessageParser.parse(e, "Error al registrar el gasto"))
            }
        }
    }

    fun eliminarGasto(gastoId: String, onResult: (Boolean, String?) -> Unit) {
        val rol = userRole.value?.uppercase()
        if (rol != "PROPIETARIO" && rol != "ADMIN") {
            onResult(false, "Solo administradores o el propietario pueden eliminar gastos")
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val result = expenseRepository.eliminarGasto(gastoId)
            result.onSuccess {
                onResult(true, "Gasto eliminado correctamente")
            }.onFailure { e ->
                onResult(false, ErrorMessageParser.parse(e, "Error al eliminar el gasto"))
            }
        }
    }

    // --- MÓDULO DE MERMA TRASLADADO ---
    val allProductsWithStock: StateFlow<List<ProductoConStock>> = activeNegocioId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList())
        else salesRepository.getAvailableProducts(id)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _mermaProductoSeleccionado = MutableStateFlow<ProductoConStock?>(null)
    val mermaProductoSeleccionado: StateFlow<ProductoConStock?> = _mermaProductoSeleccionado.asStateFlow()

    private val _mermaCantidad = MutableStateFlow(1)
    val mermaCantidad: StateFlow<Int> = _mermaCantidad.asStateFlow()

    private val _mermaLoteSeleccionado = MutableStateFlow<Lote?>(null)
    val mermaLoteSeleccionado: StateFlow<Lote?> = _mermaLoteSeleccionado.asStateFlow()

    private val _mermaMotivo = MutableStateFlow("")
    val mermaMotivo: StateFlow<String> = _mermaMotivo.asStateFlow()

    val mermaLotesDisponibles: StateFlow<List<Lote>> = _mermaProductoSeleccionado.flatMapLatest { prod ->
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

    fun setMermaLote(lote: Lote?) {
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
        val rol = userRole.value?.uppercase()
        if (rol == "VISITANTE") {
            onComplete(false, "Modo Visitante: No tienes permisos para registrar mermas")
            return
        }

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

    fun selectByBarcode(barcode: String, onResult: (Boolean, String) -> Unit) {
        val code = barcode.trim()
        val found = allProductsWithStock.value.find {
            it.producto.codigo_barras.trim().equals(code, ignoreCase = true)
        }
        if (found != null) {
            seleccionarProductoMerma(found)
            onResult(true, "Seleccionado para merma: ${found.producto.nombre}")
        } else {
            onResult(false, "No se encontró ningún producto con código '$code'")
        }
    }
}

class ExpensesViewModelFactory(
    private val expenseRepository: ExpenseRepository,
    private val salesRepository: SalesRepository,
    private val sessionManager: SessionManager
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ExpensesViewModel::class.java)) {
            return ExpensesViewModel(expenseRepository, salesRepository, sessionManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
