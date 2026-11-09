package com.example.inventary.data.repository

import androidx.room.withTransaction
import com.example.inventary.data.InventaryDatabase
import com.example.inventary.data.SessionManager
import com.example.inventary.data.dao.LoteDao
import com.example.inventary.data.dao.MovimientoDao
import com.example.inventary.data.dao.ProductoDao
import com.example.inventary.data.dao.UsuarioDao
import com.example.inventary.data.entity.Lote
import com.example.inventary.data.entity.LoteConProducto
import com.example.inventary.data.entity.Movimiento
import com.example.inventary.data.entity.Producto
import com.example.inventary.data.entity.ProductoConStock
import com.example.inventary.data.entity.TipoMovimiento
import com.example.inventary.data.entity.Usuario
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlin.math.abs

class InventoryRepository(
    private val database: InventaryDatabase,
    private val productoDao: ProductoDao,
    private val loteDao: LoteDao,
    private val movimientoDao: MovimientoDao,
    private val usuarioDao: UsuarioDao,
    private val sessionManager: SessionManager
) {
    val loggedInUserId: Flow<Long?> = sessionManager.loggedInUserId

    fun getUsuarioByIdFlow(userId: Long): Flow<Usuario?> {
        return usuarioDao.getUsuarioByIdFlow(userId)
    }

    fun getProductosConStock(userId: Long): Flow<List<ProductoConStock>> {
        return productoDao.getProductosConStock(userId)
    }

    fun getLotesConProductoFEFO(userId: Long): Flow<List<LoteConProducto>> {
        return loteDao.getLotesConProductoFEFO(userId)
    }

    suspend fun addProducto(
        codigoBarras: String,
        nombre: String,
        categoria: String,
        precioVenta: Double = 0.0
    ): Result<Long> {
        return runCatching {
            val userId = sessionManager.loggedInUserId.first()
                ?: throw IllegalStateException("No hay sesión de usuario activa")

            val cleanBarcode = codigoBarras.trim()
            if (cleanBarcode.isNotBlank()) {
                val existing = productoDao.getProductoByBarcode(userId, cleanBarcode)
                if (existing != null) {
                    throw IllegalArgumentException("Ya existe un producto activo con el código de barras '$cleanBarcode'")
                }
            }

            val producto = Producto(
                id_usuario = userId,
                codigo_barras = cleanBarcode,
                nombre = nombre.trim(),
                categoria = categoria.trim(),
                precio_venta = precioVenta,
                ruta_imagen = null,
                activo = true
            )
            productoDao.insertProducto(producto)
        }
    }

    suspend fun updateProducto(
        idProducto: Long,
        codigoBarras: String,
        nombre: String,
        categoria: String,
        precioVenta: Double = 0.0
    ): Result<Unit> {
        return runCatching {
            val existing = productoDao.getProductoById(idProducto)
                ?: throw IllegalArgumentException("Producto no encontrado")

            val cleanBarcode = codigoBarras.trim()
            if (cleanBarcode.isNotBlank()) {
                val duplicate = productoDao.getProductoByBarcode(existing.id_usuario, cleanBarcode)
                if (duplicate != null && duplicate.id_producto != idProducto) {
                    throw IllegalArgumentException("El código de barras '$cleanBarcode' ya pertenece a otro producto activo ('${duplicate.nombre}')")
                }
            }

            val updated = existing.copy(
                codigo_barras = cleanBarcode,
                nombre = nombre.trim(),
                categoria = categoria.trim(),
                precio_venta = precioVenta
            )
            productoDao.updateProducto(updated)
        }
    }

    suspend fun deleteProducto(idProducto: Long): Result<Unit> {
        return runCatching {
            productoDao.deactivateProducto(idProducto)
        }
    }

    /**
     * Registra un nuevo lote y genera su correspondiente movimiento de ENTRADA
     * dentro de una transacción atómica en Room (Corrige DAT-01).
     */
    suspend fun addLote(
        idProducto: Long,
        cantidad: Int,
        costoUnitario: Double,
        fechaVencimiento: Long?,
        motivo: String
    ): Result<Long> {
        return runCatching {
            val userId = sessionManager.loggedInUserId.first()
                ?: throw IllegalStateException("No hay sesión de usuario activa")

            database.withTransaction {
                val now = System.currentTimeMillis()
                val cleanMotivo = motivo.trim().ifEmpty { "Abastecimiento" }

                val lote = Lote(
                    id_producto = idProducto,
                    cantidad_inicial = cantidad,
                    cantidad_actual = cantidad,
                    costo_unitario = costoUnitario,
                    fecha_adquisicion = now,
                    fecha_vencimiento = fechaVencimiento,
                    motivo_ingreso = cleanMotivo
                )
                val generatedLoteId = loteDao.insertLote(lote)

                val movimientoEntrada = Movimiento(
                    id_lote = generatedLoteId,
                    id_usuario = userId,
                    tipo_movimiento = TipoMovimiento.ENTRADA,
                    cantidad = cantidad,
                    precio_venta_total = null,
                    motivo = "Ingreso de lote: $cleanMotivo",
                    fecha_movimiento = now
                )
                movimientoDao.insertMovimiento(movimientoEntrada)

                generatedLoteId
            }
        }
    }

    /**
     * Actualiza un lote y registra ajustes de inventario (ENTRADA / SALIDA)
     * si la cantidad actual fue modificada manualmente (Corrige DAT-02).
     */
    suspend fun updateLote(
        idLote: Long,
        cantidadActual: Int,
        costoUnitario: Double,
        fechaVencimiento: Long?,
        motivo: String
    ): Result<Unit> {
        return runCatching {
            val userId = sessionManager.loggedInUserId.first()
                ?: throw IllegalStateException("No hay sesión de usuario activa")

            database.withTransaction {
                val existing = loteDao.getLoteById(idLote)
                    ?: throw IllegalArgumentException("Lote no encontrado")

                val now = System.currentTimeMillis()
                val delta = cantidadActual - existing.cantidad_actual

                if (delta > 0) {
                    movimientoDao.insertMovimiento(
                        Movimiento(
                            id_lote = idLote,
                            id_usuario = userId,
                            tipo_movimiento = TipoMovimiento.ENTRADA,
                            cantidad = delta,
                            precio_venta_total = null,
                            motivo = "Ajuste manual (+): ${motivo.trim().ifEmpty { "Aumento de stock" }}",
                            fecha_movimiento = now
                        )
                    )
                } else if (delta < 0) {
                    movimientoDao.insertMovimiento(
                        Movimiento(
                            id_lote = idLote,
                            id_usuario = userId,
                            tipo_movimiento = TipoMovimiento.SALIDA,
                            cantidad = abs(delta),
                            precio_venta_total = null,
                            motivo = "Ajuste manual (-): ${motivo.trim().ifEmpty { "Disminución / Merma" }}",
                            fecha_movimiento = now
                        )
                    )
                }

                val updated = existing.copy(
                    cantidad_actual = cantidadActual,
                    costo_unitario = costoUnitario,
                    fecha_vencimiento = fechaVencimiento,
                    motivo_ingreso = motivo.trim().ifEmpty { existing.motivo_ingreso }
                )
                loteDao.updateLote(updated)
            }
        }
    }

    /**
     * Da de baja el lote y registra la salida correspondiente para auditoría (Corrige DAT-03).
     */
    suspend fun deleteLote(idLote: Long): Result<Unit> {
        return runCatching {
            val userId = sessionManager.loggedInUserId.first()
                ?: throw IllegalStateException("No hay sesión de usuario activa")

            database.withTransaction {
                val existing = loteDao.getLoteById(idLote)
                if (existing != null && existing.cantidad_actual > 0) {
                    movimientoDao.insertMovimiento(
                        Movimiento(
                            id_lote = idLote,
                            id_usuario = userId,
                            tipo_movimiento = TipoMovimiento.SALIDA,
                            cantidad = existing.cantidad_actual,
                            precio_venta_total = null,
                            motivo = "Baja total de existencias por eliminación de lote #$idLote",
                            fecha_movimiento = System.currentTimeMillis()
                        )
                    )
                }
                loteDao.deleteLoteById(idLote)
            }
        }
    }
}

