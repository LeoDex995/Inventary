package com.example.inventary.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.inventary.data.entity.Movimiento
import kotlinx.coroutines.flow.Flow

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
}
