package com.example.inventary.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventary.data.SessionManager
import com.example.inventary.data.dao.DetalleVentaConProducto
import com.example.inventary.data.dao.ReporteProductoSalida
import com.example.inventary.data.dao.VentaDao
import com.example.inventary.data.entity.Venta
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

enum class ReportPeriod(val label: String) {
    DAY("Día"),
    WEEK("Semana"),
    MONTH("Mes"),
    CUSTOM("Rango")
}

data class DateRangeFilter(
    val period: ReportPeriod = ReportPeriod.DAY,
    val startMillis: Long,
    val endMillis: Long
)

data class SalesReportUiState(
    val filter: DateRangeFilter,
    val ingresosTotales: Double = 0.0,
    val costosTotales: Double = 0.0,
    val cantidadVentas: Int = 0,
    val totalUnidadesSalientes: Int = 0,
    val productosSalientes: List<ReporteProductoSalida> = emptyList(),
    val ventasEnRango: List<Venta> = emptyList(),
    val ingresosPorMetodoPago: Map<String, Double> = emptyMap()
) {
    val utilidadNeta: Double
        get() = ingresosTotales - costosTotales

    val margenPorcentaje: Double
        get() = if (ingresosTotales > 0.0) ((ingresosTotales - costosTotales) / ingresosTotales) * 100.0 else 0.0
}

