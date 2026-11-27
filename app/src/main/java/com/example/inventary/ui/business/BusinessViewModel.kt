package com.example.inventary.ui.business

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventary.data.SessionManager
import com.example.inventary.data.dao.NegocioConRol
import com.example.inventary.data.repository.BusinessRepository
import com.example.inventary.data.repository.MiembroDetalleRemote
import com.example.inventary.ui.util.ErrorMessageParser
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

    val activeNegocioUid: StateFlow<String?> = sessionManager.activeNegocioUid
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeNegocioNombre: StateFlow<String?> = sessionManager.activeNegocioNombre
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeNegocioRol: StateFlow<String?> = sessionManager.activeNegocioRol
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeNegocioCodigo: StateFlow<String?> = sessionManager.activeNegocioCodigo
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeNegocioLogoUrl: StateFlow<String?> = sessionManager.activeNegocioLogoUrl
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _busyMessage = MutableStateFlow<String?>(null)
    val busyMessage: StateFlow<String?> = _busyMessage.asStateFlow()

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

    private val _isLoadingMonedas = MutableStateFlow(false)
    val isLoadingMonedas: StateFlow<Boolean> = _isLoadingMonedas.asStateFlow()

    init {
        refreshBusinesses()
        cargarMonedasDisponibles()
    }

    fun cargarMonedasDisponibles() {
        viewModelScope.launch {
            _isLoadingMonedas.value = true
            repository.syncMonedas()
            _isLoadingMonedas.value = false
        }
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
                _actionState.value = BusinessActionState.Error(ErrorMessageParser.parse(e, "Error al crear el negocio."))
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
                _actionState.value = BusinessActionState.Error(ErrorMessageParser.parse(e, "Error al unirse al negocio."))
            }
        }
    }

    fun seleccionarNegocio(negocio: NegocioConRol, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _busyMessage.value = "Ingresando al negocio..."
            try {
                repository.seleccionarNegocio(negocio)
                onSuccess()
            } finally {
                _busyMessage.value = null
            }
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
                _actionState.value = BusinessActionState.Error(ErrorMessageParser.parse(e, "Error al regenerar código."))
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
                _actionState.value = BusinessActionState.Error(ErrorMessageParser.parse(e, "Error al cargar miembros."))
            }
            _isLoadingMiembros.value = false
        }
    }

    fun guardarCambiosNegocio(nuevoNombre: String, pendingLogoBytes: ByteArray?, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val id = sessionManager.activeNegocioId.first() ?: return@launch
            val uid = sessionManager.activeNegocioUid.first() ?: return@launch
            _actionState.value = BusinessActionState.Loading

            var finalLogoUrl: String? = null
            if (pendingLogoBytes != null) {
                val uploadResult = repository.subirLogoNegocio(uid, pendingLogoBytes)
                if (uploadResult.isFailure) {
                    _actionState.value = BusinessActionState.Error(
                        ErrorMessageParser.parse(uploadResult.exceptionOrNull() ?: Exception(), "Error al subir logo del negocio.")
                    )
                    return@launch
                }
                finalLogoUrl = uploadResult.getOrNull()
            }

            val result = repository.actualizarNegocio(id, uid, nuevoNombre, finalLogoUrl)
            result.onSuccess {
                _actionState.value = BusinessActionState.Success("Negocio actualizado correctamente.")
                refreshBusinesses()
                onSuccess()
            }.onFailure { e ->
                _actionState.value = BusinessActionState.Error(ErrorMessageParser.parse(e, "Error al actualizar negocio."))
            }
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
                _actionState.value = BusinessActionState.Error(ErrorMessageParser.parse(e, "Error al actualizar negocio."))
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
                sessionManager.updateActiveNegocioLogoUrl(url)
                onComplete(url)
            }.onFailure { e ->
                _actionState.value = BusinessActionState.Error(ErrorMessageParser.parse(e, "Error al subir logo."))
                onComplete(null)
            }
        }
    }

    fun eliminarNegocio(onSuccess: () -> Unit) {
        viewModelScope.launch {
            val id = sessionManager.activeNegocioId.first() ?: return@launch
            val uid = sessionManager.activeNegocioUid.first() ?: return@launch
            _busyMessage.value = "Eliminando negocio, espere unos momentos..."
            _actionState.value = BusinessActionState.Loading
            val result = repository.eliminarNegocioLogico(id, uid)
            _busyMessage.value = null
            result.onSuccess {
                _actionState.value = BusinessActionState.Success("Negocio eliminado.")
                onSuccess()
            }.onFailure { e ->
                _actionState.value = BusinessActionState.Error(ErrorMessageParser.parse(e, "Error al eliminar el negocio."))
            }
        }
    }

    fun cambiarRolMiembro(miembro: MiembroDetalleRemote, nuevoRol: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val uid = sessionManager.activeNegocioUid.first() ?: return@launch
            _actionState.value = BusinessActionState.Loading
            val result = repository.cambiarRolMiembro(uid, miembro.usuario_id, nuevoRol)
            result.onSuccess {
                val membersResult = repository.obtenerMiembros(uid)
                membersResult.onSuccess { _miembros.value = it }
                _actionState.value = BusinessActionState.Success("Rol actualizado a $nuevoRol.")
                onSuccess()
            }.onFailure { e ->
                _actionState.value = BusinessActionState.Error(ErrorMessageParser.parse(e, "Error al cambiar rol."))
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
                val membersResult = repository.obtenerMiembros(uid)
                membersResult.onSuccess { _miembros.value = it }
                _actionState.value = BusinessActionState.Success("Propiedad transferida a ${miembro.perfil?.nombre_usuario ?: "el nuevo propietario"}.")
                onSuccess()
            }.onFailure { e ->
                _actionState.value = BusinessActionState.Error(ErrorMessageParser.parse(e, "Error al transferir propiedad."))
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
                _actionState.value = BusinessActionState.Error(ErrorMessageParser.parse(e, "Error al eliminar miembro."))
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
