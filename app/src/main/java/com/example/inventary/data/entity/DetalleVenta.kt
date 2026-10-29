package com.example.inventary.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "detalles_venta",
    foreignKeys = [
        ForeignKey(
            entity = Venta::class,
            parentColumns = ["id_venta"],
            childColumns = ["id_venta"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Producto::class,
            parentColumns = ["id_producto"],
            childColumns = ["id_producto"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Lote::class,
            parentColumns = ["id_lote"],
            childColumns = ["id_lote"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["id_venta"]),
        Index(value = ["id_producto"]),
        Index(value = ["id_lote"])
    ]
)
data class DetalleVenta(
    @PrimaryKey(autoGenerate = true)
    val id_detalle: Long = 0,
    val id_venta: Long,
    val id_producto: Long,
    val id_lote: Long?,
    val cantidad: Int,
    val precio_unitario: Double,
    val costo_unitario: Double, // Costo histórico capturado al momento del descuento FEFO
    val subtotal: Double
)
