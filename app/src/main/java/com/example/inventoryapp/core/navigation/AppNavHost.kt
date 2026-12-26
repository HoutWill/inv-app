package com.example.inventoryapp.core.navigation

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.inventoryapp.data.local.entity.UserEntity
import com.example.inventoryapp.data.local.entity.UserRole
import com.example.inventoryapp.data.prefs.SessionStore
import com.example.inventoryapp.data.remote.LocalBackendClient
import com.example.inventoryapp.feature.auth.AuthViewModel
import com.example.inventoryapp.feature.auth.LoginScreen
import com.example.inventoryapp.feature.auth.OnboardingScreen
import com.example.inventoryapp.feature.auth.ResetPasswordScreen
import com.example.inventoryapp.feature.auth.SignUpScreen
import com.example.inventoryapp.feature.auth.SplashScreen
import com.example.inventoryapp.feature.dashboard.InventoryDashboardScreen
import com.example.inventoryapp.feature.dashboard.InventoryViewModel
import com.example.inventoryapp.feature.inventory.InventoryCatalogViewModel
import com.example.inventoryapp.feature.inventory.InventoryCatalogViewModelFactory
import com.example.inventoryapp.feature.orders.OrdersViewModel
import com.example.inventoryapp.feature.orders.OrdersViewModelFactory
import com.example.inventoryapp.feature.partner.PartnerViewModel
import com.example.inventoryapp.feature.partner.PartnerViewModelFactory
import com.example.inventoryapp.feature.pos.PosViewModel
import com.example.inventoryapp.feature.pos.PosViewModelFactory
import com.example.inventoryapp.feature.supplier.SupplierOrdersScreen
import com.example.inventoryapp.feature.supplier.SupplierViewModel
import com.example.inventoryapp.feature.supplier.SupplierViewModelFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object Routes {
    const val INTRO = "intro"
    const val LOGIN = "login"
    const val SIGN_UP = "sign_up"
    const val RESET_PASSWORD = "reset_password"
    const val HOME = "home"
    const val SUPPLIER_ORDERS = "supplier_orders"
}

