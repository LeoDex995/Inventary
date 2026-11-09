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

class SalesRepository(
    private val database: InventaryDatabase,
    private val productoDao: ProductoDao,
    private val loteDao: LoteDao,
    private val ventaDao: VentaDao,
    private val movimientoDao: MovimientoDao,
    private val sessionManager: SessionManager
) {
    val loggedInUserId: Flow<Long?> = sessionManager.loggedInUserId

    fun getAvailableProducts(userId: Long): Flow<List<ProductoConStock>> {
        return productoDao.getProductosConStock(userId)
    }

    fun getSalesHistory(userId: Long): Flow<List<Venta>> {
        return ventaDao.getVentasPorUsuario(userId)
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
        userId: Long,
        itemsToSell: List<CartItem>,
        metodoPago: String,
        montoRecibido: Double?,
        notas: String?
    ): Result<VentaReceipt> {
        return runCatching {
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
                                id_usuario = userId,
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
                    id_usuario = userId,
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

                // 5. Devolver recibo
                VentaReceipt(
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
        }
    }
}

