package com.example.inventary.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.inventary.data.entity.Gasto
import kotlinx.coroutines.flow.Flow

@Dao
interface GastoDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGasto(gasto: Gasto): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGastos(gastos: List<Gasto>): List<Long>

    @Query("SELECT * FROM gastos WHERE negocio_id = :negocioUid ORDER BY fecha_gasto DESC")
    fun getGastosPorNegocioFlow(negocioUid: String): Flow<List<Gasto>>

    @Query("""
        SELECT * FROM gastos 
        WHERE negocio_id = :negocioUid 
          AND fecha_gasto >= :inicioDiaMs 
          AND fecha_gasto < :finDiaMs 
        ORDER BY fecha_gasto DESC
    """)
    fun getGastosDelDiaFlow(negocioUid: String, inicioDiaMs: Long, finDiaMs: Long): Flow<List<Gasto>>

    @Query("""
        SELECT * FROM gastos 
        WHERE negocio_id = :negocioUid 
          AND fecha_gasto BETWEEN :desdeMs AND :hastaMs 
        ORDER BY fecha_gasto DESC
    """)
    fun getGastosPorRangoFlow(negocioUid: String, desdeMs: Long, hastaMs: Long): Flow<List<Gasto>>

    @Query("""
        SELECT COALESCE(SUM(monto), 0.0) 
        FROM gastos 
        WHERE negocio_id = :negocioUid 
          AND fecha_gasto BETWEEN :desdeMs AND :hastaMs
    """)
    fun sumarGastosPorRangoFlow(negocioUid: String, desdeMs: Long, hastaMs: Long): Flow<Double>

    @Query("SELECT * FROM gastos WHERE sincronizado = 0")
    suspend fun getGastosPendientesSync(): List<Gasto>

    @Query("UPDATE gastos SET sincronizado = 1 WHERE id = :id")
    suspend fun marcarSincronizado(id: String): Int

    @Query("DELETE FROM gastos WHERE id = :id")
    suspend fun deleteGastoById(id: String): Int
}
