package com.example.inventary.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventary.data.repository.AuthRepository
import com.example.inventary.ui.util.ErrorMessageParser
import io.github.jan.supabase.auth.exception.AuthRestException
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
        android.util.Log.e("AuthViewModel", "Authentication error", e)
        val msg = e.message.orEmpty()
        val cause = e.cause

        if (e is AuthRestException) {
            val status = e.response.status.value
            return when {
                status == 429 || msg.contains("rate_limit", ignoreCase = true) || e.errorDescription.contains("rate_limit", ignoreCase = true) ->
                    "Demasiados intentos fallidos. Espera unos segundos e intenta nuevamente."
                status == 400 || msg.contains("invalid_credentials", ignoreCase = true) || e.errorDescription.contains("invalid login credentials", ignoreCase = true) ->
                    "Correo o contraseña incorrectos."
                msg.contains("Email not confirmed", ignoreCase = true) ->
                    "Debes confirmar tu correo electrónico antes de ingresar. Revisa tu bandeja de entrada."
                msg.contains("User already registered", ignoreCase = true) ->
                    "El correo ya se encuentra registrado."
                else -> e.errorDescription.ifBlank { e.message.orEmpty() }.ifBlank { "Error de autenticación ($status)." }
            }
        }

        val isNetwork = e is java.net.UnknownHostException ||
                e is java.net.ConnectException ||
                e is java.net.SocketTimeoutException ||
                e is java.net.NoRouteToHostException ||
                cause is java.net.UnknownHostException ||
                cause is java.net.ConnectException ||
                cause is java.net.SocketTimeoutException ||
                cause is java.net.NoRouteToHostException ||
                (e is HttpRequestException && (cause is java.io.IOException || msg.contains("Unable to resolve host", ignoreCase = true) || msg.contains("Failed to connect", ignoreCase = true)))

        if (isNetwork) {
            return "Sin conexión a internet. Verifica tu red y vuelve a intentarlo."
        }

        return when {
            msg.contains("Invalid login credentials", ignoreCase = true) || msg.contains("invalid_credentials", ignoreCase = true) ->
                "Correo o contraseña incorrectos."
            msg.contains("over_email_send_rate_limit", ignoreCase = true) || msg.contains("rate_limit", ignoreCase = true) ->
                "Demasiados intentos fallidos. Espera unos segundos e intenta nuevamente."
            msg.contains("User already registered", ignoreCase = true) ->
                "El correo ya se encuentra registrado."
            msg.contains("Email not confirmed", ignoreCase = true) ->
                "Debes confirmar tu correo electrónico antes de ingresar. Revisa tu bandeja de entrada."
            msg.contains("Password should be at least", ignoreCase = true) ->
                "La contraseña debe tener al menos 6 caracteres."
            msg.contains("invalid email", ignoreCase = true) ->
                "El formato del correo electrónico no es válido."
            else -> ErrorMessageParser.parse(e, "Ocurrió un error inesperado al autenticar.")
        }
    }

    fun clearError() {
        if (_authState.value is AuthState.Error) {
            _authState.value = AuthState.Idle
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
                onResult(false, ErrorMessageParser.parse(e, "Error al actualizar el nombre"))
            }
        }
    }

    fun uploadCurrentUserAvatar(imageBytes: ByteArray, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val result = authRepository.uploadCurrentUserAvatar(imageBytes)
            result.onSuccess {
                onResult(true, null)
            }.onFailure { e ->
                onResult(false, ErrorMessageParser.parse(e, "Error al subir foto de perfil"))
            }
        }
    }

    fun uploadCurrentUserCover(imageBytes: ByteArray, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val result = authRepository.uploadCurrentUserCover(imageBytes)
            result.onSuccess {
                onResult(true, null)
            }.onFailure { e ->
                onResult(false, ErrorMessageParser.parse(e, "Error al subir portada"))
            }
        }
    }

    fun uploadAvatar(userId: Long, imageBytes: ByteArray, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val result = authRepository.uploadAvatar(userId, imageBytes)
            result.onSuccess {
                onResult(true, null)
            }.onFailure { e ->
                onResult(false, ErrorMessageParser.parse(e, "Error al subir la imagen"))
            }
        }
    }

    fun uploadCover(userId: Long, imageBytes: ByteArray, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val result = authRepository.uploadCover(userId, imageBytes)
            result.onSuccess {
                onResult(true, null)
            }.onFailure { e ->
                onResult(false, ErrorMessageParser.parse(e, "Error al subir portada"))
            }
        }
    }

    fun updateDescripcion(userId: Long, nuevaDescripcion: String, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val result = authRepository.updateDescripcion(userId, nuevaDescripcion)
            result.onSuccess {
                onResult(true, null)
            }.onFailure { e ->
                onResult(false, ErrorMessageParser.parse(e, "Error al actualizar descripción"))
            }
        }
    }

    fun solicitarEliminacionCuenta(onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val result = authRepository.solicitarEliminacionCuenta()
            result.onSuccess {
                onResult(true, null)
            }.onFailure { e ->
                onResult(false, ErrorMessageParser.parse(e, "Error al solicitar eliminación"))
            }
        }
    }

    fun cancelarEliminacionCuenta(onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val result = authRepository.cancelarEliminacionCuenta()
            result.onSuccess {
                onResult(true, null)
            }.onFailure { e ->
                onResult(false, ErrorMessageParser.parse(e, "Error al cancelar eliminación"))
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
