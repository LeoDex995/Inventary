package com.example.inventary.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.inventary.data.entity.Producto
import com.example.inventary.data.entity.ProductoConStock
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductoDao {
    @Insert
    suspend fun insertProducto(producto: Producto): Long

    @Update
    suspend fun updateProducto(producto: Producto): Int

    @Delete
    suspend fun deleteProducto(producto: Producto): Int

    @Query("DELETE FROM productos WHERE id_producto = :id")
    suspend fun deleteProductoById(id: Long): Int

    @Query("UPDATE productos SET activo = 0 WHERE id_producto = :id")
    suspend fun deactivateProducto(id: Long): Int

    @Query("SELECT * FROM productos WHERE id_producto = :id AND activo = 1 LIMIT 1")
    suspend fun getProductoById(id: Long): Producto?

    @Query("SELECT * FROM productos WHERE supabase_id = :supabaseId LIMIT 1")
    suspend fun getProductoBySupabaseId(supabaseId: String): Producto?

    @Query("SELECT * FROM productos WHERE id_negocio = :idNegocio AND codigo_barras = :codigo AND activo = 1 LIMIT 1")
    suspend fun getProductoByBarcode(idNegocio: Long, codigo: String): Producto?

    @Query("SELECT * FROM productos WHERE id_negocio = :idNegocio AND activo = 1")
    fun getAllProductos(idNegocio: Long): Flow<List<Producto>>

    @Query("SELECT * FROM productos WHERE id_negocio = :idNegocio AND sync_status = 'PENDING_SYNC'")
    suspend fun getPendingSyncProductos(idNegocio: Long): List<Producto>

    @Query("SELECT * FROM productos WHERE id_negocio = :idNegocio")
    suspend fun getProductosByNegocioSync(idNegocio: Long): List<Producto>

    @Query("UPDATE productos SET sync_status = :status WHERE id_producto = :id")
    suspend fun updateSyncStatus(id: Long, status: String): Int

    @Query("""
        SELECT p.*, COALESCE(SUM(l.cantidad_actual), 0) AS stockTotal 
        FROM productos p 
        LEFT JOIN lotes l ON p.id_producto = l.id_producto 
        WHERE p.id_negocio = :idNegocio AND p.activo = 1
        GROUP BY p.id_producto
    """)
    fun getProductosConStock(idNegocio: Long): Flow<List<ProductoConStock>>
}
