package com.example.inventary.ui.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.inventary.data.AppThemeMode
import com.example.inventary.data.SessionManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    sessionManager: SessionManager,
    onNavigateBack: () -> Unit
) {
    val currentThemeMode by sessionManager.themeMode.collectAsStateWithLifecycle(initialValue = AppThemeMode.SYSTEM)
    val appLanguage by sessionManager.appLanguage.collectAsStateWithLifecycle(initialValue = "system")

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Configuración", fontWeight = FontWeight.Bold) },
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
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // SECCIÓN: TEMA DE LA APLICACIÓN
            item {
                Text(
                    text = "Apariencia y Tema",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(10.dp))

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ThemeOptionRow(
                            title = "Según el Sistema",
                            subtitle = "Se ajusta al tema configurado en tu dispositivo",
                            icon = Icons.Filled.BrightnessAuto,
                            selected = currentThemeMode == AppThemeMode.SYSTEM,
                            onClick = { scope.launch { sessionManager.setThemeMode(AppThemeMode.SYSTEM) } }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ThemeOptionRow(
                            title = "Modo Claro",
                            subtitle = "Fondo claro e interfaces de alto contraste",
                            icon = Icons.Filled.LightMode,
                            selected = currentThemeMode == AppThemeMode.LIGHT,
                            onClick = { scope.launch { sessionManager.setThemeMode(AppThemeMode.LIGHT) } }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ThemeOptionRow(
                            title = "Modo Oscuro",
                            subtitle = "Reduce el brillo y cuida la batería",
                            icon = Icons.Filled.DarkMode,
                            selected = currentThemeMode == AppThemeMode.DARK,
                            onClick = { scope.launch { sessionManager.setThemeMode(AppThemeMode.DARK) } }
                        )
                    }
                }
            }

            // SECCIÓN: IDIOMA / LANGUAGE (I18N-03)
            item {
                Text(
                    text = "Idioma / Language",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Selecciona el idioma de visualización de la aplicación.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ThemeOptionRow(
                            title = "Predeterminado del Dispositivo",
                            subtitle = "Usa el idioma configurado en tu teléfono",
                            icon = Icons.Filled.Language,
                            selected = appLanguage == "system",
                            onClick = {
                                scope.launch {
                                    sessionManager.setAppLanguage("system")
                                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
                                }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ThemeOptionRow(
                            title = "Español",
                            subtitle = "Interfaz en Español (predeterminado)",
                            icon = Icons.Filled.Translate,
                            selected = appLanguage == "es",
                            onClick = {
                                scope.launch {
                                    sessionManager.setAppLanguage("es")
                                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("es"))
                                }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ThemeOptionRow(
                            title = "English",
                            subtitle = "English interface",
                            icon = Icons.Filled.Translate,
                            selected = appLanguage == "en",
                            onClick = {
                                scope.launch {
                                    sessionManager.setAppLanguage("en")
                                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeOptionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        RadioButton(
            selected = selected,
            onClick = onClick
        )
    }
}
