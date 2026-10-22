package com.example.inventary

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.inventary.data.InventaryDatabase
import com.example.inventary.data.SessionManager
import com.example.inventary.ui.auth.AuthViewModel
import com.example.inventary.ui.auth.AuthViewModelFactory
import com.example.inventary.ui.auth.LoginScreen
import com.example.inventary.ui.auth.RegisterScreen
import com.example.inventary.ui.inventory.AddLoteScreen
import com.example.inventary.ui.inventory.AddProductScreen
import com.example.inventary.ui.inventory.InventoryScreen
import com.example.inventary.ui.inventory.InventoryViewModel
import com.example.inventary.ui.inventory.InventoryViewModelFactory
import com.example.inventary.ui.theme.InventaryTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        val database = InventaryDatabase.getDatabase(this)
        val sessionManager = SessionManager(this)
        val authFactory = AuthViewModelFactory(database.usuarioDao(), sessionManager)
        val inventoryFactory = InventoryViewModelFactory(database.productoDao(), database.loteDao(), database.usuarioDao(), sessionManager)

        setContent {
            InventaryTheme {
                val navController = rememberNavController()
                val loggedInUserId by sessionManager.loggedInUserId.collectAsState(initial = -1L) // -1L as loading state
                var initialStartDestination by rememberSaveable { mutableStateOf<String?>(null) }
                
                val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                val scope = rememberCoroutineScope()
                
                LaunchedEffect(loggedInUserId) {
                    if (loggedInUserId != -1L && initialStartDestination == null) {
                        initialStartDestination = if (loggedInUserId == null) "login" else "home"
                    }
                }
                
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                        if (initialStartDestination == null) {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        } else {
                            val currentBackStackEntry by navController.currentBackStackEntryAsState()
                            val currentRoute = currentBackStackEntry?.destination?.route
                            val showDrawer = currentRoute !in listOf("login", "register", null)
                            
                            ModalNavigationDrawer(
                                drawerState = drawerState,
                                gesturesEnabled = showDrawer,
                                drawerContent = {
                                    if (showDrawer) {
                                        ModalDrawerSheet {
                                            Spacer(Modifier.height(24.dp))
                                            Text(
                                                text = "Gestión de Inventario",
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                                style = MaterialTheme.typography.titleLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                            
                                            NavigationDrawerItem(
                                                icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                                                label = { Text("Home") },
                                                selected = currentRoute == "home",
                                                onClick = { 
                                                    scope.launch { drawerState.close() }
                                                    navController.navigate("home") {
                                                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                },
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                            NavigationDrawerItem(
                                                icon = { Icon(Icons.Filled.Inventory, contentDescription = null) },
                                                label = { Text("Productos") },
                                                selected = currentRoute == "inventory",
                                                onClick = { 
                                                    scope.launch { drawerState.close() }
                                                    navController.navigate("inventory") {
                                                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                },
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                            NavigationDrawerItem(
                                                icon = { Icon(Icons.Filled.AddBox, contentDescription = null) },
                                                label = { Text("Lotes") },
                                                selected = currentRoute == "lotes",
                                                onClick = { 
                                                    scope.launch { drawerState.close() }
                                                    navController.navigate("lotes") {
                                                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                },
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                            
                                            Spacer(modifier = Modifier.weight(1f))
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                            
                                            NavigationDrawerItem(
                                                icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
                                                label = { Text("Cerrar Sesión") },
                                                selected = false,
                                                onClick = { 
                                                    scope.launch { 
                                                        drawerState.close() 
                                                        sessionManager.clearSession()
                                                        navController.navigate("login") {
                                                            popUpTo(0) { inclusive = true }
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    } else {
                                        ModalDrawerSheet { } // Empty sheet when not authenticated to prevent crash
                                    }
                                }
                            ) {
                                NavHost(navController = navController, startDestination = initialStartDestination!!) {
                                    composable("login") {
                                        val authViewModel: AuthViewModel = viewModel(factory = authFactory)
                                        LoginScreen(
                                            viewModel = authViewModel,
                                            onNavigateToRegister = { navController.navigate("register") },
                                            onLoginSuccess = {
                                                navController.navigate("home") {
                                                    popUpTo("login") { inclusive = true }
                                                }
                                            }
                                        )
                                    }
                                    composable("register") {
                                        val authViewModel: AuthViewModel = viewModel(factory = authFactory)
                                        RegisterScreen(
                                            viewModel = authViewModel,
                                            onNavigateToLogin = { navController.popBackStack() },
                                            onRegisterSuccess = { /* Callback managed by RegisterScreen to pop back */ }
                                        )
                                    }
                                    composable("home") {
                                        val inventoryViewModel: InventoryViewModel = viewModel(factory = inventoryFactory)
                                        com.example.inventary.ui.inventory.HomeScreen(
                                            viewModel = inventoryViewModel,
                                            onOpenDrawer = { scope.launch { drawerState.open() } }
                                        )
                                    }
                                    composable("inventory") {
                                        val inventoryViewModel: InventoryViewModel = viewModel(factory = inventoryFactory)
                                        InventoryScreen(
                                            viewModel = inventoryViewModel,
                                            onNavigateToAddProduct = { navController.navigate("add_product") },
                                            onNavigateToProductDetail = { id -> navController.navigate("product_detail/$id") },
                                            onOpenDrawer = { scope.launch { drawerState.open() } }
                                        )
                                    }
                                    composable("lotes") {
                                        val inventoryViewModel: InventoryViewModel = viewModel(factory = inventoryFactory)
                                        com.example.inventary.ui.inventory.LotesScreen(
                                            viewModel = inventoryViewModel,
                                            onNavigateToAddLote = { navController.navigate("add_lote") },
                                            onNavigateToLoteDetail = { id -> navController.navigate("lote_detail/$id") },
                                            onOpenDrawer = { scope.launch { drawerState.open() } }
                                        )
                                    }
                                    composable(
                                        route = "product_detail/{id}",
                                        arguments = listOf(androidx.navigation.navArgument("id") { type = androidx.navigation.NavType.LongType })
                                    ) { backStackEntry ->
                                        val id = backStackEntry.arguments?.getLong("id") ?: return@composable
                                        val inventoryViewModel: InventoryViewModel = viewModel(factory = inventoryFactory)
                                        com.example.inventary.ui.inventory.ProductDetailScreen(
                                            viewModel = inventoryViewModel,
                                            productoId = id,
                                            onNavigateBack = { navController.popBackStack() },
                                            onNavigateToEdit = { editId -> navController.navigate("edit_product/$editId") }
                                        )
                                    }
                                    composable(
                                        route = "lote_detail/{id}",
                                        arguments = listOf(androidx.navigation.navArgument("id") { type = androidx.navigation.NavType.LongType })
                                    ) { backStackEntry ->
                                        val id = backStackEntry.arguments?.getLong("id") ?: return@composable
                                        val inventoryViewModel: InventoryViewModel = viewModel(factory = inventoryFactory)
                                        com.example.inventary.ui.inventory.LoteDetailScreen(
                                            viewModel = inventoryViewModel,
                                            loteId = id,
                                            onNavigateBack = { navController.popBackStack() },
                                            onNavigateToEdit = { editId -> navController.navigate("edit_lote/$editId") }
                                        )
                                    }
                                    composable("add_product") {
                                        val inventoryViewModel: InventoryViewModel = viewModel(factory = inventoryFactory)
                                        AddProductScreen(
                                            viewModel = inventoryViewModel,
                                            onNavigateBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable("add_lote") {
                                        val inventoryViewModel: InventoryViewModel = viewModel(factory = inventoryFactory)
                                        AddLoteScreen(
                                            viewModel = inventoryViewModel,
                                            onNavigateBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(
                                        route = "edit_product/{id}",
                                        arguments = listOf(androidx.navigation.navArgument("id") { type = androidx.navigation.NavType.LongType })
                                    ) { backStackEntry ->
                                        val id = backStackEntry.arguments?.getLong("id") ?: return@composable
                                        val inventoryViewModel: InventoryViewModel = viewModel(factory = inventoryFactory)
                                        com.example.inventary.ui.inventory.EditProductScreen(
                                            viewModel = inventoryViewModel,
                                            productoId = id,
                                            onNavigateBack = { navController.popBackStack() }
                                        )
                                    }
                                    composable(
                                        route = "edit_lote/{id}",
                                        arguments = listOf(androidx.navigation.navArgument("id") { type = androidx.navigation.NavType.LongType })
                                    ) { backStackEntry ->
                                        val id = backStackEntry.arguments?.getLong("id") ?: return@composable
                                        val inventoryViewModel: InventoryViewModel = viewModel(factory = inventoryFactory)
                                        com.example.inventary.ui.inventory.EditLoteScreen(
                                            viewModel = inventoryViewModel,
                                            loteId = id,
                                            onNavigateBack = { navController.popBackStack() }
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
