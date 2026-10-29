package com.example.inventary.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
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

@Dao
interface VentaDao {
    @Insert
    suspend fun insertVenta(venta: Venta): Long

    @Insert
    suspend fun insertDetalles(detalles: List<DetalleVenta>): List<Long>

    @Query("SELECT * FROM ventas WHERE id_usuario = :idUsuario ORDER BY fecha_venta DESC")
    fun getVentasPorUsuario(idUsuario: Long): Flow<List<Venta>>

    @Query("SELECT * FROM ventas WHERE id_venta = :idVenta LIMIT 1")
    suspend fun getVentaById(idVenta: Long): Venta?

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
        SELECT SUM(total_venta) 
        FROM ventas 
        WHERE id_usuario = :idUsuario AND fecha_venta BETWEEN :inicio AND :fin
    """)
    fun getTotalVentasMes(idUsuario: Long, inicio: Long, fin: Long): Flow<Double?>

    @Query("""
        SELECT SUM(costo_total) 
        FROM ventas 
        WHERE id_usuario = :idUsuario AND fecha_venta BETWEEN :inicio AND :fin
    """)
    fun getTotalCostosMes(idUsuario: Long, inicio: Long, fin: Long): Flow<Double?>

    @Query("""
        SELECT COUNT(*) 
        FROM ventas 
        WHERE id_usuario = :idUsuario AND fecha_venta BETWEEN :inicio AND :fin
    """)
    fun getCantidadVentasMes(idUsuario: Long, inicio: Long, fin: Long): Flow<Int>

    @Query("""
        SELECT p.id_producto, p.nombre AS producto_nombre, 
               SUM(d.cantidad) AS total_unidades, 
               SUM(d.subtotal) AS total_ingresos
        FROM detalles_venta d
        INNER JOIN productos p ON d.id_producto = p.id_producto
        INNER JOIN ventas v ON d.id_venta = v.id_venta
        WHERE v.id_usuario = :idUsuario AND v.fecha_venta BETWEEN :inicio AND :fin
        GROUP BY p.id_producto
        ORDER BY total_unidades DESC
        LIMIT :limit
    """)
    fun getTopProductosVendidos(idUsuario: Long, inicio: Long, fin: Long, limit: Int = 5): Flow<List<TopProductoVendido>>
}
