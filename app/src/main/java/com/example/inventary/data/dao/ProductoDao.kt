package com.example.inventary.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.inventary.data.entity.Producto
import com.example.inventary.data.entity.ProductoConStock
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductoDao {
    @Insert
    suspend fun insertProducto(producto: Producto): Long

    @androidx.room.Update
    suspend fun updateProducto(producto: Producto): Int

    @Query("SELECT * FROM productos WHERE id_producto = :id LIMIT 1")
    suspend fun getProductoById(id: Long): Producto?

    @Query("SELECT * FROM productos WHERE id_usuario = :idUsuario")
    fun getAllProductos(idUsuario: Long): Flow<List<Producto>>

    @Query("""
        SELECT p.*, COALESCE(SUM(l.cantidad_actual), 0) AS stockTotal 
        FROM productos p 
        LEFT JOIN lotes l ON p.id_producto = l.id_producto 
        WHERE p.id_usuario = :idUsuario 
        GROUP BY p.id_producto
    """)
    fun getProductosConStock(idUsuario: Long): Flow<List<ProductoConStock>>
}
