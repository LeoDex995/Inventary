package com.example.inventary.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "movimientos",
    foreignKeys = [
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
        Index(value = ["id_lote"]),
        Index(value = ["id_usuario"])
    ]
)
data class Movimiento(
    @PrimaryKey(autoGenerate = true)
    val id_movimiento: Long = 0,
    val id_lote: Long? = null,
    val id_usuario: Long,
    val tipo_movimiento: TipoMovimiento,
    val cantidad: Int,
    val precio_venta_total: Double? = null,
    val motivo: String,
    val fecha_movimiento: Long // timestamp
)

enum class TipoMovimiento {
    ENTRADA, SALIDA
}
