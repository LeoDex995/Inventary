package com.example.inventary.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.inventary.data.entity.Lote
import com.example.inventary.data.entity.LoteConProducto
import kotlinx.coroutines.flow.Flow

@Dao
interface LoteDao {
    @Insert
    suspend fun insertLote(lote: Lote): Long

    @Update
    suspend fun updateLote(lote: Lote): Int

    @Delete
    suspend fun deleteLote(lote: Lote): Int

    @Query("DELETE FROM lotes WHERE id_lote = :id")
    suspend fun deleteLoteById(id: Long): Int

    @Query("SELECT * FROM lotes WHERE id_lote = :id LIMIT 1")
    suspend fun getLoteById(id: Long): Lote?

    @Query("SELECT * FROM lotes WHERE supabase_id = :supabaseId LIMIT 1")
    suspend fun getLoteBySupabaseId(supabaseId: String): Lote?

    @Query("SELECT * FROM lotes WHERE id_producto = :idProducto ORDER BY fecha_vencimiento ASC")
    fun getLotesPorProducto(idProducto: Long): Flow<List<Lote>>

    @Query("SELECT * FROM lotes WHERE id_negocio = :idNegocio AND sync_status = 'PENDING_SYNC'")
    suspend fun getPendingSyncLotes(idNegocio: Long): List<Lote>

    @Query("SELECT * FROM lotes WHERE id_negocio = :idNegocio")
    suspend fun getLotesByNegocioSync(idNegocio: Long): List<Lote>

    @Query("UPDATE lotes SET sync_status = :status WHERE id_lote = :id")
    suspend fun updateSyncStatus(id: Long, status: String): Int

    @Query("""
        SELECT l.*, p.nombre as producto_nombre FROM lotes l 
        INNER JOIN productos p ON l.id_producto = p.id_producto 
        WHERE l.id_negocio = :idNegocio AND p.activo = 1
        ORDER BY l.fecha_adquisicion DESC
    """)
    fun getLotesConProductoPorNegocio(idNegocio: Long): Flow<List<LoteConProducto>>

    // Consulta de Lotes bajo la regla FEFO (First-Expired, First-Out) por Negocio
    @Query("""
        SELECT l.*, p.nombre as producto_nombre FROM lotes l 
        INNER JOIN productos p ON l.id_producto = p.id_producto 
        WHERE l.id_negocio = :idNegocio AND p.activo = 1
        ORDER BY CASE WHEN l.fecha_vencimiento IS NULL THEN 1 ELSE 0 END, l.fecha_vencimiento ASC, l.fecha_adquisicion ASC
    """)
    fun getLotesConProductoFEFO(idNegocio: Long): Flow<List<LoteConProducto>>

    @Query("""
        SELECT * FROM lotes 
        WHERE id_producto = :idProducto AND cantidad_actual > 0 
        ORDER BY CASE WHEN fecha_vencimiento IS NULL THEN 1 ELSE 0 END, fecha_vencimiento ASC, fecha_adquisicion ASC
    """)
    suspend fun getLotesDisponiblesFEFO(idProducto: Long): List<Lote>

    @Query("""
        SELECT * FROM lotes 
        WHERE id_producto = :idProducto AND cantidad_actual > 0 
        ORDER BY CASE WHEN fecha_vencimiento IS NULL THEN 1 ELSE 0 END, fecha_vencimiento ASC, fecha_adquisicion ASC
    """)
    fun getLotesDisponiblesFEFOFlow(idProducto: Long): Flow<List<Lote>>
}
