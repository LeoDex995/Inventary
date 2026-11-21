package com.example.inventary.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.inventary.data.entity.DetalleVenta
import com.example.inventary.data.entity.Venta
import kotlinx.coroutines.flow.Flow

data class DetalleVentaConProducto(
    val id_detalle: Long,
    val id_venta: Long,
    val id_producto: Long,
    val producto_nombre: String,
    val producto_categoria: String,
    val id_lote: Long?,
    val cantidad: Int,
    val precio_unitario: Double,
    val costo_unitario: Double,
    val subtotal: Double
)

data class TopProductoVendido(
    val id_producto: Long,
    val producto_nombre: String,
    val total_unidades: Int,
    val total_ingresos: Double
)

data class ReporteProductoSalida(
    val id_producto: Long,
    val producto_nombre: String,
    val categoria: String,
    val codigo_barras: String,
    val unidades_vendidas: Int,
    val ingresos_generados: Double,
    val costo_total: Double
) {
    val ganancia_neta: Double
        get() = ingresos_generados - costo_total
}

@Dao
interface VentaDao {
    @Insert
    suspend fun insertVenta(venta: Venta): Long

    @androidx.room.Update
    suspend fun updateVenta(venta: Venta): Int

    @Insert
    suspend fun insertDetalles(detalles: List<DetalleVenta>): List<Long>

    @Insert
    suspend fun insertDetalle(detalle: DetalleVenta): Long

    @androidx.room.Update
    suspend fun updateDetalle(detalle: DetalleVenta): Int

    @Query("SELECT * FROM detalles_venta WHERE supabase_id = :supabaseId LIMIT 1")
    suspend fun getDetalleBySupabaseId(supabaseId: String): DetalleVenta?

    @Query("SELECT * FROM ventas WHERE id_negocio = :idNegocio ORDER BY fecha_venta DESC")
    fun getVentasPorNegocio(idNegocio: Long): Flow<List<Venta>>

    @Query("SELECT * FROM ventas WHERE id_venta = :idVenta LIMIT 1")
    suspend fun getVentaById(idVenta: Long): Venta?

    @Query("SELECT * FROM ventas WHERE supabase_id = :supabaseId LIMIT 1")
    suspend fun getVentaBySupabaseId(supabaseId: String): Venta?

    @Query("SELECT * FROM ventas WHERE id_negocio = :idNegocio AND sync_status = 'PENDING_SYNC'")
    suspend fun getPendingSyncVentas(idNegocio: Long): List<Venta>

    @Query("SELECT * FROM detalles_venta WHERE id_venta = :idVenta")
    suspend fun getDetallesDirectosPorVenta(idVenta: Long): List<DetalleVenta>

    @Query("UPDATE ventas SET sync_status = :status WHERE id_venta = :id")
    suspend fun updateSyncStatus(id: Long, status: String): Int

    @Query("SELECT COALESCE(MAX(numero_venta), 0) + 1 FROM ventas WHERE id_negocio = :idNegocio AND anio_venta = :anioVenta")
    suspend fun getNextNumeroVenta(idNegocio: Long, anioVenta: Int): Int

    @Query("SELECT COALESCE(MAX(numero_venta), 0) + 1 FROM ventas WHERE id_negocio = :idNegocio")
    suspend fun getNextNumeroVenta(idNegocio: Long): Int

    @Query("""
        SELECT * FROM ventas 
        WHERE id_negocio = :idNegocio 
          AND fecha_venta >= :inicioDiaMs 
          AND fecha_venta < :finDiaMs 
        ORDER BY fecha_venta DESC
    """)
    fun getVentasDelDiaFlow(idNegocio: Long, inicioDiaMs: Long, finDiaMs: Long): Flow<List<Venta>>

    @Query("UPDATE ventas SET numero_venta = :numeroVenta WHERE id_venta = :idVenta")
    suspend fun updateNumeroVenta(idVenta: Long, numeroVenta: Int): Int

    @Query("""
        SELECT d.id_detalle, d.id_venta, d.id_producto, p.nombre AS producto_nombre, 
               p.categoria AS producto_categoria, d.id_lote, d.cantidad, 
               d.precio_unitario, d.costo_unitario, d.subtotal
        FROM detalles_venta d
        INNER JOIN productos p ON d.id_producto = p.id_producto
        WHERE d.id_venta = :idVenta
        ORDER BY d.id_detalle ASC
    """)
    suspend fun getDetallesPorVenta(idVenta: Long): List<DetalleVentaConProducto>

    @Query("""
        SELECT * FROM ventas 
        WHERE id_negocio = :idNegocio 
          AND fecha_venta BETWEEN :fechaInicio AND :fechaFin 
        ORDER BY fecha_venta DESC
    """)
    fun getVentasPorRango(
        idNegocio: Long,
        fechaInicio: Long,
        fechaFin: Long
    ): Flow<List<Venta>>

    @Query("""
        SELECT 
            p.id_producto AS id_producto,
            p.nombre AS producto_nombre,
            p.categoria AS categoria,
            p.codigo_barras AS codigo_barras,
            COALESCE(SUM(dv.cantidad), 0) AS unidades_vendidas,
            COALESCE(SUM(dv.subtotal), 0.0) AS ingresos_generados,
            COALESCE(SUM(dv.cantidad * dv.costo_unitario), 0.0) AS costo_total
        FROM detalles_venta dv
        INNER JOIN ventas v ON dv.id_venta = v.id_venta
        INNER JOIN productos p ON dv.id_producto = p.id_producto
        WHERE v.id_negocio = :idNegocio
          AND v.fecha_venta BETWEEN :fechaInicio AND :fechaFin
        GROUP BY p.id_producto
        ORDER BY unidades_vendidas DESC, ingresos_generados DESC
    """)
    fun getReporteSalidaProductos(
        idNegocio: Long,
        fechaInicio: Long,
        fechaFin: Long
    ): Flow<List<ReporteProductoSalida>>

    @Query("""
        SELECT SUM(total_venta) 
        FROM ventas 
        WHERE id_negocio = :idNegocio AND fecha_venta BETWEEN :inicio AND :fin
    """)
    fun getTotalVentasMes(idNegocio: Long, inicio: Long, fin: Long): Flow<Double?>

    @Query("""
        SELECT SUM(costo_total) 
        FROM ventas 
        WHERE id_negocio = :idNegocio AND fecha_venta BETWEEN :inicio AND :fin
    """)
    fun getTotalCostosMes(idNegocio: Long, inicio: Long, fin: Long): Flow<Double?>

    @Query("""
        SELECT COUNT(*) 
        FROM ventas 
        WHERE id_negocio = :idNegocio AND fecha_venta BETWEEN :inicio AND :fin
    """)
    fun getCantidadVentasMes(idNegocio: Long, inicio: Long, fin: Long): Flow<Int>

    @Query("""
        SELECT p.id_producto, p.nombre AS producto_nombre, 
               SUM(d.cantidad) AS total_unidades, 
               SUM(d.subtotal) AS total_ingresos
        FROM detalles_venta d
        INNER JOIN productos p ON d.id_producto = p.id_producto
        INNER JOIN ventas v ON d.id_venta = v.id_venta
        WHERE v.id_negocio = :idNegocio AND v.fecha_venta BETWEEN :inicio AND :fin
        GROUP BY p.id_producto
        ORDER BY total_unidades DESC
        LIMIT :limit
    """)
    fun getTopProductosVendidos(idNegocio: Long, inicio: Long, fin: Long, limit: Int = 5): Flow<List<TopProductoVendido>>
}
