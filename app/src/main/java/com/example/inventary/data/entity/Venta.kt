package com.example.inventary.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ventas",
    foreignKeys = [
        ForeignKey(
            entity = Usuario::class,
            parentColumns = ["id_usuario"],
            childColumns = ["id_usuario"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["id_usuario"]),
        Index(value = ["fecha_venta"])
    ]
)
data class Venta(
    @PrimaryKey(autoGenerate = true)
    val id_venta: Long = 0,
    val id_usuario: Long,
    val fecha_venta: Long, // timestamp en ms
    val total_venta: Double,
    val costo_total: Double, // Costo acumulado histórico de los lotes para calcular margen/utilidad
    val metodo_pago: String, // "EFECTIVO", "TARJETA", "TRANSFERENCIA"
    val monto_recibido: Double? = null,
    val cambio: Double? = null,
    val notas: String? = null
)
