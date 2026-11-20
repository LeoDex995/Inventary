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
    val avatar_url: String? = null
)

@Serializable
data class NegocioRpcResponse(
    val id: String,
    val nombre: String,
    val codigo_invitacion: String,
    val rol: String,
    val miembro_id: String? = null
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
                columns = Columns.raw("id, rol, activo, negocio:negocios(id, nombre, codigo_invitacion, propietario_id, logo_url, activo)")
            ) {
                filter {
                    eq("usuario_id", userUid)
                    eq("activo", true)
                }
            }.decodeList<MiembroNegocioRemote>()

            for (m in remoteMemberships) {
                val n = m.negocio ?: continue
                if (!n.activo) continue

                val existing = negocioDao.getNegocioBySupabaseId(n.id)
                val negocioId = existing?.id_negocio ?: negocioDao.insertNegocio(
                    Negocio(
                        supabase_id = n.id,
                        nombre = n.nombre,
                        codigo_invitacion = n.codigo_invitacion,
                        propietario_supabase_id = n.propietario_id,
                        logo_url = n.logo_url,
                        activo = n.activo
                    )
                )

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
        }
    }

    /**
     * Crea un negocio en Supabase a través del RPC atómico crear_negocio
     * y lo persiste de inmediato en el almacenamiento local de Room.
     */
    suspend fun crearNegocio(nombre: String, logoUrl: String? = null): Result<NegocioConRol> {
        return runCatching {
            val userId = sessionManager.loggedInUserId.first()
                ?: throw IllegalStateException("No hay sesión de usuario activa")
            val userUid = supabase.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("Usuario no autenticado en Supabase")

            val params = buildJsonObject {
                put("p_nombre", nombre.trim())
                if (logoUrl != null) put("p_logo_url", logoUrl)
            }

            val rpcResult = supabase.postgrest.rpc("crear_negocio", params).decodeAs<NegocioRpcResponse>()

            val existing = negocioDao.getNegocioBySupabaseId(rpcResult.id)
            val negocioLocalId = existing?.id_negocio ?: negocioDao.insertNegocio(
                Negocio(
                    supabase_id = rpcResult.id,
                    nombre = rpcResult.nombre,
                    codigo_invitacion = rpcResult.codigo_invitacion,
                    propietario_supabase_id = userUid,
                    logo_url = logoUrl,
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
                codigo = rpcResult.codigo_invitacion
            )

            NegocioConRol(
                id_negocio = negocioLocalId,
                supabase_id = rpcResult.id,
                nombre = rpcResult.nombre,
                codigo_invitacion = rpcResult.codigo_invitacion,
                propietario_supabase_id = userUid,
                logo_url = logoUrl,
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
                codigo = rpcResult.codigo_invitacion
            )

            runCatching { syncRepository.syncDownBusiness(rpcResult.id) }

            NegocioConRol(
                id_negocio = negocioLocalId,
                supabase_id = rpcResult.id,
                nombre = rpcResult.nombre,
                codigo_invitacion = rpcResult.codigo_invitacion,
                propietario_supabase_id = "",
                logo_url = null,
                rol = rpcResult.rol
            )
        }
    }

    suspend fun seleccionarNegocio(negocio: NegocioConRol) {
        sessionManager.saveActiveNegocio(
            id = negocio.id_negocio,
            uid = negocio.supabase_id,
            nombre = negocio.nombre,
            rol = negocio.rol,
            codigo = negocio.codigo_invitacion
        )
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
                columns = Columns.raw("id, rol, activo, usuario_id, perfil:perfiles_usuario(id, nombre_usuario, correo, avatar_url)")
            ) {
                filter {
                    eq("negocio_id", negocioUid)
                    eq("activo", true)
                }
            }.decodeList<MiembroDetalleRemote>()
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