@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModel(
    private val ventaDao: VentaDao,
    sessionManager: SessionManager
) : ViewModel() {

    private val _dateFilter = MutableStateFlow(calculateRangeForPeriod(ReportPeriod.DAY))
    val dateFilter: StateFlow<DateRangeFilter> = _dateFilter

    private val _selectedTicketDetails = MutableStateFlow<Pair<Venta, List<DetalleVentaConProducto>>?>(null)
    val selectedTicketDetails: StateFlow<Pair<Venta, List<DetalleVentaConProducto>>?> = _selectedTicketDetails

    fun loadTicketDetails(venta: Venta) {
        viewModelScope.launch {
            val detalles = ventaDao.getDetallesPorVenta(venta.id_venta)
            _selectedTicketDetails.value = Pair(venta, detalles)
        }
    }

    fun dismissTicketDetails() {
        _selectedTicketDetails.value = null
    }

    val uiState: StateFlow<SalesReportUiState> = combine(
        sessionManager.activeNegocioId.filterNotNull(),
        _dateFilter
    ) { negocioId, filter ->
        Pair(negocioId, filter)
    }.flatMapLatest { (negocioId, filter) ->
        combine(
            ventaDao.getVentasPorRango(negocioId, filter.startMillis, filter.endMillis),
            ventaDao.getReporteSalidaProductos(negocioId, filter.startMillis, filter.endMillis)
        ) { ventas, productos ->
            val ingresos = ventas.sumOf { it.total_venta }
            val costos = ventas.sumOf { it.costo_total }
            val totalUnidades = productos.sumOf { it.unidades_vendidas }
            val porMetodo = ventas
                .groupBy { it.metodo_pago }
                .mapValues { (_, list) -> list.sumOf { it.total_venta } }

            SalesReportUiState(
                filter = filter,
                ingresosTotales = ingresos,
                costosTotales = costos,
                cantidadVentas = ventas.size,
                totalUnidadesSalientes = totalUnidades,
                productosSalientes = productos,
                ventasEnRango = ventas,
                ingresosPorMetodoPago = porMetodo
            )
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        SalesReportUiState(filter = _dateFilter.value)
    )

    fun selectPeriod(period: ReportPeriod) {
        if (period == ReportPeriod.CUSTOM) {
            _dateFilter.value = _dateFilter.value.copy(period = ReportPeriod.CUSTOM)
        } else {
            _dateFilter.value = calculateRangeForPeriod(period)
        }
    }

    /**
     * Desplaza el periodo actual hacia atrás (-1) o hacia adelante (+1)
     */
    fun shiftPeriod(direction: Int) {
        val current = _dateFilter.value
        val calStart = Calendar.getInstance().apply { timeInMillis = current.startMillis }
        val calEnd = Calendar.getInstance().apply { timeInMillis = current.endMillis }

        when (current.period) {
            ReportPeriod.DAY -> {
                calStart.add(Calendar.DAY_OF_YEAR, direction)
                calEnd.add(Calendar.DAY_OF_YEAR, direction)
            }
            ReportPeriod.WEEK -> {
                calStart.add(Calendar.WEEK_OF_YEAR, direction)
                calEnd.add(Calendar.WEEK_OF_YEAR, direction)
            }
            ReportPeriod.MONTH -> {
                calStart.add(Calendar.MONTH, direction)
                calStart.set(Calendar.DAY_OF_MONTH, 1)
                calEnd.timeInMillis = calStart.timeInMillis
                calEnd.set(Calendar.DAY_OF_MONTH, calEnd.getActualMaximum(Calendar.DAY_OF_MONTH))
                setEndOfDay(calEnd)
            }
            ReportPeriod.CUSTOM -> {
                val diffDays = ((current.endMillis - current.startMillis) / (24L * 60 * 60 * 1000)).toInt().coerceAtLeast(1)
                calStart.add(Calendar.DAY_OF_YEAR, direction * diffDays)
                calEnd.add(Calendar.DAY_OF_YEAR, direction * diffDays)
            }
        }

        _dateFilter.value = current.copy(
            startMillis = calStart.timeInMillis,
            endMillis = calEnd.timeInMillis
        )
    }

    /**
     * Ajusta manualmente la fecha de inicio y fin a partir de timestamps UTC del DatePicker de Material 3
     */
    fun setCustomDateRange(utcStartMillis: Long, utcEndMillis: Long) {
        val localStart = utcDateMillisToLocalStartOfDay(utcStartMillis)
        val localEnd = utcDateMillisToLocalEndOfDay(utcEndMillis)
        val (safeStart, safeEnd) = if (localStart <= localEnd) {
            Pair(localStart, localEnd)
        } else {
            Pair(utcDateMillisToLocalStartOfDay(utcEndMillis), utcDateMillisToLocalEndOfDay(utcStartMillis))
        }
        _dateFilter.value = DateRangeFilter(
            period = ReportPeriod.CUSTOM,
            startMillis = safeStart,
            endMillis = safeEnd
        )
    }

    companion object {
        private fun setStartOfDay(cal: Calendar) {
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
        }

        private fun setEndOfDay(cal: Calendar) {
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
        }

        private fun utcDateMillisToLocalStartOfDay(utcMillis: Long): Long {
            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = utcMillis
            }
            return Calendar.getInstance().apply {
                set(
                    utcCal.get(Calendar.YEAR),
                    utcCal.get(Calendar.MONTH),
                    utcCal.get(Calendar.DAY_OF_MONTH)
                )
                setStartOfDay(this)
            }.timeInMillis
        }

        private fun utcDateMillisToLocalEndOfDay(utcMillis: Long): Long {
            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = utcMillis
            }
            return Calendar.getInstance().apply {
                set(
                    utcCal.get(Calendar.YEAR),
                    utcCal.get(Calendar.MONTH),
                    utcCal.get(Calendar.DAY_OF_MONTH)
                )
                setEndOfDay(this)
            }.timeInMillis
        }

        fun calculateRangeForPeriod(period: ReportPeriod): DateRangeFilter {
            val calStart = Calendar.getInstance()
            val calEnd = Calendar.getInstance()

            when (period) {
                ReportPeriod.DAY -> {
                    setStartOfDay(calStart)
                    setEndOfDay(calEnd)
                }
                ReportPeriod.WEEK -> {
                    calStart.firstDayOfWeek = Calendar.MONDAY
                    calStart.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                    if (calStart.timeInMillis > calEnd.timeInMillis) {
                        calStart.add(Calendar.WEEK_OF_YEAR, -1)
                    }
                    setStartOfDay(calStart)
                    calEnd.timeInMillis = calStart.timeInMillis
                    calEnd.add(Calendar.DAY_OF_YEAR, 6)
                    setEndOfDay(calEnd)
                }
                ReportPeriod.MONTH -> {
                    calStart.set(Calendar.DAY_OF_MONTH, 1)
                    setStartOfDay(calStart)
                    calEnd.set(Calendar.DAY_OF_MONTH, calEnd.getActualMaximum(Calendar.DAY_OF_MONTH))
                    setEndOfDay(calEnd)
                }
                ReportPeriod.CUSTOM -> {
                    setStartOfDay(calStart)
                    setEndOfDay(calEnd)
                }
            }

            return DateRangeFilter(
                period = period,
                startMillis = calStart.timeInMillis,
                endMillis = calEnd.timeInMillis
            )
        }
    }
}

class StatisticsViewModelFactory(
    private val ventaDao: VentaDao,
    private val sessionManager: SessionManager
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(StatisticsViewModel::class.java)) {
            return StatisticsViewModel(ventaDao, sessionManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

