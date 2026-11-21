package com.example.inventary.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "gastos",
    indices = [
        Index(value = ["negocio_id", "fecha_gasto"]),
        Index(value = ["usuario_id"])
    ]
)
data class Gasto(
    @PrimaryKey
    val id: String, // UUID
    val negocio_id: String,
    val usuario_id: String,
    val titulo: String,
    val monto: Double,
    val descripcion: String? = null,
    val fecha_gasto: Long, // timestamp ms
    val sincronizado: Boolean = false
)
