package com.example.inventary.ui.business

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.canhub.cropper.CropImageContract
import com.canhub.cropper.CropImageContractOptions
import com.example.inventary.R
import com.example.inventary.data.dao.MonedaDao
import com.example.inventary.data.entity.Moneda
import com.example.inventary.data.repository.MiembroDetalleRemote
import com.example.inventary.data.repository.SyncRepository
import com.example.inventary.ui.components.FullScreenLoadingOverlay
import com.example.inventary.ui.util.ImageUploadHelper
import com.example.inventary.ui.util.LocalCurrency
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.Normalizer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamBusinessScreen(
    businessViewModel: BusinessViewModel,
    syncRepository: SyncRepository,
    monedaDao: MonedaDao,
    currentUserId: String?,
    onNavigateBack: () -> Unit,
    onBusinessDeletedOrLeft: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val currency = LocalCurrency.current

    val activeId by businessViewModel.activeNegocioId.collectAsStateWithLifecycle()
    val activeNombre by businessViewModel.activeNegocioNombre.collectAsStateWithLifecycle()
    val activeRol by businessViewModel.activeNegocioRol.collectAsStateWithLifecycle()
    val activeCodigo by businessViewModel.activeNegocioCodigo.collectAsStateWithLifecycle()
    val activeLogoUrl by businessViewModel.activeNegocioLogoUrl.collectAsStateWithLifecycle()
    val busyMessage by businessViewModel.busyMessage.collectAsStateWithLifecycle()
    val miembros by businessViewModel.miembros.collectAsStateWithLifecycle()
    val isLoadingMiembros by businessViewModel.isLoadingMiembros.collectAsStateWithLifecycle()
    val actionState by businessViewModel.actionState.collectAsStateWithLifecycle()

    val monedasList by monedaDao.getAllMonedas().collectAsStateWithLifecycle(initialValue = emptyList())
    val currentMoneda = remember(monedasList, currency) {
        monedasList.find { it.codigo_iso.equals(currency.codigoIso, ignoreCase = true) }
    }

    var showManageBusinessDialog by rememberSaveable { mutableStateOf(false) }
    var selectedMemberForDetail by remember { mutableStateOf<MiembroDetalleRemote?>(null) }
    var memberToRemove by remember { mutableStateOf<MiembroDetalleRemote?>(null) }
    var showCurrencyModal by rememberSaveable { mutableStateOf(false) }
    var currencySearchQuery by rememberSaveable { mutableStateOf("") }
    var pendingCurrencyChange by remember { mutableStateOf<Moneda?>(null) }

    val isOwner = activeRol?.uppercase() == "PROPIETARIO"
    val isAdmin = activeRol?.uppercase() == "ADMIN"
    val canManageInvite = isOwner || isAdmin

    LaunchedEffect(Unit) {
        businessViewModel.cargarMiembros()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_team), fontWeight = FontWeight.Bold) },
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
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 1. Tarjeta del Negocio Activo
                item {
                    ElevatedCard(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!activeLogoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = activeLogoUrl,
                                        contentDescription = "Logo del Negocio",
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(14.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(54.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = (activeNombre?.firstOrNull() ?: 'N').uppercase().toString(),
                                                style = MaterialTheme.typography.headlineMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeNombre ?: stringResource(R.string.team_active_business_default),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = "${currency.codigoIso} (${currency.simbolo})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (isOwner) {
                                Spacer(Modifier.height(14.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { showManageBusinessDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.team_manage_business_btn))
                                }
                            }
                        }
                    }
                }

                // 2. Moneda del Negocio
                item {
                    Text(
                        text = stringResource(R.string.team_currency_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (canManageInvite) stringResource(R.string.team_currency_desc_admin)
                        else stringResource(R.string.team_currency_desc_member),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))

                    OutlinedCard(
                        onClick = {
                            if (canManageInvite) {
                                showCurrencyModal = true
                            }
                        },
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
                                            text = currentMoneda?.simbolo ?: currency.simbolo,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Spacer(Modifier.width(14.dp))
                                Column {
                                    Text(
                                        text = currentMoneda?.nombre ?: stringResource(R.string.team_currency_fallback_name),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${currency.codigoIso} • ${currentMoneda?.pais_principal ?: "Global"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (canManageInvite) {
                                Icon(
                                    Icons.Filled.ChevronRight,
                                    contentDescription = stringResource(R.string.team_currency_change_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 3. Bloque de Invitación
                item {
                    Text(
                        text = stringResource(R.string.team_invite_code_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.team_invite_code_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = activeCodigo ?: "INV-XXXXXX",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                FilledTonalIconButton(
                                    onClick = {
                                        val code = activeCodigo ?: ""
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.team_invite_code_title), code))
                                        Toast.makeText(context, context.getString(R.string.drawer_code_copied, code), Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.drawer_copy_code_cd))
                                }
                                if (canManageInvite) {
                                    Spacer(Modifier.width(6.dp))
                                    FilledTonalIconButton(
                                        onClick = {
                                            businessViewModel.regenerarCodigoInvitacion { nuevo ->
                                                Toast.makeText(context, context.getString(R.string.team_new_code_toast, nuevo), Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.team_regen_code_cd))
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Lista de Integrantes
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.team_members_header, miembros.size),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { businessViewModel.cargarMiembros() }) {
                            Icon(Icons.Filled.Sync, contentDescription = stringResource(R.string.team_refresh_members_cd))
                        }
                    }
                }

                if (isLoadingMiembros) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                } else if (miembros.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.team_no_members),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(miembros, key = { it.id }) { miembro ->
                        val (badgeBg, badgeColor) = when (miembro.rol.uppercase()) {
                            "PROPIETARIO" -> Pair(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                            "ADMIN" -> Pair(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.secondary)
                            "VENDEDOR" -> Pair(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.tertiary)
                            else -> Pair(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        OutlinedCard(
                            onClick = { selectedMemberForDetail = miembro },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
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
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = miembro.perfil?.nombre_usuario ?: stringResource(R.string.default_user),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = miembro.perfil?.correo ?: "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = badgeBg
                                ) {
                                    Text(
                                        text = when (miembro.rol.uppercase()) {
                                            "PROPIETARIO" -> stringResource(R.string.team_role_owner)
                                            "ADMIN" -> stringResource(R.string.team_role_admin)
                                            "VENDEDOR" -> stringResource(R.string.team_role_seller)
                                            "VISITANTE" -> stringResource(R.string.team_role_visitor)
                                            else -> miembro.rol
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                if ((isOwner || isAdmin) && miembro.rol.uppercase() != "PROPIETARIO" && miembro.usuario_id != currentUserId) {
                                    Spacer(Modifier.width(6.dp))
                                    IconButton(
                                        onClick = { memberToRemove = miembro },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Filled.PersonRemove, contentDescription = stringResource(R.string.team_remove_member_cd), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (busyMessage != null) {
                FullScreenLoadingOverlay(message = busyMessage!!)
            }
        }
    }

    // Modal de Detalle de Integrante (MemberDetailSheet)
    selectedMemberForDetail?.let { target ->
        MemberDetailSheet(
            miembro = target,
            currentUserId = currentUserId,
            currentUserRole = activeRol,
            onCambiarRol = { m, newRole ->
                businessViewModel.cambiarRolMiembro(m, newRole) {
                    selectedMemberForDetail = null
                    scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.team_role_updated_msg, newRole)) }
                }
            },
            onTransferirPropiedad = { m ->
                businessViewModel.transferirPropiedad(m) {
                    selectedMemberForDetail = null
                    scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.team_ownership_transferred_msg)) }
                }
            },
            onDismissRequest = { selectedMemberForDetail = null }
        )
    }

    // Diálogo Gestionar Negocio (Nombre, Logo y Soft Delete)
    if (showManageBusinessDialog) {
        ManageBusinessModal(
            currentNombre = activeNombre ?: "",
            currentLogoUrl = activeLogoUrl,
            businessViewModel = businessViewModel,
            onDismiss = { showManageBusinessDialog = false },
            onBusinessDeleted = {
                showManageBusinessDialog = false
                onBusinessDeletedOrLeft()
            }
        )
    }

    // Diálogo de confirmación antes de cambiar la moneda del negocio
    if (pendingCurrencyChange != null) {
        val targetMoneda = pendingCurrencyChange!!
        AlertDialog(
            onDismissRequest = { pendingCurrencyChange = null },
            icon = { Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(stringResource(R.string.team_currency_confirm_title), fontWeight = FontWeight.Bold) },
            text = {
                Text(stringResource(R.string.team_currency_confirm_msg, targetMoneda.nombre, targetMoneda.simbolo))
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toApply = targetMoneda
                        pendingCurrencyChange = null
                        showCurrencyModal = false
                        currencySearchQuery = ""
                        scope.launch {
                            val negId = activeId ?: businessViewModel.activeNegocioId.value
                            if (negId != null) {
                                syncRepository.updateNegocioMoneda(negId, toApply.codigo_iso)
                                val negUid = businessViewModel.activeNegocioUid.value
                                if (!negUid.isNullOrBlank()) {
                                    syncRepository.pushPendingChanges(negId)
                                }
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.team_currency_updated_msg, toApply.nombre, toApply.simbolo)
                                )
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.team_currency_confirm_btn))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCurrencyChange = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Modal BottomSheet de Selección de Moneda con Buscador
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
                    text = stringResource(R.string.team_select_currency_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = currencySearchQuery,
                    onValueChange = { currencySearchQuery = it },
                    placeholder = { Text(stringResource(R.string.team_select_currency_search)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (currencySearchQuery.isNotBlank()) {
                            IconButton(onClick = { currencySearchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.clear))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(16.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredMonedas, key = { it.codigo_iso }) { item ->
                        val isSelected = item.codigo_iso.equals(currency.codigoIso, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (!isSelected) {
                                        pendingCurrencyChange = item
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
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = item.simbolo,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = item.nombre,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${item.codigo_iso} • ${item.pais_principal}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = stringResource(R.string.currency_selected_cd),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Diálogo confirmación retirar miembro
    memberToRemove?.let { miembro ->
        val name = miembro.perfil?.nombre_usuario ?: miembro.perfil?.correo ?: stringResource(R.string.default_user)
        AlertDialog(
            onDismissRequest = { memberToRemove = null },
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.team_remove_member_title, name), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.team_remove_member_msg)) },
            confirmButton = {
                Button(
                    onClick = {
                        businessViewModel.eliminarMiembro(miembro) {
                            memberToRemove = null
                            scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.team_member_removed_msg)) }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.team_remove_member_btn))
                }
            },
            dismissButton = {
                TextButton(onClick = { memberToRemove = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
fun ManageBusinessModal(
    currentNombre: String,
    currentLogoUrl: String? = null,
    businessViewModel: BusinessViewModel,
    onDismiss: () -> Unit,
    onBusinessDeleted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val actionState by businessViewModel.actionState.collectAsStateWithLifecycle()

    var editNombre by rememberSaveable { mutableStateOf(currentNombre) }
    var showDeleteConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var deleteInputConfirmText by rememberSaveable { mutableStateOf("") }
    var pendingLogoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingLogoPreviewUri by remember { mutableStateOf<Uri?>(null) }

    val cropLogoLauncher = rememberLauncherForActivityResult(CropImageContract()) { result ->
        if (result.isSuccessful) {
            val uri = result.uriContent
            if (uri != null) {
                scope.launch {
                    val bytes = ImageUploadHelper.readAndCompressImage(context, uri, 512, 512)
                    if (bytes != null) {
                        pendingLogoBytes = bytes
                        pendingLogoPreviewUri = uri
                    } else {
                        ImageUploadHelper.clearCropCache(context)
                        Toast.makeText(context, context.getString(R.string.team_logo_process_error), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        } else {
            ImageUploadHelper.clearCropCache(context)
            val isCancelled = result.error?.message?.contains("cancelled", ignoreCase = true) == true
            if (result.error != null && !isCancelled) {
                Toast.makeText(context, context.getString(R.string.crop_error_msg, result.error?.message ?: ""), Toast.LENGTH_SHORT).show()
            }
        }
    }

    val galleryLogoLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val check = ImageUploadHelper.validateImageSize(context, uri)
            if (check.isFailure) {
                Toast.makeText(context, check.exceptionOrNull()?.message ?: context.getString(R.string.team_image_limit_fallback), Toast.LENGTH_LONG).show()
                return@rememberLauncherForActivityResult
            }
            val options = ImageUploadHelper.buildCropOptions(
                context = context,
                aspectRatioX = 1,
                aspectRatioY = 1,
                title = context.getString(R.string.team_crop_logo_title)
            )
            cropLogoLauncher.launch(
                CropImageContractOptions(
                    uri = uri,
                    cropImageOptions = options
                )
            )
        }
    }

    val displayLogo = pendingLogoPreviewUri ?: currentLogoUrl
    val hasChanges = (editNombre.trim() != currentNombre.trim()) || (pendingLogoBytes != null)
    val isBusy = actionState is BusinessActionState.Loading

    AlertDialog(
        onDismissRequest = {
            if (!isBusy) {
                pendingLogoBytes = null
                pendingLogoPreviewUri = null
                ImageUploadHelper.clearCropCache(context)
                onDismiss()
            }
        },
        title = { Text(stringResource(R.string.team_manage_modal_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (actionState is BusinessActionState.Error) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = (actionState as BusinessActionState.Error).message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = editNombre,
                    onValueChange = { editNombre = it },
                    label = { Text(stringResource(R.string.business_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                // Subida y Vista Previa de Logo (1:1, máx 5 MB)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (displayLogo != null) {
                            AsyncImage(
                                model = displayLogo,
                                contentDescription = stringResource(R.string.team_manage_modal_title),
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                        }

                        OutlinedButton(
                            onClick = { galleryLogoLauncher.launch("image/*") },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (displayLogo != null) stringResource(R.string.team_change_logo) else stringResource(R.string.team_upload_logo))
                        }
                    }

                    if (pendingLogoBytes != null) {
                        Text(
                            text = stringResource(R.string.team_logo_preview_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Zona de Peligro: Soft Delete
                Text(
                    text = stringResource(R.string.team_danger_zone),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                OutlinedButton(
                    onClick = { showDeleteConfirmDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.team_delete_business_btn), fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    businessViewModel.guardarCambiosNegocio(editNombre.trim(), pendingLogoBytes) {
                        ImageUploadHelper.clearCropCache(context)
                        onDismiss()
                    }
                },
                enabled = editNombre.isNotBlank() && hasChanges && !isBusy
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(stringResource(R.string.save_changes))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    pendingLogoBytes = null
                    pendingLogoPreviewUri = null
                    ImageUploadHelper.clearCropCache(context)
                    onDismiss()
                },
                enabled = !isBusy
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )

    // Diálogo con confirmación reforzada para Soft Delete
    if (showDeleteConfirmDialog) {
        val matchesName = deleteInputConfirmText.trim().equals(currentNombre.trim(), ignoreCase = true)
        AlertDialog(
            onDismissRequest = {
                showDeleteConfirmDialog = false
                deleteInputConfirmText = ""
            },
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.team_delete_confirm_title), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.team_delete_confirm_msg, currentNombre))
                    OutlinedTextField(
                        value = deleteInputConfirmText,
                        onValueChange = { deleteInputConfirmText = it },
                        placeholder = { Text(currentNombre) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        businessViewModel.eliminarNegocio {
                            showDeleteConfirmDialog = false
                            deleteInputConfirmText = ""
                            onBusinessDeleted()
                        }
                    },
                    enabled = matchesName,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.team_delete_confirm_btn))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDeleteConfirmDialog = false
                    deleteInputConfirmText = ""
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
