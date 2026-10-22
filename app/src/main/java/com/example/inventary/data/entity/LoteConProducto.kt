package com.example.inventary.data.entity

import androidx.room.Embedded

data class LoteConProducto(
    @Embedded val lote: Lote,
    val producto_nombre: String
)
