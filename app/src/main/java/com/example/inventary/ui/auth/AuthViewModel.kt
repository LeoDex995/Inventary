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
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class AuthViewModel(
    private val usuarioDao: UsuarioDao,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState

    // Criptografía moderna: PBKDF2 con Salt aleatorio y 12,000 iteraciones
    private fun hashPasswordPBKDF2(
        password: String,
        salt: ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }
    ): String {
        val spec = PBEKeySpec(password.toCharArray(), salt, 12000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val hash = factory.generateSecret(spec).encoded
        val saltBase64 = Base64.getEncoder().encodeToString(salt)
        val hashBase64 = Base64.getEncoder().encodeToString(hash)
        return "$saltBase64:$hashBase64"
    }

    private fun verifyPassword(inputPassword: String, storedHash: String): Boolean {
        return if (storedHash.contains(":")) {
            val parts = storedHash.split(":")
            if (parts.size != 2) return false
            val salt = Base64.getDecoder().decode(parts[0])
            val expectedHash = parts[1]
            val spec = PBEKeySpec(inputPassword.toCharArray(), salt, 12000, 256)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val hash = factory.generateSecret(spec).encoded
            val hashBase64 = Base64.getEncoder().encodeToString(hash)
            hashBase64 == expectedHash
        } else {
            // Retrocompatibilidad con usuarios creados previamente con SHA-256 plano
            val bytes = inputPassword.toByteArray()
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest(bytes)
            val legacyHash = digest.fold("") { str, it -> str + "%02x".format(it) }
            legacyHash == storedHash
        }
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
                
                val hashedPassword = hashPasswordPBKDF2(contrasena)
                val newUser = Usuario(
                    nombre_usuario = nombreUsuario.trim(),
                    correo = correo.trim().lowercase(),
                    password_hash = hashedPassword
                )
                usuarioDao.insertUsuario(newUser)
                
                // Emite éxito pero SIN auto-loguear al usuario
                _authState.value = AuthState.Success
            } catch (e: Exception) {
                _authState.value = AuthState.Error(e.message ?: "Error al registrar en base de datos")
            }
        }
    }

    fun login(correo: String, contrasena: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            try {
                val user = usuarioDao.getUsuarioByCorreo(correo.trim().lowercase())
                if (user != null) {
                    if (verifyPassword(contrasena, user.password_hash)) {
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
