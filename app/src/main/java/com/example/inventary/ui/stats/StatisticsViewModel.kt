package com.example.inventary.ui.stats

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventary.R
import com.example.inventary.data.SessionManager
import com.example.inventary.data.dao.DetalleVentaConProducto
import com.example.inventary.data.dao.GastoDao
import com.example.inventary.data.dao.MovimientoConDetalle
import com.example.inventary.data.dao.MovimientoDao
import com.example.inventary.data.dao.ReporteProductoSalida
import com.example.inventary.data.dao.VentaDao
import com.example.inventary.data.entity.Gasto
import com.example.inventary.data.entity.TipoMovimiento
import com.example.inventary.data.entity.Venta
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

enum class ReportPeriod(@param:StringRes val labelRes: Int) {
    DAY(R.string.period_day),
    WEEK(R.string.period_week),
    MONTH(R.string.period_month),
    CUSTOM(R.string.period_custom)
}

data class DateRangeFilter(
    val period: ReportPeriod = ReportPeriod.DAY,
    val startMillis: Long,
    val endMillis: Long
)

enum class TipoSalidaItem {
    VENTA,
    MERMA,
    ELIMINACION_LOTE
}

data class SalidaItem(
    val id: String,
    val tipo: TipoSalidaItem,
    val titulo: String,
    val subtitulo: String?,
    val unidades: Int,
    val montoOPerdida: Double,
    val motivo: String? = null,
    val fecha: Long
)

data class SalesReportUiState(
    val filter: DateRangeFilter,
    val ingresosTotales: Double = 0.0,
    val costosTotales: Double = 0.0,
    val cantidadVentas: Int = 0,
    val unidadesVendidas: Int = 0,
    val unidadesMermadas: Int = 0,
    val costoMermas: Double = 0.0,
    val unidadesLotesEliminados: Int = 0,
    val costoLotesEliminados: Double = 0.0,
    val totalGastosOperativos: Double = 0.0,
    val cantidadGastos: Int = 0,
    val productosSalientes: List<ReporteProductoSalida> = emptyList(),
    val salidasCombinadas: List<SalidaItem> = emptyList(),
    val ventasEnRango: List<Venta> = emptyList(),
    val gastosEnRango: List<Gasto> = emptyList(),
    val ingresosPorMetodoPago: Map<String, Double> = emptyMap(),
    val selectedPaymentMethodFilter: String? = null
) {
    val ventasFiltradas: List<Venta>
        get() = if (selectedPaymentMethodFilter == null) ventasEnRango
                else ventasEnRango.filter { it.metodo_pago.equals(selectedPaymentMethodFilter, ignoreCase = true) }

    val gananciaBrutaVentas: Double
        get() = ingresosTotales - costosTotales

    val unidadesSalientesTotales: Int
        get() = unidadesVendidas + unidadesMermadas + unidadesLotesEliminados

    val totalEgresosYPerdidas: Double
        get() = totalGastosOperativos + costoMermas + costoLotesEliminados

    val balanceNetoReal: Double
        get() = gananciaBrutaVentas - totalEgresosYPerdidas

    val margenPorcentaje: Double
        get() = if (ingresosTotales > 0.0) (gananciaBrutaVentas / ingresosTotales) * 100.0 else 0.0
}

