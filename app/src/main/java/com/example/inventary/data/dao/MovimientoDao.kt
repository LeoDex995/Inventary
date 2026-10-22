package com.example.inventary.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.inventary.data.entity.Movimiento

@Dao
interface MovimientoDao {
    @Insert
    suspend fun insertMovimiento(movimiento: Movimiento): Long

    @Query("SELECT * FROM movimientos ORDER BY fecha_movimiento DESC")
    suspend fun getAllMovimientos(): List<Movimiento>
}
