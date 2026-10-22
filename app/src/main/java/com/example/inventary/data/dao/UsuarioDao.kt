package com.example.inventary.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.inventary.data.entity.Usuario

@Dao
interface UsuarioDao {
    @Insert
    suspend fun insertUsuario(usuario: Usuario): Long

    @Query("SELECT * FROM usuarios WHERE correo = :correo LIMIT 1")
    suspend fun getUsuarioByCorreo(correo: String): Usuario?

    @Query("SELECT * FROM usuarios WHERE nombre_usuario = :nombreUsuario LIMIT 1")
    suspend fun getUsuarioByNombre(nombreUsuario: String): Usuario?

    @Query("SELECT * FROM usuarios WHERE id_usuario = :id LIMIT 1")
    fun getUsuarioByIdFlow(id: Long): kotlinx.coroutines.flow.Flow<Usuario?>
}
