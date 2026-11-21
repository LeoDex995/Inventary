package com.example.inventary.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventary.data.repository.AuthRepository
import io.github.jan.supabase.exceptions.HttpRequestException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState

    val savedEmail: StateFlow<String> = authRepository.savedEmail.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        ""
    )

    val rememberMe: StateFlow<Boolean> = authRepository.rememberMe.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        true
    )

    private fun parseAuthError(e: Throwable): String {
        val msg = e.message.orEmpty()
        return when {
            e is HttpRequestException || msg.contains("ConnectException", ignoreCase = true) || msg.contains("timeout", ignoreCase = true) ->
                "Error de conexión. Verifica tu acceso a Internet."
            msg.contains("Invalid login credentials", ignoreCase = true) ->
                "Correo o contraseña incorrectos."
            msg.contains("User already registered", ignoreCase = true) ->
                "El correo ya se encuentra registrado."
            msg.contains("Email not confirmed", ignoreCase = true) ->
                "Debes confirmar tu correo electrónico antes de ingresar. Revisa tu bandeja de entrada."
            msg.contains("Password should be at least", ignoreCase = true) ->
                "La contraseña debe tener al menos 6 caracteres."
            msg.contains("invalid email", ignoreCase = true) ->
                "El formato del correo electrónico no es válido."
            msg.contains("over_email_send_rate_limit", ignoreCase = true) ->
                "Has superado el límite de intentos. Espera unos minutos antes de volver a intentar."
            else -> e.localizedMessage ?: "Ocurrió un error inesperado al autenticar."
        }
    }

    fun registerUser(nombreUsuario: String, correo: String, contrasena: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val result = authRepository.register(nombreUsuario, correo, contrasena)
            result.onSuccess {
                _authState.value = AuthState.Success
            }.onFailure { e ->
                _authState.value = AuthState.Error(parseAuthError(e))
            }
        }
    }

    fun login(correo: String, contrasena: String, recordar: Boolean = true) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val result = authRepository.login(correo, contrasena, recordar)
            result.onSuccess {
                _authState.value = AuthState.Success
            }.onFailure { e ->
                _authState.value = AuthState.Error(parseAuthError(e))
            }
        }
    }

    fun sendPasswordReset(correo: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val result = authRepository.sendPasswordReset(correo)
            result.onSuccess {
                _authState.value = AuthState.PasswordResetSent(correo)
            }.onFailure { e ->
                _authState.value = AuthState.Error(parseAuthError(e))
            }
        }
    }

    fun updateNombreUsuario(userId: Long, nuevoNombre: String, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val result = authRepository.updateNombreUsuario(userId, nuevoNombre)
            result.onSuccess {
                onResult(true, null)
            }.onFailure { e ->
                onResult(false, e.localizedMessage ?: "Error al actualizar el nombre")
            }
        }
    }

    fun uploadAvatar(userId: Long, imageBytes: ByteArray, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val result = authRepository.uploadAvatar(userId, imageBytes)
            result.onSuccess {
                onResult(true, null)
            }.onFailure { e ->
                onResult(false, e.localizedMessage ?: "Error al subir la imagen")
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
    data class PasswordResetSent(val email: String) : AuthState()
    data class Error(val message: String) : AuthState()
}

class AuthViewModelFactory(
    private val authRepository: AuthRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AuthViewModel(authRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
