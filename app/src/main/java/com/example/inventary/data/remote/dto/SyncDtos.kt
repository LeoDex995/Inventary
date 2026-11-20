package com.example.inventary.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ProductoDto(
    val id: String,
    val negocio_id: String,
    val codigo_barras: String = "",
    val nombre: String,
    val categoria: String = "General",
    val precio_venta: Double = 0.0,
    val imagen_url: String? = null,
    val activo: Boolean = true,
    val creado_por: String? = null
)

@Serializable
data class LoteDto(
    val id: String,
    val negocio_id: String,
    val producto_id: String,
    val cantidad_inicial: Int,
    val cantidad_actual: Int,
    val costo_unitario: Double = 0.0,
    val fecha_adquisicion: Long,
    val fecha_vencimiento: Long? = null,
    val motivo_ingreso: String = "Compra a proveedor",
    val creado_por: String? = null
)

@Serializable
data class VentaDto(
    val id: String,
    val negocio_id: String,
    val usuario_id: String,
    val fecha_venta: Long,
    val total_venta: Double,
    val costo_total: Double = 0.0,
    val metodo_pago: String,
    val monto_recibido: Double? = null,
    val cambio: Double? = null,
    val notas: String? = null
)

@Serializable
data class DetalleVentaDto(
    val id: String,
    val negocio_id: String,
    val venta_id: String,
    val producto_id: String,
    val lote_id: String? = null,
    val cantidad: Int,
    val precio_unitario: Double,
    val costo_unitario: Double,
    val subtotal: Double
)

@Serializable
data class MovimientoDto(
    val id: String,
    val negocio_id: String,
    val producto_id: String? = null,
    val lote_id: String? = null,
    val usuario_id: String,
    val tipo_movimiento: String,
    val cantidad: Int,
    val precio_venta_total: Double? = null,
    val motivo: String,
    val fecha_movimiento: Long
)

@Serializable
data class VentaRpcResponse(
    val status: String,
    val venta_id: String,
    val total_venta: Double,
    val costo_total: Double,
    val cambio: Double? = null
)

@Serializable
data class PosPresencePayload(
    val userId: String,
    val userName: String,
    val items: List<CartPresenceItem>
)

@Serializable
data class CartPresenceItem(
    val productoSupabaseId: String,
    val cantidad: Int
)

