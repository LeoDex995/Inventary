package com.example.inventary.ui.business

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.inventary.data.repository.MiembroDetalleRemote

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberDetailSheet(
    miembro: MiembroDetalleRemote,
    currentUserId: String?,
    currentUserRole: String?,
    onCambiarRol: (MiembroDetalleRemote, String) -> Unit,
    onTransferirPropiedad: (MiembroDetalleRemote) -> Unit,
    onDismissRequest: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showTransferConfirmDialog by rememberSaveable { mutableStateOf(false) }

    val isSelf = miembro.usuario_id == currentUserId
    val targetIsOwner = miembro.rol.uppercase() == "PROPIETARIO"
    val isCurrentOwner = currentUserRole?.uppercase() == "PROPIETARIO"
    val isCurrentAdmin = currentUserRole?.uppercase() == "ADMIN"
    val targetIsAdmin = miembro.rol.uppercase() == "ADMIN"

    val roleLabel = when (miembro.rol.uppercase()) {
        "PROPIETARIO" -> "Propietario"
        "ADMIN" -> "Administrador"
        "VENDEDOR" -> "Vendedor"
        "VISITANTE" -> "Visitante"
        else -> miembro.rol
    }

    val (badgeBg, badgeColor) = when (miembro.rol.uppercase()) {
        "PROPIETARIO" -> Pair(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
        "ADMIN" -> Pair(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.secondary)
        "VENDEDOR" -> Pair(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.tertiary)
        else -> Pair(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp)
        ) {
            // 1. Portada de Perfil (16:9 Banner)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
            ) {
                val portadaUrl = miembro.perfil?.portada_url
                if (!portadaUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = portadaUrl,
                        contentDescription = "Portada",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
                    val defaultGradientColors = if (isDark) {
                        listOf(Color(0xFF0F172A), Color(0xFF1E3A8A), Color(0xFF115E59))
                    } else {
                        listOf(Color(0xFF1E40AF), Color(0xFF3B82F6), Color(0xFF0D9488))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(defaultGradientColors)
                            )
                    )
                }
            }

            // 2. Avatar Circular Superpuesto
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .offset(y = (-40).dp)
                        .size(80.dp)
                        .clip(CircleShape)
                        .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    val avatarUrl = miembro.perfil?.resolvedAvatar
                    if (!avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = avatarUrl,
                            contentDescription = "Avatar",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = (miembro.perfil?.nombre_usuario?.firstOrNull() ?: 'U').uppercase().toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                // 3. Información del Integrante
                Column(
                    modifier = Modifier.offset(y = (-30).dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = miembro.perfil?.nombre_usuario ?: "Usuario",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = miembro.perfil?.correo ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeBg,
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = roleLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    // Descripción / Estado del usuario
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Descripción / Estado:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = miembro.perfil?.descripcion?.ifBlank { "Sin descripción de perfil." } ?: "Sin descripción de perfil.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // 4. Panel de Roles y Transferencia (solo si no es uno mismo y no es propietario)
                if (!isSelf && !targetIsOwner && (isCurrentOwner || isCurrentAdmin)) {
                    HorizontalDivider(
                        modifier = Modifier.offset(y = (-16).dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = (-8).dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Asignar Rol",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (isCurrentAdmin && targetIsAdmin) {
                            Text(
                                text = "Los administradores no pueden modificar el rol de otros administradores.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val availableRoles = if (isCurrentOwner) {
                                listOf("ADMIN" to "Administrador", "VENDEDOR" to "Vendedor", "VISITANTE" to "Visitante")
                            } else {
                                listOf("VENDEDOR" to "Vendedor", "VISITANTE" to "Visitante")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                availableRoles.forEach { (roleCode, roleName) ->
                                    val isCurrentRole = miembro.rol.uppercase() == roleCode
                                    FilterChip(
                                        selected = isCurrentRole,
                                        onClick = {
                                            if (!isCurrentRole) {
                                                onCambiarRol(miembro, roleCode)
                                            }
                                        },
                                        label = { Text(roleName) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Opción de Transferir Negocio (Exclusiva para PROPIETARIO)
                        if (isCurrentOwner) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { showTransferConfirmDialog = true },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Transferir Propiedad del Negocio", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Diálogo de confirmación crítica para Transferencia de Propiedad
    if (showTransferConfirmDialog) {
        val targetName = miembro.perfil?.nombre_usuario ?: miembro.perfil?.correo ?: "este usuario"
        AlertDialog(
            onDismissRequest = { showTransferConfirmDialog = false },
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("¿Transferir propiedad del negocio?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "El integrante '$targetName' pasará a ser el nuevo PROPIETARIO con control administrativo total del establecimiento.\n\n" +
                    "Tu rol cambiará automáticamente a VENDEDOR. Esta acción es inmediata e irreversible a menos que el nuevo propietario te la transfiera de vuelta."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showTransferConfirmDialog = false
                        onTransferirPropiedad(miembro)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Confirmar Transferencia")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTransferConfirmDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
