package com.example.inventary.ui.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.inventary.ui.inventory.InventoryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    inventoryViewModel: InventoryViewModel,
    authViewModel: AuthViewModel,
    onNavigateBack: () -> Unit
) {
    val currentUser by inventoryViewModel.currentUser.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var nombreUsuario by rememberSaveable(currentUser) {
        mutableStateOf(currentUser?.nombre_usuario ?: "")
    }
    var isSaving by remember { mutableStateOf(false) }
    var isUploadingPhoto by remember { mutableStateOf(false) }

    val cropLauncher = rememberLauncherForActivityResult(CropImageContract()) { result ->
        if (result.isSuccessful) {
            val uriContent = result.uriContent
            val user = currentUser
            if (uriContent != null && user != null) {
                isUploadingPhoto = true
                scope.launch {
                    try {
                        val bytes = withContext(Dispatchers.IO) {
                            compressAndResizeImage(context, uriContent)
                        }
                        authViewModel.uploadAvatar(user.id_usuario, bytes) { success, error ->
                            isUploadingPhoto = false
                            scope.launch {
                                if (success) {
                                    snackbarHostState.showSnackbar("Foto de perfil actualizada correctamente")
                                } else {
                                    snackbarHostState.showSnackbar(error ?: "Error al subir foto de perfil")
                                }
                            }
                        }
                    } catch (e: Exception) {
                        isUploadingPhoto = false
                        snackbarHostState.showSnackbar("Error al procesar imagen: ${e.localizedMessage}")
                    }
                }
            }
        } else if (result.error != null) {
            scope.launch {
                snackbarHostState.showSnackbar("Error de recorte: ${result.error?.message}")
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            // Validación estricta de tamaño máximo (5 MB = 5 * 1024 * 1024 bytes)
            val fileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
            val fileSize = fileDescriptor?.statSize ?: 0L
            fileDescriptor?.close()

            if (fileSize > 5 * 1024 * 1024) {
                scope.launch {
                    snackbarHostState.showSnackbar("La imagen seleccionada supera el límite máximo de 5 MB. Elige una imagen más liviana.")
                }
            } else {
                // Abrir editor de recorte con aspecto 1:1
                val options = CropImageOptions().apply {
                    aspectRatioX = 1
                    aspectRatioY = 1
                    fixAspectRatio = true
                    cropShape = CropImageView.CropShape.RECTANGLE
                    guidelines = CropImageView.Guidelines.ON
                    activityTitle = "Recortar Foto de Perfil"
                }
                cropLauncher.launch(CropImageContractOptions(uri, options))
            }
        }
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
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Contenedor de Avatar con selector
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable {
                        if (!isUploadingPhoto) {
                            photoPickerLauncher.launch(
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
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                // Overlay de cámara o progreso de carga
                if (isUploadingPhoto) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 6.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.PhotoCamera,
                                    contentDescription = "Cambiar Foto",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Toca la imagen para cambiar la foto (máx. 5 MB)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(8.dp))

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

            Spacer(Modifier.weight(1f))

            Button(
                onClick = {
                    val user = currentUser ?: return@Button
                    val clean = nombreUsuario.trim()
                    if (clean.isBlank()) {
                        scope.launch { snackbarHostState.showSnackbar("El nombre de usuario no puede estar vacío") }
                        return@Button
                    }
                    isSaving = true
                    authViewModel.updateNombreUsuario(user.id_usuario, clean) { success, error ->
                        isSaving = false
                        scope.launch {
                            if (success) {
                                snackbarHostState.showSnackbar("Nombre actualizado correctamente")
                            } else {
                                snackbarHostState.showSnackbar(error ?: "Error al actualizar")
                            }
                        }
                    }
                },
                enabled = !isSaving && nombreUsuario.isNotBlank() && nombreUsuario != currentUser?.nombre_usuario,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Guardar Cambios", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun compressAndResizeImage(context: Context, uri: Uri, targetSize: Int = 512): ByteArray {
    val inputStream = context.contentResolver.openInputStream(uri)
    val original = BitmapFactory.decodeStream(inputStream)
    inputStream?.close()

    val scaled = Bitmap.createScaledBitmap(original, targetSize, targetSize, true)
    val out = ByteArrayOutputStream()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        scaled.compress(Bitmap.CompressFormat.WEBP_LOSSY, 85, out)
    } else {
        @Suppress("DEPRECATION")
        scaled.compress(Bitmap.CompressFormat.WEBP, 85, out)
    }
    return out.toByteArray()
}
