package com.example.inventary.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.inventary.data.AppThemeMode
import com.example.inventary.data.SessionManager
import com.example.inventary.data.dao.MonedaDao
import com.example.inventary.data.entity.Moneda
import com.example.inventary.data.repository.SyncRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.Normalizer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    sessionManager: SessionManager,
    syncRepository: SyncRepository,
    monedaDao: MonedaDao,
    onNavigateBack: () -> Unit
) {
    val currentThemeMode by sessionManager.themeMode.collectAsStateWithLifecycle(initialValue = AppThemeMode.SYSTEM)
    val activeNegocioId by sessionManager.activeNegocioId.collectAsStateWithLifecycle(initialValue = null)
    val activeMonedaCodigo by sessionManager.activeNegocioMoneda.collectAsStateWithLifecycle(initialValue = "PEN")
    val monedasList by monedaDao.getAllMonedas().collectAsStateWithLifecycle(initialValue = emptyList())

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCurrencyModal by rememberSaveable { mutableStateOf(false) }
    var currencySearchQuery by rememberSaveable { mutableStateOf("") }
    var pendingCurrencyChange by remember { mutableStateOf<Moneda?>(null) }

    val currentMoneda = monedasList.find { it.codigo_iso.equals(activeMonedaCodigo, ignoreCase = true) }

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

            // SECCIÓN: MONEDA DEL NEGOCIO
            item {
                Text(
                    text = "Moneda del Negocio",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Define el símbolo y formato monetario para los precios, ventas e inventario del negocio activo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                OutlinedCard(
                    onClick = { showCurrencyModal = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = currentMoneda?.simbolo ?: "$",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = currentMoneda?.nombre ?: "Sol peruano",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${currentMoneda?.codigo_iso ?: "PEN"} • ${currentMoneda?.pais_principal ?: "Perú"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = "Cambiar Moneda",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // Diálogo de confirmación antes de cambiar la moneda del negocio (ERR-05)
    if (pendingCurrencyChange != null) {
        val targetMoneda = pendingCurrencyChange!!
        AlertDialog(
            onDismissRequest = { pendingCurrencyChange = null },
            icon = { Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("¿Cambiar moneda del negocio?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Esta acción cambiará la moneda a ${targetMoneda.nombre} (${targetMoneda.simbolo}) para todos los miembros del negocio activo.\n\n" +
                    "Nota: Los montos y precios existentes no se convertirán automáticamente; conservarán sus valores numéricos bajo la nueva moneda."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toApply = targetMoneda
                        pendingCurrencyChange = null
                        showCurrencyModal = false
                        currencySearchQuery = ""
                        scope.launch {
                            val negId = activeNegocioId ?: sessionManager.activeNegocioId.first()
                            if (negId != null) {
                                syncRepository.updateNegocioMoneda(negId, toApply.codigo_iso)
                                val negUid = sessionManager.activeNegocioUid.first()
                                if (!negUid.isNullOrBlank()) {
                                    syncRepository.pushPendingChanges(negId)
                                }
                                snackbarHostState.showSnackbar(
                                    "Moneda actualizada a ${toApply.nombre} (${toApply.simbolo})"
                                )
                            }
                        }
                    }
                ) {
                    Text("Cambiar moneda")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCurrencyChange = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Modal / BottomSheet de Selección de Moneda con Buscador por País y Código ISO
    if (showCurrencyModal) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val normalizedQuery = remember(currencySearchQuery) {
            Normalizer.normalize(currencySearchQuery.trim(), Normalizer.Form.NFD)
                .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
                .lowercase()
        }

        val filteredMonedas = remember(monedasList, normalizedQuery) {
            if (normalizedQuery.isBlank()) {
                monedasList
            } else {
                monedasList.filter { m ->
                    val normPais = Normalizer.normalize(m.pais_principal, Normalizer.Form.NFD)
                        .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
                        .lowercase()
                    val normNombre = Normalizer.normalize(m.nombre, Normalizer.Form.NFD)
                        .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
                        .lowercase()
                    val normBusqueda = Normalizer.normalize(m.paises_busqueda, Normalizer.Form.NFD)
                        .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
                        .lowercase()

                    m.codigo_iso.lowercase().contains(normalizedQuery) ||
                        normPais.contains(normalizedQuery) ||
                        normNombre.contains(normalizedQuery) ||
                        normBusqueda.contains(normalizedQuery)
                }
            }
        }

        ModalBottomSheet(
            onDismissRequest = {
                showCurrencyModal = false
                currencySearchQuery = ""
            },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Seleccionar Moneda",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = currencySearchQuery,
                    onValueChange = { currencySearchQuery = it },
                    placeholder = { Text("Buscar por país (ej. Perú, México) o código (PEN, USD)...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (currencySearchQuery.isNotEmpty()) {
                            IconButton(onClick = { currencySearchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Limpiar")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (filteredMonedas.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No se encontraron monedas para '$currencySearchQuery'",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(filteredMonedas, key = { it.codigo_iso }) { moneda ->
                            val isSelected = moneda.codigo_iso.equals(activeMonedaCodigo, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.surface,
                                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (moneda.codigo_iso.equals(activeMonedaCodigo, ignoreCase = true)) {
                                            showCurrencyModal = false
                                            currencySearchQuery = ""
                                        } else {
                                            pendingCurrencyChange = moneda
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = moneda.simbolo,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = "${moneda.nombre} (${moneda.codigo_iso})",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = moneda.pais_principal,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = "Seleccionada",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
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
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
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
