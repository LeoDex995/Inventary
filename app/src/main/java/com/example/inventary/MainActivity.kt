package com.example.inventary

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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

        val inventoryFactory = InventoryViewModelFactory(inventoryRepository)
        val salesFactory = SalesViewModelFactory(salesRepository, syncRepository)
        val statisticsFactory = StatisticsViewModelFactory(
            ventaDao = database.ventaDao(),
            sessionManager = sessionManager
        )

        setContent {
            val themeMode by sessionManager.themeMode.collectAsState(initial = AppThemeMode.SYSTEM)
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

                if (initialStartDestination == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    val context = LocalContext.current
                    val currentBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = currentBackStackEntry?.destination?.route
                    val isAuthScreen = currentRoute in listOf("login", "register", "business_onboarding", null)
                    val showBottomBar = currentRoute in listOf("home", "inventory", "lotes", "sales")
                    val sharedInventoryViewModel: InventoryViewModel = viewModel(factory = inventoryFactory)
                    val sharedSalesViewModel: SalesViewModel = viewModel(factory = salesFactory)
                    val sharedBusinessViewModel: BusinessViewModel = viewModel(factory = businessFactory)
                    var showBusinessTeamDialog by rememberSaveable { mutableStateOf(false) }

                    val navigateTab: (String) -> Unit = { route ->
                        if (currentRoute != route) {
                            if (route == "home") {
                                val popped = navController.popBackStack("home", inclusive = false)
                                if (!popped) {
                                    navController.navigate("home") {
                                        launchSingleTop = true
                                    }
                                }
                            } else {
                                navController.navigate(route) {
                                    popUpTo("home") {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    }

                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        gesturesEnabled = !isAuthScreen && (currentRoute?.startsWith("scanner") != true),
                        drawerContent = {
                            if (!isAuthScreen) {
                                val currentUser by sharedInventoryViewModel.currentUser.collectAsState()
                                val activeNegocioNombre by sessionManager.activeNegocioNombre.collectAsState(initial = null)
                                val activeNegocioRol by sessionManager.activeNegocioRol.collectAsState(initial = null)
                                val activeNegocioCodigo by sessionManager.activeNegocioCodigo.collectAsState(initial = null)

                                ModalDrawerSheet {
                                    Spacer(Modifier.height(16.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                scope.launch { drawerState.close() }
                                                navController.navigate("profile")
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
                                                    text = currentUser?.nombre_usuario ?: "Usuario",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Icon(
                                                    Icons.Filled.Edit,
                                                    contentDescription = "Editar Perfil",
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
                                                        Icon(
                                                            Icons.Filled.Storefront,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(18.dp),
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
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
                                                            text = (activeNegocioRol ?: "MIEMBRO").uppercase(),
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
                                                            text = "Código: $activeNegocioCodigo",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        IconButton(
                                                            onClick = {
                                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                                val clip = ClipData.newPlainText("Código Negocio", activeNegocioCodigo)
                                                                clipboard.setPrimaryClip(clip)
                                                                Toast.makeText(context, "Código copiado: $activeNegocioCodigo", Toast.LENGTH_SHORT).show()
                                                            },
                                                            modifier = Modifier.size(24.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Filled.ContentCopy,
                                                                contentDescription = "Copiar código",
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
                                        label = { Text("Inicio / Dashboard") },
                                        selected = currentRoute == "home",
                                        onClick = {
                                            scope.launch { drawerState.close() }
                                            navigateTab("home")
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                    NavigationDrawerItem(
                                        icon = { Icon(Icons.Filled.Inventory2, contentDescription = null) },
                                        label = { Text("Productos") },
                                        selected = currentRoute == "inventory",
                                        onClick = {
                                            scope.launch { drawerState.close() }
                                            navigateTab("inventory")
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                    NavigationDrawerItem(
                                        icon = { Icon(Icons.Filled.Layers, contentDescription = null) },
                                        label = { Text("Lotes y Existencias") },
                                        selected = currentRoute == "lotes",
                                        onClick = {
                                            scope.launch { drawerState.close() }
                                            navigateTab("lotes")
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                    NavigationDrawerItem(
                                        icon = { Icon(Icons.Filled.ShoppingCartCheckout, contentDescription = null) },
                                        label = { Text("Ventas / Salidas (POS)") },
                                        selected = currentRoute == "sales",
                                        onClick = {
                                            scope.launch { drawerState.close() }
                                            navigateTab("sales")
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                    NavigationDrawerItem(
                                        icon = { Icon(Icons.Filled.BarChart, contentDescription = null) },
                                        label = { Text("Reportes de Ventas") },
                                        selected = currentRoute == "statistics",
                                        onClick = {
                                            scope.launch { drawerState.close() }
                                            if (currentRoute != "statistics") {
                                                navController.navigate("statistics")
                                            }
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                    NavigationDrawerItem(
                                        icon = { Icon(Icons.Filled.Groups, contentDescription = null) },
                                        label = { Text("Equipo y Negocio") },
                                        selected = false,
                                        onClick = {
                                            scope.launch {
                                                drawerState.close()
                                                showBusinessTeamDialog = true
                                            }
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                    NavigationDrawerItem(
                                        icon = { Icon(Icons.Filled.SwapHoriz, contentDescription = null) },
                                        label = { Text("Cambiar de Negocio") },
                                        selected = false,
                                        onClick = {
                                            scope.launch {
                                                drawerState.close()
                                                navController.navigate("business_onboarding")
                                            }
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )

                                    Spacer(modifier = Modifier.weight(1f))
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                                    NavigationDrawerItem(
                                        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                        label = { Text("Configuración") },
                                        selected = currentRoute == "settings",
                                        onClick = {
                                            scope.launch {
                                                drawerState.close()
                                                navController.navigate("settings")
                                            }
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )

                                    NavigationDrawerItem(
                                        icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
                                        label = { Text("Cerrar Sesión") },
                                        selected = false,
                                        onClick = {
                                            scope.launch {
                                                drawerState.close()
                                                authRepository.logout()
                                                navController.navigate("login") {
                                                    popUpTo(0) { inclusive = true }
                                                }
                                            }
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            } else {
                                ModalDrawerSheet { }
                            }
                        }
                    ) {
                        Scaffold(
                            bottomBar = {
                                if (showBottomBar) {
                                    NavigationBar {
                                        NavigationBarItem(
                                            selected = currentRoute == "home",
                                            onClick = { navigateTab("home") },
                                            icon = { Icon(Icons.Filled.Dashboard, contentDescription = "Inicio") },
                                            label = { Text("Inicio") }
                                        )
                                        NavigationBarItem(
                                            selected = currentRoute == "inventory",
                                            onClick = { navigateTab("inventory") },
                                            icon = { Icon(Icons.Filled.Inventory2, contentDescription = "Productos") },
                                            label = { Text("Productos") }
                                        )
                                        NavigationBarItem(
                                            selected = currentRoute == "lotes",
                                            onClick = { navigateTab("lotes") },
                                            icon = { Icon(Icons.Filled.Layers, contentDescription = "Lotes") },
                                            label = { Text("Lotes") }
                                        )
                                        NavigationBarItem(
                                            selected = currentRoute == "sales",
                                            onClick = { navigateTab("sales") },
                                            icon = { Icon(Icons.Filled.ShoppingCartCheckout, contentDescription = "Ventas") },
                                            label = { Text("Ventas") }
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            NavHost(
                                navController = navController,
                                startDestination = initialStartDestination!!,
                                modifier = Modifier.padding(innerPadding)
                            ) {
                                composable("login") {
                                    val authViewModel: AuthViewModel = viewModel(factory = authFactory)
                                    LoginScreen(
                                        viewModel = authViewModel,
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
                                        onNavigateToAddProduct = { navController.navigate("add_product") },
                                        onNavigateToAddLote = { navController.navigate("add_lote") },
                                        onNavigateToSales = { navigateTab("sales") },
                                        onNavigateToStatistics = { navController.navigate("statistics") },
                                        onNavigateToScanner = { navController.navigate("scanner/home") },
                                        onNavigateToProductDetail = { id -> navController.navigate("product_detail/$id") }
                                    )
                                }
                                composable("inventory") {
                                    InventoryScreen(
                                        viewModel = sharedInventoryViewModel,
                                        onNavigateToAddProduct = { navController.navigate("add_product") },
                                        onNavigateToProductDetail = { id -> navController.navigate("product_detail/$id") },
                                        onNavigateToScanner = { navController.navigate("scanner/inventory") },
                                        onOpenDrawer = { scope.launch { drawerState.open() } }
                                    )
                                }
                                composable("lotes") {
                                    LotesScreen(
                                        viewModel = sharedInventoryViewModel,
                                        onNavigateToAddLote = { navController.navigate("add_lote") },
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
                                        }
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
                                        onNavigateBack = { navController.popBackStack() }
                                    )
                                }
                                composable("add_lote") {
                                    AddLoteScreen(
                                        viewModel = sharedInventoryViewModel,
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
                                                "add_product", "edit_product", "sales" -> {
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
                                                            val added = sharedSalesViewModel.agregarProductoAlCarrito(prod, 1)
                                                            navController.popBackStack()
                                                            navigateTab("sales")
                                                            val msg = if (added) "Producto '${prod.nombre}' añadido al carrito" else "Producto encontrado pero sin stock disponible"
                                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            navController.popBackStack()
                                                            navController.navigate("add_product")
                                                            navController.currentBackStackEntry?.savedStateHandle?.set("scanned_barcode", code.trim())
                                                            Toast.makeText(context, "Código no registrado. Puedes crear el producto ahora.", Toast.LENGTH_LONG).show()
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
                                        onNavigateBack = { navController.popBackStack() }
                                    )
                                }
                                composable("settings") {
                                    SettingsScreen(
                                        sessionManager = sessionManager,
                                        syncRepository = syncRepository,
                                        monedaDao = database.monedaDao(),
                                        onNavigateBack = { navController.popBackStack() }
                                    )
                                }
                            }
                        }
                    }

                    if (showBusinessTeamDialog) {
                        BusinessTeamDialog(
                            businessViewModel = sharedBusinessViewModel,
                            onDismiss = { showBusinessTeamDialog = false }
                        )
                    }
                }
            }
        }
    }
}
}

@Composable
fun BusinessTeamDialog(
    businessViewModel: BusinessViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activeNombre by businessViewModel.activeNegocioNombre.collectAsState()
    val activeRol by businessViewModel.activeNegocioRol.collectAsState()
    val activeCodigo by businessViewModel.activeNegocioCodigo.collectAsState()
    val canManage by businessViewModel.canManageBusiness.collectAsState()
    val miembros by businessViewModel.miembros.collectAsState()
    val isLoading by businessViewModel.isLoadingMiembros.collectAsState()

    var showRegenerateConfirm by remember { mutableStateOf(false) }
    var memberToRemove by remember { mutableStateOf<MiembroDetalleRemote?>(null) }

    LaunchedEffect(Unit) {
        businessViewModel.cargarMiembros()
    }

    if (showRegenerateConfirm) {
        AlertDialog(
            onDismissRequest = { showRegenerateConfirm = false },
            icon = { Icon(Icons.Filled.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("¿Regenerar Código?") },
            text = { Text("El código anterior dejará de funcionar para nuevos ingresos. Los miembros actuales conservarán su acceso.") },
            confirmButton = {
                Button(onClick = {
                    showRegenerateConfirm = false
                    businessViewModel.regenerarCodigoInvitacion { nuevoCodigo ->
                        Toast.makeText(context, "Nuevo código: $nuevoCodigo", Toast.LENGTH_LONG).show()
                    }
                }) {
                    Text("Regenerar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRegenerateConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    memberToRemove?.let { miembro ->
        AlertDialog(
            onDismissRequest = { memberToRemove = null },
            icon = { Icon(Icons.Filled.PersonRemove, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("¿Expulsar Miembro?") },
            text = { Text("¿Estás seguro de que deseas retirar a '${miembro.perfil?.nombre_usuario ?: miembro.perfil?.correo ?: "este usuario"}' del negocio?") },
            confirmButton = {
                Button(
                    onClick = {
                        businessViewModel.eliminarMiembro(miembro) {
                            Toast.makeText(context, "Miembro retirado", Toast.LENGTH_SHORT).show()
                        }
                        memberToRemove = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Expulsar")
                }
            },
            dismissButton = {
                TextButton(onClick = { memberToRemove = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(activeNombre ?: "Mi Negocio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Rol: ${(activeRol ?: "MIEMBRO").uppercase()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Tarjeta de Código de Invitación
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Código de Invitación", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = activeCodigo ?: "---",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row {
                            IconButton(
                                onClick = {
                                    activeCodigo?.let { code ->
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clip = ClipData.newPlainText("Código de Invitación", code)
                                        clipboard.setPrimaryClip(clip)
                                        Toast.makeText(context, "Código copiado: $code", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copiar código", tint = MaterialTheme.colorScheme.primary)
                            }
                            if (canManage) {
                                IconButton(onClick = { showRegenerateConfirm = true }) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Regenerar código", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Integrantes del Equipo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))

                if (isLoading) {
                    Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                } else if (miembros.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                        Text("No se pudo cargar la lista de miembros", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        miembros.forEach { m ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = (m.perfil?.nombre_usuario?.take(1) ?: m.rol.take(1)).uppercase(),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = m.perfil?.nombre_usuario ?: "Usuario",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = m.perfil?.correo ?: "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = when (m.rol.uppercase()) {
                                        "PROPIETARIO" -> MaterialTheme.colorScheme.primaryContainer
                                        "ADMIN" -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                ) {
                                    Text(
                                        text = m.rol.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (canManage && m.rol.uppercase() != "PROPIETARIO") {
                                    IconButton(
                                        onClick = { memberToRemove = m },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.PersonRemove,
                                            contentDescription = "Expulsar",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}
