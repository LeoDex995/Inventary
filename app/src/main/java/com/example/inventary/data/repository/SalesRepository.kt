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
import com.example.inventary.data.remote.dto.VentaRpcResponse
import com.example.inventary.ui.sales.CartItem
import com.example.inventary.ui.sales.ReceiptItem
import com.example.inventary.ui.sales.VentaReceipt
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class StockConflictException(
    val productoNombre: String,
    val cantidadSolicitada: Int,
    val stockDisponible: Int,
    message: String = "Conflicto de stock para '$productoNombre': Se solicitaron $cantidadSolicitada unidades, pero solo quedan $stockDisponible disponibles."
) : Exception(message)

class SalesRepository(
    private val database: InventaryDatabase,
    private val productoDao: ProductoDao,
    private val loteDao: LoteDao,
    private val ventaDao: VentaDao,
    private val movimientoDao: MovimientoDao,
    private val sessionManager: SessionManager,
    private val supabase: SupabaseClient,
    private val syncRepository: SyncRepository
) {
    val loggedInUserId: Flow<Long?> = sessionManager.loggedInUserId
    val loggedInSupabaseUid: Flow<String?> = sessionManager.loggedInSupabaseUid
    val activeNegocioId: Flow<Long?> = sessionManager.activeNegocioId
    val activeNegocioUid: Flow<String?> = sessionManager.activeNegocioUid

    fun getAvailableProducts(negocioId: Long): Flow<List<ProductoConStock>> {
        return productoDao.getProductosConStock(negocioId)
    }

    fun getSalesHistory(negocioId: Long): Flow<List<Venta>> {
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val inicio = cal.timeInMillis
        cal.add(java.util.Calendar.DAY_OF_MONTH, 1)
        val fin = cal.timeInMillis
        return ventaDao.getVentasDelDiaFlow(negocioId, inicio, fin)
    }

    suspend fun getHistoricalSaleDetails(idVenta: Long): List<DetalleVentaConProducto> {
        return ventaDao.getDetallesPorVenta(idVenta)
    }

    fun getLotesDisponiblesPorProducto(productoId: Long): Flow<List<com.example.inventary.data.entity.Lote>> {
        return loteDao.getLotesDisponiblesFEFOFlow(productoId)
    }

    /**
     * Motor de Venta FEFO Atómico.
     * Capa 1: Intenta ejecutar el RPC procesar_venta_fefo en PostgreSQL con bloqueo FOR UPDATE.
     * Si detecta concurrencia, arroja StockConflictException.
     * Si no hay conexión o falla la red, ejecuta el cobro localmente en Room y marca PENDING_SYNC.
     */
    suspend fun processCheckout(
        itemsToSell: List<CartItem>,
        metodoPago: String,
        montoRecibido: Double?,
        notas: String?,
        descuento: Double = 0.0
    ): Result<VentaReceipt> {
        return runCatching {
            val negocioId = sessionManager.activeNegocioId.first()
                ?: throw IllegalStateException("No hay un negocio activo seleccionado")
            val negocioUid = sessionManager.activeNegocioUid.first()
            val userId = sessionManager.loggedInUserId.first()
                ?: throw IllegalStateException("No hay sesión de usuario activa")
            val vendedorActual = database.usuarioDao().getUsuarioById(userId)?.nombre_usuario ?: "Usuario"

            if (itemsToSell.isEmpty()) {
                throw IllegalStateException("El carrito de ventas está vacío")
            }

            val subtotalBruto = itemsToSell.sumOf { it.subtotal }
            val totalVenta = (subtotalBruto - descuento).coerceAtLeast(0.0)
            if (metodoPago == "EFECTIVO" && montoRecibido != null && montoRecibido < totalVenta) {
                throw IllegalArgumentException("El monto recibido no puede ser menor al total de la venta")
            }

            val timestamp = System.currentTimeMillis()

            // 1. Intento por RPC atómico en Supabase si hay negocio remoto activo
            if (!negocioUid.isNullOrBlank()) {
                try {
                    val pItems = buildJsonArray {
                        for (item in itemsToSell) {
                            val prodUid = item.producto.supabase_id
                            if (prodUid.isNotBlank()) {
                                add(buildJsonObject {
                                    put("producto_id", prodUid)
                                    put("cantidad", item.cantidad)
                                    put("precio_unitario", item.precioUnitario)
                                })
                            }
                        }
                    }

                    val cal = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
                    val anioVenta = cal.get(java.util.Calendar.YEAR)

                    val params = buildJsonObject {
                        put("p_negocio_id", negocioUid)
                        put("p_fecha_venta", timestamp)
                        put("p_metodo_pago", metodoPago)
                        if (montoRecibido != null) put("p_monto_recibido", montoRecibido)
                        if (notas != null) put("p_notas", notas)
                        put("p_items", pItems)
                        put("p_descuento", descuento)
                        put("p_anio_venta", anioVenta)
                    }

                    val rpcResponse = supabase.postgrest.rpc("procesar_venta_fefo", params).decodeAs<VentaRpcResponse>()

                    // Sincronizar de inmediato la venta y el descuento oficial a Room
                    runCatching { syncRepository.syncDownBusiness(negocioUid) }

                    val localVenta = ventaDao.getVentaBySupabaseId(rpcResponse.venta_id)
                    val receiptItems = itemsToSell.map { item ->
                        ReceiptItem(
                            productoNombre = item.producto.nombre,
                            cantidad = item.cantidad,
                            precioUnitario = item.precioUnitario,
                            subtotal = item.subtotal
                        )
                    }

                    return@runCatching VentaReceipt(
                        idVenta = localVenta?.id_venta ?: 0L,
                        numeroVenta = rpcResponse.numero_venta ?: localVenta?.numero_venta ?: 1,
                        fecha = timestamp,
                        items = receiptItems,
                        totalVenta = rpcResponse.total_venta,
                        costoTotal = rpcResponse.costo_total,
                        metodoPago = metodoPago,
                        montoRecibido = montoRecibido,
                        cambio = rpcResponse.cambio,
                        notas = notas?.trim()?.ifBlank { null },
                        nombreVendedor = rpcResponse.nombre_vendedor ?: localVenta?.nombre_vendedor ?: vendedorActual
                    )
                } catch (e: Exception) {
                    val msg = e.message ?: ""
                    if (msg.contains("STOCK_CONFLICTO")) {
                        val parts = msg.substringAfter("STOCK_CONFLICTO|").split("|")
                        val prodNombre = parts.getOrNull(0) ?: "Producto"
                        val solicitado = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
                        val disponible = parts.getOrNull(2)?.trim()?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0
                        runCatching { syncRepository.syncDownBusiness(negocioUid) }
                        throw StockConflictException(
                            productoNombre = prodNombre,
                            cantidadSolicitada = solicitado,
                            stockDisponible = disponible,
                            message = "Conflicto de stock para '$prodNombre': Se solicitaron $solicitado pero solo quedan $disponible en inventario."
                        )
                    }
                    // Si no es conflicto de stock sino falla de conectividad, se recurre al cobro local offline
                }
            }

            // 2. Fallback de Cobro Local Atómico en Room (Tolerancia Offline)
            executeLocalCheckout(
                itemsToSell = itemsToSell,
                metodoPago = metodoPago,
                montoRecibido = montoRecibido,
                notas = notas,
                negocioId = negocioId,
                userId = userId,
                timestamp = timestamp,
                totalVenta = totalVenta,
                descuento = descuento,
                vendedor = vendedorActual
            )
        }
    }

    private suspend fun executeLocalCheckout(
        itemsToSell: List<CartItem>,
        metodoPago: String,
        montoRecibido: Double?,
        notas: String?,
        negocioId: Long,
        userId: Long,
        timestamp: Long,
        totalVenta: Double,
        descuento: Double = 0.0,
        vendedor: String = "Usuario"
    ): VentaReceipt {
        return database.withTransaction {
            // Verificación previa de existencias FEFO exclusivamente para productos que controlan stock
            for (item in itemsToSell) {
                if (item.producto.controlar_stock) {
                    val lotesDisponibles = loteDao.getLotesDisponiblesFEFO(item.producto.id_producto)
                    val totalDisponible = lotesDisponibles.sumOf { it.cantidad_actual }
                    if (totalDisponible < item.cantidad) {
                        throw IllegalStateException(
                            "Stock insuficiente para '${item.producto.nombre}'. Disponible: $totalDisponible, Requerido: ${item.cantidad}"
                        )
                    }
                }
            }

            var costoTotalAcumulado = 0.0
            val detallesToInsert = mutableListOf<DetalleVenta>()
            val receiptItems = mutableListOf<ReceiptItem>()
            val movimientosToInsert = mutableListOf<Movimiento>()

            // Deducir existencias lote por lote bajo FEFO o registrar servicios/sin stock
            for (item in itemsToSell) {
                if (!item.producto.controlar_stock) {
                    val subtotal = item.cantidad * item.precioUnitario
                    detallesToInsert.add(
                        DetalleVenta(
                            supabase_id = java.util.UUID.randomUUID().toString(),
                            id_venta = 0,
                            id_producto = item.producto.id_producto,
                            id_lote = null,
                            cantidad = item.cantidad,
                            precio_unitario = item.precioUnitario,
                            costo_unitario = 0.0,
                            subtotal = subtotal
                        )
                    )
                    receiptItems.add(
                        ReceiptItem(
                            productoNombre = item.producto.nombre,
                            cantidad = item.cantidad,
                            precioUnitario = item.precioUnitario,
                            subtotal = subtotal
                        )
                    )
                    continue
                }

                var restantePorDescontar = item.cantidad
                val lotesDisponibles = loteDao.getLotesDisponiblesFEFO(item.producto.id_producto)
                var subtotalProducto = 0.0

                for (lote in lotesDisponibles) {
                    if (restantePorDescontar <= 0) break

                    val unidadesADescontar = minOf(restantePorDescontar, lote.cantidad_actual)
                    val nuevoStockLote = lote.cantidad_actual - unidadesADescontar
                    val subtotalLote = unidadesADescontar * item.precioUnitario

                    loteDao.updateLote(lote.copy(cantidad_actual = nuevoStockLote, sync_status = "PENDING_SYNC"))

                    detallesToInsert.add(
                        DetalleVenta(
                            supabase_id = java.util.UUID.randomUUID().toString(),
                            id_venta = 0,
                            id_producto = item.producto.id_producto,
                            id_lote = lote.id_lote,
                            cantidad = unidadesADescontar,
                            precio_unitario = item.precioUnitario,
                            costo_unitario = lote.costo_unitario,
                            subtotal = subtotalLote
                        )
                    )

                    movimientosToInsert.add(
                        Movimiento(
                            supabase_id = java.util.UUID.randomUUID().toString(),
                            id_negocio = negocioId,
                            id_lote = lote.id_lote,
                            id_usuario = userId,
                            tipo_movimiento = TipoMovimiento.SALIDA,
                            cantidad = unidadesADescontar,
                            precio_venta_total = subtotalLote,
                            motivo = "Venta POS",
                            fecha_movimiento = timestamp,
                            sync_status = "PENDING_SYNC"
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
                        precioUnitario = item.precioUnitario,
                        subtotal = subtotalProducto
                    )
                )
            }

            val cambio = if (metodoPago == "EFECTIVO" && montoRecibido != null) {
                (montoRecibido - totalVenta).coerceAtLeast(0.0)
            } else null

            val cal = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
            val anioVenta = cal.get(java.util.Calendar.YEAR)
            val nextNumeroVenta = ventaDao.getNextNumeroVenta(negocioId, anioVenta)
            val cleanNotas = notas?.trim()?.ifBlank { null }

            val venta = Venta(
                supabase_id = java.util.UUID.randomUUID().toString(),
                id_negocio = negocioId,
                id_usuario = userId,
                nombre_vendedor = vendedor,
                anio_venta = anioVenta,
                numero_venta = nextNumeroVenta,
                fecha_venta = timestamp,
                total_venta = totalVenta,
                costo_total = costoTotalAcumulado,
                metodo_pago = metodoPago,
                monto_recibido = montoRecibido,
                cambio = cambio,
                notas = cleanNotas,
                descuento = descuento,
                sync_status = "PENDING_SYNC"
            )
            val generatedVentaId = ventaDao.insertVenta(venta)

            val finalDetalles = detallesToInsert.map { it.copy(id_venta = generatedVentaId) }
            ventaDao.insertDetalles(finalDetalles)

            for (movimiento in movimientosToInsert) {
                movimientoDao.insertMovimiento(movimiento.copy(motivo = "Venta POS #$nextNumeroVenta"))
            }

            VentaReceipt(
                idVenta = generatedVentaId,
                numeroVenta = nextNumeroVenta,
                fecha = timestamp,
                items = receiptItems,
                totalVenta = totalVenta,
                costoTotal = costoTotalAcumulado,
                metodoPago = metodoPago,
                montoRecibido = montoRecibido,
                cambio = cambio,
                notas = cleanNotas,
                nombreVendedor = vendedor
            )
        }
    }

    /**
     * Registra una salida por Merma (pérdida, daño, vencimiento).
     * Soporta deducción sobre un lote específico o deducción automática bajo FEFO.
     * En ningún caso crea registros en ventas.
     */
    suspend fun registrarMerma(
        productoId: Long,
        cantidad: Int,
        motivo: String,
        loteId: Long? = null
    ): Result<Unit> {
        return runCatching {
            val negocioId = sessionManager.activeNegocioId.first()
                ?: throw IllegalStateException("No hay un negocio activo seleccionado")
            val negocioUid = sessionManager.activeNegocioUid.first()
            val userId = sessionManager.loggedInUserId.first()
                ?: throw IllegalStateException("No hay sesión de usuario activa")

            if (cantidad <= 0) {
                throw IllegalArgumentException("La cantidad mermada debe ser mayor a 0")
            }
            if (motivo.isBlank()) {
                throw IllegalArgumentException("El motivo de la merma es obligatorio")
            }

            val prod = productoDao.getProductoById(productoId)
                ?: throw IllegalStateException("Producto no encontrado")

            val timestamp = System.currentTimeMillis()

            // 1. Online: RPC registrar_merma si hay negocio remoto activo
            if (!negocioUid.isNullOrBlank() && prod.supabase_id.isNotBlank()) {
                try {
                    val loteSupabaseId = if (loteId != null) {
                        loteDao.getLoteById(loteId)?.supabase_id?.ifBlank { null }
                    } else null

                    val params = buildJsonObject {
                        put("p_negocio_id", negocioUid)
                        put("p_producto_id", prod.supabase_id)
                        put("p_cantidad", cantidad)
                        put("p_motivo", motivo.trim())
                        put("p_fecha_movimiento", timestamp)
                        if (loteSupabaseId != null) {
                            put("p_lote_id", loteSupabaseId)
                        } else {
                            put("p_lote_id", kotlinx.serialization.json.JsonNull)
                        }
                    }
                    supabase.postgrest.rpc("registrar_merma", params)
                    runCatching { syncRepository.syncDownBusiness(negocioUid) }
                    return@runCatching
                } catch (e: Exception) {
                    // Si falla la conexión, fallback a Room local
                }
            }

            // 2. Fallback Offline: Descuento atómico en Room
            database.withTransaction {
                if (loteId != null) {
                    val targetLote = loteDao.getLoteById(loteId)
                        ?: throw IllegalStateException("Lote seleccionado no encontrado")
                    if (targetLote.cantidad_actual < cantidad) {
                        throw IllegalStateException("Stock insuficiente en el lote: disponible ${targetLote.cantidad_actual}, requerido $cantidad")
                    }
                    val nuevoStock = targetLote.cantidad_actual - cantidad
                    loteDao.updateLote(targetLote.copy(cantidad_actual = nuevoStock, sync_status = "PENDING_SYNC"))

                    movimientoDao.insertMovimiento(
                        Movimiento(
                            supabase_id = java.util.UUID.randomUUID().toString(),
                            id_negocio = negocioId,
                            id_lote = targetLote.id_lote,
                            id_usuario = userId,
                            tipo_movimiento = TipoMovimiento.MERMA,
                            cantidad = cantidad,
                            costo_unitario = targetLote.costo_unitario,
                            precio_venta_total = 0.0,
                            motivo = "Merma: ${motivo.trim()}",
                            fecha_movimiento = timestamp,
                            sync_status = "PENDING_SYNC"
                        )
                    )
                } else {
                    val lotesDisponibles = loteDao.getLotesDisponiblesFEFO(productoId)
                    val totalDisponible = lotesDisponibles.sumOf { it.cantidad_actual }
                    if (totalDisponible < cantidad) {
                        throw IllegalStateException("Stock insuficiente: disponible $totalDisponible, requerido $cantidad")
                    }
                    var restante = cantidad
                    for (lote in lotesDisponibles) {
                        if (restante <= 0) break
                        val aDescontar = minOf(restante, lote.cantidad_actual)
                        val nuevoStock = lote.cantidad_actual - aDescontar
                        loteDao.updateLote(lote.copy(cantidad_actual = nuevoStock, sync_status = "PENDING_SYNC"))

                        movimientoDao.insertMovimiento(
                            Movimiento(
                                supabase_id = java.util.UUID.randomUUID().toString(),
                                id_negocio = negocioId,
                                id_lote = lote.id_lote,
                                id_usuario = userId,
                                tipo_movimiento = TipoMovimiento.MERMA,
                                cantidad = aDescontar,
                                costo_unitario = lote.costo_unitario,
                                precio_venta_total = 0.0,
                                motivo = "Merma: ${motivo.trim()}",
                                fecha_movimiento = timestamp,
                                sync_status = "PENDING_SYNC"
                            )
                        )
                        restante -= aDescontar
                    }
                }
            }
        }
    }
}

