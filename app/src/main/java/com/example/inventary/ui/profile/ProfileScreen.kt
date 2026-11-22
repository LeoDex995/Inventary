package com.example.inventary.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.canhub.cropper.CropImageContract
import com.canhub.cropper.CropImageContractOptions
import com.canhub.cropper.CropImageOptions
import com.canhub.cropper.CropImageView
import com.example.inventary.ui.auth.AuthViewModel
import com.example.inventary.ui.business.BusinessViewModel
import com.example.inventary.ui.inventory.InventoryViewModel
import com.example.inventary.ui.util.ImageUploadHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    inventoryViewModel: InventoryViewModel,
    authViewModel: AuthViewModel,
    businessViewModel: BusinessViewModel? = null,
    onNavigateBack: () -> Unit,
    onNavigateToLogin: () -> Unit = {}
) {
    val currentUser by inventoryViewModel.currentUser.collectAsStateWithLifecycle()
    val negociosState = businessViewModel?.userBusinesses?.collectAsStateWithLifecycle()
    val negocios = negociosState?.value ?: emptyList()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var nombreUsuario by rememberSaveable(currentUser) {
        mutableStateOf(currentUser?.nombre_usuario ?: "")
    }
    var descripcion by rememberSaveable(currentUser) {
        mutableStateOf(currentUser?.descripcion ?: "")
    }
    var isSaving by remember { mutableStateOf(false) }
    var isUploadingAvatar by remember { mutableStateOf(false) }
    var isUploadingCover by remember { mutableStateOf(false) }
    var isDeletingAccount by remember { mutableStateOf(false) }

    var showFirstDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showSecondDeleteDialog by rememberSaveable { mutableStateOf(false) }

    // Launcher de recorte para Avatar (1:1)
    val cropAvatarLauncher = rememberLauncherForActivityResult(CropImageContract()) { result ->
        if (result.isSuccessful) {
            val uriContent = result.uriContent
            if (uriContent != null) {
                isUploadingAvatar = true
                scope.launch {
                    try {
                        val bytes = ImageUploadHelper.compressToWebp(context, uriContent, maxWidth = 512, maxHeight = 512)
                        authViewModel.uploadCurrentUserAvatar(bytes) { success, error ->
                            isUploadingAvatar = false
                            ImageUploadHelper.clearCropCache(context)
                            scope.launch {
                                if (success) {
                                    snackbarHostState.showSnackbar("Foto de perfil actualizada correctamente")
                                } else {
                                    snackbarHostState.showSnackbar(error ?: "Error al subir foto de perfil")
                                }
                            }
                        }
                    } catch (e: Exception) {
                        isUploadingAvatar = false
                        ImageUploadHelper.clearCropCache(context)
                        snackbarHostState.showSnackbar("Error al procesar imagen: ${e.localizedMessage}")
                    }
                }
            }
        } else {
            ImageUploadHelper.clearCropCache(context)
            val isCancelled = result.error?.message?.contains("cancelled", ignoreCase = true) == true
            if (result.error != null && !isCancelled) {
                scope.launch {
                    snackbarHostState.showSnackbar("Error de recorte: ${result.error?.message}")
                }
            }
        }
    }

    val photoPickerAvatarLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            if (!ImageUploadHelper.isWithinSizeLimit(context, uri)) {
                scope.launch {
                    snackbarHostState.showSnackbar("La imagen seleccionada supera el límite máximo de 5 MB. Elige una imagen más liviana.")
                }
            } else {
                val options = ImageUploadHelper.buildCropOptions(
                    context = context,
                    aspectRatioX = 1,
                    aspectRatioY = 1,
                    title = "Recortar Foto de Perfil"
                )
                cropAvatarLauncher.launch(CropImageContractOptions(uri, options))
            }
        }
    }

    // Launcher de recorte para Portada (16:9)
    val cropCoverLauncher = rememberLauncherForActivityResult(CropImageContract()) { result ->
        if (result.isSuccessful) {
            val uriContent = result.uriContent
            if (uriContent != null) {
                isUploadingCover = true
                scope.launch {
                    try {
                        val bytes = ImageUploadHelper.compressToWebp(context, uriContent, maxWidth = 1280, maxHeight = 720)
                        authViewModel.uploadCurrentUserCover(bytes) { success, error ->
                            isUploadingCover = false
                            ImageUploadHelper.clearCropCache(context)
                            scope.launch {
                                if (success) {
                                    snackbarHostState.showSnackbar("Portada de perfil actualizada")
                                } else {
                                    snackbarHostState.showSnackbar(error ?: "Error al subir portada")
                                }
                            }
                        }
                    } catch (e: Exception) {
                        isUploadingCover = false
                        ImageUploadHelper.clearCropCache(context)
                        snackbarHostState.showSnackbar("Error al procesar portada: ${e.localizedMessage}")
                    }
                }
            }
        } else {
            ImageUploadHelper.clearCropCache(context)
            val isCancelled = result.error?.message?.contains("cancelled", ignoreCase = true) == true
            if (result.error != null && !isCancelled) {
                scope.launch {
                    snackbarHostState.showSnackbar("Error de recorte de portada: ${result.error?.message}")
                }
            }
        }
    }

    val photoPickerCoverLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            if (!ImageUploadHelper.isWithinSizeLimit(context, uri)) {
                scope.launch {
                    snackbarHostState.showSnackbar("La portada seleccionada supera el límite de 5 MB.")
                }
            } else {
                val options = ImageUploadHelper.buildCropOptions(
                    context = context,
                    aspectRatioX = 16,
                    aspectRatioY = 9,
                    title = "Recortar Portada de Perfil"
                )
                cropCoverLauncher.launch(CropImageContractOptions(uri, options))
            }
        }
    }

    // 1.ª Advertencia de eliminación de cuenta
    if (showFirstDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showFirstDeleteDialog = false },
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Eliminar Cuenta") },
            text = {
                Text("¿Estás seguro de que deseas iniciar el proceso de eliminación de tu cuenta?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFirstDeleteDialog = false
                        if (negocios.isNotEmpty()) {
                            showSecondDeleteDialog = true
                        } else {
                            isDeletingAccount = true
                            authViewModel.solicitarEliminacionCuenta { success, err ->
                                isDeletingAccount = false
                                if (success) {
                                    onNavigateToLogin()
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar(err ?: "Error al solicitar eliminación")
                                    }
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Continuar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFirstDeleteDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // 2.ª Advertencia de eliminación si pertenece a negocios
    if (showSecondDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showSecondDeleteDialog = false },
            icon = { Icon(Icons.Filled.ReportProblem, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Aviso de Negocios Vinculados") },
            text = {
                Text(
                    "Serás deshabilitado de todos los negocios en los que apareces y se eliminarán los negocios donde seas el único usuario.\n\n¿Confirmas la solicitud de eliminación?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSecondDeleteDialog = false
                        isDeletingAccount = true
                        authViewModel.solicitarEliminacionCuenta { success, err ->
                            isDeletingAccount = false
                            if (success) {
                                onNavigateToLogin()
                            } else {
                                scope.launch {
                                    snackbarHostState.showSnackbar(err ?: "Error al solicitar eliminación")
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Confirmar Eliminación")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSecondDeleteDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Mi Perfil", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
        ) {
            // Contenedor de Portada Superior (16:9)
            val isDarkProfile = androidx.compose.foundation.isSystemInDarkTheme()
            val coverDefaultColors = if (isDarkProfile) {
                listOf(androidx.compose.ui.graphics.Color(0xFF0F172A), androidx.compose.ui.graphics.Color(0xFF1E3A8A), androidx.compose.ui.graphics.Color(0xFF115E59))
            } else {
                listOf(androidx.compose.ui.graphics.Color(0xFF1E40AF), androidx.compose.ui.graphics.Color(0xFF3B82F6), androidx.compose.ui.graphics.Color(0xFF0D9488))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = coverDefaultColors
                        )
                    )
                    .clickable {
                        if (!isUploadingCover) {
                            photoPickerCoverLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    }
            ) {
                val coverUrl = currentUser?.portada_url
                if (!coverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = "Portada de perfil",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                if (isUploadingCover) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(32.dp))
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                Icons.Filled.PhotoCamera,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Cambiar portada",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Bloque del Avatar superpuesto a la Portada
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .offset(y = (-50).dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable {
                            if (!isUploadingAvatar) {
                                photoPickerAvatarLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val avatarUrl = currentUser?.avatar_url
                    if (!avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = avatarUrl,
                            contentDescription = "Avatar de Usuario",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = (currentUser?.nombre_usuario?.take(1) ?: "U").uppercase(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    if (isUploadingAvatar) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 4.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                modifier = Modifier.size(24.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.PhotoCamera,
                                        contentDescription = "Cambiar Foto",
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Formulario de Datos
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-36).dp)
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Toca la imagen o portada para cambiarlas (máx. 5 MB)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Campo de Nombre de Usuario
                OutlinedTextField(
                    value = nombreUsuario,
                    onValueChange = { if (it.length <= 50) nombreUsuario = it },
                    label = { Text("Nombre de Usuario *") },
                    placeholder = { Text("Tu nombre o apodo") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                // Campo de Descripción / Estado breve (máx 120 caracteres)
                OutlinedTextField(
                    value = descripcion,
                    onValueChange = { if (it.length <= 120) descripcion = it },
                    label = { Text("Descripción / Estado breve") },
                    placeholder = { Text("Ej: Administrador general de tienda...") },
                    leadingIcon = { Icon(Icons.Filled.Badge, contentDescription = null) },
                    supportingText = {
                        Text(
                            text = "${descripcion.length}/120 caracteres",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 3
                )

                // Campo de Correo Electrónico (Solo Lectura)
                OutlinedTextField(
                    value = currentUser?.correo ?: "",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Correo Electrónico (Registrado)") },
                    leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                    trailingIcon = {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = "Solo lectura",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                // Botón Guardar Cambios
                val hasChanges = (nombreUsuario.trim() != currentUser?.nombre_usuario?.trim()) ||
                        (descripcion.trim() != (currentUser?.descripcion ?: "").trim())

                Button(
                    onClick = {
                        val user = currentUser ?: return@Button
                        val cleanName = nombreUsuario.trim()
                        if (cleanName.isBlank()) {
                            scope.launch { snackbarHostState.showSnackbar("El nombre de usuario no puede estar vacío") }
                            return@Button
                        }
                        isSaving = true
                        scope.launch {
                            var anyError: String? = null
                            if (cleanName != user.nombre_usuario) {
                                authViewModel.updateNombreUsuario(user.id_usuario, cleanName) { success, err ->
                                    if (!success) anyError = err
                                }
                            }
                            if (descripcion.trim() != (user.descripcion ?: "")) {
                                authViewModel.updateDescripcion(user.id_usuario, descripcion.trim()) { success, err ->
                                    if (!success && anyError == null) anyError = err
                                }
                            }
                            isSaving = false
                            if (anyError != null) {
                                snackbarHostState.showSnackbar(anyError ?: "Error al guardar")
                            } else {
                                snackbarHostState.showSnackbar("Perfil actualizado correctamente")
                            }
                        }
                    },
                    enabled = !isSaving && nombreUsuario.isNotBlank() && hasChanges,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Guardar Cambios", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Zona de Peligro: Eliminación de Cuenta
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.1f)
                    ),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.error))
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Zona de Peligro",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "Al solicitar la eliminación de tu cuenta, entrará en un periodo de gracia de 30 días. Si inicias sesión antes, la solicitud será cancelada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { showFirstDeleteDialog = true },
                            enabled = !isDeletingAccount,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (isDeletingAccount) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onError,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Filled.DeleteForever, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Eliminar Cuenta")
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}
