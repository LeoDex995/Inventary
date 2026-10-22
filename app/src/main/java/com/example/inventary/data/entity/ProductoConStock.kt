package com.example.inventary.data.entity

import androidx.room.Embedded

data class ProductoConStock(
    @Embedded val producto: Producto,
    val stockTotal: Int
)
