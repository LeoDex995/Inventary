package com.example.inventary.data.repository

import com.example.inventary.data.SessionManager
import com.example.inventary.data.dao.GastoDao
import com.example.inventary.data.entity.Gasto
import com.example.inventary.data.remote.dto.GastoDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID

class ExpenseRepository(
    private val gastoDao: GastoDao,
    private val sessionManager: SessionManager,
    private val supabase: SupabaseClient
) {
    val activeNegocioUid: Flow<String?> = sessionManager.activeNegocioUid
    val activeNegocioRol: Flow<String?> = sessionManager.activeNegocioRol

    fun getGastosDelDia(negocioUid: String, inicioMs: Long, finMs: Long): Flow<List<Gasto>> {
        return gastoDao.getGastosDelDiaFlow(negocioUid, inicioMs, finMs)
    }

    fun getGastosPorRango(negocioUid: String, desdeMs: Long, hastaMs: Long): Flow<List<Gasto>> {
        return gastoDao.getGastosPorRangoFlow(negocioUid, desdeMs, hastaMs)
    }

    suspend fun registrarGasto(titulo: String, monto: Double, descripcion: String?): Result<Gasto> {
        return runCatching {
            val negocioUid = sessionManager.activeNegocioUid.first()
                ?: throw IllegalStateException("No hay un negocio seleccionado")
            val usuarioUid = supabase.auth.currentUserOrNull()?.id
                ?: sessionManager.loggedInSupabaseUid.first()
                ?: throw IllegalStateException("Usuario no autenticado")

            val id = UUID.randomUUID().toString()
            val timestamp = System.currentTimeMillis()
            val gasto = Gasto(
                id = id,
                negocio_id = negocioUid,
                usuario_id = usuarioUid,
                titulo = titulo.trim(),
                monto = monto,
                descripcion = descripcion?.trim()?.ifBlank { null },
                fecha_gasto = timestamp,
                sincronizado = false
            )

            gastoDao.insertGasto(gasto)

            // Subir a Supabase
            try {
                supabase.postgrest["gastos"].insert(
                    GastoDto(
                        id = id,
                        negocio_id = negocioUid,
                        usuario_id = usuarioUid,
                        titulo = gasto.titulo,
                        monto = gasto.monto,
                        descripcion = gasto.descripcion,
                        fecha_gasto = gasto.fecha_gasto
                    )
                )
                gastoDao.marcarSincronizado(id)
            } catch (_: Exception) {
                // Offline fallback
            }

            gasto
        }
    }

    suspend fun eliminarGasto(gastoId: String): Result<Unit> {
        return runCatching {
            val rol = sessionManager.activeNegocioRol.first()?.uppercase()
            if (rol != "PROPIETARIO" && rol != "ADMIN") {
                throw IllegalStateException("Permiso denegado: solo Propietarios o Administradores pueden eliminar gastos")
            }
            gastoDao.deleteGastoById(gastoId)
            try {
                supabase.postgrest["gastos"].delete {
                    filter { eq("id", gastoId) }
                }
            } catch (_: Exception) {}
        }
    }
}
