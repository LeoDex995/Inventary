package com.example.inventary

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil3.compose.AsyncImage
import com.example.inventary.data.AppThemeMode
import com.example.inventary.data.InventaryDatabase
import com.example.inventary.data.SessionManager
import com.example.inventary.data.remote.SupabaseModule
import com.example.inventary.data.repository.AuthRepository
import com.example.inventary.data.repository.BusinessRepository
import com.example.inventary.data.repository.ExpenseRepository
import com.example.inventary.data.repository.InventoryRepository
import com.example.inventary.data.repository.MiembroDetalleRemote
import com.example.inventary.data.repository.SalesRepository
import com.example.inventary.data.repository.SyncRepository
import com.example.inventary.ui.auth.AuthViewModel
import com.example.inventary.ui.auth.AuthViewModelFactory
import com.example.inventary.ui.auth.LoginScreen
import com.example.inventary.ui.auth.RegisterScreen
import com.example.inventary.ui.business.BusinessOnboardingScreen
import com.example.inventary.ui.business.BusinessViewModel
import com.example.inventary.ui.business.BusinessViewModelFactory
import com.example.inventary.ui.business.TeamBusinessScreen
import com.example.inventary.ui.expenses.ExpensesScreen
import com.example.inventary.ui.expenses.ExpensesViewModel
import com.example.inventary.ui.expenses.ExpensesViewModelFactory
import com.example.inventary.ui.inventory.*
import com.example.inventary.ui.profile.ProfileScreen
import com.example.inventary.ui.sales.SalesScreen
import com.example.inventary.ui.sales.SalesViewModel
import com.example.inventary.ui.sales.SalesViewModelFactory
import com.example.inventary.ui.scanner.BarcodeScannerScreen
import com.example.inventary.ui.settings.SettingsScreen
import com.example.inventary.ui.stats.StatisticsScreen
import com.example.inventary.ui.stats.StatisticsViewModel
import com.example.inventary.ui.stats.StatisticsViewModelFactory
import com.example.inventary.ui.theme.InventaryTheme
import com.example.inventary.ui.util.CurrencyInfo
import com.example.inventary.ui.util.LocalCurrency
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(
                    OVERRIDE_TRANSITION_OPEN,
                    android.R.anim.fade_in,
                    android.R.anim.fade_out
                )
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            }
        }
        enableEdgeToEdge()

        val database = InventaryDatabase.getDatabase(this)
        val sessionManager = SessionManager(this)
        val authRepository = AuthRepository(
            supabase = SupabaseModule.client,
            usuarioDao = database.usuarioDao(),
            sessionManager = sessionManager
        )
        val authFactory = AuthViewModelFactory(authRepository)

        val syncRepository = SyncRepository(
            supabase = SupabaseModule.client,
            database = database,
            negocioDao = database.negocioDao(),
            productoDao = database.productoDao(),
            loteDao = database.loteDao(),
            ventaDao = database.ventaDao(),
            movimientoDao = database.movimientoDao(),
            usuarioDao = database.usuarioDao(),
            sessionManager = sessionManager
        )

        val businessRepository = BusinessRepository(
            supabase = SupabaseModule.client,
            negocioDao = database.negocioDao(),
            sessionManager = sessionManager,
            syncRepository = syncRepository
        )
        val businessFactory = BusinessViewModelFactory(businessRepository, sessionManager)

        val inventoryRepository = InventoryRepository(
            database = database,
            productoDao = database.productoDao(),
            loteDao = database.loteDao(),
            movimientoDao = database.movimientoDao(),
            usuarioDao = database.usuarioDao(),
            sessionManager = sessionManager,
            syncRepository = syncRepository
        )
        val salesRepository = SalesRepository(
            database = database,
            productoDao = database.productoDao(),
            loteDao = database.loteDao(),
            ventaDao = database.ventaDao(),
            movimientoDao = database.movimientoDao(),
            sessionManager = sessionManager,
            supabase = SupabaseModule.client,
            syncRepository = syncRepository
        )

        val expenseRepository = ExpenseRepository(
            gastoDao = database.gastoDao(),
            sessionManager = sessionManager,
            supabase = SupabaseModule.client
        )

        val inventoryFactory = InventoryViewModelFactory(inventoryRepository)
        val salesFactory = SalesViewModelFactory(salesRepository, syncRepository)
        val expensesFactory = ExpensesViewModelFactory(expenseRepository, salesRepository, sessionManager)
        val statisticsFactory = StatisticsViewModelFactory(
            ventaDao = database.ventaDao(),
            movimientoDao = database.movimientoDao(),
            gastoDao = database.gastoDao(),
            sessionManager = sessionManager
        )

        setContent {
            val themeModeState by sessionManager.themeMode.collectAsState(initial = null)
            val themeMode = themeModeState
            if (themeMode == null) {
                Box(modifier = Modifier.fillMaxSize())
            } else {
                val isDark = when (themeMode) {
                    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                    AppThemeMode.LIGHT -> false
                    AppThemeMode.DARK -> true
                }

                val activeMonedaCodigo by sessionManager.activeNegocioMoneda.collectAsState(initial = "PEN")
                val currentMoneda by database.monedaDao().getMonedaByCodigoFlow(activeMonedaCodigo).collectAsState(initial = null)
                val currencyInfo = remember(currentMoneda) {
                    currentMoneda?.let { CurrencyInfo(it.codigo_iso, it.simbolo, it.decimales) } ?: CurrencyInfo()
                }

                InventaryTheme(darkTheme = isDark) {
                CompositionLocalProvider(LocalCurrency provides currencyInfo) {
                    val navController = rememberNavController()
                    val loggedInUserId by sessionManager.loggedInUserId.collectAsState(initial = -1L)
                    val loggedInSupabaseUid by sessionManager.loggedInSupabaseUid.collectAsState(initial = null)
                    val activeNegocioId by sessionManager.activeNegocioId.collectAsState(initial = -1L)
                    val activeNegocioUid by sessionManager.activeNegocioUid.collectAsState(initial = null)
                    var initialStartDestination by rememberSaveable { mutableStateOf<String?>(null) }

                val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                val scope = rememberCoroutineScope()

                LaunchedEffect(loggedInUserId, activeNegocioId) {
                    if (initialStartDestination == null) {
                        if (loggedInUserId == -1L) return@LaunchedEffect

                        if (loggedInUserId == null) {
                            initialStartDestination = "login"
                            return@LaunchedEffect
                        }

                        if (savedInstanceState == null) {
                            val cleared = sessionManager.clearSessionIfNotRemembered()
                            if (cleared) {
                                authRepository.logout()
                                initialStartDestination = "login"
                                return@LaunchedEffect
                            }
                        }

                        if (activeNegocioId == -1L) return@LaunchedEffect

                        initialStartDestination = if (activeNegocioId == null) "business_onboarding" else "home"
                    }
                }

                LaunchedEffect(activeNegocioUid) {
                    val uid = activeNegocioUid
                    if (!uid.isNullOrBlank()) {
                        scope.launch {
                            val currentNegId = sessionManager.activeNegocioId.first()
                            if (currentNegId != null) {
                                syncRepository.pushPendingChanges(currentNegId)
                            }
                            syncRepository.syncDownBusiness(uid)
                            syncRepository.startRealtimeSubscription(uid, scope)
                        }
                    } else {
                        syncRepository.unsubscribeRealtime()
                    }
                }

                // Sincronización al regresar a primer plano (ON_RESUME)
                val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner, activeNegocioUid) {
                    val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                        if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                            val uid = activeNegocioUid
                            if (!uid.isNullOrBlank()) {
                                scope.launch {
                                    val currentNegId = sessionManager.activeNegocioId.first()
                                    if (currentNegId != null) {
                                        syncRepository.pushPendingChanges(currentNegId)
                                    }
                                    syncRepository.pullBusinessData(uid)
                                }
                            }
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                // Sincronización al reconectar a internet (NetworkCallback)
                val appContext = LocalContext.current.applicationContext
                DisposableEffect(activeNegocioUid) {
                    val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                    val callback = object : android.net.ConnectivityManager.NetworkCallback() {
                        override fun onAvailable(network: android.net.Network) {
                            val uid = activeNegocioUid
                            if (!uid.isNullOrBlank()) {
                                scope.launch {
                                    val currentNegId = sessionManager.activeNegocioId.first()
                                    if (currentNegId != null) {
                                        syncRepository.pushPendingChanges(currentNegId)
                                    }
                                    syncRepository.pullBusinessData(uid)
                                }
                            }
                        }
                    }
                    val request = android.net.NetworkRequest.Builder()
                        .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .build()
                    try {
                        connectivityManager?.registerNetworkCallback(request, callback)
                    } catch (_: Exception) {}
                    onDispose {
                        try {
                            connectivityManager?.unregisterNetworkCallback(callback)
                        } catch (_: Exception) {}
                    }
                }

                if (initialStartDestination == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    val context = LocalContext.current
                    val currentBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = currentBackStackEntry?.destination?.route
                    val isAuthScreen = currentRoute == null || currentRoute in listOf("login", "register", "business_onboarding")
                    val showBottomBar = currentRoute in listOf("home", "inventory", "lotes", "sales")
                    val sharedInventoryViewModel: InventoryViewModel = viewModel(factory = inventoryFactory)
                    val sharedSalesViewModel: SalesViewModel = viewModel(factory = salesFactory)
                    val sharedBusinessViewModel: BusinessViewModel = viewModel(factory = businessFactory)
                    val activeNegocioRol by sessionManager.activeNegocioRol.collectAsState(initial = null)
                    val activeNegocioLogoUrl by sessionManager.activeNegocioLogoUrl.collectAsState(initial = null)
                    val canModifyStock = activeNegocioRol?.uppercase() != "VISITANTE"
                    val canViewFinancialCosts = activeNegocioRol?.uppercase() in setOf("PROPIETARIO", "ADMIN")

                    LaunchedEffect(isAuthScreen) {
                        if (isAuthScreen && drawerState.isOpen) {
                            drawerState.close()
                        }
                    }

                    val navigateTab: (String) -> Unit = { route ->
                        if (currentRoute != route) {
                            val hasHome = runCatching { navController.getBackStackEntry("home") }.isSuccess
                            if (route == "home") {
                                if (hasHome) {
                                    navController.popBackStack("home", inclusive = false)
                                } else {
                                    navController.navigate("home") {
                                        launchSingleTop = true
                                    }
                                }
                            } else {
                                navController.navigate(route) {
                                    if (hasHome) {
                                        popUpTo("home") {
                                            saveState = true
                                        }
                                    }
                                    launchSingleTop = true
                                    restoreState = hasHome
                                }
                            }
                        }
                    }

                    val closeDrawerAndRun: (suspend () -> Unit) -> Unit = { action ->
                        scope.launch {
                            if (drawerState.isOpen) {
                                drawerState.close()
                            }
                            action()
                        }
                    }

                    val navigateDrawerSecondary: (String) -> Unit = { route ->
                        closeDrawerAndRun {
                            if (currentRoute != route) {
                                val hasHome = runCatching { navController.getBackStackEntry("home") }.isSuccess
                                navController.navigate(route) {
                                    if (hasHome) {
                                        popUpTo("home") {
                                            saveState = false
                                        }
                                    }
                                    launchSingleTop = true
                                }
                            }
                        }
                    }

                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        gesturesEnabled = !isAuthScreen && (currentRoute?.startsWith("scanner") != true),
                        drawerContent = {
                            val currentUser by sharedInventoryViewModel.currentUser.collectAsState()
                            val activeNegocioNombre by sessionManager.activeNegocioNombre.collectAsState(initial = null)
                            val activeNegocioCodigo by sessionManager.activeNegocioCodigo.collectAsState(initial = null)

                            ModalDrawerSheet {
                                if (!isAuthScreen) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .navigationBarsPadding()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .verticalScroll(rememberScrollState())
                                        ) {
                                            Spacer(Modifier.height(16.dp))
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        navigateDrawerSecondary("profile")
                                                    }
                                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val avatarUrl = currentUser?.avatar_url
                                            if (!avatarUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = avatarUrl,
                                                    contentDescription = "Foto de perfil",
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                            } else {
                                                Text(
                                                    text = (currentUser?.nombre_usuario?.take(1) ?: "U").uppercase(),
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = currentUser?.nombre_usuario ?: stringResource(R.string.default_user),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Icon(
                                                    Icons.Filled.Edit,
                                                    contentDescription = stringResource(R.string.drawer_edit_profile_cd),
                                                    modifier = Modifier.size(14.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Text(
                                                text = currentUser?.correo ?: "inventary@local",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (activeNegocioNombre != null) {
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 4.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    ) {
                                                        if (!activeNegocioLogoUrl.isNullOrBlank()) {
                                                            AsyncImage(
                                                                model = activeNegocioLogoUrl,
                                                                contentDescription = "Logo",
                                                                modifier = Modifier
                                                                    .size(24.dp)
                                                                    .clip(RoundedCornerShape(6.dp)),
                                                                contentScale = ContentScale.Crop
                                                            )
                                                        } else {
                                                            Icon(
                                                                Icons.Filled.Storefront,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(18.dp),
                                                                tint = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                        Spacer(Modifier.width(8.dp))
                                                        Text(
                                                            text = activeNegocioNombre ?: "",
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1
                                                        )
                                                    }
                                                    Spacer(Modifier.width(8.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = MaterialTheme.colorScheme.primaryContainer
                                                    ) {
                                                        Text(
                                                            text = (activeNegocioRol ?: stringResource(R.string.default_role_member)).uppercase(),
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                                        )
                                                    }
                                                }
                                                if (!activeNegocioCodigo.isNullOrBlank()) {
                                                    Spacer(Modifier.height(4.dp))
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(
                                                            text = stringResource(R.string.drawer_code_label, activeNegocioCodigo ?: ""),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        IconButton(
                                                            onClick = {
                                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                                val clip = ClipData.newPlainText("Invite Code", activeNegocioCodigo)
                                                                clipboard.setPrimaryClip(clip)
                                                                Toast.makeText(context, context.getString(R.string.drawer_code_copied, activeNegocioCodigo ?: ""), Toast.LENGTH_SHORT).show()
                                                            },
                                                            modifier = Modifier.size(24.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Filled.ContentCopy,
                                                                contentDescription = stringResource(R.string.drawer_copy_code_cd),
                                                                modifier = Modifier.size(14.dp),
                                                                tint = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                                            NavigationDrawerItem(
                                                icon = { Icon(Icons.Filled.Dashboard, contentDescription = null) },
                                                label = { Text(stringResource(R.string.nav_home_drawer)) },
                                                selected = currentRoute == "home",
                                                onClick = {
                                                    closeDrawerAndRun { navigateTab("home") }
                                                },
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                            NavigationDrawerItem(
                                                icon = { Icon(Icons.Filled.Inventory2, contentDescription = null) },
                                                label = { Text(stringResource(R.string.nav_inventory)) },
                                                selected = currentRoute == "inventory",
                                                onClick = {
                                                    closeDrawerAndRun { navigateTab("inventory") }
                                                },
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                            NavigationDrawerItem(
                                                icon = { Icon(Icons.Filled.Layers, contentDescription = null) },
                                                label = { Text(stringResource(R.string.nav_lotes_drawer)) },
                                                selected = currentRoute == "lotes",
                                                onClick = {
                                                    closeDrawerAndRun { navigateTab("lotes") }
                                                },
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                            NavigationDrawerItem(
                                                icon = { Icon(Icons.Filled.ShoppingCartCheckout, contentDescription = null) },
                                                label = { Text(stringResource(R.string.nav_sales_drawer)) },
                                                selected = currentRoute == "sales",
                                                onClick = {
                                                    closeDrawerAndRun { navigateTab("sales") }
                                                },
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                            NavigationDrawerItem(
                                                icon = { Icon(Icons.Filled.BarChart, contentDescription = null) },
                                                label = { Text(stringResource(R.string.nav_stats)) },
                                                selected = currentRoute == "statistics",
                                                onClick = {
                                                    navigateDrawerSecondary("statistics")
                                                },
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                            NavigationDrawerItem(
                                                icon = { Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null) },
                                                label = { Text(stringResource(R.string.nav_expenses)) },
                                                selected = currentRoute == "expenses",
                                                onClick = {
                                                    navigateDrawerSecondary("expenses")
                                                },
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                            NavigationDrawerItem(
                                                icon = { Icon(Icons.Filled.Groups, contentDescription = null) },
                                                label = { Text(stringResource(R.string.nav_team)) },
                                                selected = currentRoute == "team_business",
                                                onClick = {
                                                    navigateDrawerSecondary("team_business")
                                                },
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                            NavigationDrawerItem(
                                                icon = { Icon(Icons.Filled.SwapHoriz, contentDescription = null) },
                                                label = { Text(stringResource(R.string.nav_switch_business)) },
                                                selected = false,
                                                onClick = {
                                                    closeDrawerAndRun {
                                                        navController.navigate("business_onboarding") {
                                                            launchSingleTop = true
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                        }

                                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                                        NavigationDrawerItem(
                                            icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                            label = { Text(stringResource(R.string.nav_settings)) },
                                            selected = currentRoute == "settings",
                                            onClick = {
                                                navigateDrawerSecondary("settings")
                                            },
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                        )

                                        NavigationDrawerItem(
                                            icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
                                            label = { Text(stringResource(R.string.nav_logout)) },
                                            selected = false,
                                            onClick = {
                                                closeDrawerAndRun {
                                                    authRepository.logout()
                                                    navController.navigate("login") {
                                                        popUpTo(0) { inclusive = true }
                                                    }
                                                }
                                            },
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    ) {
                        Scaffold(
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            bottomBar = {
                                if (showBottomBar) {
                                    NavigationBar {
                                        NavigationBarItem(
                                            selected = currentRoute == "home",
                                            onClick = { navigateTab("home") },
                                            icon = { Icon(Icons.Filled.Dashboard, contentDescription = stringResource(R.string.nav_home)) },
                                            label = { Text(stringResource(R.string.nav_home)) }
                                        )
                                        NavigationBarItem(
                                            selected = currentRoute == "inventory",
                                            onClick = { navigateTab("inventory") },
                                            icon = { Icon(Icons.Filled.Inventory2, contentDescription = stringResource(R.string.nav_inventory)) },
                                            label = { Text(stringResource(R.string.nav_inventory)) }
                                        )
                                        NavigationBarItem(
                                            selected = currentRoute == "lotes",
                                            onClick = { navigateTab("lotes") },
                                            icon = { Icon(Icons.Filled.Layers, contentDescription = stringResource(R.string.nav_lotes)) },
                                            label = { Text(stringResource(R.string.nav_lotes)) }
                                        )
                                        NavigationBarItem(
                                            selected = currentRoute == "sales",
                                            onClick = { navigateTab("sales") },
                                            icon = { Icon(Icons.Filled.ShoppingCartCheckout, contentDescription = stringResource(R.string.nav_sales)) },
                                            label = { Text(stringResource(R.string.nav_sales)) }
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            NavHost(
                                navController = navController,
                                startDestination = initialStartDestination!!,
                                modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
                            ) {
                                composable("login") {
                                    val authViewModel: AuthViewModel = viewModel(factory = authFactory)
                                    LoginScreen(
                                        viewModel = authViewModel,
                                        sessionManager = sessionManager,
                                        onNavigateToRegister = { navController.navigate("register") },
                                        onLoginSuccess = {
                                            scope.launch {
                                                val activeNegocio = sessionManager.activeNegocioId.first()
                                                if (activeNegocio == null) {
                                                    navController.navigate("business_onboarding") {
                                                        popUpTo("login") { inclusive = true }
                                                    }
                                                } else {
                                                    navController.navigate("home") {
                                                        popUpTo("login") { inclusive = true }
                                                    }
                                                }
                                            }
                                        }
                                    )
                                }
                                composable("business_onboarding") {
                                    val businessViewModel: BusinessViewModel = viewModel(factory = businessFactory)
                                    BusinessOnboardingScreen(
                                        viewModel = businessViewModel,
                                        monedaDao = database.monedaDao(),
                                        onLogout = {
                                            scope.launch {
                                                authRepository.logout()
                                                navController.navigate("login") {
                                                    popUpTo(0) { inclusive = true }
                                                }
                                            }
                                        },
                                        onBusinessSelected = {
                                            val popped = navController.popBackStack("home", inclusive = false)
                                            if (!popped) {
                                                navController.navigate("home") {
                                                    popUpTo("business_onboarding") { inclusive = true }
                                                }
                                            }
                                        }
                                    )
                                }
                                composable("register") {
                                    val authViewModel: AuthViewModel = viewModel(factory = authFactory)
                                    RegisterScreen(
                                        viewModel = authViewModel,
                                        onNavigateToLogin = { navController.popBackStack() },
                                        onRegisterSuccess = { }
                                    )
                                }
                                composable("home") {
                                    HomeScreen(
                                        viewModel = sharedInventoryViewModel,
                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                        onNavigateToInventory = { navigateTab("inventory") },
                                        onNavigateToLotes = { navigateTab("lotes") },
                                        onNavigateToAddProduct = {
                                            if (canModifyStock) navController.navigate("add_product")
                                            else Toast.makeText(context, context.getString(R.string.visitor_readonly_toast), Toast.LENGTH_SHORT).show()
                                        },
                                        onNavigateToAddLote = {
                                            if (canModifyStock) navController.navigate("add_lote")
                                            else Toast.makeText(context, context.getString(R.string.visitor_readonly_toast), Toast.LENGTH_SHORT).show()
                                        },
                                        onNavigateToSales = { navigateTab("sales") },
                                        onNavigateToStatistics = { navController.navigate("statistics") },
                                        onNavigateToExpenses = { navController.navigate("expenses") },
                                        onNavigateToTeamBusiness = { navController.navigate("team_business") },
                                        onNavigateToScanner = { navController.navigate("scanner/home") },
                                        onNavigateToNotifications = { navController.navigate("notifications") },
                                        onNavigateToProductDetail = { id -> navController.navigate("product_detail/$id") }
                                    )
                                }
                                composable("notifications") {
                                    NotificationsScreen(
                                        viewModel = sharedInventoryViewModel,
                                        onNavigateBack = { navController.popBackStack() },
                                        onNavigateToProductDetail = { id -> navController.navigate("product_detail/$id") },
                                        onNavigateToLoteDetail = { id -> navController.navigate("lote_detail/$id") }
                                    )
                                }
                                composable("inventory") {
                                    InventoryScreen(
                                        viewModel = sharedInventoryViewModel,
                                        onNavigateToAddProduct = {
                                            if (canModifyStock) navController.navigate("add_product")
                                            else Toast.makeText(context, context.getString(R.string.visitor_readonly_toast), Toast.LENGTH_SHORT).show()
                                        },
                                        onNavigateToProductDetail = { id -> navController.navigate("product_detail/$id") },
                                        onNavigateToScanner = { navController.navigate("scanner/inventory") },
                                        onOpenDrawer = { scope.launch { drawerState.open() } }
                                    )
                                }
                                composable("lotes") {
                                    LotesScreen(
                                        viewModel = sharedInventoryViewModel,
                                        onNavigateToAddLote = {
                                            if (canModifyStock) navController.navigate("add_lote")
                                            else Toast.makeText(context, context.getString(R.string.visitor_readonly_toast), Toast.LENGTH_SHORT).show()
                                        },
                                        onNavigateToLoteDetail = { id -> navController.navigate("lote_detail/$id") },
                                        onOpenDrawer = { scope.launch { drawerState.open() } }
                                    )
                                }
                                composable("sales") { backStackEntry ->
                                    val scannedBarcode = backStackEntry.savedStateHandle.get<String>("scanned_barcode")
                                    SalesScreen(
                                        salesViewModel = sharedSalesViewModel,
                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                        onNavigateToScanner = { navController.navigate("scanner/sales") },
                                        onNavigateToInventory = { navigateTab("inventory") },
                                        scannedBarcode = scannedBarcode,
                                        onClearScannedBarcode = {
                                            backStackEntry.savedStateHandle.remove<String>("scanned_barcode")
                                        },
                                        canModifyStock = canModifyStock,
                                        canViewFinancialCosts = canViewFinancialCosts
                                    )
                                }
                                composable("statistics") {
                                    val statsViewModel: StatisticsViewModel = viewModel(factory = statisticsFactory)
                                    StatisticsScreen(
                                        viewModel = statsViewModel,
                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                        onNavigateBack = { navController.popBackStack() },
                                        onNavigateToHome = {
                                             val popped = navController.popBackStack("home", inclusive = false)
                                             if (!popped) {
                                                 navigateTab("home")
                                             }
                                        }
                                    )
                                }
                                composable("expenses") { backStackEntry ->
                                    val scannedBarcode = backStackEntry.savedStateHandle.get<String>("scanned_barcode")
                                    val expensesViewModel: ExpensesViewModel = viewModel(factory = expensesFactory)
                                    ExpensesScreen(
                                        viewModel = expensesViewModel,
                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                        onNavigateBack = { navController.popBackStack() },
                                        onNavigateToScanner = { navController.navigate("scanner/expenses") },
                                        scannedBarcode = scannedBarcode,
                                        onClearScannedBarcode = {
                                            backStackEntry.savedStateHandle.remove<String>("scanned_barcode")
                                        },
                                        canModifyStock = canModifyStock,
                                        userRole = activeNegocioRol ?: "MIEMBRO"
                                    )
                                }
                                composable(
                                    route = "product_detail/{id}",
                                    arguments = listOf(androidx.navigation.navArgument("id") {
                                        type = androidx.navigation.NavType.LongType
                                    })
                                ) { backStackEntry ->
                                    val id = backStackEntry.arguments?.getLong("id") ?: return@composable
                                    ProductDetailScreen(
                                        viewModel = sharedInventoryViewModel,
                                        productoId = id,
                                        onNavigateBack = { navController.popBackStack() },
                                        onNavigateToEdit = { editId -> navController.navigate("edit_product/$editId") }
                                    )
                                }
                                composable(
                                    route = "lote_detail/{id}",
                                    arguments = listOf(androidx.navigation.navArgument("id") {
                                        type = androidx.navigation.NavType.LongType
                                    })
                                ) { backStackEntry ->
                                    val id = backStackEntry.arguments?.getLong("id") ?: return@composable
                                    LoteDetailScreen(
                                        viewModel = sharedInventoryViewModel,
                                        loteId = id,
                                        onNavigateBack = { navController.popBackStack() },
                                        onNavigateToEdit = { editId -> navController.navigate("edit_lote/$editId") }
                                    )
                                }
                                composable("add_product") { backStackEntry ->
                                    val scannedBarcode = backStackEntry.savedStateHandle.get<String>("scanned_barcode")
                                    AddProductScreen(
                                        viewModel = sharedInventoryViewModel,
                                        scannedBarcode = scannedBarcode,
                                        onNavigateToScanner = { navController.navigate("scanner/add_product") },
                                        onNavigateBack = { navController.popBackStack() },
                                        onNavigateToAddLote = { newId ->
                                            navController.popBackStack()
                                            navController.navigate("add_lote?productoId=$newId")
                                        }
                                    )
                                }
                                composable(
                                    route = "add_lote?productoId={productoId}",
                                    arguments = listOf(androidx.navigation.navArgument("productoId") {
                                        type = androidx.navigation.NavType.LongType
                                        defaultValue = -1L
                                    })
                                ) { backStackEntry ->
                                    val prodId = backStackEntry.arguments?.getLong("productoId")?.takeIf { it != -1L }
                                    AddLoteScreen(
                                        viewModel = sharedInventoryViewModel,
                                        preselectedProductoId = prodId,
                                        onNavigateBack = { navController.popBackStack() }
                                    )
                                }
                                composable(
                                    route = "edit_product/{id}",
                                    arguments = listOf(androidx.navigation.navArgument("id") {
                                        type = androidx.navigation.NavType.LongType
                                    })
                                ) { backStackEntry ->
                                    val id = backStackEntry.arguments?.getLong("id") ?: return@composable
                                    val scannedBarcode = backStackEntry.savedStateHandle.get<String>("scanned_barcode")
                                    EditProductScreen(
                                        viewModel = sharedInventoryViewModel,
                                        productoId = id,
                                        scannedBarcode = scannedBarcode,
                                        onNavigateToScanner = { navController.navigate("scanner/edit_product") },
                                        onNavigateBack = { navController.popBackStack() }
                                    )
                                }
                                composable(
                                    route = "edit_lote/{id}",
                                    arguments = listOf(androidx.navigation.navArgument("id") {
                                        type = androidx.navigation.NavType.LongType
                                    })
                                ) { backStackEntry ->
                                    val id = backStackEntry.arguments?.getLong("id") ?: return@composable
                                    EditLoteScreen(
                                        viewModel = sharedInventoryViewModel,
                                        loteId = id,
                                        onNavigateBack = { navController.popBackStack() }
                                    )
                                }
                                composable(
                                    route = "scanner/{origin}",
                                    arguments = listOf(androidx.navigation.navArgument("origin") {
                                        type = androidx.navigation.NavType.StringType
                                    })
                                ) { backStackEntry ->
                                    val origin = backStackEntry.arguments?.getString("origin") ?: "inventory"
                                    BarcodeScannerScreen(
                                        onBarcodeScanned = { code ->
                                            when (origin) {
                                                "add_product", "edit_product", "sales", "expenses" -> {
                                                    navController.previousBackStackEntry?.savedStateHandle?.set("scanned_barcode", code)
                                                    navController.popBackStack()
                                                }
                                                "inventory" -> {
                                                    sharedInventoryViewModel.searchQueryProductos.value = code
                                                    navController.popBackStack()
                                                }
                                                "home" -> {
                                                    scope.launch {
                                                        val currentNegId = sessionManager.activeNegocioId.first() ?: 0L
                                                        val prod = database.productoDao().getProductoByBarcode(currentNegId, code.trim())
                                                        if (prod != null) {
                                                            if (canModifyStock) {
                                                                val added = sharedSalesViewModel.agregarProductoAlCarrito(prod, 1)
                                                                navController.popBackStack()
                                                                navigateTab("sales")
                                                                val msg = if (added) context.getString(R.string.scanner_home_added, prod.nombre)
                                                                else context.getString(R.string.scanner_home_no_stock)
                                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                            } else {
                                                                navController.popBackStack()
                                                                navController.navigate("product_detail/${prod.id_producto}")
                                                                Toast.makeText(context, context.getString(R.string.visitor_readonly_toast), Toast.LENGTH_SHORT).show()
                                                            }
                                                        } else {
                                                            navController.popBackStack()
                                                            if (canModifyStock) {
                                                                navController.navigate("add_product")
                                                                navController.currentBackStackEntry?.savedStateHandle?.set("scanned_barcode", code.trim())
                                                                Toast.makeText(context, context.getString(R.string.scanner_home_unregistered_create), Toast.LENGTH_LONG).show()
                                                            } else {
                                                                Toast.makeText(context, context.getString(R.string.scanner_home_unregistered), Toast.LENGTH_SHORT).show()
                                                            }
                                                        }
                                                    }
                                                }
                                                else -> navController.popBackStack()
                                            }
                                        },
                                        onNavigateBack = { navController.popBackStack() }
                                    )
                                }
                                composable("profile") {
                                    val authViewModel: AuthViewModel = viewModel(factory = authFactory)
                                    ProfileScreen(
                                        inventoryViewModel = sharedInventoryViewModel,
                                        authViewModel = authViewModel,
                                        businessViewModel = sharedBusinessViewModel,
                                        onNavigateBack = { navController.popBackStack() },
                                        onNavigateToLogin = {
                                            navController.navigate("login") {
                                                popUpTo(0) { inclusive = true }
                                            }
                                        }
                                    )
                                }
                                composable("settings") {
                                    SettingsScreen(
                                        sessionManager = sessionManager,
                                        onNavigateBack = { navController.popBackStack() }
                                    )
                                }
                                composable("team_business") {
                                    TeamBusinessScreen(
                                        businessViewModel = sharedBusinessViewModel,
                                        syncRepository = syncRepository,
                                        monedaDao = database.monedaDao(),
                                        currentUserId = loggedInSupabaseUid,
                                        onNavigateBack = { navController.popBackStack() },
                                        onBusinessDeletedOrLeft = {
                                            navController.navigate("business_onboarding") {
                                                popUpTo("home") { inclusive = true }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
            }
        }
    }
}
