package com.example.inventary.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.inventary.data.entity.Movimiento
import com.example.inventary.data.entity.TipoMovimiento
import kotlinx.coroutines.flow.Flow

data class MovimientoConDetalle(
    val id_movimiento: Long,
    val supabase_id: String,
    val id_negocio: Long,
    val id_lote: Long?,
    val id_usuario: Long,
    val tipo_movimiento: TipoMovimiento,
    val cantidad: Int,
    val costo_unitario: Double,
    val precio_venta_total: Double?,
    val motivo: String,
    val fecha_movimiento: Long,
    val producto_nombre: String?,
    val producto_categoria: String?
)

@Dao
interface MovimientoDao {
    @Insert
    suspend fun insertMovimiento(movimiento: Movimiento): Long

    @androidx.room.Update
    suspend fun updateMovimiento(movimiento: Movimiento): Int

    @Query("SELECT * FROM movimientos WHERE supabase_id = :supabaseId LIMIT 1")
    suspend fun getMovimientoBySupabaseId(supabaseId: String): Movimiento?

    @Query("SELECT * FROM movimientos ORDER BY fecha_movimiento DESC")
    suspend fun getAllMovimientos(): List<Movimiento>

    @Query("SELECT * FROM movimientos WHERE id_negocio = :idNegocio ORDER BY fecha_movimiento DESC")
    fun getMovimientosPorNegocio(idNegocio: Long): Flow<List<Movimiento>>

    @Query("SELECT * FROM movimientos WHERE id_negocio = :idNegocio AND sync_status = 'PENDING_SYNC'")
    suspend fun getPendingSyncMovimientos(idNegocio: Long): List<Movimiento>

    @Query("UPDATE movimientos SET sync_status = :status WHERE id_movimiento = :id")
    suspend fun updateSyncStatus(id: Long, status: String): Int

    @Query("""
        SELECT * FROM movimientos 
        WHERE id_negocio = :idNegocio 
          AND fecha_movimiento BETWEEN :fechaInicio AND :fechaFin 
          AND tipo_movimiento IN ('MERMA', 'ELIMINACION_LOTE')
        ORDER BY fecha_movimiento DESC
    """)
    fun getMermasYEliminacionesPorRango(
        idNegocio: Long,
        fechaInicio: Long,
        fechaFin: Long
    ): Flow<List<Movimiento>>

    @Query("""
        SELECT m.id_movimiento, m.supabase_id, m.id_negocio, m.id_lote, m.id_usuario,
               m.tipo_movimiento, m.cantidad, m.costo_unitario, m.precio_venta_total,
               m.motivo, m.fecha_movimiento,
               p.nombre AS producto_nombre, p.categoria AS producto_categoria
        FROM movimientos m
        LEFT JOIN lotes l ON m.id_lote = l.id_lote
        LEFT JOIN productos p ON l.id_producto = p.id_producto
        WHERE m.id_negocio = :idNegocio 
          AND m.fecha_movimiento BETWEEN :fechaInicio AND :fechaFin 
          AND m.tipo_movimiento IN ('MERMA', 'ELIMINACION_LOTE')
        ORDER BY m.fecha_movimiento DESC
    """)
    fun getMermasYEliminacionesDetalladasPorRango(
        idNegocio: Long,
        fechaInicio: Long,
        fechaFin: Long
    ): Flow<List<MovimientoConDetalle>>
}
