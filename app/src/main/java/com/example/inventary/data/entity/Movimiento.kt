package com.example.inventary.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "movimientos",
    foreignKeys = [
        ForeignKey(
            entity = Negocio::class,
            parentColumns = ["id_negocio"],
            childColumns = ["id_negocio"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Lote::class,
            parentColumns = ["id_lote"],
            childColumns = ["id_lote"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = Usuario::class,
            parentColumns = ["id_usuario"],
            childColumns = ["id_usuario"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["id_negocio"]),
        Index(value = ["id_lote"]),
        Index(value = ["id_usuario"]),
        Index(value = ["supabase_id"], unique = true)
    ]
)
data class Movimiento(
    @PrimaryKey(autoGenerate = true)
    val id_movimiento: Long = 0,
    val supabase_id: String = "",
    val id_negocio: Long = 0,
    val id_lote: Long? = null,
    val id_usuario: Long, // Quién registró el movimiento (auditoría)
    val tipo_movimiento: TipoMovimiento,
    val cantidad: Int,
    val costo_unitario: Double = 0.0,
    val precio_venta_total: Double? = null,
    val motivo: String,
    val fecha_movimiento: Long, // timestamp
    val updated_at: Long = System.currentTimeMillis(),
    val sync_status: String = "SYNCED"
)

enum class TipoMovimiento {
    ENTRADA, SALIDA, MERMA, ELIMINACION_LOTE
}
