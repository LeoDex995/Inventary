package com.example.inventary.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "usuarios",
    indices = [
        Index(value = ["correo"], unique = true),
        Index(value = ["supabase_uid"], unique = true)
    ]
)
data class Usuario(
    @PrimaryKey(autoGenerate = true)
    val id_usuario: Long = 0,
    val supabase_uid: String? = null,
    val nombre_usuario: String,
    val correo: String,
    val password_hash: String = "",
    val avatar_url: String? = null,
    val portada_url: String? = null,
    val descripcion: String? = null,
    val activo: Boolean = true,
    val eliminacion_solicitada_en: Long? = null,
    val eliminacion_programada_para: Long? = null,
    val updated_at: Long = System.currentTimeMillis()
)
