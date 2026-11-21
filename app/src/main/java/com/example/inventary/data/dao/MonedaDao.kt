package com.example.inventary.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.inventary.data.entity.Moneda
import kotlinx.coroutines.flow.Flow

@Dao
interface MonedaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(monedas: List<Moneda>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(moneda: Moneda): Long

    @Query("SELECT * FROM monedas WHERE activo = 1 ORDER BY pais_principal ASC")
    fun getAllMonedas(): Flow<List<Moneda>>

    @Query("SELECT * FROM monedas WHERE activo = 1 ORDER BY pais_principal ASC")
    suspend fun getAllMonedasSync(): List<Moneda>

    @Query("SELECT * FROM monedas WHERE codigo_iso = :codigo LIMIT 1")
    suspend fun getMonedaByCodigo(codigo: String): Moneda?

    @Query("SELECT * FROM monedas WHERE codigo_iso = :codigo LIMIT 1")
    fun getMonedaByCodigoFlow(codigo: String): Flow<Moneda?>
}
