package com.example.inventary.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "productos",
    foreignKeys = [
        ForeignKey(
            entity = Negocio::class,
            parentColumns = ["id_negocio"],
            childColumns = ["id_negocio"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["id_negocio"]),
        Index(value = ["id_negocio", "codigo_barras"]),
        Index(value = ["supabase_id"], unique = true)
    ]
)
data class Producto(
    @PrimaryKey(autoGenerate = true)
    val id_producto: Long = 0,
    val supabase_id: String = "",
    val id_negocio: Long,
    val codigo_barras: String,
    val nombre: String,
    val categoria: String,
    val precio_venta: Double = 0.0,
    val ruta_imagen: String? = null,
    val imagen_url: String? = null,
    val tipo_item: String = "PRODUCTO",
    val controlar_stock: Boolean = true,
    val activo: Boolean = true,
    val updated_at: Long = System.currentTimeMillis(),
    val sync_status: String = "SYNCED"
)
