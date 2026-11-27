package com.example.inventary.data.repository

import com.example.inventary.data.SessionManager
import com.example.inventary.data.dao.NegocioConRol
import com.example.inventary.data.dao.NegocioDao
import com.example.inventary.data.entity.MiembroNegocio
import com.example.inventary.data.entity.Negocio
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.storage.upload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

@Serializable
data class MiembroDetalleRemote(
    val id: String,
    val rol: String,
    val activo: Boolean = true,
    val usuario_id: String,
    val perfil: PerfilUsuarioRemote? = null
)

@Serializable
data class PerfilUsuarioRemote(
    val id: String,
    val nombre_usuario: String,
    val correo: String,
    val avatar_url: String? = null,
    val portada_url: String? = null,
    val descripcion: String? = null
) {
    val resolvedAvatar: String? get() = avatar_url
}

@Serializable
data class NegocioRpcResponse(
    val id: String,
    val nombre: String,
    val codigo_invitacion: String,
    val rol: String,
    val miembro_id: String? = null,
    val logo_url: String? = null,
    val moneda_codigo: String? = null
)

@Serializable
data class MiembroNegocioRemote(
    val id: String,
    val rol: String,
    val activo: Boolean = true,
    val negocio: NegocioRemote? = null
)

@Serializable
data class NegocioRemote(
    val id: String,
    val nombre: String,
    val codigo_invitacion: String,
    val propietario_id: String,
    val logo_url: String? = null,
    val moneda_codigo: String = "PEN",
    val activo: Boolean = true
)

