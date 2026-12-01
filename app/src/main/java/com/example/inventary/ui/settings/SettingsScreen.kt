package com.example.inventary.ui.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.inventary.R
import com.example.inventary.data.AppThemeMode
import com.example.inventary.data.SessionManager
import com.example.inventary.ui.components.FullScreenLoadingOverlay
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    sessionManager: SessionManager,
    onNavigateBack: () -> Unit
) {
    val currentThemeMode by sessionManager.themeMode.collectAsStateWithLifecycle(initialValue = AppThemeMode.SYSTEM)
    val appLanguage by sessionManager.appLanguage.collectAsStateWithLifecycle(initialValue = "system")
    val activeLocaleTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    val effectiveLanguage = remember(appLanguage, activeLocaleTags) {
        when {
            activeLocaleTags.startsWith("en", ignoreCase = true) -> "en"
            activeLocaleTags.startsWith("es", ignoreCase = true) -> "es"
            activeLocaleTags.isBlank() -> if (appLanguage == "en" || appLanguage == "es") "system" else appLanguage
            else -> appLanguage
        }
    }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var isApplyingLanguage by remember { mutableStateOf(false) }

    val applyLanguageChange: (String) -> Unit = { targetLanguage ->
        if (!isApplyingLanguage && targetLanguage != effectiveLanguage) {
            isApplyingLanguage = true
            scope.launch {
                sessionManager.setAppLanguage(targetLanguage)
                delay(180)
                val locales = when (targetLanguage) {
                    "es" -> LocaleListCompat.forLanguageTags("es")
                    "en" -> LocaleListCompat.forLanguageTags("en")
                    else -> LocaleListCompat.getEmptyLocaleList()
                }
                AppCompatDelegate.setApplicationLocales(locales)
                isApplyingLanguage = false
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.settings_title), fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_cd))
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
                        text = stringResource(R.string.appearance_section),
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
                                title = stringResource(R.string.theme_system),
                                subtitle = stringResource(R.string.theme_system_sub),
                                icon = Icons.Filled.BrightnessAuto,
                                selected = currentThemeMode == AppThemeMode.SYSTEM,
                                onClick = { scope.launch { sessionManager.setThemeMode(AppThemeMode.SYSTEM) } }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ThemeOptionRow(
                                title = stringResource(R.string.theme_light),
                                subtitle = stringResource(R.string.theme_light_sub),
                                icon = Icons.Filled.LightMode,
                                selected = currentThemeMode == AppThemeMode.LIGHT,
                                onClick = { scope.launch { sessionManager.setThemeMode(AppThemeMode.LIGHT) } }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ThemeOptionRow(
                                title = stringResource(R.string.theme_dark),
                                subtitle = stringResource(R.string.theme_dark_sub),
                                icon = Icons.Filled.DarkMode,
                                selected = currentThemeMode == AppThemeMode.DARK,
                                onClick = { scope.launch { sessionManager.setThemeMode(AppThemeMode.DARK) } }
                            )
                        }
                    }
                }

                // SECCIÓN: IDIOMA / LANGUAGE (I18N-02 / UX-03)
                item {
                    Text(
                        text = stringResource(R.string.language_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.language_subtitle),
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
                                title = stringResource(R.string.language_system),
                                subtitle = stringResource(R.string.language_system_sub),
                                icon = Icons.Filled.Language,
                                selected = effectiveLanguage == "system",
                                onClick = { applyLanguageChange("system") }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ThemeOptionRow(
                                title = stringResource(R.string.language_es),
                                subtitle = stringResource(R.string.language_es_sub),
                                icon = Icons.Filled.Translate,
                                selected = effectiveLanguage == "es",
                                onClick = { applyLanguageChange("es") }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ThemeOptionRow(
                                title = stringResource(R.string.language_en),
                                subtitle = stringResource(R.string.language_en_sub),
                                icon = Icons.Filled.Translate,
                                selected = effectiveLanguage == "en",
                                onClick = { applyLanguageChange("en") }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isApplyingLanguage,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150))
        ) {
            FullScreenLoadingOverlay(message = stringResource(R.string.language_applying))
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
