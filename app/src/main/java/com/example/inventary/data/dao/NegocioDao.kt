package com.example.inventary.data.dao

import androidx.room.*
import com.example.inventary.data.entity.MiembroNegocio
import com.example.inventary.data.entity.Negocio
import kotlinx.coroutines.flow.Flow

data class NegocioConRol(
    val id_negocio: Long,
    val supabase_id: String,
    val nombre: String,
    val codigo_invitacion: String,
    val propietario_supabase_id: String,
    val logo_url: String?,
    val rol: String
)

@Dao
interface NegocioDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNegocio(negocio: Negocio): Long

    @Update
    suspend fun updateNegocio(negocio: Negocio): Int

    @Query("SELECT * FROM negocios WHERE id_negocio = :id LIMIT 1")
    suspend fun getNegocioById(id: Long): Negocio?

    @Query("SELECT * FROM negocios WHERE supabase_id = :supabaseId LIMIT 1")
    suspend fun getNegocioBySupabaseId(supabaseId: String): Negocio?

    @Query("SELECT * FROM negocios WHERE codigo_invitacion = :codigo LIMIT 1")
    suspend fun getNegocioByCodigo(codigo: String): Negocio?

    @Query("UPDATE negocios SET codigo_invitacion = :nuevoCodigo WHERE id_negocio = :idNegocio")
    suspend fun updateCodigoInvitacion(idNegocio: Long, nuevoCodigo: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMiembro(miembro: MiembroNegocio): Long

    @Query("""
        SELECT n.id_negocio, n.supabase_id, n.nombre, n.codigo_invitacion,
               n.propietario_supabase_id, n.logo_url, m.rol
        FROM negocios n
        INNER JOIN miembros_negocio m ON n.id_negocio = m.id_negocio
        WHERE m.id_usuario = :idUsuario AND m.activo = 1 AND n.activo = 1
    """)
    fun getNegociosPorUsuario(idUsuario: Long): Flow<List<NegocioConRol>>

    @Query("""
        SELECT n.id_negocio, n.supabase_id, n.nombre, n.codigo_invitacion,
               n.propietario_supabase_id, n.logo_url, m.rol
        FROM negocios n
        INNER JOIN miembros_negocio m ON n.id_negocio = m.id_negocio
        WHERE m.id_usuario = :idUsuario AND m.activo = 1 AND n.activo = 1
    """)
    suspend fun getNegociosActivosPorUsuarioDirecto(idUsuario: Long): List<NegocioConRol>

    @Query("""
        SELECT m.rol FROM miembros_negocio m
        WHERE m.id_negocio = :idNegocio AND m.id_usuario = :idUsuario AND m.activo = 1
        LIMIT 1
    """)
    suspend fun getRolDeUsuario(idNegocio: Long, idUsuario: Long): String?

    @Query("UPDATE negocios SET activo = 0, eliminado_en = :timestamp WHERE id_negocio = :idNegocio")
    suspend fun marcarNegocioEliminado(idNegocio: Long, timestamp: Long = System.currentTimeMillis()): Int

    @Query("UPDATE negocios SET nombre = :nombre, logo_url = COALESCE(:logoUrl, logo_url) WHERE id_negocio = :idNegocio")
    suspend fun updateNegocioDatos(idNegocio: Long, nombre: String, logoUrl: String?): Int

    @Query("UPDATE negocios SET propietario_supabase_id = :nuevoPropietarioSupabaseId WHERE id_negocio = :idNegocio")
    suspend fun updatePropietario(idNegocio: Long, nuevoPropietarioSupabaseId: String): Int

    @Query("UPDATE miembros_negocio SET rol = :nuevoRol WHERE id_negocio = :idNegocio AND id_usuario = :idUsuario")
    suspend fun updateRolMiembro(idNegocio: Long, idUsuario: Long, nuevoRol: String): Int

    @Query("DELETE FROM negocios WHERE id_negocio = :id")
    suspend fun deleteNegocioById(id: Long): Int
}
