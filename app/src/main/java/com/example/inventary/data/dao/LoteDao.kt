package com.example.inventary.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.inventary.data.entity.Lote
import kotlinx.coroutines.flow.Flow

@Dao
interface LoteDao {
    @Insert
    suspend fun insertLote(lote: Lote): Long

    @androidx.room.Update
    suspend fun updateLote(lote: Lote): Int

    @Query("SELECT * FROM lotes WHERE id_lote = :id LIMIT 1")
    suspend fun getLoteById(id: Long): Lote?

    @Query("SELECT * FROM lotes WHERE id_producto = :idProducto ORDER BY fecha_vencimiento ASC")
    fun getLotesPorProducto(idProducto: Long): Flow<List<Lote>>

    @Query("""
        SELECT l.*, p.nombre as producto_nombre FROM lotes l 
        INNER JOIN productos p ON l.id_producto = p.id_producto 
        WHERE p.id_usuario = :idUsuario 
        ORDER BY l.fecha_vencimiento ASC
    """)
    fun getLotesConProductoPorUsuario(idUsuario: Long): Flow<List<com.example.inventary.data.entity.LoteConProducto>>
}
