package com.example.inventary.data.repository

import androidx.room.withTransaction
import com.example.inventary.data.InventaryDatabase
import com.example.inventary.data.SessionManager
import com.example.inventary.data.dao.LoteDao
import com.example.inventary.data.dao.MovimientoDao
import com.example.inventary.data.dao.ProductoDao
import com.example.inventary.data.dao.UsuarioDao
import com.example.inventary.data.entity.Gasto
import com.example.inventary.data.entity.Lote
import com.example.inventary.data.entity.LoteConProducto
import com.example.inventary.data.entity.Movimiento
import com.example.inventary.data.entity.Producto
import com.example.inventary.data.entity.ProductoConStock
import com.example.inventary.data.entity.TipoMovimiento
import com.example.inventary.data.entity.Usuario
import com.example.inventary.data.entity.Venta
import com.example.inventary.data.remote.SupabaseModule
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.math.abs

class InventoryRepository(
    private val database: InventaryDatabase,
    private val productoDao: ProductoDao,
    private val loteDao: LoteDao,
    private val movimientoDao: MovimientoDao,
    private val usuarioDao: UsuarioDao,
    private val sessionManager: SessionManager,
    private val syncRepository: SyncRepository,
    private val supabase: SupabaseClient = SupabaseModule.client
) {
    val loggedInUserId: Flow<Long?> = sessionManager.loggedInUserId
    val activeNegocioId: Flow<Long?> = sessionManager.activeNegocioId
    val activeNegocioUid: Flow<String?> = sessionManager.activeNegocioUid
    val activeNegocioNombre: Flow<String?> = sessionManager.activeNegocioNombre
    val activeNegocioRol: Flow<String?> = sessionManager.activeNegocioRol

    fun getUsuarioByIdFlow(userId: Long): Flow<Usuario?> {
        return usuarioDao.getUsuarioByIdFlow(userId)
    }

    fun getProductosConStock(negocioId: Long): Flow<List<ProductoConStock>> {
        return productoDao.getProductosConStock(negocioId)
    }

    fun getLotesConProductoFEFO(negocioId: Long): Flow<List<LoteConProducto>> {
        return loteDao.getLotesConProductoFEFO(negocioId)
    }

    fun getVentasDelDiaFlow(negocioId: Long): Flow<List<Venta>> {
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val inicio = cal.timeInMillis
        cal.add(java.util.Calendar.DAY_OF_MONTH, 1)
        val fin = cal.timeInMillis
        return database.ventaDao().getVentasDelDiaFlow(negocioId, inicio, fin)
    }

    fun getVentasPorNegocioFlow(negocioId: Long): Flow<List<Venta>> {
        return database.ventaDao().getVentasPorNegocio(negocioId)
    }

    fun getGastosPorNegocioFlow(negocioUid: String): Flow<List<Gasto>> {
        return database.gastoDao().getGastosPorNegocioFlow(negocioUid)
    }

    suspend fun addProducto(
        codigoBarras: String,
        nombre: String,
        categoria: String,
        precioVenta: Double = 0.0,
        tipoItem: String = "PRODUCTO",
        controlarStock: Boolean = true,
        imageBytes: ByteArray? = null
    ): Result<Long> {
        return runCatching {
            val negocioId = sessionManager.activeNegocioId.first()
                ?: throw IllegalStateException("No hay un negocio activo seleccionado")

            val cleanBarcode = codigoBarras.trim()
            if (cleanBarcode.isNotBlank()) {
                val existing = productoDao.getProductoByBarcode(negocioId, cleanBarcode)
                if (existing != null) {
                    throw IllegalArgumentException("Ya existe un producto activo con el código de barras '$cleanBarcode' en este negocio")
                }
            }

            val uuid = java.util.UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val producto = Producto(
                supabase_id = uuid,
                id_negocio = negocioId,
                codigo_barras = cleanBarcode,
                nombre = nombre.trim(),
                categoria = categoria.trim(),
                precio_venta = precioVenta,
                tipo_item = tipoItem,
                controlar_stock = if (tipoItem == "SERVICIO") false else controlarStock,
                ruta_imagen = null,
                imagen_url = null,
                activo = true,
                updated_at = now,
                sync_status = "PENDING_SYNC"
            )
            val generatedId = productoDao.insertProducto(producto)
            val inserted = producto.copy(id_producto = generatedId)
            runCatching { syncRepository.pushProducto(inserted) }

            if (imageBytes != null) {
                runCatching {
                    uploadProductImage(generatedId, imageBytes)
                }
            }

            generatedId
        }
    }

    suspend fun uploadProductImage(productoId: Long, imageBytes: ByteArray): Result<String> = runCatching {
        val existing = productoDao.getProductoById(productoId)
            ?: throw IllegalArgumentException("Producto no encontrado")
        val negocioUid = sessionManager.activeNegocioUid.first()
            ?: throw IllegalStateException("No hay un negocio activo seleccionado")
        val productoUid = existing.supabase_id.ifBlank {
            throw IllegalStateException("El producto no cuenta con identificador único")
        }

        val path = "$negocioUid/$productoUid.webp"
        supabase.storage["product-images"].upload(path, imageBytes) {
            upsert = true
        }

        val publicUrl = supabase.storage["product-images"].publicUrl(path) + "?t=${System.currentTimeMillis()}"

        val updated = existing.copy(
            imagen_url = publicUrl,
            ruta_imagen = path,
            updated_at = System.currentTimeMillis(),
            sync_status = "PENDING_SYNC"
        )
        productoDao.updateProducto(updated)
        runCatching { syncRepository.pushProducto(updated) }
        publicUrl
    }

    suspend fun removeProductImage(productoId: Long): Result<Unit> = runCatching {
        val existing = productoDao.getProductoById(productoId)
            ?: throw IllegalArgumentException("Producto no encontrado")
        val negocioUid = sessionManager.activeNegocioUid.first()
        val productoUid = existing.supabase_id

        if (!negocioUid.isNullOrBlank() && productoUid.isNotBlank()) {
            val path = "$negocioUid/$productoUid.webp"
            runCatching {
                supabase.storage["product-images"].delete(path)
            }
        }

        val updated = existing.copy(
            imagen_url = null,
            ruta_imagen = null,
            updated_at = System.currentTimeMillis(),
            sync_status = "PENDING_SYNC"
        )
        productoDao.updateProducto(updated)
        runCatching { syncRepository.pushProducto(updated) }
    }

    suspend fun updateProducto(
        idProducto: Long,
        codigoBarras: String,
        nombre: String,
        categoria: String,
        precioVenta: Double = 0.0,
        tipoItem: String = "PRODUCTO",
        controlarStock: Boolean = true
    ): Result<Unit> {
        return runCatching {
            val existing = productoDao.getProductoById(idProducto)
                ?: throw IllegalArgumentException("Producto no encontrado")

            val cleanBarcode = codigoBarras.trim()
            if (cleanBarcode.isNotBlank()) {
                val duplicate = productoDao.getProductoByBarcode(existing.id_negocio, cleanBarcode)
                if (duplicate != null && duplicate.id_producto != idProducto) {
                    throw IllegalArgumentException("El código de barras '$cleanBarcode' ya pertenece a otro producto activo ('${duplicate.nombre}')")
                }
            }

            val now = System.currentTimeMillis()
            val effectiveControlarStock = if (tipoItem == "SERVICIO") false else controlarStock
            val updated = existing.copy(
                codigo_barras = cleanBarcode,
                nombre = nombre.trim(),
                categoria = categoria.trim(),
                precio_venta = precioVenta,
                tipo_item = tipoItem,
                controlar_stock = effectiveControlarStock,
                updated_at = now,
                sync_status = "PENDING_SYNC"
            )
            productoDao.updateProducto(updated)
            runCatching { syncRepository.pushProducto(updated) }
        }
    }

    suspend fun deleteProducto(idProducto: Long): Result<Unit> {
        return runCatching {
            val existing = productoDao.getProductoById(idProducto)
            if (existing != null) {
                val deactivated = existing.copy(
                    activo = false,
                    updated_at = System.currentTimeMillis(),
                    sync_status = "PENDING_SYNC"
                )
                productoDao.updateProducto(deactivated)
                runCatching { syncRepository.pushProducto(deactivated) }
            }
        }
    }

    /**
     * Registra un nuevo lote y genera su correspondiente movimiento de ENTRADA en una transacción atómica.
     * LOT-01: Almacena costo_total_lote y deriva costo_unitario automáticamente.
     */
    suspend fun addLote(
        idProducto: Long,
        cantidad: Int,
        costoTotalLote: Double,
        fechaVencimiento: Long?,
        motivoIngreso: String
    ): Result<Long> {
        return runCatching {
            val negocioId = sessionManager.activeNegocioId.first()
                ?: throw IllegalStateException("No hay un negocio activo seleccionado")
            val userId = sessionManager.loggedInUserId.first()
                ?: throw IllegalStateException("No hay sesión de usuario activa")

            val costoUnitario = if (cantidad > 0) Math.round((costoTotalLote / cantidad) * 100.0) / 100.0 else 0.0

            val result = database.withTransaction {
                val now = System.currentTimeMillis()
                val loteUuid = java.util.UUID.randomUUID().toString()
                val lote = Lote(
                    supabase_id = loteUuid,
                    id_negocio = negocioId,
                    id_producto = idProducto,
                    cantidad_inicial = cantidad,
                    cantidad_actual = cantidad,
                    costo_unitario = costoUnitario,
                    costo_total_lote = costoTotalLote,
                    fecha_adquisicion = now,
                    fecha_vencimiento = fechaVencimiento,
                    motivo_ingreso = motivoIngreso.trim(),
                    updated_at = now,
                    sync_status = "PENDING_SYNC"
                )
                val loteId = loteDao.insertLote(lote)

                val movimientoEntrada = Movimiento(
                    supabase_id = java.util.UUID.randomUUID().toString(),
                    id_negocio = negocioId,
                    id_lote = loteId,
                    id_usuario = userId,
                    tipo_movimiento = TipoMovimiento.ENTRADA,
                    cantidad = cantidad,
                    precio_venta_total = null,
                    motivo = "Ingreso inicial de lote ($motivoIngreso)",
                    fecha_movimiento = now,
                    updated_at = now,
                    sync_status = "PENDING_SYNC"
                )
                val movId = movimientoDao.insertMovimiento(movimientoEntrada)

                Triple(loteId, lote.copy(id_lote = loteId), movimientoEntrada.copy(id_movimiento = movId))
            }
            runCatching {
                syncRepository.pushLote(result.second)
                syncRepository.pushMovimiento(result.third)
            }
            result.first
        }
    }

    /**
     * Modifica el lote y genera el movimiento de ajuste (ENTRADA o SALIDA) en una transacción atómica.
     * LOT-01: Almacena costo_total_lote y ajusta costo_unitario.
     */
    suspend fun updateLote(
        idLote: Long,
        cantidadActual: Int,
        costoTotalLote: Double,
        fechaVencimiento: Long?,
        motivoAjuste: String
    ): Result<Unit> {
        return runCatching {
            val userId = sessionManager.loggedInUserId.first()
                ?: throw IllegalStateException("No hay sesión de usuario activa")

            val result = database.withTransaction {
                val existing = loteDao.getLoteById(idLote)
                    ?: throw IllegalArgumentException("Lote no encontrado")

                val diff = cantidadActual - existing.cantidad_actual
                val now = System.currentTimeMillis()
                var mov: Movimiento? = null

                if (diff > 0) {
                    val m = Movimiento(
                        supabase_id = java.util.UUID.randomUUID().toString(),
                        id_negocio = existing.id_negocio,
                        id_lote = idLote,
                        id_usuario = userId,
                        tipo_movimiento = TipoMovimiento.ENTRADA,
                        cantidad = diff,
                        precio_venta_total = null,
                        motivo = "Ajuste de inventario (aumento): $motivoAjuste",
                        fecha_movimiento = now,
                        updated_at = now,
                        sync_status = "PENDING_SYNC"
                    )
                    val movId = movimientoDao.insertMovimiento(m)
                    mov = m.copy(id_movimiento = movId)
                } else if (diff < 0) {
                    val m = Movimiento(
                        supabase_id = java.util.UUID.randomUUID().toString(),
                        id_negocio = existing.id_negocio,
                        id_lote = idLote,
                        id_usuario = userId,
                        tipo_movimiento = TipoMovimiento.SALIDA,
                        cantidad = abs(diff),
                        precio_venta_total = null,
                        motivo = "Ajuste de inventario (reducción): $motivoAjuste",
                        fecha_movimiento = now,
                        updated_at = now,
                        sync_status = "PENDING_SYNC"
                    )
                    val movId = movimientoDao.insertMovimiento(m)
                    mov = m.copy(id_movimiento = movId)
                }

                val unitCost = if (existing.cantidad_inicial > 0) {
                    Math.round((costoTotalLote / existing.cantidad_inicial) * 100.0) / 100.0
                } else {
                    existing.costo_unitario
                }

                val updated = existing.copy(
                    cantidad_actual = cantidadActual,
                    costo_unitario = unitCost,
                    costo_total_lote = costoTotalLote,
                    fecha_vencimiento = fechaVencimiento,
                    motivo_ingreso = motivoAjuste.trim(),
                    updated_at = now,
                    sync_status = "PENDING_SYNC"
                )
                loteDao.updateLote(updated)
                Pair(updated, mov)
            }
            runCatching {
                syncRepository.pushLote(result.first)
                result.second?.let { syncRepository.pushMovimiento(it) }
            }
        }
    }

    /**
     * Da de baja el lote y registra la salida correspondiente para auditoría (preservación histórica).
     */
    suspend fun deleteLote(idLote: Long, motivo: String = "Eliminación de lote"): Result<Unit> {
        return runCatching {
            val userId = sessionManager.loggedInUserId.first()
                ?: throw IllegalStateException("No hay sesión de usuario activa")
            val existing = loteDao.getLoteById(idLote)
            val now = System.currentTimeMillis()

            if (existing != null && existing.supabase_id.isNotBlank() && !existing.supabase_id.startsWith("local-") && !existing.supabase_id.startsWith("mig-")) {
                try {
                    val params = buildJsonObject {
                        put("p_lote_id", existing.supabase_id)
                        put("p_motivo", motivo.trim().ifBlank { "Eliminación de lote" })
                        put("p_fecha_movimiento", now)
                    }
                    supabase.postgrest.rpc("eliminar_lote_con_registro", params)
                    val negocioUid = sessionManager.activeNegocioUid.first()
                    if (negocioUid != null) {
                        syncRepository.syncDownBusiness(negocioUid)
                    }
                    return@runCatching
                } catch (e: Exception) {
                    // Fallback local
                }
            }

            database.withTransaction {
                if (existing != null && existing.cantidad_actual > 0) {
                    val m = Movimiento(
                        supabase_id = java.util.UUID.randomUUID().toString(),
                        id_negocio = existing.id_negocio,
                        id_lote = null,
                        id_usuario = userId,
                        tipo_movimiento = TipoMovimiento.ELIMINACION_LOTE,
                        cantidad = existing.cantidad_actual,
                        costo_unitario = existing.costo_unitario,
                        precio_venta_total = null,
                        motivo = motivo.trim().ifBlank { "Eliminación de lote #${existing.id_lote}" },
                        fecha_movimiento = now,
                        updated_at = now,
                        sync_status = "PENDING_SYNC"
                    )
                    movimientoDao.insertMovimiento(m)
                }
                loteDao.deleteLoteById(idLote)
            }
        }
    }
}
