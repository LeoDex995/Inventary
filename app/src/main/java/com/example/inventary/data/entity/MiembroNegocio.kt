package com.example.inventary.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "miembros_negocio",
    foreignKeys = [
        ForeignKey(
            entity = Negocio::class,
            parentColumns = ["id_negocio"],
            childColumns = ["id_negocio"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Usuario::class,
            parentColumns = ["id_usuario"],
            childColumns = ["id_usuario"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["id_negocio"]),
        Index(value = ["id_usuario"]),
        Index(value = ["id_negocio", "id_usuario"], unique = true),
        Index(value = ["supabase_id"], unique = true)
    ]
)
data class MiembroNegocio(
    @PrimaryKey(autoGenerate = true)
    val id_miembro: Long = 0,
    val supabase_id: String = "",
    val id_negocio: Long,
    val id_usuario: Long,
    val rol: String, // "PROPIETARIO", "ADMIN", "VENDEDOR"
    val activo: Boolean = true,
    val joined_at: Long = System.currentTimeMillis()
)
