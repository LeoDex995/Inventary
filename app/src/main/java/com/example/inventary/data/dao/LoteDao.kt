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

    @Query("SELECT * FROM lotes WHERE id_producto = :idProducto ORDER BY fecha_vencimiento ASC")
    fun getLotesPorProducto(idProducto: Long): Flow<List<Lote>>

    @Query("""
        SELECT l.*, p.nombre as producto_nombre FROM lotes l 
        INNER JOIN productos p ON l.id_producto = p.id_producto 
        WHERE p.id_usuario = :idUsuario 
        ORDER BY l.fecha_adquisicion DESC
    """)
    fun getLotesConProductoPorUsuario(idUsuario: Long): Flow<List<LoteConProducto>>
}
