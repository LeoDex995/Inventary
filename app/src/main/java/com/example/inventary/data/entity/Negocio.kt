package com.example.inventary.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "negocios",
    indices = [
        Index(value = ["supabase_id"], unique = true),
        Index(value = ["codigo_invitacion"], unique = true)
    ]
)
data class Negocio(
    @PrimaryKey(autoGenerate = true)
    val id_negocio: Long = 0,
    val supabase_id: String = "",
    val nombre: String,
    val codigo_invitacion: String,
    val propietario_supabase_id: String,
    val logo_url: String? = null,
    val moneda_codigo: String = "PEN",
    val activo: Boolean = true,
    val eliminado: Boolean = false,
    val eliminado_en: Long? = null,
    val updated_at: Long = System.currentTimeMillis()
)