@Composable
fun AppNavHost(
    startDestination: String,
    inventoryViewModel: InventoryViewModel,
    authViewModel: AuthViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    initialUser: UserEntity? = null
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val application = remember(context) { context.applicationContext as Application }
    val sessionStore = remember(context) { SessionStore(context) }
    val scope = rememberCoroutineScope()
    val currentUser by authViewModel.currentUser.collectAsState()
    var cachedUser by remember(initialUser) { mutableStateOf(initialUser) }
    LaunchedEffect(currentUser) {
        if (currentUser != null) cachedUser = currentUser
    }

    val inventoryCatalogViewModel: InventoryCatalogViewModel = viewModel(
        factory = remember(application) { InventoryCatalogViewModelFactory(application) }
    )
    val ordersViewModel: OrdersViewModel = viewModel(
        factory = remember(application) { OrdersViewModelFactory(application) }
    )
    val posViewModel: PosViewModel = viewModel(
        factory = remember(application) { PosViewModelFactory(application) }
    )
    val partnerViewModel: PartnerViewModel = viewModel(
        factory = remember(application) { PartnerViewModelFactory(application) }
    )
    val supplierViewModel: SupplierViewModel = viewModel(
        factory = remember(application) { SupplierViewModelFactory(application) }
    )

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.INTRO) {
            OnboardingScreen(
                onFinished = {
                    scope.launch { sessionStore.setHasSeenIntro() }
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.INTRO) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.LOGIN) {
            LoginScreen(
                viewModel = authViewModel,
                onLoginSuccess = { user ->
                    cachedUser = user
                    val target = if (user.role == UserRole.SUPPLIER) Routes.SUPPLIER_ORDERS else Routes.HOME
                    navController.navigate(target) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateToSignUp = {
                    navController.navigate(Routes.SIGN_UP)
                },
                onNavigateToResetPassword = {
                    navController.navigate(Routes.RESET_PASSWORD)
                }
            )
        }

        composable(Routes.SIGN_UP) {
            SignUpScreen(
                viewModel = authViewModel,
                onSignUpSuccess = { user ->
                    cachedUser = user
                    val target = if (user.role == UserRole.SUPPLIER) Routes.SUPPLIER_ORDERS else Routes.HOME
                    navController.navigate(target) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateToLogin = {
                    navController.popBackStack()
                },
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Routes.RESET_PASSWORD) {
            ResetPasswordScreen(
                viewModel = authViewModel,
                onResetSuccess = {
                    navController.popBackStack()
                },
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Routes.HOME) {
            val user = currentUser ?: cachedUser
            LaunchedEffect(user?.id) {
                val uid = user?.id.orEmpty()
                inventoryCatalogViewModel.bindOwner(uid)
                posViewModel.bindOwner(uid)
                ordersViewModel.bindMiddleman(uid)
            }
            val userName = user?.fullName?.ifBlank { "User" } ?: "User"
            val userRole = if (user?.role == UserRole.SUPPLIER) {
                "Supplier"
            } else {
                "Middleman"
            }

            InventoryDashboardScreen(
                viewModel = inventoryViewModel,
                inventoryCatalogViewModel = inventoryCatalogViewModel,
                ordersViewModel = ordersViewModel,
                posViewModel = posViewModel,
                partnerViewModel = partnerViewModel,
                currentUser = user,
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                userName = userName,
                userRole = userRole,
                onLogout = {
                    cachedUser = null
                    LocalBackendClient.saveToken(context, null)
                    inventoryCatalogViewModel.bindOwner("")
                    posViewModel.bindOwner("")
                    ordersViewModel.bindMiddleman("")
                    authViewModel.logout {
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            )
        }

        composable(Routes.SUPPLIER_ORDERS) {
            val user = currentUser ?: cachedUser?.takeIf { it.role == UserRole.SUPPLIER }
            LaunchedEffect(user?.id) {
                val uid = user?.id.orEmpty()
                inventoryCatalogViewModel.bindOwner(uid)
                supplierViewModel.bindSupplier(uid)
            }
            val allProducts by inventoryCatalogViewModel.allProducts.collectAsState()
            val scopedOrders by remember(user?.id.orEmpty(), ordersViewModel) {
                ordersViewModel.observeOrdersForSupplierUser(user?.id.orEmpty())
            }.collectAsState(initial = emptyList())

            if (user == null) {
                // Wait for DataStore session before redirecting so cold relaunch doesn't bounce logged-in users to Login
                SplashScreen()
                LaunchedEffect(Unit) {
                    val savedId = sessionStore.loggedInUserId.first()
                    if (savedId.isNullOrBlank()) {
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            } else {
                SupplierOrdersScreen(
                    user = user,
                    orders = scopedOrders,
                    products = allProducts,
                    isDarkTheme = isDarkTheme,
                    viewModel = inventoryViewModel,
                    supplierViewModel = supplierViewModel,
                    onToggleTheme = onToggleTheme,
                    onConfirmOrder = { orderId, note ->
                        supplierViewModel.confirmOrder(orderId, note)
                    },
                    onRejectOrder = { orderId, reason ->
                        supplierViewModel.rejectOrder(orderId, reason)
                    },
                    onMarkDelivered = { orderId, tracking, carrier, eta, weight, note ->
                        supplierViewModel.dispatchOrder(orderId, tracking, carrier, eta, weight, note)
                    },
                    onUpdateOrder = { orderId, title, qty, price ->
                        ordersViewModel.updateOrderDetails(orderId, title, qty, price)
                    },
                    onDeleteOrder = { orderId ->
                        ordersViewModel.deleteOrder(orderId)
                    },
                    onAddProduct = { product ->
                        supplierViewModel.addCatalogProduct(product)
                    },
                    onUpdateProduct = { product ->
                        supplierViewModel.updateCatalogProduct(product)
                    },
                    onDeleteProduct = { product ->
                        supplierViewModel.deleteCatalogProduct(product)
                    },
                    onLoadOrderDetails = { orderId ->
                        supplierViewModel.loadOrderDetails(orderId)
                    },
                    onLogout = {
                        cachedUser = null
                        LocalBackendClient.saveToken(context, null)
                        inventoryCatalogViewModel.bindOwner("")
                        supplierViewModel.bindSupplier("")
                        authViewModel.logout {
                            navController.navigate(Routes.LOGIN) {
                                popUpTo(0) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
        }
    }
}
