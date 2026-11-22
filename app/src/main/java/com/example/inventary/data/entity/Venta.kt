package com.example.inventary.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ventas",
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
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["id_negocio"]),
        Index(value = ["id_usuario"]),
        Index(value = ["fecha_venta"]),
        Index(value = ["supabase_id"], unique = true),
        Index(value = ["id_negocio", "anio_venta", "numero_venta"], unique = true)
    ]
)
data class Venta(
    @PrimaryKey(autoGenerate = true)
    val id_venta: Long = 0,
    val supabase_id: String = "",
    val id_negocio: Long,
    val id_usuario: Long, // Quién realizó la venta (auditoría / cajero)
    val nombre_vendedor: String = "Usuario",
    val anio_venta: Int = 2026,
    val numero_venta: Int = 1,
    val fecha_venta: Long, // timestamp en ms
    val total_venta: Double,
    val costo_total: Double,
    val metodo_pago: String, // "EFECTIVO", "TARJETA", "TRANSFERENCIA"
    val monto_recibido: Double? = null,
    val cambio: Double? = null,
    val notas: String? = null,
    val descuento: Double = 0.0,
    val updated_at: Long = System.currentTimeMillis(),
    val sync_status: String = "SYNCED"
)
