package com.example.inventary.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "lotes",
    foreignKeys = [
        ForeignKey(
            entity = Producto::class,
            parentColumns = ["id_producto"],
            childColumns = ["id_producto"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Negocio::class,
            parentColumns = ["id_negocio"],
            childColumns = ["id_negocio"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["id_producto"]),
        Index(value = ["id_negocio"]),
        Index(value = ["supabase_id"], unique = true)
    ]
)
data class Lote(
    @PrimaryKey(autoGenerate = true)
    val id_lote: Long = 0,
    val supabase_id: String = "",
    val id_negocio: Long = 0,
    val id_producto: Long,
    val cantidad_inicial: Int,
    val cantidad_actual: Int,
    val costo_total_lote: Double = 0.0,
    val costo_unitario: Double,
    val fecha_adquisicion: Long, // timestamp
    val fecha_vencimiento: Long?, // timestamp (regla FEFO)
    val motivo_ingreso: String,
    val updated_at: Long = System.currentTimeMillis(),
    val sync_status: String = "SYNCED"
)
