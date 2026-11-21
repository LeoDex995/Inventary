package com.example.inventary.data.repository

import com.example.inventary.data.SessionManager
import com.example.inventary.data.dao.UsuarioDao
import com.example.inventary.data.entity.Usuario
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class AuthRepository(
    private val supabase: SupabaseClient,
    private val usuarioDao: UsuarioDao,
    private val sessionManager: SessionManager
) {
    val savedEmail: Flow<String> = sessionManager.savedEmail
    val rememberMe: Flow<Boolean> = sessionManager.rememberMe

    /**
     * Registra un nuevo usuario en Supabase Auth y crea/sincroniza el registro espejo en Room.
     */
    suspend fun register(nombreUsuario: String, correo: String, contrasena: String): Result<Unit> {
        return runCatching {
            val cleanEmail = correo.trim().lowercase()
            val cleanName = nombreUsuario.trim()

            supabase.auth.signUpWith(Email) {
                email = cleanEmail
                password = contrasena
                data = buildJsonObject {
                    put("nombre_usuario", cleanName)
                }
            }

            val remoteUser = supabase.auth.currentUserOrNull()
            if (remoteUser != null) {
                syncLocalUser(
                    supabaseUid = remoteUser.id,
                    email = cleanEmail,
                    nombreUsuario = cleanName
                )
            }
        }
    }

    /**
     * Inicia sesión contra Supabase Auth, sincroniza el usuario en Room
     * y persiste la sesión y preferencia de recordatorio en DataStore (SessionManager).
     */
    suspend fun login(correo: String, contrasena: String, recordar: Boolean = true): Result<Long> {
        return runCatching {
            val cleanEmail = correo.trim().lowercase()

            supabase.auth.signInWith(Email) {
                email = cleanEmail
                password = contrasena
            }

            val remoteUser = supabase.auth.currentUserOrNull()
                ?: throw IllegalStateException("No se pudo obtener la sesión desde Supabase.")

            val remotePerfil = runCatching {
                supabase.postgrest["perfiles_usuario"].select {
                    filter { eq("id", remoteUser.id) }
                }.decodeSingleOrNull<com.example.inventary.data.remote.dto.PerfilUsuarioDto>()
            }.getOrNull()

            if (remotePerfil?.eliminacion_solicitada_en != null) {
                runCatching {
                    supabase.postgrest.rpc("cancelar_eliminacion_cuenta")
                    sessionManager.setAccountReactivatedNotice(true)
                }
            }

            val nombreMeta = remotePerfil?.resolvedNombre
                ?: remoteUser.userMetadata?.get("nombre_usuario")?.jsonPrimitive?.contentOrNull
                ?: cleanEmail.substringBefore("@")

            val localUserId = syncLocalUser(
                supabaseUid = remoteUser.id,
                email = cleanEmail,
                nombreUsuario = nombreMeta,
                avatarUrl = remotePerfil?.resolvedFotoUrl,
                portadaUrl = remotePerfil?.portada_url,
                descripcion = remotePerfil?.descripcion
            )

            sessionManager.saveSession(
                userId = localUserId,
                supabaseUid = remoteUser.id,
                rememberMe = recordar,
                email = cleanEmail
            )
            localUserId
        }
    }

    /**
     * Cierra la sesión en Supabase invalidando el JWT y limpia DataStore.
     */
    suspend fun logout() {
        runCatching { supabase.auth.signOut() }
        sessionManager.clearSession()
    }

    /**
     * Envía correo de restablecimiento de contraseña mediante Supabase Auth.
     */
    suspend fun sendPasswordReset(correo: String): Result<Unit> {
        return runCatching {
            val cleanEmail = correo.trim().lowercase()
            supabase.auth.resetPasswordForEmail(cleanEmail)
        }
    }

    suspend fun updateNombreUsuario(userId: Long, nuevoNombre: String): Result<Unit> = runCatching {
        val user = usuarioDao.getUsuarioById(userId)
            ?: throw IllegalStateException("Usuario no encontrado")
        val cleanName = nuevoNombre.trim()
        if (cleanName.isBlank()) throw IllegalArgumentException("El nombre no puede estar vacío")

        usuarioDao.updateUsuario(user.copy(nombre_usuario = cleanName, updated_at = System.currentTimeMillis()))

        // Actualizar en Supabase si tiene sesión remota
        val uid = user.supabase_uid ?: supabase.auth.currentUserOrNull()?.id
        if (uid != null) {
            runCatching {
                supabase.postgrest["perfiles_usuario"].update(mapOf("nombre_usuario" to cleanName)) {
                    filter { eq("id", uid) }
                }
            }
        }
    }

    suspend fun uploadCurrentUserAvatar(imageBytes: ByteArray): Result<String> {
        val currentUserId = sessionManager.loggedInUserId.first()
            ?: throw IllegalStateException("No hay sesión de usuario activa")
        return uploadAvatar(currentUserId, imageBytes)
    }

    suspend fun uploadCurrentUserCover(imageBytes: ByteArray): Result<String> {
        val currentUserId = sessionManager.loggedInUserId.first()
            ?: throw IllegalStateException("No hay sesión de usuario activa")
        return uploadCover(currentUserId, imageBytes)
    }

    suspend fun uploadAvatar(userId: Long, imageBytes: ByteArray): Result<String> = runCatching {
        val user = usuarioDao.getUsuarioById(userId)
            ?: throw IllegalStateException("Usuario no encontrado")
        val uid = user.supabase_uid ?: supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Usuario no autenticado en la nube")

        val path = "$uid/avatar.webp"
        supabase.storage["avatars"].upload(path, imageBytes) {
            upsert = true
        }

        val publicUrl = supabase.storage["avatars"].publicUrl(path) + "?v=${System.currentTimeMillis()}"

        usuarioDao.updateUsuario(user.copy(avatar_url = publicUrl, updated_at = System.currentTimeMillis()))

        runCatching {
            supabase.postgrest["perfiles_usuario"].update(mapOf("avatar_url" to publicUrl)) {
                filter { eq("id", uid) }
            }
        }

        publicUrl
    }

    suspend fun uploadCover(userId: Long, imageBytes: ByteArray): Result<String> = runCatching {
        val user = usuarioDao.getUsuarioById(userId)
            ?: throw IllegalStateException("Usuario no encontrado")
        val uid = user.supabase_uid ?: supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Usuario no autenticado en la nube")

        val path = "$uid/cover.webp"
        supabase.storage["profile-covers"].upload(path, imageBytes) {
            upsert = true
        }

        val publicUrl = supabase.storage["profile-covers"].publicUrl(path) + "?v=${System.currentTimeMillis()}"

        usuarioDao.updateUsuario(user.copy(portada_url = publicUrl, updated_at = System.currentTimeMillis()))

        runCatching {
            supabase.postgrest["perfiles_usuario"].update(mapOf("portada_url" to publicUrl)) {
                filter { eq("id", uid) }
            }
        }

        publicUrl
    }

    suspend fun updateDescripcion(userId: Long, nuevaDescripcion: String): Result<Unit> = runCatching {
        val user = usuarioDao.getUsuarioById(userId)
            ?: throw IllegalStateException("Usuario no encontrado")
        val cleanDesc = nuevaDescripcion.trim().take(120)

        usuarioDao.updateUsuario(user.copy(descripcion = cleanDesc, updated_at = System.currentTimeMillis()))

        val uid = user.supabase_uid ?: supabase.auth.currentUserOrNull()?.id
        if (uid != null) {
            runCatching {
                supabase.postgrest["perfiles_usuario"].update(mapOf("descripcion" to cleanDesc)) {
                    filter { eq("id", uid) }
                }
            }
        }
    }

    suspend fun solicitarEliminacionCuenta(): Result<Unit> = runCatching {
        supabase.postgrest.rpc("solicitar_eliminacion_cuenta")
        sessionManager.setPendingAccountDeletionNotice(true)
        logout()
    }

    suspend fun cancelarEliminacionCuenta(): Result<Unit> = runCatching {
        supabase.postgrest.rpc("cancelar_eliminacion_cuenta")
    }

    /**
     * Sincroniza el usuario remoto en la tabla local de Room para mantener relaciones existentes.
     */
    suspend fun syncLocalUser(
        supabaseUid: String,
        email: String,
        nombreUsuario: String,
        avatarUrl: String? = null,
        portadaUrl: String? = null,
        descripcion: String? = null
    ): Long {
        val byUid = usuarioDao.getUsuarioBySupabaseUid(supabaseUid)
        if (byUid != null) {
            val updated = byUid.copy(
                nombre_usuario = if (nombreUsuario.isNotBlank()) nombreUsuario else byUid.nombre_usuario,
                avatar_url = avatarUrl ?: byUid.avatar_url,
                portada_url = portadaUrl ?: byUid.portada_url,
                descripcion = descripcion ?: byUid.descripcion,
                updated_at = System.currentTimeMillis()
            )
            usuarioDao.updateUsuario(updated)
            return byUid.id_usuario
        }

        // Si ya existía por correo localmente antes de migrar a Supabase, lo vinculamos con supabase_uid
        val byEmail = usuarioDao.getUsuarioByCorreo(email)
        if (byEmail != null) {
            val updated = byEmail.copy(
                supabase_uid = supabaseUid,
                nombre_usuario = if (nombreUsuario.isNotBlank()) nombreUsuario else byEmail.nombre_usuario,
                avatar_url = avatarUrl ?: byEmail.avatar_url,
                portada_url = portadaUrl ?: byEmail.portada_url,
                descripcion = descripcion ?: byEmail.descripcion,
                password_hash = "", // Se limpia el hash antiguo por seguridad
                updated_at = System.currentTimeMillis()
            )
            usuarioDao.updateUsuario(updated)
            return byEmail.id_usuario
        }

        // Si es un usuario nuevo en este dispositivo, lo insertamos en Room
        return usuarioDao.insertUsuario(
            Usuario(
                supabase_uid = supabaseUid,
                nombre_usuario = nombreUsuario,
                correo = email,
                avatar_url = avatarUrl,
                portada_url = portadaUrl,
                descripcion = descripcion,
                password_hash = ""
            )
        )
    }
}
