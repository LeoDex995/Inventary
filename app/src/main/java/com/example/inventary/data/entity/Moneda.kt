package com.example.inventary.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "monedas",
    indices = [
        Index(value = ["codigo_iso"], unique = true)
    ]
)
data class Moneda(
    @PrimaryKey
    val codigo_iso: String, // ej. "PEN", "USD", "EUR"
    val nombre: String,
    val simbolo: String, // ej. "S/", "$", "€"
    val pais_principal: String,
    val paises_busqueda: String = "",
    val decimales: Int = 2,
    val activo: Boolean = true
)
