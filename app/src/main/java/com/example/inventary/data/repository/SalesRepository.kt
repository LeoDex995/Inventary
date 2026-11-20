package com.example.inventary.data.repository

import androidx.room.withTransaction
import com.example.inventary.data.InventaryDatabase
import com.example.inventary.data.SessionManager
import com.example.inventary.data.dao.DetalleVentaConProducto
import com.example.inventary.data.dao.LoteDao
import com.example.inventary.data.dao.MovimientoDao
import com.example.inventary.data.dao.ProductoDao
import com.example.inventary.data.dao.VentaDao
import com.example.inventary.data.entity.DetalleVenta
import com.example.inventary.data.entity.Movimiento
import com.example.inventary.data.entity.ProductoConStock
import com.example.inventary.data.entity.TipoMovimiento
import com.example.inventary.data.entity.Venta
import com.example.inventary.ui.sales.CartItem
import com.example.inventary.ui.sales.ReceiptItem
import com.example.inventary.ui.sales.VentaReceipt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class SalesRepository(
    private val database: InventaryDatabase,
    private val productoDao: ProductoDao,
    private val loteDao: LoteDao,
    private val ventaDao: VentaDao,
    private val movimientoDao: MovimientoDao,
    private val sessionManager: SessionManager
) {
    val loggedInUserId: Flow<Long?> = sessionManager.loggedInUserId
    val activeNegocioId: Flow<Long?> = sessionManager.activeNegocioId

    fun getAvailableProducts(negocioId: Long): Flow<List<ProductoConStock>> {
        return productoDao.getProductosConStock(negocioId)
    }

    fun getSalesHistory(negocioId: Long): Flow<List<Venta>> {
        return ventaDao.getVentasPorNegocio(negocioId)
    }

    suspend fun getHistoricalSaleDetails(idVenta: Long): List<DetalleVentaConProducto> {
        return ventaDao.getDetallesPorVenta(idVenta)
    }

    /**
     * Motor de Venta FEFO / FIFO Atómico en Room.
     * Descuenta los lotes ordenados por caducidad (los que vencen antes salen primero).
     * Registra Venta, Detalles de Venta, y Movimientos de SALIDA en una única transacción atómica.
     */
    suspend fun processCheckout(
        itemsToSell: List<CartItem>,
        metodoPago: String,
        montoRecibido: Double?,
        notas: String?
    ): Result<VentaReceipt> {
        return runCatching {
            val negocioId = sessionManager.activeNegocioId.first()
                ?: throw IllegalStateException("No hay un negocio activo seleccionado")
            val userId = sessionManager.loggedInUserId.first()
                ?: throw IllegalStateException("No hay sesión de usuario activa")

            if (itemsToSell.isEmpty()) {
                throw IllegalStateException("El carrito de ventas está vacío")
            }

            val totalVenta = itemsToSell.sumOf { it.subtotal }
            if (metodoPago == "EFECTIVO" && montoRecibido != null && montoRecibido < totalVenta) {
                throw IllegalArgumentException("El monto recibido no puede ser menor al total de la venta")
            }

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
                val movimientosToInsert = mutableListOf<Movimiento>()

                // 2. Deducir existencias lote por lote bajo FEFO
                for (item in itemsToSell) {
                    var restantePorDescontar = item.cantidad
                    val lotesDisponibles = loteDao.getLotesDisponiblesFEFO(item.producto.id_producto)
                    var subtotalProducto = 0.0

                    for (lote in lotesDisponibles) {
                        if (restantePorDescontar <= 0) break

                        val unidadesADescontar = minOf(restantePorDescontar, lote.cantidad_actual)
                        val nuevoStockLote = lote.cantidad_actual - unidadesADescontar
                        val subtotalLote = unidadesADescontar * item.producto.precio_venta

                        // Actualizar Lote en memoria para guardarlo
                        lote.let {
                            val updatedLote = it.copy(cantidad_actual = nuevoStockLote)
                            loteDao.updateLote(updatedLote)
                        }

                        // Preparar detalle de venta (con costo unitario histórico capturado)
                        detallesToInsert.add(
                            DetalleVenta(
                                id_venta = 0, // Se actualizará al generar id_venta
                                id_producto = item.producto.id_producto,
                                id_lote = lote.id_lote,
                                cantidad = unidadesADescontar,
                                precio_unitario = item.producto.precio_venta,
                                costo_unitario = lote.costo_unitario,
                                subtotal = subtotalLote
                            )
                        )

                        // Preparar movimiento de salida para auditoría
                        movimientosToInsert.add(
                            Movimiento(
                                id_negocio = negocioId,
                                id_lote = lote.id_lote,
                                id_usuario = userId,
                                tipo_movimiento = TipoMovimiento.SALIDA,
                                cantidad = unidadesADescontar,
                                precio_venta_total = subtotalLote,
                                motivo = "Venta POS",
                                fecha_movimiento = timestamp
                            )
                        )

                        costoTotalAcumulado += (unidadesADescontar * lote.costo_unitario)
                        subtotalProducto += subtotalLote
                        restantePorDescontar -= unidadesADescontar
                    }

                    receiptItems.add(
                        ReceiptItem(
                            productoNombre = item.producto.nombre,
                            cantidad = item.cantidad,
                            precioUnitario = item.producto.precio_venta,
                            subtotal = subtotalProducto
                        )
                    )
                }

                // 3. Insertar Cabecera de la Venta
                val cambio = if (metodoPago == "EFECTIVO" && montoRecibido != null) {
                    (montoRecibido - totalVenta).coerceAtLeast(0.0)
                } else null

                val venta = Venta(
                    id_negocio = negocioId,
                    id_usuario = userId,
                    fecha_venta = timestamp,
                    total_venta = totalVenta,
                    costo_total = costoTotalAcumulado,
                    metodo_pago = metodoPago,
                    monto_recibido = montoRecibido,
                    cambio = cambio,
                    notas = notas
                )
                val generatedVentaId = ventaDao.insertVenta(venta)

                // 4. Actualizar id_venta en los detalles y en los movimientos e insertarlos
                val finalDetalles = detallesToInsert.map { it.copy(id_venta = generatedVentaId) }
                ventaDao.insertDetalles(finalDetalles)

                for (movimiento in movimientosToInsert) {
                    movimientoDao.insertMovimiento(movimiento.copy(motivo = "Venta POS #$generatedVentaId"))
                }

                VentaReceipt(
                    idVenta = generatedVentaId,
                    fecha = timestamp,
                    items = receiptItems,
                    totalVenta = totalVenta,
                    costoTotal = costoTotalAcumulado,
                    metodoPago = metodoPago,
                    montoRecibido = montoRecibido,
                    cambio = cambio,
                    notas = notas
                )
            }
        }
    }
}
