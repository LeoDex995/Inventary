package com.example.inventary.ui.business

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventary.data.SessionManager
import com.example.inventary.data.dao.NegocioConRol
import com.example.inventary.data.repository.BusinessRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class BusinessActionState {
    object Idle : BusinessActionState()
    object Loading : BusinessActionState()
    data class Success(val message: String) : BusinessActionState()
    data class Error(val message: String) : BusinessActionState()
}

class BusinessViewModel(
    private val repository: BusinessRepository,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _actionState = MutableStateFlow<BusinessActionState>(BusinessActionState.Idle)
    val actionState: StateFlow<BusinessActionState> = _actionState.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val userBusinesses: StateFlow<List<NegocioConRol>> = sessionManager.loggedInUserId
        .filterNotNull()
        .flatMapLatest { userId -> repository.getLocalBusinesses(userId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeNegocioId: StateFlow<Long?> = sessionManager.activeNegocioId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeNegocioNombre: StateFlow<String?> = sessionManager.activeNegocioNombre
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeNegocioRol: StateFlow<String?> = sessionManager.activeNegocioRol
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeNegocioCodigo: StateFlow<String?> = sessionManager.activeNegocioCodigo
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        refreshBusinesses()
    }

    fun refreshBusinesses() {
        viewModelScope.launch {
            val userId = sessionManager.loggedInUserId.filterNotNull()
            launch {
                sessionManager.loggedInUserId.collect { uid ->
                    if (uid != null) {
                        repository.syncRemoteBusinesses(uid)
                    }
                }
            }
        }
    }

    fun crearNegocio(nombre: String, onSuccess: () -> Unit) {
        if (nombre.isBlank()) {
            _actionState.value = BusinessActionState.Error("El nombre del negocio no puede estar vacío.")
            return
        }

        viewModelScope.launch {
            _actionState.value = BusinessActionState.Loading
            val result = repository.crearNegocio(nombre.trim())
            result.onSuccess { negocio ->
                _actionState.value = BusinessActionState.Success("Negocio '${negocio.nombre}' creado exitosamente.")
                onSuccess()
            }.onFailure { e ->
                _actionState.value = BusinessActionState.Error(e.localizedMessage ?: "Error al crear el negocio.")
            }
        }
    }

    fun unirseANegocio(codigo: String, onSuccess: () -> Unit) {
        if (codigo.isBlank()) {
            _actionState.value = BusinessActionState.Error("Ingresa el código de invitación.")
            return
        }

        viewModelScope.launch {
            _actionState.value = BusinessActionState.Loading
            val result = repository.unirseANegocio(codigo.trim())
            result.onSuccess { negocio ->
                _actionState.value = BusinessActionState.Success("Te has unido a '${negocio.nombre}'.")
                onSuccess()
            }.onFailure { e ->
                _actionState.value = BusinessActionState.Error(
                    if (e.message?.contains("inválido", ignoreCase = true) == true) {
                        "Código de invitación inválido o negocio inactivo."
                    } else {
                        e.localizedMessage ?: "Error al unirse al negocio."
                    }
                )
            }
        }
    }

    fun seleccionarNegocio(negocio: NegocioConRol, onSuccess: () -> Unit) {
        viewModelScope.launch {
            repository.seleccionarNegocio(negocio)
            onSuccess()
        }
    }

    fun clearError() {
        _actionState.value = BusinessActionState.Idle
    }
}

class BusinessViewModelFactory(
    private val repository: BusinessRepository,
    private val sessionManager: SessionManager
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BusinessViewModel::class.java)) {
            return BusinessViewModel(repository, sessionManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
