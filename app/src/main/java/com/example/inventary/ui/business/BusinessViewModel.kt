package com.example.inventary.ui.business

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventary.data.SessionManager
import com.example.inventary.data.dao.NegocioConRol
import com.example.inventary.data.repository.BusinessRepository
import com.example.inventary.data.repository.MiembroDetalleRemote
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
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

    val canManageBusiness: StateFlow<Boolean> = activeNegocioRol
        .map { r ->
            val role = r?.uppercase()
            role == "PROPIETARIO" || role == "ADMIN"
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _miembros = MutableStateFlow<List<MiembroDetalleRemote>>(emptyList())
    val miembros: StateFlow<List<MiembroDetalleRemote>> = _miembros.asStateFlow()

    private val _isLoadingMiembros = MutableStateFlow(false)
    val isLoadingMiembros: StateFlow<Boolean> = _isLoadingMiembros.asStateFlow()

    init {
        refreshBusinesses()
    }

    fun refreshBusinesses() {
        viewModelScope.launch {
            val uid = sessionManager.loggedInUserId.first()
            if (uid != null) {
                repository.syncRemoteBusinesses(uid)
            }
        }
    }

    fun crearNegocio(nombre: String, monedaCodigo: String = "USD", onSuccess: () -> Unit) {
        if (nombre.isBlank()) {
            _actionState.value = BusinessActionState.Error("El nombre del negocio no puede estar vacío.")
            return
        }

        viewModelScope.launch {
            _actionState.value = BusinessActionState.Loading
            val result = repository.crearNegocio(nombre.trim(), monedaCodigo = monedaCodigo)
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

    fun regenerarCodigoInvitacion(onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            val id = sessionManager.activeNegocioId.first() ?: return@launch
            val uid = sessionManager.activeNegocioUid.first() ?: return@launch

            _actionState.value = BusinessActionState.Loading
            val result = repository.regenerarCodigoInvitacion(id, uid)
            result.onSuccess { nuevoCodigo ->
                _actionState.value = BusinessActionState.Success("Nuevo código generado: $nuevoCodigo")
                onSuccess(nuevoCodigo)
            }.onFailure { e ->
                _actionState.value = BusinessActionState.Error(e.localizedMessage ?: "Error al regenerar código.")
            }
        }
    }

    fun cargarMiembros() {
        viewModelScope.launch {
            val uid = sessionManager.activeNegocioUid.first() ?: return@launch
            _isLoadingMiembros.value = true
            val result = repository.obtenerMiembros(uid)
            result.onSuccess { lista ->
                _miembros.value = lista
            }.onFailure { e ->
                _actionState.value = BusinessActionState.Error(e.localizedMessage ?: "Error al cargar miembros.")
            }
            _isLoadingMiembros.value = false
        }
    }

    fun actualizarNegocio(nuevoNombre: String, nuevoLogoUrl: String? = null, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val id = sessionManager.activeNegocioId.first() ?: return@launch
            val uid = sessionManager.activeNegocioUid.first() ?: return@launch
            _actionState.value = BusinessActionState.Loading
            val result = repository.actualizarNegocio(id, uid, nuevoNombre, nuevoLogoUrl)
            result.onSuccess {
                _actionState.value = BusinessActionState.Success("Negocio actualizado correctamente.")
                refreshBusinesses()
                onSuccess()
            }.onFailure { e ->
                _actionState.value = BusinessActionState.Error(e.localizedMessage ?: "Error al actualizar negocio.")
            }
        }
    }

    fun subirLogo(byteArray: ByteArray, onComplete: (String?) -> Unit) {
        viewModelScope.launch {
            val uid = sessionManager.activeNegocioUid.first() ?: return@launch onComplete(null)
            _actionState.value = BusinessActionState.Loading
            val result = repository.subirLogoNegocio(uid, byteArray)
            result.onSuccess { url ->
                _actionState.value = BusinessActionState.Idle
                onComplete(url)
            }.onFailure { e ->
                _actionState.value = BusinessActionState.Error("Error al subir logo: ${e.localizedMessage}")
                onComplete(null)
            }
        }
    }

    fun eliminarNegocio(onSuccess: () -> Unit) {
        viewModelScope.launch {
            val id = sessionManager.activeNegocioId.first() ?: return@launch
            val uid = sessionManager.activeNegocioUid.first() ?: return@launch
            _actionState.value = BusinessActionState.Loading
            val result = repository.eliminarNegocioLogico(id, uid)
            result.onSuccess {
                _actionState.value = BusinessActionState.Success("Negocio eliminado.")
                refreshBusinesses()
                onSuccess()
            }.onFailure { e ->
                _actionState.value = BusinessActionState.Error(e.localizedMessage ?: "Error al eliminar el negocio.")
            }
        }
    }

    fun cambiarRolMiembro(miembro: MiembroDetalleRemote, nuevoRol: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val uid = sessionManager.activeNegocioUid.first() ?: return@launch
            _actionState.value = BusinessActionState.Loading
            val result = repository.cambiarRolMiembro(uid, miembro.usuario_id, nuevoRol)
            result.onSuccess {
                _actionState.value = BusinessActionState.Success("Rol actualizado a $nuevoRol.")
                cargarMiembros()
                onSuccess()
            }.onFailure { e ->
                _actionState.value = BusinessActionState.Error(e.localizedMessage ?: "Error al cambiar rol.")
            }
        }
    }

    fun transferirPropiedad(miembro: MiembroDetalleRemote, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val id = sessionManager.activeNegocioId.first() ?: return@launch
            val uid = sessionManager.activeNegocioUid.first() ?: return@launch
            _actionState.value = BusinessActionState.Loading
            val result = repository.transferirPropiedad(id, uid, miembro.usuario_id)
            result.onSuccess {
                _actionState.value = BusinessActionState.Success("Propiedad transferida a ${miembro.perfil?.nombre_usuario ?: "el nuevo propietario"}.")
                cargarMiembros()
                onSuccess()
            }.onFailure { e ->
                _actionState.value = BusinessActionState.Error(e.localizedMessage ?: "Error al transferir propiedad.")
            }
        }
    }

    fun eliminarMiembro(miembro: MiembroDetalleRemote, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _actionState.value = BusinessActionState.Loading
            val result = repository.eliminarMiembro(miembro.id, miembro.rol)
            result.onSuccess {
                _actionState.value = BusinessActionState.Success("Miembro eliminado del negocio.")
                cargarMiembros()
                onSuccess()
            }.onFailure { e ->
                _actionState.value = BusinessActionState.Error(e.localizedMessage ?: "Error al eliminar miembro.")
            }
        }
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
