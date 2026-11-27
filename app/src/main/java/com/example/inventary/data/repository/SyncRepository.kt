package com.example.inventary.data.repository

import androidx.room.withTransaction
import com.example.inventary.data.InventaryDatabase
import com.example.inventary.data.SessionManager
import com.example.inventary.data.dao.LoteDao
import com.example.inventary.data.dao.MovimientoDao
import com.example.inventary.data.dao.NegocioDao
import com.example.inventary.data.dao.ProductoDao
import com.example.inventary.data.dao.UsuarioDao
import com.example.inventary.data.dao.VentaDao
import com.example.inventary.data.entity.DetalleVenta
import com.example.inventary.data.entity.Gasto
import com.example.inventary.data.entity.Lote
import com.example.inventary.data.entity.Moneda
import com.example.inventary.data.entity.Movimiento
import com.example.inventary.data.entity.Producto
import com.example.inventary.data.entity.TipoMovimiento
import com.example.inventary.data.entity.Venta
import com.example.inventary.data.remote.dto.DetalleVentaDto
import com.example.inventary.data.remote.dto.GastoDto
import com.example.inventary.data.remote.dto.LoteDto
import com.example.inventary.data.remote.dto.MonedaDto
import com.example.inventary.data.remote.dto.MovimientoDto
import com.example.inventary.data.remote.dto.NegocioSyncDto
import com.example.inventary.data.remote.dto.PosPresencePayload
import com.example.inventary.data.remote.dto.ProductoDto
import com.example.inventary.data.remote.dto.VentaDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.presenceDataFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SyncRepository(
    private val supabase: SupabaseClient,
    private val database: InventaryDatabase,
    private val negocioDao: NegocioDao,
    private val productoDao: ProductoDao,
    private val loteDao: LoteDao,
    private val ventaDao: VentaDao,
    private val movimientoDao: MovimientoDao,
    private val usuarioDao: UsuarioDao,
    private val sessionManager: SessionManager
) {
    private var activeRealtimeChannel: RealtimeChannel? = null
    private var presenceChannel: RealtimeChannel? = null
    private var realtimeSyncJob: Job? = null
    private val _otherUsersPresence = MutableStateFlow<List<PosPresencePayload>>(emptyList())
    val otherUsersPresence: StateFlow<List<PosPresencePayload>> = _otherUsersPresence.asStateFlow()

    /**
     * Descarga de Supabase el catálogo completo de productos, lotes, ventas,
     * detalles y movimientos asociados al negocio seleccionado y los actualiza en Room.
     */
    suspend fun syncDownBusiness(negocioUid: String): Result<Unit> = runCatching {
        // Validación de revocación de membresía (SEC-02)
        val currentUserUid = supabase.auth.currentUserOrNull()?.id
        if (currentUserUid != null) {
            val memberships = supabase.postgrest["miembros_negocio"].select {
                filter {
                    eq("negocio_id", negocioUid)
                    eq("usuario_id", currentUserUid)
                    eq("activo", true)
                }
            }.decodeList<MiembroNegocioRemote>()
            if (memberships.isEmpty()) {
                unsubscribeRealtime()
                sessionManager.clearActiveNegocio()
                return@runCatching
            } else {
                sessionManager.updateActiveNegocioRol(memberships.first().rol)
            }
        }

        val localNegocio = negocioDao.getNegocioBySupabaseId(negocioUid)
            ?: throw IllegalStateException("Negocio local no encontrado para UID: $negocioUid")
        val localNegocioId = localNegocio.id_negocio
        val activeUserId = sessionManager.loggedInUserId.first() ?: 1L

        // 0. Sincronizar Catálogo de Monedas y Configuración del Negocio
        syncMonedas()

        runCatching {
            val remoteNegocio = supabase.postgrest["negocios"].select {
                filter { eq("id", negocioUid) }
            }.decodeSingleOrNull<NegocioSyncDto>()
            if (remoteNegocio != null) {
                val local = negocioDao.getNegocioBySupabaseId(negocioUid)
                if (local != null) {
                    val eliminadoEnMs = remoteNegocio.eliminado_en?.let { isoStr ->
                        try {
                            java.time.Instant.parse(isoStr).toEpochMilli()
                        } catch (_: Exception) {
                            System.currentTimeMillis()
                        }
                    }
                    if (!remoteNegocio.activo) {
                        negocioDao.updateNegocio(local.copy(activo = false, eliminado_en = eliminadoEnMs ?: System.currentTimeMillis()))
                        sessionManager.clearActiveNegocio()
                        return@runCatching
                    }
                    negocioDao.updateNegocio(
                        local.copy(
                            nombre = remoteNegocio.nombre,
                            moneda_codigo = remoteNegocio.moneda_codigo,
                            logo_url = remoteNegocio.logo_url,
                            activo = remoteNegocio.activo,
                            eliminado_en = eliminadoEnMs
                        )
                    )
                    sessionManager.updateActiveNegocioMoneda(remoteNegocio.moneda_codigo)
                }
            }
        }

        // 1. Sincronizar Productos
        val remoteProductos = supabase.postgrest["productos"].select {
            filter {
                eq("negocio_id", negocioUid)
            }
        }.decodeList<ProductoDto>()

        database.withTransaction {
            for (dto in remoteProductos) {
                val existing = productoDao.getProductoBySupabaseId(dto.id)
                if (existing != null) {
                    if (existing.sync_status != "PENDING_SYNC") {
                        productoDao.updateProducto(
                            existing.copy(
                                codigo_barras = dto.codigo_barras,
                                nombre = dto.nombre,
                                categoria = dto.categoria,
                                precio_venta = dto.precio_venta,
                                tipo_item = dto.tipo_item,
                                controlar_stock = dto.controlar_stock,
                                imagen_url = dto.imagen_url,
                                activo = dto.activo,
                                updated_at = System.currentTimeMillis(),
                                sync_status = "SYNCED"
                            )
                        )
                    }
                } else {
                    productoDao.insertProducto(
                        Producto(
                            supabase_id = dto.id,
                            id_negocio = localNegocioId,
                            codigo_barras = dto.codigo_barras,
                            nombre = dto.nombre,
                            categoria = dto.categoria,
                            precio_venta = dto.precio_venta,
                            tipo_item = dto.tipo_item,
                            controlar_stock = dto.controlar_stock,
                            imagen_url = dto.imagen_url,
                            activo = dto.activo,
                            updated_at = System.currentTimeMillis(),
                            sync_status = "SYNCED"
                        )
                    )
                }
            }
        }

        // 2. Sincronizar Lotes
        val remoteLotes = supabase.postgrest["lotes"].select {
            filter {
                eq("negocio_id", negocioUid)
            }
        }.decodeList<LoteDto>()

        database.withTransaction {
            for (dto in remoteLotes) {
                val localProd = productoDao.getProductoBySupabaseId(dto.producto_id) ?: continue
                val existing = loteDao.getLoteBySupabaseId(dto.id)
                if (existing != null) {
                    if (existing.sync_status != "PENDING_SYNC") {
                        loteDao.updateLote(
                            existing.copy(
                                id_producto = localProd.id_producto,
                                cantidad_inicial = dto.cantidad_inicial,
                                cantidad_actual = dto.cantidad_actual,
                                costo_total_lote = dto.costo_total_lote,
                                costo_unitario = dto.costo_unitario,
                                fecha_adquisicion = dto.fecha_adquisicion,
                                fecha_vencimiento = dto.fecha_vencimiento,
                                motivo_ingreso = dto.motivo_ingreso,
                                updated_at = System.currentTimeMillis(),
                                sync_status = "SYNCED"
                            )
                        )
                    }
                } else {
                    loteDao.insertLote(
                        Lote(
                            supabase_id = dto.id,
                            id_negocio = localNegocioId,
                            id_producto = localProd.id_producto,
                            cantidad_inicial = dto.cantidad_inicial,
                            cantidad_actual = dto.cantidad_actual,
                            costo_total_lote = dto.costo_total_lote,
                            costo_unitario = dto.costo_unitario,
                            fecha_adquisicion = dto.fecha_adquisicion,
                            fecha_vencimiento = dto.fecha_vencimiento,
                            motivo_ingreso = dto.motivo_ingreso,
                            updated_at = System.currentTimeMillis(),
                            sync_status = "SYNCED"
                        )
                    )
                }
            }
        }

        // 3. Sincronizar Ventas
        val remoteVentas = supabase.postgrest["ventas"].select {
            filter {
                eq("negocio_id", negocioUid)
            }
        }.decodeList<VentaDto>()

        database.withTransaction {
            for (dto in remoteVentas) {
                val existing = ventaDao.getVentaBySupabaseId(dto.id)
                val localUser = usuarioDao.getUsuarioBySupabaseUid(dto.usuario_id)
                val userId = localUser?.id_usuario ?: activeUserId

                if (existing != null) {
                    if (existing.sync_status != "PENDING_SYNC") {
                        ventaDao.updateVenta(
                            existing.copy(
                                anio_venta = dto.anio_venta,
                                numero_venta = dto.numero_venta ?: existing.numero_venta,
                                nombre_vendedor = dto.nombre_vendedor,
                                total_venta = dto.total_venta,
                                costo_total = dto.costo_total,
                                metodo_pago = dto.metodo_pago,
                                monto_recibido = dto.monto_recibido,
                                cambio = dto.cambio,
                                notas = dto.resolvedNotas,
                                descuento = dto.descuento,
                                updated_at = System.currentTimeMillis(),
                                sync_status = "SYNCED"
                            )
                        )
                    }
                } else {
                    val assignedNumero = dto.numero_venta ?: ventaDao.getNextNumeroVenta(localNegocioId, dto.anio_venta)
                    ventaDao.insertVenta(
                        Venta(
                            supabase_id = dto.id,
                            id_negocio = localNegocioId,
                            id_usuario = userId,
                            nombre_vendedor = dto.nombre_vendedor,
                            anio_venta = dto.anio_venta,
                            numero_venta = assignedNumero,
                            fecha_venta = dto.fecha_venta,
                            total_venta = dto.total_venta,
                            costo_total = dto.costo_total,
                            metodo_pago = dto.metodo_pago,
                            monto_recibido = dto.monto_recibido,
                            cambio = dto.cambio,
                            notas = dto.resolvedNotas,
                            descuento = dto.descuento,
                            updated_at = System.currentTimeMillis(),
                            sync_status = "SYNCED"
                        )
                    )
                }
            }
        }

        // 4. Sincronizar Detalles de Venta
        val remoteDetalles = supabase.postgrest["detalles_venta"].select {
            filter {
                eq("negocio_id", negocioUid)
            }
        }.decodeList<DetalleVentaDto>()

        database.withTransaction {
            for (dto in remoteDetalles) {
                val localVenta = ventaDao.getVentaBySupabaseId(dto.venta_id) ?: continue
                val localProd = productoDao.getProductoBySupabaseId(dto.producto_id) ?: continue
                val localLote = dto.lote_id?.let { loteDao.getLoteBySupabaseId(it) }

                val existing = ventaDao.getDetalleBySupabaseId(dto.id)
                if (existing != null) {
                    ventaDao.updateDetalle(
                        existing.copy(
                            id_venta = localVenta.id_venta,
                            id_producto = localProd.id_producto,
                            id_lote = localLote?.id_lote,
                            cantidad = dto.cantidad,
                            precio_unitario = dto.precio_unitario,
                            costo_unitario = dto.costo_unitario,
                            subtotal = dto.subtotal
                        )
                    )
                } else {
                    ventaDao.insertDetalle(
                        DetalleVenta(
                            supabase_id = dto.id,
                            id_venta = localVenta.id_venta,
                            id_producto = localProd.id_producto,
                            id_lote = localLote?.id_lote,
                            cantidad = dto.cantidad,
                            precio_unitario = dto.precio_unitario,
                            costo_unitario = dto.costo_unitario,
                            subtotal = dto.subtotal
                        )
                    )
                }
            }
        }

        // 5. Sincronizar Movimientos
        val remoteMovimientos = supabase.postgrest["movimientos"].select {
            filter {
                eq("negocio_id", negocioUid)
            }
        }.decodeList<MovimientoDto>()

        database.withTransaction {
            for (dto in remoteMovimientos) {
                val localLote = dto.lote_id?.let { loteDao.getLoteBySupabaseId(it) }
                val localUser = usuarioDao.getUsuarioBySupabaseUid(dto.usuario_id)
                val userId = localUser?.id_usuario ?: activeUserId

                val existing = movimientoDao.getMovimientoBySupabaseId(dto.id)
                val tipo = runCatching { TipoMovimiento.valueOf(dto.tipo_movimiento) }.getOrDefault(TipoMovimiento.ENTRADA)

                if (existing != null) {
                    if (existing.sync_status != "PENDING_SYNC") {
                        movimientoDao.updateMovimiento(
                            existing.copy(
                                id_lote = localLote?.id_lote,
                                id_usuario = userId,
                                tipo_movimiento = tipo,
                                cantidad = dto.cantidad,
                                costo_unitario = dto.costo_unitario,
                                precio_venta_total = dto.precio_venta_total,
                                motivo = dto.motivo,
                                fecha_movimiento = dto.fecha_movimiento,
                                updated_at = System.currentTimeMillis(),
                                sync_status = "SYNCED"
                            )
                        )
                    }
                } else {
                    movimientoDao.insertMovimiento(
                        Movimiento(
                            supabase_id = dto.id,
                            id_negocio = localNegocioId,
                            id_lote = localLote?.id_lote,
                            id_usuario = userId,
                            tipo_movimiento = tipo,
                            cantidad = dto.cantidad,
                            costo_unitario = dto.costo_unitario,
                            precio_venta_total = dto.precio_venta_total,
                            motivo = dto.motivo,
                            fecha_movimiento = dto.fecha_movimiento,
                            updated_at = System.currentTimeMillis(),
                            sync_status = "SYNCED"
                        )
                    )
                }
            }
        }

        // 6. Sincronizar Gastos
        runCatching {
            val remoteGastos = supabase.postgrest["gastos"].select {
                filter { eq("negocio_id", negocioUid) }
            }.decodeList<GastoDto>()

            database.withTransaction {
                val entities = remoteGastos.map { g ->
                    Gasto(
                        id = g.id,
                        negocio_id = g.negocio_id,
                        usuario_id = g.usuario_id,
                        titulo = g.titulo,
                        monto = g.monto,
                        descripcion = g.descripcion,
                        fecha_gasto = g.fecha_gasto,
                        sincronizado = true
                    )
                }
                database.gastoDao().insertGastos(entities)
            }
        }

        // 7. Reconciliar lotes eliminados en Supabase (SYNC-03)
        val remoteLoteIds = remoteLotes.map { it.id }.toSet()
        val localLotes = loteDao.getLotesByNegocioSync(localNegocioId)
        for (localLote in localLotes) {
            if (localLote.sync_status == "SYNCED" && !remoteLoteIds.contains(localLote.supabase_id) && localLote.supabase_id.isNotBlank() && !localLote.supabase_id.startsWith("mig-")) {
                loteDao.deleteLoteById(localLote.id_lote)
            }
        }
    }

    /**
     * Sube un producto a Supabase PostgREST y actualiza el estado de sincronización en Room.
     */
    suspend fun pushProducto(producto: Producto): Result<Unit> = runCatching {
        val negocio = negocioDao.getNegocioById(producto.id_negocio)
            ?: throw IllegalStateException("Negocio local no encontrado")
        val userUid = supabase.auth.currentUserOrNull()?.id

        val dto = ProductoDto(
            id = producto.supabase_id,
            negocio_id = negocio.supabase_id,
            codigo_barras = producto.codigo_barras,
            nombre = producto.nombre,
            categoria = producto.categoria,
            precio_venta = producto.precio_venta,
            tipo_item = producto.tipo_item,
            controlar_stock = producto.controlar_stock,
            imagen_url = producto.imagen_url,
            activo = producto.activo,
            creado_por = userUid
        )

        supabase.postgrest["productos"].upsert(dto)
        productoDao.updateSyncStatus(producto.id_producto, "SYNCED")
    }

    suspend fun deleteProductoRemote(supabaseId: String): Result<Unit> = runCatching {
        if (supabaseId.isNotBlank() && !supabaseId.startsWith("mig-")) {
            supabase.postgrest["productos"].delete {
                filter {
                    eq("id", supabaseId)
                }
            }
        }
    }

    /**
     * Sube un lote a Supabase PostgREST y actualiza el estado de sincronización en Room.
     */
    suspend fun pushLote(lote: Lote): Result<Unit> = runCatching {
        val negocio = negocioDao.getNegocioById(lote.id_negocio)
            ?: throw IllegalStateException("Negocio local no encontrado")
        val prod = productoDao.getProductoById(lote.id_producto)
            ?: throw IllegalStateException("Producto local no encontrado para el lote")
        val userUid = supabase.auth.currentUserOrNull()?.id

        val dto = LoteDto(
            id = lote.supabase_id,
            negocio_id = negocio.supabase_id,
            producto_id = prod.supabase_id,
            cantidad_inicial = lote.cantidad_inicial,
            cantidad_actual = lote.cantidad_actual,
            costo_total_lote = lote.costo_total_lote,
            costo_unitario = lote.costo_unitario,
            fecha_adquisicion = lote.fecha_adquisicion,
            fecha_vencimiento = lote.fecha_vencimiento,
            motivo_ingreso = lote.motivo_ingreso,
            creado_por = userUid
        )

        supabase.postgrest["lotes"].upsert(dto)
        loteDao.updateSyncStatus(lote.id_lote, "SYNCED")
    }

    suspend fun deleteLoteRemote(supabaseId: String): Result<Unit> = runCatching {
        if (supabaseId.isNotBlank() && !supabaseId.startsWith("mig-")) {
            supabase.postgrest["lotes"].delete {
                filter {
                    eq("id", supabaseId)
                }
            }
        }
    }

    suspend fun pushMovimiento(movimiento: Movimiento): Result<Unit> = runCatching {
        val negocio = negocioDao.getNegocioById(movimiento.id_negocio)
            ?: throw IllegalStateException("Negocio local no encontrado")
        val lote = movimiento.id_lote?.let { loteDao.getLoteById(it) }
        val prod = lote?.let { productoDao.getProductoById(it.id_producto) }
        val user = usuarioDao.getUsuarioById(movimiento.id_usuario)
        val userUid = user?.supabase_uid ?: supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Usuario no autenticado")

        val dto = MovimientoDto(
            id = movimiento.supabase_id,
            negocio_id = negocio.supabase_id,
            producto_id = prod?.supabase_id,
            lote_id = lote?.supabase_id,
            usuario_id = userUid,
            tipo_movimiento = movimiento.tipo_movimiento.name,
            cantidad = movimiento.cantidad,
            costo_unitario = movimiento.costo_unitario,
            precio_venta_total = movimiento.precio_venta_total,
            motivo = movimiento.motivo,
            fecha_movimiento = movimiento.fecha_movimiento
        )
        supabase.postgrest["movimientos"].upsert(dto)
        movimientoDao.updateSyncStatus(movimiento.id_movimiento, "SYNCED")
    }

    suspend fun pushVenta(venta: Venta): Result<Unit> = runCatching {
        val negocio = negocioDao.getNegocioById(venta.id_negocio)
            ?: throw IllegalStateException("Negocio local no encontrado")
        val user = usuarioDao.getUsuarioById(venta.id_usuario)
        val userUid = user?.supabase_uid ?: supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Usuario no autenticado")

        val ventaDto = VentaDto(
            id = venta.supabase_id,
            negocio_id = negocio.supabase_id,
            usuario_id = userUid,
            nombre_vendedor = venta.nombre_vendedor,
            anio_venta = venta.anio_venta,
            numero_venta = venta.numero_venta,
            fecha_venta = venta.fecha_venta,
            total_venta = venta.total_venta,
            costo_total = venta.costo_total,
            metodo_pago = venta.metodo_pago,
            monto_recibido = venta.monto_recibido,
            cambio = venta.cambio,
            notas = venta.notas,
            descuento = venta.descuento
        )
        supabase.postgrest["ventas"].upsert(ventaDto)

        val detalles = ventaDao.getDetallesDirectosPorVenta(venta.id_venta)
        for (det in detalles) {
            val prod = productoDao.getProductoById(det.id_producto)
            val lote = det.id_lote?.let { loteDao.getLoteById(it) }
            val detDto = DetalleVentaDto(
                id = det.supabase_id,
                negocio_id = negocio.supabase_id,
                venta_id = venta.supabase_id,
                producto_id = prod?.supabase_id ?: "",
                lote_id = lote?.supabase_id,
                cantidad = det.cantidad,
                precio_unitario = det.precio_unitario,
                costo_unitario = det.costo_unitario,
                subtotal = det.subtotal
            )
            supabase.postgrest["detalles_venta"].upsert(detDto)
        }

        ventaDao.updateSyncStatus(venta.id_venta, "SYNCED")
    }

    /**
     * Sube a Supabase todos los cambios locales pendientes de sincronización (SYNC-02).
     */
    suspend fun pushPendingChanges(negocioId: Long): Result<Unit> = runCatching {
        val pendingProductos = productoDao.getPendingSyncProductos(negocioId)
        for (prod in pendingProductos) {
            pushProducto(prod)
        }

        val pendingLotes = loteDao.getPendingSyncLotes(negocioId)
        for (lote in pendingLotes) {
            pushLote(lote)
        }

        val pendingVentas = ventaDao.getPendingSyncVentas(negocioId)
        for (venta in pendingVentas) {
            pushVenta(venta)
        }

        val pendingMovimientos = movimientoDao.getPendingSyncMovimientos(negocioId)
        for (mov in pendingMovimientos) {
            pushMovimiento(mov)
        }

        val pendingGastos = database.gastoDao().getGastosPendientesSync()
        for (gasto in pendingGastos) {
            try {
                supabase.postgrest["gastos"].upsert(
                    GastoDto(
                        id = gasto.id,
                        negocio_id = gasto.negocio_id,
                        usuario_id = gasto.usuario_id,
                        titulo = gasto.titulo,
                        monto = gasto.monto,
                        descripcion = gasto.descripcion,
                        fecha_gasto = gasto.fecha_gasto
                    )
                )
                database.gastoDao().marcarSincronizado(gasto.id)
            } catch (_: Exception) {}
        }
    }

    /**
     * Suscribe la aplicación a Supabase Realtime para recibir cambios en tiempo real
     * de los productos y lotes del negocio activo con debounce de 600ms (SYNC-03).
     */
    fun startRealtimeSubscription(negocioUid: String, scope: CoroutineScope) {
        scope.launch {
            runCatching {
                activeRealtimeChannel?.let {
                    runCatching { supabase.realtime.removeChannel(it) }
                }

                val channel = supabase.realtime.channel("negocio-changes-$negocioUid")
                activeRealtimeChannel = channel

                val changesFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public")
                channel.subscribe()

                changesFlow.collect {
                    // Refrescar datos en segundo plano agrupados con debounce de 500ms (SYNC-03)
                    realtimeSyncJob?.cancel()
                    realtimeSyncJob = scope.launch {
                        delay(500)
                        syncDownBusiness(negocioUid)
                    }
                }
            }.onFailure {
                android.util.Log.e("SyncRepository", "Error en startRealtimeSubscription", it)
            }
        }
    }

    suspend fun pullBusinessData(negocioUid: String) {
        syncDownBusiness(negocioUid)
    }

    /**
     * Publica el contenido actual del carrito del vendedor mediante Supabase Realtime Presence
     * para alertar a otros cajeros/vendedores y prevenir la venta duplicada de existencias.
     * Utiliza UUIDs de Supabase tanto para userId como para productoSupabaseId (CON-02).
     */
    fun trackPosPresence(negocioUid: String, payload: PosPresencePayload, scope: CoroutineScope) {
        scope.launch {
            runCatching {
                val channel = presenceChannel ?: supabase.realtime.channel("pos-presence-$negocioUid").also {
                    presenceChannel = it
                    val presenceFlow = it.presenceDataFlow<PosPresencePayload>()
                    it.subscribe()
                    scope.launch {
                        presenceFlow.collect { list ->
                            val currentUid = supabase.auth.currentUserOrNull()?.id
                            _otherUsersPresence.value = list.filter { p -> p.userId != currentUid }
                        }
                    }
                }

                val json = buildJsonObject {
                    put("userId", payload.userId)
                    put("userName", payload.userName)
                    put("items", buildJsonArray {
                        for (item in payload.items) {
                            add(buildJsonObject {
                                put("productoSupabaseId", item.productoSupabaseId)
                                put("cantidad", item.cantidad)
                            })
                        }
                    })
                }
                channel.track(json)
            }
        }
    }

    /**
     * Descarga el catálogo global de monedas activas desde Supabase y lo guarda en Room.
     */
    suspend fun syncMonedas(): Result<Unit> = runCatching {
        val remoteMonedas = supabase.postgrest["monedas"].select().decodeList<MonedaDto>()
        if (remoteMonedas.isNotEmpty()) {
            val entities = remoteMonedas.map { m ->
                Moneda(
                    codigo_iso = m.codigo_iso,
                    nombre = m.nombre,
                    simbolo = m.simbolo,
                    pais_principal = m.pais_principal,
                    paises_busqueda = m.paises_busqueda,
                    decimales = m.decimales,
                    activo = m.activo
                )
            }
            database.monedaDao().insertOrUpdate(entities)
        }
    }

    suspend fun updateNegocioMoneda(negocioId: Long, monedaCodigo: String): Result<Unit> = runCatching {
        val negocio = negocioDao.getNegocioById(negocioId) ?: return@runCatching
        negocioDao.updateNegocio(negocio.copy(moneda_codigo = monedaCodigo))
        sessionManager.updateActiveNegocioMoneda(monedaCodigo)
        if (negocio.supabase_id.isNotBlank() && !negocio.supabase_id.startsWith("local-")) {
            supabase.postgrest["negocios"].update(mapOf("moneda_codigo" to monedaCodigo)) {
                filter { eq("id", negocio.supabase_id) }
            }
        }
    }

    suspend fun clearPosPresence() {
        runCatching {
            presenceChannel?.untrack()
        }
    }

    suspend fun unsubscribeRealtime() {
        activeRealtimeChannel?.let {
            runCatching { supabase.realtime.removeChannel(it) }
            activeRealtimeChannel = null
        }
        presenceChannel?.let {
            runCatching { supabase.realtime.removeChannel(it) }
            presenceChannel = null
        }
    }
}
