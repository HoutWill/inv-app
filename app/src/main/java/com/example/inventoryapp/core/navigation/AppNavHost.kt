package com.example.inventoryapp.core.navigation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.inventoryapp.data.local.entity.PurchaseOrderItemEntity
import com.example.inventoryapp.data.local.entity.SupplierEntity
import com.example.inventoryapp.data.local.entity.UserEntity
import com.example.inventoryapp.data.local.entity.UserRole
import com.example.inventoryapp.data.prefs.SessionStore
import com.example.inventoryapp.feature.auth.AuthViewModel
import com.example.inventoryapp.feature.auth.LoginScreen
import com.example.inventoryapp.feature.auth.OnboardingScreen
import com.example.inventoryapp.feature.auth.ResetPasswordScreen
import com.example.inventoryapp.feature.auth.SignUpScreen
import com.example.inventoryapp.feature.dashboard.InventoryDashboardScreen
import com.example.inventoryapp.feature.dashboard.InventoryViewModel
import com.example.inventoryapp.feature.supplier.SupplierOrdersScreen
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
    onToggleTheme: () -> Unit
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val sessionStore = remember { SessionStore(context) }
    val scope = rememberCoroutineScope()
    val currentUser by authViewModel.currentUser.collectAsState()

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
                    val target = if (user.role == UserRole.SUPPLIER) Routes.SUPPLIER_ORDERS else Routes.HOME
                    navController.navigate(target) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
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
                    val target = if (user.role == UserRole.SUPPLIER) Routes.SUPPLIER_ORDERS else Routes.HOME
                    navController.navigate(target) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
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
            val user = currentUser
            val userName = user?.fullName?.ifBlank { "User" } ?: "User"
            val userRole = if (user?.role == UserRole.SUPPLIER) {
                "Supplier"
            } else {
                "Middle Man"
            }

            InventoryDashboardScreen(
                viewModel = inventoryViewModel,
                currentUser = user,
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                userName = userName,
                userRole = userRole,
                onLogout = {
                    authViewModel.logout {
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(Routes.HOME) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(Routes.SUPPLIER_ORDERS) {
            val user = currentUser
            val allProducts by inventoryViewModel.allProducts.collectAsState()
            val scopedOrders by remember(user?.id.orEmpty()) {
                inventoryViewModel.observeOrdersForSupplierUser(user?.id.orEmpty())
            }.collectAsState(initial = emptyList())

            if (user == null) {
                // No session; return to login safely inside LaunchedEffect
                LaunchedEffect(Unit) {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.SUPPLIER_ORDERS) { inclusive = true }
                    }
                }
            } else {
                SupplierOrdersScreen(
                    user = user,
                    orders = scopedOrders,
                    products = allProducts,
                    isDarkTheme = isDarkTheme,
                    viewModel = inventoryViewModel,
                    onToggleTheme = onToggleTheme,
                    onConfirmOrder = { orderId, note ->
                        inventoryViewModel.confirmOrder(orderId, note)
                    },
                    onRejectOrder = { orderId, reason ->
                        inventoryViewModel.rejectOrder(orderId, reason)
                    },
                    onMarkDelivered = { orderId, tracking, carrier, eta, weight, note ->
                        inventoryViewModel.markOrderDelivered(orderId, tracking, carrier, eta, weight, note)
                    },
                    onUpdateOrder = { orderId, title, qty, price ->
                        inventoryViewModel.updateOrderDetails(orderId, title, qty, price)
                    },
                    onDeleteOrder = { orderId ->
                        inventoryViewModel.deleteOrder(orderId)
                    },
                    onAddProduct = { product ->
                        inventoryViewModel.addProduct(product)
                    },
                    onUpdateProduct = { product ->
                        inventoryViewModel.updateProduct(product)
                    },
                    onDeleteProduct = { product ->
                        inventoryViewModel.deleteProduct(product)
                    },
                    onLoadOrderDetails = { orderId ->
                        inventoryViewModel.getOrderWithItems(orderId)
                    },
                    onLogout = {
                        authViewModel.logout {
                            navController.navigate(Routes.LOGIN) {
                                popUpTo(Routes.SUPPLIER_ORDERS) { inclusive = true }
                            }
                        }
                    }
                )
            }
        }
    }
}
