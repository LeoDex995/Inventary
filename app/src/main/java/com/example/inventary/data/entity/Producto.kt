package com.example.inventary.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "productos",
    foreignKeys = [
        ForeignKey(
            entity = Usuario::class,
            parentColumns = ["id_usuario"],
            childColumns = ["id_usuario"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["id_usuario"])]
)
data class Producto(
    @PrimaryKey(autoGenerate = true)
    val id_producto: Long = 0,
    val id_usuario: Long,
    val codigo_barras: String,
    val nombre: String,
    val categoria: String,
    val ruta_imagen: String?
)
