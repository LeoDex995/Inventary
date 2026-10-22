package com.example.inventary.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventary.data.SessionManager
import com.example.inventary.data.dao.UsuarioDao
import com.example.inventary.data.entity.Usuario
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.security.MessageDigest

class AuthViewModel(
    private val usuarioDao: UsuarioDao,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState

    // Hash algorithm (basic SHA-256 implementation)
    private fun hashPassword(password: String): String {
        val bytes = password.toByteArray()
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(bytes)
        return digest.fold("") { str, it -> str + "%02x".format(it) }
    }

    fun registerUser(nombreUsuario: String, correo: String, contrasena: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            try {
                // Verificar si el correo ya está registrado en Room
                val existing = usuarioDao.getUsuarioByCorreo(correo)
                if (existing != null) {
                    _authState.value = AuthState.Error("El correo ya está registrado")
                    return@launch
                }
                
                val hashedPassword = hashPassword(contrasena)
                val newUser = Usuario(
                    nombre_usuario = nombreUsuario,
                    correo = correo,
                    password_hash = hashedPassword
                )
                // Dao insertUsuario maneja la insersión (podría lanzar excepción SQLiteConstraintException)
                usuarioDao.insertUsuario(newUser)
                
                // Emite éxito pero SIN auto-loguear al usuario
                _authState.value = AuthState.Success
            } catch (e: Exception) {
                // Capturamos cualquier error desde la DB y se lo enviamos a la UI
                _authState.value = AuthState.Error(e.message ?: "Error al registrar en base de datos")
            }
        }
    }

    fun login(correo: String, contrasena: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            try {
                val user = usuarioDao.getUsuarioByCorreo(correo)
                if (user != null) {
                    val hashedPassword = hashPassword(contrasena)
                    if (user.password_hash == hashedPassword) {
                        sessionManager.saveSession(user.id_usuario)
                        _authState.value = AuthState.Success
                    } else {
                        _authState.value = AuthState.Error("Contraseña incorrecta")
                    }
                } else {
                    _authState.value = AuthState.Error("Usuario no encontrado")
                }
            } catch (e: Exception) {
                _authState.value = AuthState.Error(e.message ?: "Error desconocido")
            }
        }
    }
    
    fun resetState() {
        _authState.value = AuthState.Idle
    }
}

sealed class AuthState {
    object Idle : AuthState()
    object Loading : AuthState()
    object Success : AuthState()
    data class Error(val message: String) : AuthState()
}

class AuthViewModelFactory(
    private val usuarioDao: UsuarioDao,
    private val sessionManager: SessionManager
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AuthViewModel(usuarioDao, sessionManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
