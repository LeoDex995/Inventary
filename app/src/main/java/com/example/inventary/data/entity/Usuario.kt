package com.example.inventary.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "usuarios")
data class Usuario(
    @PrimaryKey(autoGenerate = true)
    val id_usuario: Long = 0,
    val nombre_usuario: String,
    val correo: String,
    val password_hash: String
)
