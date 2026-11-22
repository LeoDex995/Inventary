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
    val tipo_item: String = "PRODUCTO",
    val controlar_stock: Boolean = true,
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
    val costo_total_lote: Double = 0.0,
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
    val nombre_vendedor: String = "Usuario",
    val anio_venta: Int = 2026,
    val numero_venta: Int? = null,
    val fecha_venta: Long,
    val total_venta: Double,
    val costo_total: Double = 0.0,
    val metodo_pago: String,
    val monto_recibido: Double? = null,
    val cambio: Double? = null,
    val notas: String? = null,
    val descuento: Double = 0.0
) {
    val resolvedNotas: String? get() = notas
}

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
    val costo_unitario: Double = 0.0,
    val precio_venta_total: Double? = null,
    val motivo: String,
    val fecha_movimiento: Long
)

@Serializable
data class VentaRpcResponse(
    val status: String,
    val venta_id: String,
    val nombre_vendedor: String? = null,
    val anio_venta: Int? = null,
    val numero_venta: Int? = null,
    val subtotal_bruto: Double? = null,
    val descuento: Double? = null,
    val total_venta: Double,
    val costo_total: Double,
    val cambio: Double? = null
)

@Serializable
data class GastoDto(
    val id: String,
    val negocio_id: String,
    val usuario_id: String,
    val titulo: String,
    val monto: Double,
    val descripcion: String? = null,
    val fecha_gasto: Long
)

@Serializable
data class MonedaDto(
    val codigo_iso: String,
    val nombre: String,
    val simbolo: String,
    val pais_principal: String,
    val paises_busqueda: String = "",
    val decimales: Int = 2,
    val activo: Boolean = true
)

@Serializable
data class NegocioSyncDto(
    val id: String,
    val nombre: String,
    val codigo_invitacion: String,
    val propietario_id: String,
    val logo_url: String? = null,
    val moneda_codigo: String = "PEN",
    val activo: Boolean = true,
    val eliminado_en: String? = null
)

@Serializable
data class PerfilUsuarioDto(
    val id: String,
    val nombre_completo: String = "",
    val nombre_usuario: String? = null,
    val correo: String? = null,
    val avatar_url: String? = null,
    val portada_url: String? = null,
    val descripcion: String? = null,
    val activo: Boolean = true,
    val eliminacion_solicitada_en: String? = null,
    val eliminacion_programada_para: String? = null
) {
    val resolvedFotoUrl: String? get() = avatar_url
    val resolvedNombre: String get() = nombre_usuario ?: nombre_completo
}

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