class BusinessRepository(
    private val supabase: SupabaseClient,
    private val negocioDao: NegocioDao,
    private val sessionManager: SessionManager,
    private val syncRepository: SyncRepository
) {
    val activeNegocioId: Flow<Long?> = sessionManager.activeNegocioId
    val activeNegocioUid: Flow<String?> = sessionManager.activeNegocioUid
    val activeNegocioNombre: Flow<String?> = sessionManager.activeNegocioNombre
    val activeNegocioRol: Flow<String?> = sessionManager.activeNegocioRol
    val activeNegocioCodigo: Flow<String?> = sessionManager.activeNegocioCodigo

    fun getLocalBusinesses(userId: Long): Flow<List<NegocioConRol>> {
        return negocioDao.getNegociosPorUsuario(userId)
    }

    /**
     * Sincroniza desde Supabase todos los negocios donde el usuario actual es miembro.
     */
    suspend fun syncRemoteBusinesses(userId: Long): Result<Unit> {
        return runCatching {
            val userUid = supabase.auth.currentUserOrNull()?.id ?: return@runCatching

            val remoteMemberships = supabase.postgrest.from("miembros_negocio").select(
                columns = Columns.raw("id, rol, activo, negocio:negocios(id, nombre, codigo_invitacion, propietario_id, logo_url, moneda_codigo, activo)")
            ) {
                filter {
                    eq("usuario_id", userUid)
                    eq("activo", true)
                }
            }.decodeList<MiembroNegocioRemote>()

            val activeRemoteNegocioIds = mutableSetOf<String>()
            for (m in remoteMemberships) {
                val n = m.negocio ?: continue
                if (!n.activo) continue
                activeRemoteNegocioIds.add(n.id)

                val existing = negocioDao.getNegocioBySupabaseId(n.id)
                val negocioId = existing?.id_negocio ?: negocioDao.insertNegocio(
                    Negocio(
                        supabase_id = n.id,
                        nombre = n.nombre,
                        codigo_invitacion = n.codigo_invitacion,
                        propietario_supabase_id = n.propietario_id,
                        logo_url = n.logo_url,
                        moneda_codigo = n.moneda_codigo,
                        activo = n.activo
                    )
                )

                if (existing != null) {
                    negocioDao.updateNegocio(
                        existing.copy(
                            nombre = n.nombre,
                            codigo_invitacion = n.codigo_invitacion,
                            propietario_supabase_id = n.propietario_id,
                            logo_url = n.logo_url,
                            moneda_codigo = n.moneda_codigo,
                            activo = true,
                            eliminado_en = null
                        )
                    )
                }

                negocioDao.insertMiembro(
                    MiembroNegocio(
                        supabase_id = m.id,
                        id_negocio = negocioId,
                        id_usuario = userId,
                        rol = m.rol,
                        activo = m.activo
                    )
                )
            }

            // Desactivar en Room cualquier negocio local del usuario que no figure en las membresías activas devueltas
            val localBusinesses = negocioDao.getNegociosActivosPorUsuarioDirecto(userId)
            for (loc in localBusinesses) {
                if (loc.supabase_id.isNotBlank() && !activeRemoteNegocioIds.contains(loc.supabase_id)) {
                    negocioDao.marcarNegocioEliminado(loc.id_negocio)
                }
            }
        }
    }

    /**
     * Crea un negocio en Supabase a través del RPC atómico crear_negocio
     * y lo persiste de inmediato en el almacenamiento local de Room.
     */
    suspend fun crearNegocio(nombre: String, logoUrl: String? = null, monedaCodigo: String = "USD"): Result<NegocioConRol> {
        return runCatching {
            val userId = sessionManager.loggedInUserId.first()
                ?: throw IllegalStateException("No hay sesión de usuario activa")
            val userUid = supabase.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("Usuario no autenticado en Supabase")

            val params = buildJsonObject {
                put("p_nombre", nombre.trim())
                if (logoUrl != null) put("p_logo_url", logoUrl)
                put("p_moneda_codigo", monedaCodigo.trim().uppercase())
            }

            val rpcResult = supabase.postgrest.rpc("crear_negocio", params).decodeAs<NegocioRpcResponse>()

            val existing = negocioDao.getNegocioBySupabaseId(rpcResult.id)
            val negocioLocalId = existing?.id_negocio ?: negocioDao.insertNegocio(
                Negocio(
                    supabase_id = rpcResult.id,
                    nombre = rpcResult.nombre,
                    codigo_invitacion = rpcResult.codigo_invitacion,
                    propietario_supabase_id = userUid,
                    logo_url = logoUrl ?: rpcResult.logo_url,
                    moneda_codigo = monedaCodigo.trim().uppercase(),
                    activo = true
                )
            )

            val miembroId = rpcResult.miembro_id ?: "owner-${rpcResult.id}"
            negocioDao.insertMiembro(
                MiembroNegocio(
                    supabase_id = miembroId,
                    id_negocio = negocioLocalId,
                    id_usuario = userId,
                    rol = rpcResult.rol,
                    activo = true
                )
            )

            sessionManager.saveActiveNegocio(
                id = negocioLocalId,
                uid = rpcResult.id,
                nombre = rpcResult.nombre,
                rol = rpcResult.rol,
                codigo = rpcResult.codigo_invitacion,
                logoUrl = logoUrl ?: rpcResult.logo_url
            )
            sessionManager.updateActiveNegocioMoneda(monedaCodigo.trim().uppercase())

            NegocioConRol(
                id_negocio = negocioLocalId,
                supabase_id = rpcResult.id,
                nombre = rpcResult.nombre,
                codigo_invitacion = rpcResult.codigo_invitacion,
                propietario_supabase_id = userUid,
                logo_url = logoUrl ?: rpcResult.logo_url,
                rol = rpcResult.rol
            )
        }
    }

    /**
     * Une al usuario a un negocio existente a través del código de invitación (RPC unirse_a_negocio_por_codigo)
     */
    suspend fun unirseANegocio(codigoInvitacion: String): Result<NegocioConRol> {
        return runCatching {
            val userId = sessionManager.loggedInUserId.first()
                ?: throw IllegalStateException("No hay sesión de usuario activa")
            val cleanCode = codigoInvitacion.trim().uppercase()

            val params = buildJsonObject {
                put("p_codigo_invitacion", cleanCode)
            }

            val rpcResult = supabase.postgrest.rpc("unirse_a_negocio_por_codigo", params).decodeAs<NegocioRpcResponse>()

            val existing = negocioDao.getNegocioBySupabaseId(rpcResult.id)
            val negocioLocalId = existing?.id_negocio ?: negocioDao.insertNegocio(
                Negocio(
                    supabase_id = rpcResult.id,
                    nombre = rpcResult.nombre,
                    codigo_invitacion = rpcResult.codigo_invitacion,
                    propietario_supabase_id = "",
                    logo_url = rpcResult.logo_url,
                    moneda_codigo = rpcResult.moneda_codigo ?: "USD",
                    activo = true
                )
            )

            val miembroId = rpcResult.miembro_id ?: "member-${rpcResult.id}-$userId"
            negocioDao.insertMiembro(
                MiembroNegocio(
                    supabase_id = miembroId,
                    id_negocio = negocioLocalId,
                    id_usuario = userId,
                    rol = rpcResult.rol,
                    activo = true
                )
            )

            sessionManager.saveActiveNegocio(
                id = negocioLocalId,
                uid = rpcResult.id,
                nombre = rpcResult.nombre,
                rol = rpcResult.rol,
                codigo = rpcResult.codigo_invitacion,
                logoUrl = rpcResult.logo_url
            )
            if (rpcResult.moneda_codigo != null) {
                sessionManager.updateActiveNegocioMoneda(rpcResult.moneda_codigo)
            }

            runCatching { syncRepository.syncDownBusiness(rpcResult.id) }

            NegocioConRol(
                id_negocio = negocioLocalId,
                supabase_id = rpcResult.id,
                nombre = rpcResult.nombre,
                codigo_invitacion = rpcResult.codigo_invitacion,
                propietario_supabase_id = "",
                logo_url = rpcResult.logo_url,
                rol = rpcResult.rol
            )
        }
    }

    suspend fun syncMonedas(): Result<Unit> {
        return syncRepository.syncMonedas()
    }

    suspend fun seleccionarNegocio(negocio: NegocioConRol) {
        sessionManager.saveActiveNegocio(
            id = negocio.id_negocio,
            uid = negocio.supabase_id,
            nombre = negocio.nombre,
            rol = negocio.rol,
            codigo = negocio.codigo_invitacion,
            logoUrl = negocio.logo_url
        )
        negocioDao.getNegocioById(negocio.id_negocio)?.moneda_codigo?.let {
            sessionManager.updateActiveNegocioMoneda(it)
        }
        runCatching { syncRepository.syncDownBusiness(negocio.supabase_id) }
    }

    suspend fun deseleccionarNegocio() {
        sessionManager.clearActiveNegocio()
    }

    /**
     * Regenera el código de invitación del negocio.
     * Restringido a PROPIETARIO y ADMIN.
     */
    suspend fun regenerarCodigoInvitacion(negocioId: Long, negocioUid: String): Result<String> {
        return runCatching {
            val rol = sessionManager.activeNegocioRol.first()?.uppercase()
            if (rol != "PROPIETARIO" && rol != "ADMIN") {
                throw IllegalStateException("Permiso denegado: solo Propietarios o Administradores pueden regenerar el código.")
            }

            val nuevoCodigo = "INV-" + UUID.randomUUID().toString().replace("-", "").take(6).uppercase()

            // 1. Actualizar en Supabase PostgREST
            supabase.postgrest.from("negocios").update({
                set("codigo_invitacion", nuevoCodigo)
            }) {
                filter {
                    eq("id", negocioUid)
                }
            }

            // 2. Actualizar en SQLite Room
            negocioDao.updateCodigoInvitacion(negocioId, nuevoCodigo)

            // 3. Actualizar SessionManager
            val nombre = sessionManager.activeNegocioNombre.first() ?: ""
            sessionManager.saveActiveNegocio(
                id = negocioId,
                uid = negocioUid,
                nombre = nombre,
                rol = rol ?: "PROPIETARIO",
                codigo = nuevoCodigo
            )

            nuevoCodigo
        }
    }

    /**
     * Obtiene la lista de miembros del negocio activo.
     */
    suspend fun obtenerMiembros(negocioUid: String): Result<List<MiembroDetalleRemote>> {
        return runCatching {
            supabase.postgrest.from("miembros_negocio").select(
                columns = Columns.raw("id, rol, activo, usuario_id, perfil:perfiles_usuario(id, nombre_usuario, correo, avatar_url, portada_url, descripcion)")
            ) {
                filter {
                    eq("negocio_id", negocioUid)
                    eq("activo", true)
                }
            }.decodeList<MiembroDetalleRemote>()
        }
    }

    /**
     * Actualiza el nombre y/o logo del negocio.
     * Restringido a PROPIETARIO.
     */
    suspend fun actualizarNegocio(negocioId: Long, negocioUid: String, nuevoNombre: String, nuevoLogoUrl: String?): Result<Unit> {
        return runCatching {
            supabase.postgrest.from("negocios").update({
                set("nombre", nuevoNombre.trim())
                if (nuevoLogoUrl != null) set("logo_url", nuevoLogoUrl)
            }) {
                filter { eq("id", negocioUid) }
            }
            negocioDao.updateNegocioDatos(negocioId, nuevoNombre.trim(), nuevoLogoUrl)
            sessionManager.updateActiveNegocioNombre(nuevoNombre.trim())
            if (nuevoLogoUrl != null) {
                sessionManager.updateActiveNegocioLogoUrl(nuevoLogoUrl)
            }
            syncRepository.pushPendingChanges(negocioId)
        }
    }

    /**
     * Sube el logo del negocio al bucket business-logos/{negocioUid}/logo.webp
     */
    suspend fun subirLogoNegocio(negocioUid: String, byteArray: ByteArray): Result<String> {
        return runCatching {
            val path = "$negocioUid/logo.webp"
            supabase.storage["business-logos"].upload(path, byteArray) {
                upsert = true
            }
            val publicUrl = supabase.storage["business-logos"].publicUrl(path) + "?v=${System.currentTimeMillis()}"
            sessionManager.updateActiveNegocioLogoUrl(publicUrl)
            publicUrl
        }
    }

    /**
     * Eliminación lógica del negocio (Soft Delete).
     * Invoca la RPC eliminar_negocio_logico y limpia la selección activa.
     */
    suspend fun eliminarNegocioLogico(negocioId: Long, negocioUid: String): Result<Unit> {
        return runCatching {
            val params = buildJsonObject {
                put("p_negocio_id", negocioUid)
            }
            supabase.postgrest.rpc("eliminar_negocio_logico", params)
            negocioDao.marcarNegocioEliminado(negocioId)
            sessionManager.clearActiveNegocio()
        }
    }

    /**
     * Cambia el rol de un integrante en el negocio activo (RPC cambiar_rol_miembro).
     */
    suspend fun cambiarRolMiembro(negocioUid: String, targetUserId: String, nuevoRol: String): Result<Unit> {
        return runCatching {
            val params = buildJsonObject {
                put("p_negocio_id", negocioUid)
                put("p_objetivo_usuario_id", targetUserId)
                put("p_nuevo_rol", nuevoRol)
            }
            supabase.postgrest.rpc("cambiar_rol_miembro", params)
        }
    }

    /**
     * Transfiere la propiedad del negocio a otro miembro (RPC transferir_propiedad_negocio).
     * El usuario actual pasa al rol VENDEDOR.
     */
    suspend fun transferirPropiedad(negocioId: Long, negocioUid: String, nuevoPropietarioId: String): Result<Unit> {
        return runCatching {
            val params = buildJsonObject {
                put("p_negocio_id", negocioUid)
                put("p_nuevo_propietario_id", nuevoPropietarioId)
            }
            supabase.postgrest.rpc("transferir_propiedad_negocio", params)
            sessionManager.updateActiveNegocioRol("VENDEDOR")
            negocioDao.updatePropietario(negocioId, nuevoPropietarioId)
        }
    }

    /**
     * Expulsa o elimina a un miembro del negocio.
     * Restringido a PROPIETARIO y ADMIN (no se puede expulsar al propietario).
     */
    suspend fun eliminarMiembro(miembroUid: String, rolMiembro: String): Result<Unit> {
        return runCatching {
            val rolActual = sessionManager.activeNegocioRol.first()?.uppercase()
            if (rolActual != "PROPIETARIO" && rolActual != "ADMIN") {
                throw IllegalStateException("Permiso denegado: solo Propietarios o Administradores pueden gestionar miembros.")
            }
            if (rolMiembro.uppercase() == "PROPIETARIO") {
                throw IllegalStateException("No es posible expulsar al propietario del negocio.")
            }

            supabase.postgrest.from("miembros_negocio").delete {
                filter {
                    eq("id", miembroUid)
                }
            }
        }
    }
}