@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModel(
    private val ventaDao: VentaDao,
    private val movimientoDao: MovimientoDao,
    private val gastoDao: GastoDao,
    sessionManager: SessionManager
) : ViewModel() {

    private val _dateFilter = MutableStateFlow(calculateRangeForPeriod(ReportPeriod.DAY))
    val dateFilter: StateFlow<DateRangeFilter> = _dateFilter

    private val _selectedPaymentMethod = MutableStateFlow<String?>(null)

    val canViewFinancialCosts: StateFlow<Boolean> = sessionManager.activeNegocioRol
        .map { r ->
            val role = r?.uppercase()
            role == "PROPIETARIO" || role == "ADMIN"
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun togglePaymentMethodFilter(method: String) {
        _selectedPaymentMethod.value = if (_selectedPaymentMethod.value == method) null else method
    }

    fun clearPaymentMethodFilter() {
        _selectedPaymentMethod.value = null
    }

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
        sessionManager.activeNegocioUid,
        _dateFilter
    ) { negocioId, negocioUid, filter ->
        Triple(negocioId, negocioUid, filter)
    }.flatMapLatest { (negocioId, negocioUid, filter) ->
        val gastosFlow = if (!negocioUid.isNullOrBlank()) {
            gastoDao.getGastosPorRangoFlow(negocioUid, filter.startMillis, filter.endMillis)
        } else {
            flowOf(emptyList())
        }

        combine(
            ventaDao.getVentasPorRango(negocioId, filter.startMillis, filter.endMillis),
            ventaDao.getReporteSalidaProductos(negocioId, filter.startMillis, filter.endMillis),
            movimientoDao.getMermasYEliminacionesDetalladasPorRango(negocioId, filter.startMillis, filter.endMillis),
            gastosFlow,
            _selectedPaymentMethod
        ) { ventas, productos, movimientos, gastos, selectedMethod ->
            val ingresos = ventas.sumOf { it.total_venta }
            val costos = ventas.sumOf { it.costo_total }
            val totalUnidadesVendidas = productos.sumOf { it.unidades_vendidas }

            val mermas = movimientos.filter { it.tipo_movimiento == TipoMovimiento.MERMA }
            val unidadesMermadas = mermas.sumOf { it.cantidad }
            val costoMermas = mermas.sumOf { it.cantidad * it.costo_unitario }

            val eliminaciones = movimientos.filter { it.tipo_movimiento == TipoMovimiento.ELIMINACION_LOTE }
            val unidadesLotesElim = eliminaciones.sumOf { it.cantidad }
            val costoLotesElim = eliminaciones.sumOf { it.cantidad * it.costo_unitario }

            val totalGastos = gastos.sumOf { it.monto }

            val porMetodo = ventas
                .groupBy { it.metodo_pago }
                .mapValues { (_, list) -> list.sumOf { it.total_venta } }

            // Unificar lista de Salidas (Ventas por producto + Mermas + Eliminaciones de lotes)
            val salidasList = mutableListOf<SalidaItem>()
            productos.forEach { p ->
                salidasList.add(
                    SalidaItem(
                        id = "prod-${p.id_producto}",
                        tipo = TipoSalidaItem.VENTA,
                        titulo = p.producto_nombre,
                        subtitulo = p.categoria,
                        unidades = p.unidades_vendidas,
                        montoOPerdida = p.ingresos_generados,
                        motivo = null,
                        fecha = filter.endMillis
                    )
                )
            }
            movimientos.forEach { m ->
                salidasList.add(
                    SalidaItem(
                        id = "mov-${m.id_movimiento}",
                        tipo = if (m.tipo_movimiento == TipoMovimiento.MERMA) TipoSalidaItem.MERMA else TipoSalidaItem.ELIMINACION_LOTE,
                        titulo = m.producto_nombre ?: if (m.tipo_movimiento == TipoMovimiento.MERMA) "Producto Mermado" else "Lote Dado de Baja",
                        subtitulo = m.producto_categoria,
                        unidades = m.cantidad,
                        montoOPerdida = m.cantidad * m.costo_unitario,
                        motivo = m.motivo,
                        fecha = m.fecha_movimiento
                    )
                )
            }
            salidasList.sortByDescending { it.fecha }

            SalesReportUiState(
                filter = filter,
                ingresosTotales = ingresos,
                costosTotales = costos,
                cantidadVentas = ventas.size,
                unidadesVendidas = totalUnidadesVendidas,
                unidadesMermadas = unidadesMermadas,
                costoMermas = costoMermas,
                unidadesLotesEliminados = unidadesLotesElim,
                costoLotesEliminados = costoLotesElim,
                totalGastosOperativos = totalGastos,
                cantidadGastos = gastos.size,
                productosSalientes = productos,
                salidasCombinadas = salidasList,
                ventasEnRango = ventas,
                gastosEnRango = gastos,
                ingresosPorMetodoPago = porMetodo,
                selectedPaymentMethodFilter = selectedMethod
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

    fun setSingleDay(utcDateMillis: Long) {
        val start = utcDateMillisToLocalStartOfDay(utcDateMillis)
        val end = utcDateMillisToLocalEndOfDay(utcDateMillis)
        _dateFilter.value = DateRangeFilter(
            period = ReportPeriod.DAY,
            startMillis = start,
            endMillis = end
        )
    }

    fun setWeekRange(startUtcMillis: Long, endUtcMillis: Long) {
        val localStart = utcDateMillisToLocalStartOfDay(startUtcMillis)
        val localEnd = utcDateMillisToLocalEndOfDay(endUtcMillis)
        val (safeStart, safeEnd) = if (localStart <= localEnd) {
            Pair(localStart, localEnd)
        } else {
            Pair(utcDateMillisToLocalStartOfDay(endUtcMillis), utcDateMillisToLocalEndOfDay(startUtcMillis))
        }
        _dateFilter.value = DateRangeFilter(
            period = ReportPeriod.WEEK,
            startMillis = safeStart,
            endMillis = safeEnd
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
    private val movimientoDao: MovimientoDao,
    private val gastoDao: GastoDao,
    private val sessionManager: SessionManager
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(StatisticsViewModel::class.java)) {
            return StatisticsViewModel(ventaDao, movimientoDao, gastoDao, sessionManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
