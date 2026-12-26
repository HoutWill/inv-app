package com.example.inventoryapp.feature.dashboard
import androidx.compose.ui.graphics.luminance
import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.inventoryapp.R
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.data.local.entity.PosPaymentMethod
import com.example.inventoryapp.data.local.entity.canRequestSupply
import com.example.inventoryapp.data.local.entity.isDirectSlot
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderItemEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderStatus
import com.example.inventoryapp.data.local.entity.StockTransactionEntity
import com.example.inventoryapp.data.local.entity.SupplierEntity
import com.example.inventoryapp.data.local.entity.UserEntity
import com.example.inventoryapp.data.local.entity.UserRole
import com.example.inventoryapp.data.remote.LocalBackendClient
import com.example.inventoryapp.data.remote.OnlineProductData
import com.example.inventoryapp.data.repository.OrderWithItems
import com.example.inventoryapp.feature.partner.ConnectPartnerBottomSheet
import com.example.inventoryapp.feature.partner.PartnerRequestsBottomSheet
import com.example.inventoryapp.feature.scanner.BarcodeScannerScreen
import com.example.inventoryapp.feature.supplier.NewPurchaseOrderDialog
import com.example.inventoryapp.feature.supplier.ReportSupplierIssueBottomSheet
import com.example.inventoryapp.core.util.AppCurrency
import com.example.inventoryapp.core.util.CurrencyFormatter
import com.example.inventoryapp.core.util.ProductImageHelper
import com.example.inventoryapp.core.util.ProductThumbnail
import java.text.NumberFormat
import com.example.inventoryapp.feature.supplier.SupplierAddEditDialog
import com.example.inventoryapp.feature.supplier.SuppliersManagementScreen
import com.example.inventoryapp.core.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.inventoryapp.feature.inventory.AddProductDialog
import com.example.inventoryapp.feature.inventory.AddProductDraft
import com.example.inventoryapp.feature.inventory.AvailableStockBottomSheet
import com.example.inventoryapp.feature.inventory.InventoryCatalogViewModel
import com.example.inventoryapp.feature.inventory.InventorySummaryScreen
import com.example.inventoryapp.feature.inventory.LowStockBottomSheet
import com.example.inventoryapp.feature.inventory.ProductDetailsBottomSheet
import com.example.inventoryapp.feature.inventory.StatisticsScreen
import com.example.inventoryapp.feature.inventory.StockAuditLogsScreen
import com.example.inventoryapp.feature.inventory.StockHistoryBottomSheet
import com.example.inventoryapp.feature.inventory.StockNotificationsDialog
import com.example.inventoryapp.feature.inventory.StockTransfersBottomSheet
import com.example.inventoryapp.feature.inventory.UpcomingItemsBottomSheet
import com.example.inventoryapp.feature.orders.MiddlemanTrackingScreen
import com.example.inventoryapp.feature.orders.MovementListScreen
import com.example.inventoryapp.feature.orders.OrdersViewModel
import com.example.inventoryapp.feature.orders.StockInDetailBottomSheet
import com.example.inventoryapp.feature.partner.PartnerViewModel
import com.example.inventoryapp.feature.pos.PosCheckoutBottomSheet
import com.example.inventoryapp.feature.pos.PosHoldCartBottomSheet
import com.example.inventoryapp.feature.pos.PosInvoiceReceiptBottomSheet
import com.example.inventoryapp.feature.pos.PosOrdersManagementBottomSheet
import com.example.inventoryapp.feature.pos.PosRegisterScreen
import com.example.inventoryapp.feature.pos.PosViewModel

enum class ScannerTarget {
    NONE,
    DASHBOARD_SCAN,
    ADD_PRODUCT_SKU,
    POS_SCAN
}

private val DASHBOARD_CATEGORY_LIST = listOf("All", "Seafood", "Meat", "Produce", "Dairy", "Beverages", "Pantry", "Snacks", "Other")
private val PO_TITLE_SUFFIX_REGEX = Regex("\\s+(Restock|Inbound|Batch)$", RegexOption.IGNORE_CASE)
private val SUPPLIER_SUFFIX_REGEX = Regex("\\s+(Supply|Supplier Co\\.|Supplier Co|Co\\.|Co|Ltd|Inc)$", RegexOption.IGNORE_CASE)
private val DASHBOARD_TIME_FORMAT = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("hh:mm a", Locale.US)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryDashboardScreen(
    viewModel: InventoryViewModel = viewModel(
        factory = InventoryViewModelFactory(LocalContext.current.applicationContext as Application)
    ),
    inventoryCatalogViewModel: InventoryCatalogViewModel? = null,
    ordersViewModel: OrdersViewModel? = null,
    posViewModel: PosViewModel? = null,
    partnerViewModel: PartnerViewModel? = null,
    currentUser: UserEntity? = null,
    isDarkTheme: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    onToggleTheme: () -> Unit = {},
    userName: String = "Account",
    userRole: String = "Middleman • Inventory HQ",
    onLogout: (() -> Unit)? = null,
    onSwitchToSupplier: (() -> Unit)? = null
) {
    val legacyUiState by viewModel.uiState.collectAsState()
    val catalogState = inventoryCatalogViewModel?.uiState?.collectAsState()?.value
    val ordersState = ordersViewModel?.uiState?.collectAsState()?.value
    val posState = posViewModel?.uiState?.collectAsState()?.value
    val partnerState = partnerViewModel?.uiState?.collectAsState()?.value

    // Merge focused feature ViewModel states over the legacy facade state for zero-break migration.
    val uiState = remember(legacyUiState, catalogState, ordersState, posState, partnerState) {
        var merged = legacyUiState
        if (catalogState != null) {
            merged = merged.copy(
                products = catalogState.products,
                filteredProducts = catalogState.filteredProducts,
                transactions = catalogState.transactions,
                suppliers = partnerState?.suppliers ?: catalogState.suppliers,
                searchQuery = catalogState.searchQuery,
                selectedCategory = catalogState.selectedCategory,
                selectedSubcategory = catalogState.selectedSubcategory,
                sortOption = catalogState.sortOption,
                scannedSku = catalogState.scannedSku,
                matchedProduct = catalogState.matchedProduct,
                onlineProduct = catalogState.onlineProduct,
                isFetchingOnline = catalogState.isFetchingOnline,
                totalSkus = catalogState.totalSkus,
                totalItemsCount = catalogState.totalItemsCount,
                totalInventoryValue = catalogState.totalInventoryValue,
                lowStockCount = catalogState.lowStockCount
            )
        } else if (partnerState != null) {
            merged = merged.copy(suppliers = partnerState.suppliers)
        }
        if (ordersState != null) {
            merged = merged.copy(orders = ordersState.orders)
        }
        if (posState != null) {
            merged = merged.copy(
                totalSalesToday = posState.totalSalesToday,
                selectedCurrency = posState.selectedCurrency,
                exchangeRateUsdToKhr = posState.exchangeRateUsdToKhr,
                paymentQrUri = posState.paymentQrUri,
                paymentQrLabel = posState.paymentQrLabel
            )
        }
        merged
    }

    val effectiveUser = remember(currentUser, userName, userRole) {
        currentUser ?: UserEntity(
            id = "local_user",
            fullName = userName.ifBlank { "User" },
            email = "",
            passwordHash = "",
            role = UserRole.OWNER,
            uniqueCode = "",
            phoneNumber = ""
        )
    }

    var localUser by remember(effectiveUser) { mutableStateOf(effectiveUser) }
    var isEditProfileOpen by remember { mutableStateOf(false) }

    LaunchedEffect(currentUser) {
        if (currentUser != null) {
            localUser = currentUser
        }
    }

    val legacyPartnerUiState by viewModel.partnerUiState.collectAsState()
    val partnerUiState = remember(partnerState, legacyPartnerUiState) {
        if (partnerState != null) {
            PartnerConnectionUiState(
                searchResult = partnerState.searchResult,
                isSearching = partnerState.isSearching,
                searchError = partnerState.searchError,
                isSubmitting = partnerState.isSubmitting,
                actionMessage = partnerState.actionMessage
            )
        } else {
            legacyPartnerUiState
        }
    }
    val incomingRequestsFlow = remember(effectiveUser.id, partnerViewModel) {
        partnerViewModel?.observeIncomingRequests(effectiveUser.id)
            ?: viewModel.observeIncomingRequests(effectiveUser.id)
    }
    val sentRequestsFlow = remember(effectiveUser.id, partnerViewModel) {
        partnerViewModel?.observeSentRequests(effectiveUser.id)
            ?: viewModel.observeSentRequests(effectiveUser.id)
    }
    val activeConnectionsFlow = remember(effectiveUser.id, partnerViewModel) {
        partnerViewModel?.observeActiveConnections(effectiveUser.id)
            ?: viewModel.observeActiveConnections(effectiveUser.id)
    }
    val pendingPartnerCountFlow = remember(effectiveUser.id, partnerViewModel) {
        partnerViewModel?.observePendingIncomingCount(effectiveUser.id)
            ?: viewModel.observePendingIncomingCount(effectiveUser.id)
    }
    val incomingPartnerRequests by incomingRequestsFlow.collectAsState(initial = emptyList())
    val sentPartnerRequests by sentRequestsFlow.collectAsState(initial = emptyList())
    val activePartnerConnections by activeConnectionsFlow.collectAsState(initial = emptyList())
    val pendingPartnerCount by pendingPartnerCountFlow.collectAsState(initial = 0)
    val allSupplierIssues by viewModel.supplierIssues.collectAsState()
    val supplierIssues = remember(allSupplierIssues, effectiveUser.id) {
        if (effectiveUser.id.isBlank()) emptyList()
        else allSupplierIssues.filter { it.middlemanId == effectiveUser.id }
    }

    // Focused feature ViewModel dispatch helpers (fall back cleanly to legacy InventoryViewModel)
    val adjustStockAction: (ProductEntity, Int, String, String?) -> Unit = { product, delta, type, note ->
        if (inventoryCatalogViewModel != null) {
            inventoryCatalogViewModel.adjustStock(product, delta, type, note)
        } else {
            viewModel.adjustStock(product, delta, type, note)
        }
    }
    val deleteProductAction: (ProductEntity) -> Unit = { product ->
        if (inventoryCatalogViewModel != null) {
            inventoryCatalogViewModel.deleteProduct(product)
        } else {
            viewModel.deleteProduct(product)
        }
    }
    val clearScannedSkuAction: () -> Unit = {
        if (inventoryCatalogViewModel != null) {
            inventoryCatalogViewModel.clearScannedSku()
        } else {
            viewModel.clearScannedSku()
        }
    }
    val importOnlineAction: (OnlineProductData) -> Unit = { online ->
        if (inventoryCatalogViewModel != null) {
            inventoryCatalogViewModel.importOnlineProduct(online)
        } else {
            viewModel.importOnlineProduct(online)
        }
    }
    val loadOrderWithItemsAction: suspend (String) -> OrderWithItems? = { orderId ->
        if (ordersViewModel != null) {
            ordersViewModel.getOrderWithItems(orderId)
        } else {
            viewModel.getOrderWithItems(orderId)
        }
    }
    val receiveOrderAction: (String, Boolean, (Boolean) -> Unit) -> Unit = { orderId, markPaid, onComplete ->
        if (ordersViewModel != null) {
            ordersViewModel.receiveOrder(orderId, markPaymentPaidOnReceive = markPaid) { result ->
                onComplete(result.isSuccess)
            }
        } else {
            viewModel.receiveOrder(orderId, markPaymentPaidOnReceive = markPaid, onComplete = onComplete)
        }
    }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by rememberSaveable { mutableIntStateOf(0) }
    var scannerTarget by remember { mutableStateOf(ScannerTarget.NONE) }
    var isAddProductOpen by remember { mutableStateOf(false) }
    var isNotificationsOpen by remember { mutableStateOf(false) }
    var isConnectPartnerOpen by remember { mutableStateOf(false) }
    var isPartnerRequestsOpen by remember { mutableStateOf(false) }
    var viewingProductDetails by remember { mutableStateOf<ProductEntity?>(null) }
    var pendingDeleteProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var addProductDraft by remember { mutableStateOf(AddProductDraft()) }
    var scannedNotFoundSku by remember { mutableStateOf<String?>(null) }
    var isLowStockSheetOpen by remember { mutableStateOf(false) }
    var isAvailableStockSheetOpen by remember { mutableStateOf(false) }
    var isUpcomingSheetOpen by remember { mutableStateOf(false) }
    var isStockHistorySheetOpen by remember { mutableStateOf(false) }
    var isStockTransfersSheetOpen by remember { mutableStateOf(false) }
    var viewingOrderWithItems by remember { mutableStateOf<OrderWithItems?>(null) }
    var showNewPoDialog by remember { mutableStateOf(false) }
    var showAddSupplierDialog by remember { mutableStateOf(false) }
    var selectedSupplierForPo by remember { mutableStateOf<SupplierEntity?>(null) }
    var selectedProductForPo by remember { mutableStateOf<ProductEntity?>(null) }
    var reportingIssueTarget by remember { mutableStateOf<Triple<String, String, OrderWithItems?>?>(null) }

    // POS State & Cart
    val posCart = remember { mutableStateMapOf<String, Int>() }
    var isPosCheckoutOpen by remember { mutableStateOf(false) }
    var isPosUnpaidTabsOpen by remember { mutableStateOf(false) }
    var posOrdersInitialTab by remember { mutableIntStateOf(0) }
    var isPosCartMinimized by remember { mutableStateOf(false) }
    var receiptOrderToShow by remember { mutableStateOf<com.example.inventoryapp.data.local.entity.SalesOrderEntity?>(null) }
    val legacyUnpaidOrders by viewModel.unpaidSalesOrders.collectAsState()
    val legacyUnpaidOrdersCount by viewModel.unpaidSalesOrdersCount.collectAsState()
    val legacyAllSalesOrders by viewModel.allSalesOrders.collectAsState()
    val legacyParkedCarts by viewModel.parkedCarts.collectAsState()
    val legacyParkedCartsCount by viewModel.parkedCartsCount.collectAsState()
    val unpaidOrders = posState?.unpaidOrders ?: legacyUnpaidOrders
    val unpaidOrdersCount = posState?.unpaidOrdersCount ?: legacyUnpaidOrdersCount
    val allSalesOrders = posState?.allOrders ?: legacyAllSalesOrders
    val parkedCarts = posState?.parkedCarts ?: legacyParkedCarts
    val parkedCartsCount = posState?.parkedCartsCount ?: legacyParkedCartsCount
    var isPosHoldCartOpen by remember { mutableStateOf(false) }

    val handleRequestSupply: (ProductEntity) -> Unit = { item ->
        val sup = uiState.suppliers.find { it.id == item.supplierId }
        selectedSupplierForPo = sup
        selectedProductForPo = item
        showNewPoDialog = true
    }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var drawerDestination by remember { mutableStateOf<DrawerDestination?>(null) }

    val activeTrackingCount = remember(uiState.orders) {
        uiState.orders.count {
            it.status == PurchaseOrderStatus.PENDING ||
            it.status == PurchaseOrderStatus.CONFIRMED ||
            it.status == PurchaseOrderStatus.DELIVERED
        }
    }

    InventoryNavigationDrawer(
        drawerState = drawerState,
        currentDestination = drawerDestination ?: when (activeTab) {
            0 -> DrawerDestination.DASHBOARD
            1 -> DrawerDestination.ITEMS
            2 -> DrawerDestination.STATISTICS
            else -> DrawerDestination.DASHBOARD
        },
        userName = localUser.fullName,
        userRole = userRole,
        onLogout = onLogout,
        onSwitchToSupplier = onSwitchToSupplier,
        onEditProfile = {
            scope.launch { drawerState.close() }
            isEditProfileOpen = true
        },
        onDestinationSelected = { dest ->
            scope.launch { drawerState.close() }
            when (dest) {
                DrawerDestination.DASHBOARD -> {
                    drawerDestination = null
                    activeTab = 0
                }
                DrawerDestination.ITEMS -> {
                    drawerDestination = null
                    activeTab = 1
                }
                DrawerDestination.STATISTICS -> {
                    drawerDestination = null
                    activeTab = 2
                }
                DrawerDestination.POS_ORDERS -> {
                    drawerDestination = null
                    activeTab = 3
                    posOrdersInitialTab = 1
                    isPosUnpaidTabsOpen = true
                }
                DrawerDestination.INVENTORY_SUMMARY -> {
                    drawerDestination = DrawerDestination.INVENTORY_SUMMARY
                }
                DrawerDestination.MOVEMENT_LIST -> {
                    drawerDestination = null
                    isStockTransfersSheetOpen = true
                }
                DrawerDestination.TRACKING -> {
                    drawerDestination = DrawerDestination.TRACKING
                }
                DrawerDestination.AUDIT_LOGS -> {
                    drawerDestination = null
                    isStockHistorySheetOpen = true
                }
                DrawerDestination.SUPPLIERS -> {
                    drawerDestination = DrawerDestination.SUPPLIERS
                }
                DrawerDestination.SETTINGS -> {
                    drawerDestination = DrawerDestination.SETTINGS
                }
            }
        },
        onCloseDrawer = { scope.launch { drawerState.close() } },
        isDarkTheme = isDarkTheme,
        onToggleTheme = onToggleTheme,
        totalSkus = uiState.totalSkus,
        activeTrackingCount = activeTrackingCount
    ) {
        // Scroll-aware visibility for Floating Bottom Navigation Bar & FAB (TopBar stays pinned to avoid Scaffold relayout jank)
        var isBarsVisible by remember { mutableStateOf(true) }
        val nestedScrollConnection = remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    // Scrolling down (finger moves upward): hide floating bottom bar & FAB
                    if (available.y < -12f) {
                        if (isBarsVisible) isBarsVisible = false
                    } else if (available.y > 12f) {
                        // Scrolling up (finger moves downward): reveal smoothly
                        if (!isBarsVisible) isBarsVisible = true
                    }
                    return Offset.Zero
                }
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (drawerDestination == null) {
                    InventoryTopBar(
                        totalSkus = uiState.totalSkus,
                        lowStockCount = uiState.lowStockCount,
                        isDarkTheme = isDarkTheme,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onToggleTheme = onToggleTheme,
                        onOpenNotifications = { isNotificationsOpen = true },
                        onAddProduct = null,
                        showTitleAndLogo = false,
                        customTitle = null,
                        showCurrencyPill = true,
                        pendingPartnerRequestsCount = pendingPartnerCount,
                        pendingOrdersCount = uiState.orders.count { it.status == PurchaseOrderStatus.PENDING },
                        onOpenPartnerNetwork = { isPartnerRequestsOpen = true },
                        currentCurrency = uiState.selectedCurrency,
                        onCurrencySelected = { currency ->
                            if (posViewModel != null) posViewModel.setSelectedCurrency(currency)
                            else viewModel.setSelectedCurrency(currency)
                        },
                        onToggleCurrency = {
                            if (posViewModel != null) {
                                val next = if (uiState.selectedCurrency == AppCurrency.USD) AppCurrency.KHR else AppCurrency.USD
                                posViewModel.setSelectedCurrency(next)
                            } else {
                                viewModel.toggleCurrency()
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            // System back button returns from full-screen drawer destination back to the dashboard
            BackHandler(enabled = drawerDestination != null) {
                drawerDestination = null
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(nestedScrollConnection)
                    .padding(
                        top = if (drawerDestination == null) innerPadding.calculateTopPadding() else 0.dp,
                        bottom = 0.dp
                    )
            ) {
                if (drawerDestination != null) {
                    when (drawerDestination) {
                        DrawerDestination.INVENTORY_SUMMARY -> {
                            InventorySummaryScreen(
                                products = uiState.products,
                                totalSkus = uiState.totalSkus,
                                totalItems = uiState.totalItemsCount,
                                totalValue = uiState.totalInventoryValue,
                                onBack = { drawerDestination = null },
                                onProductClick = { product -> viewingProductDetails = product },
                                currency = uiState.selectedCurrency,
                                exchangeRate = uiState.exchangeRateUsdToKhr,
                                isDarkTheme = isDarkTheme
                            )
                        }
                        DrawerDestination.MOVEMENT_LIST -> {
                            MovementListScreen(
                                stockTransactions = uiState.transactions,
                                products = uiState.products,
                                onLogMovement = { product, delta, type, note ->
                                    adjustStockAction(product, delta, type, note)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Logged $type for ${product.name} ($delta ${product.unit})")
                                    }
                                },
                                onBack = { drawerDestination = null },
                                onScanClicked = { scannerTarget = ScannerTarget.DASHBOARD_SCAN },
                                isDarkTheme = isDarkTheme
                            )
                        }
                        DrawerDestination.TRACKING -> {
                            MiddlemanTrackingScreen(
                                orders = uiState.orders,
                                onBack = { drawerDestination = null },
                                onScanClicked = { scannerTarget = ScannerTarget.DASHBOARD_SCAN },
                                onOrderClick = { orderId ->
                                    scope.launch {
                                        val loaded = loadOrderWithItemsAction(orderId)
                                        viewingOrderWithItems = loaded ?: uiState.orders.find { it.id == orderId }?.let { OrderWithItems(it, emptyList()) }
                                    }
                                },
                                onReceiveOrder = { orderId ->
                                    receiveOrderAction(orderId, false) { success ->
                                        if (success) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Shipment received & inventory stocked!")
                                            }
                                        }
                                    }
                                },
                                onReportIssue = { order ->
                                    scope.launch {
                                        val loaded = loadOrderWithItemsAction(order.id)
                                        reportingIssueTarget = Triple(
                                            order.supplierId,
                                            order.supplierName,
                                            loaded ?: OrderWithItems(order, emptyList())
                                        )
                                    }
                                },
                                onCancelOrder = { orderId ->
                                    val onCancelResult: (Result<Unit>) -> Unit = { result ->
                                        scope.launch {
                                            if (result.isSuccess) {
                                                snackbarHostState.showSnackbar("Purchase order cancelled")
                                            } else {
                                                snackbarHostState.showSnackbar(result.exceptionOrNull()?.message ?: "Could not cancel order")
                                            }
                                        }
                                    }
                                    if (ordersViewModel != null) ordersViewModel.cancelOrder(orderId, onCancelResult)
                                    else viewModel.cancelOrder(orderId, onCancelResult)
                                },
                                isDarkTheme = isDarkTheme,
                                currency = uiState.selectedCurrency,
                                exchangeRate = uiState.exchangeRateUsdToKhr
                            )
                        }
                        DrawerDestination.SUPPLIERS -> {
                            SuppliersManagementScreen(
                                suppliers = uiState.suppliers,
                                openOrdersMap = remember(uiState.orders) {
                                    uiState.orders
                                        .filter { it.status != PurchaseOrderStatus.RECEIVED && it.status != PurchaseOrderStatus.REJECTED && it.status != PurchaseOrderStatus.CANCELLED }
                                        .groupingBy { it.supplierId }
                                        .eachCount()
                                },
                                submittedReports = supplierIssues,
                                onBack = { drawerDestination = null },
                                onSaveSupplier = { supplier ->
                                    val onSaved: () -> Unit = {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Supplier '${supplier.name}' saved!")
                                        }
                                    }
                                    if (partnerViewModel != null) {
                                        partnerViewModel.saveSupplier(supplier) { if (it.isSuccess) onSaved() }
                                    } else {
                                        viewModel.saveSupplier(supplier) { onSaved() }
                                    }
                                },
                                onToggleSupplierActive = { id, active ->
                                    if (partnerViewModel != null) partnerViewModel.toggleSupplierActive(id, active)
                                    else viewModel.toggleSupplierActive(id, active)
                                },
                                onDeleteSupplier = { supplier ->
                                    val onDeleted: (Boolean) -> Unit = { success ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                if (success) "Deleted supplier '${supplier.name}'" else "Failed to delete supplier"
                                            )
                                        }
                                    }
                                    if (partnerViewModel != null) {
                                        partnerViewModel.deleteSupplier(supplier) { onDeleted(it.isSuccess) }
                                    } else {
                                        viewModel.deleteSupplier(supplier, onDeleted)
                                    }
                                },
                                onNewPurchaseOrder = { supplier ->
                                    selectedSupplierForPo = supplier
                                    showNewPoDialog = true
                                },
                                onReportIssue = { supplier ->
                                    reportingIssueTarget = Triple(supplier.id, supplier.name, null)
                                },
                                isDarkTheme = isDarkTheme,
                                onOpenConnectPartner = { isConnectPartnerOpen = true },
                                onClearAllSuppliers = {
                                    val onCleared: () -> Unit = {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("All supplier records cleared")
                                        }
                                    }
                                    if (partnerViewModel != null) {
                                        partnerViewModel.clearAllSuppliers { if (it.isSuccess) onCleared() }
                                    } else {
                                        viewModel.clearAllSuppliers { onCleared() }
                                    }
                                }
                            )
                        }
                        DrawerDestination.AUDIT_LOGS -> {
                            StockAuditLogsScreen(
                                transactions = uiState.transactions,
                                onBack = { drawerDestination = null },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        DrawerDestination.SETTINGS -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 2.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .statusBarsPadding()
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { drawerDestination = null },
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Back",
                                                tint = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Settings & Database",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                InventorySettingsScreen(
                                    totalSkus = uiState.totalSkus,
                                    totalItems = uiState.totalItemsCount,
                                    selectedCurrency = uiState.selectedCurrency,
                                    exchangeRate = uiState.exchangeRateUsdToKhr,
                                    onSelectCurrency = { currency ->
                                        if (posViewModel != null) posViewModel.setSelectedCurrency(currency)
                                        else viewModel.setSelectedCurrency(currency)
                                    },
                                    onSaveExchangeRate = { rate ->
                                        if (posViewModel != null) posViewModel.setExchangeRate(rate)
                                        else viewModel.setExchangeRate(rate)
                                    },
                                    paywayMerchantId = uiState.paywayMerchantId,
                                    paywayApiKey = uiState.paywayApiKey,
                                    paywayIsSandbox = uiState.paywayIsSandbox,
                                    paymentQrUri = uiState.paymentQrUri,
                                    paymentQrLabel = uiState.paymentQrLabel,
                                    onSavePaymentQr = { uri, label ->
                                        if (posViewModel != null) posViewModel.setPaymentQr(uri, label)
                                        else viewModel.setPaymentQr(uri, label)
                                    },
                                    onSavePaywayConfig = { mId, key, sandbox ->
                                        viewModel.setPaywayConfig(mId, key, sandbox)
                                    },
                                    currentUser = effectiveUser,
                                    suppliers = uiState.suppliers,
                                    products = uiState.products,
                                    orders = uiState.orders,
                                    isDarkTheme = isDarkTheme,
                                    onClearAllData = { viewModel.clearAllData() }
                                )
                            }
                        }
                        else -> {}
                    }
                } else {
                    // Instant tab switch (avoids composing two full screens concurrently during slide animation on low-end CPUs)
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (activeTab) {
                        0 -> {
                            // TAB 0: Executive Dashboard Overview
                            DashboardOverviewTab(
                                uiState = uiState,
                                isDarkTheme = isDarkTheme,
                                onScanClicked = { scannerTarget = if (activeTab == 3) ScannerTarget.POS_SCAN else ScannerTarget.DASHBOARD_SCAN },
                                onAddProductClicked = {
                                    addProductDraft = AddProductDraft()
                                    isAddProductOpen = true
                                },
                                onAddSupplier = { showAddSupplierDialog = true },
                                onRestockSupplier = { supplier ->
                                    selectedSupplierForPo = supplier
                                    showNewPoDialog = true
                                },
                                onViewAllSuppliers = {
                                    drawerDestination = DrawerDestination.SUPPLIERS
                                },
                                onNavigateToItems = { activeTab = 1 },
                                onNavigateToLowStock = {
                                    isLowStockSheetOpen = true
                                },
                                onNavigateToMoveSummary = {
                                    isStockTransfersSheetOpen = true
                                },
                                onNavigateToUpcoming = {
                                    isUpcomingSheetOpen = true
                                },
                                onNavigateToQtyChanges = {
                                    isAvailableStockSheetOpen = true
                                },
                                onProductClick = { product -> viewingProductDetails = product },
                                onQuantityChange = { item, delta ->
                                    val type = if (delta > 0) "STOCK_IN" else "STOCK_OUT"
                                    adjustStockAction(item, delta, type, "Dashboard quick adjustment")
                                },
                                onClearScannedSku = clearScannedSkuAction,
                                onImportOnlineProduct = { onlineData ->
                                    importOnlineAction(onlineData)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Auto-imported '${onlineData.name}' with +10 stock!")
                                    }
                                },
                                onRegisterNewProduct = { sku, onlineData ->
                                    addProductDraft = if (onlineData != null) {
                                        AddProductDraft(
                                            sku = onlineData.sku,
                                            name = onlineData.name,
                                            brand = onlineData.brand,
                                            category = onlineData.category,
                                            unit = onlineData.unit,
                                            sellingPrice = String.format(Locale.US, "%.2f", onlineData.suggestedPrice),
                                            costPrice = String.format(Locale.US, "%.2f", onlineData.suggestedPrice * 0.6)
                                        )
                                    } else {
                                        AddProductDraft(sku = sku)
                                    }
                                    isAddProductOpen = true
                                },
                                onOrderClick = { orderId ->
                                    scope.launch {
                                        val loaded = loadOrderWithItemsAction(orderId)
                                        viewingOrderWithItems = loaded ?: uiState.orders.find { it.id == orderId }?.let { OrderWithItems(it, emptyList()) }
                                    }
                                },
                                onActivityClick = { activity ->
                                    if (activity.orderId != null) {
                                        scope.launch {
                                            val loaded = loadOrderWithItemsAction(activity.orderId)
                                            viewingOrderWithItems = loaded
                                                ?: uiState.orders.find { it.id == activity.orderId }?.let { OrderWithItems(it, emptyList()) }
                                        }
                                    }
                                    // Non-order stock activities have no purchase order detail to show.
                                },
                                // Only the supplier confirms an order; the middleman receives stock in on delivery.
                                onConfirmOrder = {},
                                onReceiveOrder = { orderId ->
                                    receiveOrderAction(orderId, false) { success ->
                                        if (success) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Shipment received & inventory stocked successfully!")
                                            }
                                        }
                                    }
                                },
                                onRequestSupply = handleRequestSupply
                            )
                        }
                        1 -> {
                            // TAB 1: Dedicated Items & Catalog Screen
                            InventoryItemsCatalogTab(
                                uiState = uiState,
                                categoryList = DASHBOARD_CATEGORY_LIST,
                                isDarkTheme = isDarkTheme,
                                onSearchChanged = { q ->
                                    if (inventoryCatalogViewModel != null) inventoryCatalogViewModel.onSearchQueryChanged(q)
                                    else viewModel.onSearchQueryChanged(q)
                                },
                                onCategorySelected = { cat ->
                                    if (inventoryCatalogViewModel != null) inventoryCatalogViewModel.onCategorySelected(cat)
                                    else viewModel.onCategorySelected(cat)
                                },
                                onSubcategorySelected = { sub ->
                                    if (inventoryCatalogViewModel != null) inventoryCatalogViewModel.onSubcategorySelected(sub)
                                    else viewModel.onSubcategorySelected(sub)
                                },
                                onSortChanged = { sort ->
                                    if (inventoryCatalogViewModel != null) inventoryCatalogViewModel.onSortOptionChanged(sort)
                                    else viewModel.onSortOptionChanged(sort)
                                },
                                onScanClicked = { scannerTarget = if (activeTab == 3) ScannerTarget.POS_SCAN else ScannerTarget.DASHBOARD_SCAN },
                                onAddProductClicked = {
                                    addProductDraft = AddProductDraft(sku = uiState.searchQuery)
                                    isAddProductOpen = true
                                },
                                onProductClick = { product -> viewingProductDetails = product },
                                onQuantityChange = { item, delta ->
                                    val type = if (delta > 0) "STOCK_IN" else "STOCK_OUT"
                                    adjustStockAction(item, delta, type, "Catalog stock adjustment")
                                },
                                onDeleteProduct = { item ->
                                    pendingDeleteProduct = item
                                },
                                onClearScannedSku = clearScannedSkuAction,
                                onImportOnlineProduct = { onlineData ->
                                    importOnlineAction(onlineData)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Auto-imported '${onlineData.name}' with +10 stock!")
                                    }
                                },
                                onRegisterNewProduct = { sku, onlineData ->
                                    addProductDraft = if (onlineData != null) {
                                        AddProductDraft(
                                            sku = onlineData.sku,
                                            name = onlineData.name,
                                            brand = onlineData.brand,
                                            category = onlineData.category,
                                            unit = onlineData.unit,
                                            sellingPrice = String.format(Locale.US, "%.2f", onlineData.suggestedPrice),
                                            costPrice = String.format(Locale.US, "%.2f", onlineData.suggestedPrice * 0.6)
                                        )
                                    } else {
                                        AddProductDraft(sku = sku)
                                    }
                                    isAddProductOpen = true
                                },
                                onRequestSupply = handleRequestSupply
                            )
                        }
                        2 -> {
                            // TAB 2: Authentic Statistics Screen (Behance Slide 6/7)
                            StatisticsScreen(
                                totalSkus = uiState.totalSkus,
                                totalItems = uiState.totalItemsCount,
                                totalValue = uiState.totalInventoryValue,
                                lowStockCount = uiState.lowStockCount,
                                outOfStockCount = uiState.products.count { it.quantity <= 0 },
                                products = uiState.products,
                                transactions = uiState.transactions,
                                isDarkTheme = isDarkTheme,
                                modifier = Modifier.padding(bottom = 88.dp)
                            )
                        }
                        3 -> {
                            // TAB 3: POS Register Screen (with My Stock, Cart, Pay Later)
                            PosRegisterScreen(
                                products = uiState.products,
                                unpaidTabsCount = unpaidOrdersCount,
                                parkedCartsCount = parkedCartsCount,
                                salesHistoryCount = allSalesOrders.size,
                                cart = posCart,
                                onUpdateCartQuantity = { product, newQty ->
                                    if (newQty <= 0) {
                                        posCart.remove(product.id)
                                    } else {
                                        posCart[product.id] = newQty
                                    }
                                    if (posCart.isEmpty()) {
                                        isPosCartMinimized = false
                                    }
                                },
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onOpenUnpaidTabs = {
                                    posOrdersInitialTab = 0
                                    isPosUnpaidTabsOpen = true
                                },
                                onOpenSalesHistory = {
                                    posOrdersInitialTab = 1
                                    isPosUnpaidTabsOpen = true
                                },
                                onOpenScanner = { scannerTarget = ScannerTarget.POS_SCAN },
                                onOpenCheckout = {
                                    isUpcomingSheetOpen = false
                                    isLowStockSheetOpen = false
                                    isStockTransfersSheetOpen = false
                                    isStockHistorySheetOpen = false
                                    isNotificationsOpen = false
                                    isPosUnpaidTabsOpen = false
                                    viewingProductDetails = null
                                    isPosCheckoutOpen = true
                                },
                                onHoldCart = { isPosHoldCartOpen = true },
                                onOpenPartnerNetwork = { isPartnerRequestsOpen = true },
                                isDarkTheme = isDarkTheme,
                                isCartMinimized = isPosCartMinimized,
                                isBottomBarVisible = isBarsVisible && !isPosCheckoutOpen,
                                onToggleCartMinimized = { isPosCartMinimized = !isPosCartMinimized },
                                currency = uiState.selectedCurrency,
                                exchangeRate = uiState.exchangeRateUsdToKhr,
                                showSubHeader = false,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // Draw-phase progress for floating Bottom Bar & FAB (skips Composition & Layout during scroll hide/show)
                val barVisibilityProgress by animateFloatAsState(
                    targetValue = if (isBarsVisible) 1f else 0f,
                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                    label = "DashboardBarsVisibility"
                )
                val cartTotalCount by remember { derivedStateOf { posCart.values.sum() } }

                // Floating Action Button (+ Add) positioned at bottom-right above the bottom navigation bar
                // Only visible on Items / Catalog tab (activeTab == 1); removed from Home page (activeTab == 0)
                if (drawerDestination == null && activeTab == 1) {
                    FloatingActionButton(
                        onClick = {
                            if (isBarsVisible) {
                                addProductDraft = AddProductDraft(sku = uiState.searchQuery)
                                isAddProductOpen = true
                            }
                        },
                        containerColor = AppPrimary,
                        contentColor = Color.White,
                        shape = CircleShape,
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(end = 20.dp, bottom = 96.dp)
                            .graphicsLayer {
                                val p = barVisibilityProgress
                                alpha = p
                                scaleX = 0.85f + 0.15f * p
                                scaleY = 0.85f + 0.15f * p
                                translationY = (1f - p) * (size.height * 2.5f)
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Product",
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                // Floating Bottom Navigation Bar (draw-phase slide on scroll down, zero recomposition)
                if (drawerDestination == null && !isPosCheckoutOpen) {
                    InventoryBottomBar(
                        selectedTab = activeTab,
                        onTabSelected = { tab ->
                            if (tab == 3 && activeTab == 3 && posCart.isNotEmpty() && isPosCartMinimized) {
                                isPosCartMinimized = false
                            } else {
                                drawerDestination = null
                                isUpcomingSheetOpen = false
                                isLowStockSheetOpen = false
                                isStockTransfersSheetOpen = false
                                isStockHistorySheetOpen = false
                                isNotificationsOpen = false
                                isPosCheckoutOpen = false
                                isPosUnpaidTabsOpen = false
                                viewingProductDetails = null
                                activeTab = tab
                                if (tab == 3 && posCart.isNotEmpty()) {
                                    isPosCartMinimized = false
                                }
                                isBarsVisible = true
                            }
                        },
                        onScanClicked = { scannerTarget = if (activeTab == 3) ScannerTarget.POS_SCAN else ScannerTarget.DASHBOARD_SCAN },
                        totalItemCount = uiState.totalSkus,
                        cartItemCount = cartTotalCount,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
                            .fillMaxWidth()
                            .graphicsLayer {
                                val p = barVisibilityProgress
                                alpha = p
                                translationY = (1f - p) * size.height
                            }
                    )
                }
            }

            // Fullscreen Camera Barcode Scanner
            if (scannerTarget != ScannerTarget.NONE) {
                BarcodeScannerScreen(
                    onBarcodeScanned = { scannedSku ->
                        when (scannerTarget) {
                            ScannerTarget.DASHBOARD_SCAN -> {
                                val cleanSku = scannedSku.trim()
                                val cleanWithoutHash = cleanSku.removePrefix("#").trim()
                                val cleanNoZeros = cleanWithoutHash.trimStart('0')
                                val scannedDigits = cleanWithoutHash.filter { it.isDigit() }
                                scannerTarget = ScannerTarget.NONE

                                // 1. Match against Supplier Orders (PO Number, Tracking/Waybill Number, or Order ID)
                                val matchedOrder = uiState.orders.find { order ->
                                    val poClean = order.orderNumber.trim().removePrefix("#")
                                    val orderDigits = order.orderNumber.filter { it.isDigit() }
                                    poClean.equals(cleanWithoutHash, ignoreCase = true) ||
                                    order.orderNumber.contains(cleanWithoutHash, ignoreCase = true) ||
                                    cleanWithoutHash.contains(poClean, ignoreCase = true) ||
                                    (scannedDigits.length >= 3 && orderDigits.endsWith(scannedDigits)) ||
                                    (scannedDigits.length >= 3 && order.orderNumber.contains(scannedDigits)) ||
                                    (order.trackingNumber.isNotBlank() && (order.trackingNumber.contains(cleanSku, ignoreCase = true) || cleanSku.contains(order.trackingNumber, ignoreCase = true))) ||
                                    order.id.equals(cleanSku, ignoreCase = true)
                                }

                                if (matchedOrder != null) {
                                    scope.launch {
                                        val loaded = loadOrderWithItemsAction(matchedOrder.id)
                                        viewingOrderWithItems = loaded ?: OrderWithItems(matchedOrder, emptyList())
                                        snackbarHostState.showSnackbar("Matched Supplier Order: ${matchedOrder.orderNumber}")
                                    }
                                } else {
                                    // 2. Match against Inventory / Supplier Catalog Products
                                    if (inventoryCatalogViewModel != null) inventoryCatalogViewModel.onSkuScanned(scannedSku)
                                else viewModel.onSkuScanned(scannedSku)
                                    val exactMatch = uiState.products.find { it.sku.trim().equals(cleanSku, ignoreCase = true) }
                                    val matchedProd = exactMatch ?: uiState.products.find { prod ->
                                        val prodSku = prod.sku.trim().removePrefix("#")
                                        prodSku.equals(cleanWithoutHash, ignoreCase = true) ||
                                        (cleanNoZeros.isNotBlank() && prodSku.trimStart('0').equals(cleanNoZeros, ignoreCase = true)) ||
                                        (cleanNoZeros.isNotBlank() && prod.sku.trim().trimStart('0').equals(cleanNoZeros, ignoreCase = true)) ||
                                        prod.sku.contains(cleanWithoutHash, ignoreCase = true)
                                    }

                                    if (matchedProd != null) {
                                        viewingProductDetails = matchedProd
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Found '${matchedProd.name}' (${matchedProd.quantity} ${matchedProd.unit})")
                                        }
                                    } else {
                                        scannedNotFoundSku = cleanSku
                                    }
                                }
                            }
                            ScannerTarget.ADD_PRODUCT_SKU -> {
                                addProductDraft = addProductDraft.copy(sku = scannedSku, name = "")
                                isAddProductOpen = true
                                scannerTarget = ScannerTarget.NONE
                            }
                            ScannerTarget.POS_SCAN -> {
                                val cleanSku = scannedSku.trim()
                                val cleanWithoutHash = cleanSku.removePrefix("#").trim()
                                val cleanNoZeros = cleanWithoutHash.trimStart('0')
                                scannerTarget = ScannerTarget.NONE

                                val exactMatch = uiState.products.find { it.sku.trim().equals(cleanSku, ignoreCase = true) }
                                val matchedProd = exactMatch ?: uiState.products.find { prod ->
                                    val prodSku = prod.sku.trim().removePrefix("#")
                                    prodSku.equals(cleanWithoutHash, ignoreCase = true) ||
                                    (cleanNoZeros.isNotBlank() && prodSku.trimStart('0').equals(cleanNoZeros, ignoreCase = true)) ||
                                    (cleanNoZeros.isNotBlank() && prod.sku.trim().trimStart('0').equals(cleanNoZeros, ignoreCase = true)) ||
                                    prod.sku.contains(cleanWithoutHash, ignoreCase = true)
                                }

                                if (matchedProd != null) {
                                    val currentQty = posCart[matchedProd.id] ?: 0
                                    posCart[matchedProd.id] = currentQty + 1
                                    isPosCartMinimized = false
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Added '${matchedProd.name}' to cart (${currentQty + 1} ${matchedProd.unit})")
                                    }
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Product #$cleanSku not found in inventory")
                                    }
                                }
                            }
                            else -> {
                                scannerTarget = ScannerTarget.NONE
                            }
                        }
                    },
                    onClose = {
                        if (scannerTarget == ScannerTarget.ADD_PRODUCT_SKU) {
                            isAddProductOpen = true
                        }
                        scannerTarget = ScannerTarget.NONE
                    }
                )
            }

            // Add Product Dialog
            if (isAddProductOpen) {
                AddProductDialog(
                    initialDraft = addProductDraft,
                    suppliers = uiState.suppliers.filter { it.isActive },
                    existingSkus = uiState.products.map { it.sku }.toSet(),
                    isDarkTheme = isDarkTheme,
                    onDismiss = { isAddProductOpen = false },
                    onRequestScanSku = { draft ->
                        addProductDraft = draft
                        isAddProductOpen = false
                        scannerTarget = ScannerTarget.ADD_PRODUCT_SKU
                    },
                    onProductAdded = { newProduct ->
                        val onAdded: (Boolean, String?) -> Unit = { success, errMsg ->
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (success) "Product '${newProduct.name}' added to inventory!"
                                    else (errMsg ?: "Could not add product")
                                )
                            }
                        }
                        if (inventoryCatalogViewModel != null) inventoryCatalogViewModel.addProduct(newProduct, onAdded)
                        else viewModel.addProduct(newProduct, onAdded)
                        isAddProductOpen = false
                        activeTab = 0 // Stay on Home tab
                    }
                )
            }

            // Product Not Found Dialog (prompts user to add the scanned item if not in database)
            scannedNotFoundSku?.let { missingSku ->
                val onlineInfo = if (uiState.onlineProduct?.sku == missingSku) uiState.onlineProduct else null
                ProductNotFoundDialog(
                    scannedSku = missingSku,
                    onlineProduct = onlineInfo,
                    isFetchingOnline = uiState.isFetchingOnline,
                    onDismiss = {
                        scannedNotFoundSku = null
                        clearScannedSkuAction()
                    },
                    onAddProduct = {
                        val draft = if (onlineInfo != null) {
                            AddProductDraft(
                                sku = onlineInfo.sku,
                                name = onlineInfo.name,
                                brand = onlineInfo.brand,
                                category = onlineInfo.category,
                                unit = onlineInfo.unit,
                                sellingPrice = String.format(Locale.US, "%.2f", onlineInfo.suggestedPrice),
                                costPrice = String.format(Locale.US, "%.2f", onlineInfo.suggestedPrice * 0.6)
                            )
                        } else {
                            AddProductDraft(sku = missingSku)
                        }
                        scannedNotFoundSku = null
                        addProductDraft = draft
                        isAddProductOpen = true
                    },
                    onAutoImport = { online ->
                        importOnlineAction(online)
                        scannedNotFoundSku = null
                        activeTab = 0 // Stay on Home tab
                        scope.launch {
                            snackbarHostState.showSnackbar("Auto-imported '${online.name}' with +10 stock!")
                        }
                    }
                )
            }

            // POS Checkout Bottom Sheet (ABA PayWay 2.11 + Pay Later)
            if (isPosCheckoutOpen) {
                val productsById = remember(uiState.products) { uiState.products.associateBy { it.id } }
                val totalAmountUsd = posCart.entries.sumOf { (prodId, qty) ->
                    (productsById[prodId]?.sellingPrice ?: 0.0) * qty
                }
                val totalItemCount = posCart.values.sum()
                val itemsSummary = posCart.entries.joinToString(", ") { (prodId, qty) ->
                    "${qty}x ${productsById[prodId]?.name ?: "Item"}"
                }

                val cartItemsList = posCart.mapNotNull { (prodId, qty) ->
                    productsById[prodId]?.let { it to qty }
                }

                PosCheckoutBottomSheet(
                    totalAmountUsd = totalAmountUsd,
                    itemCount = totalItemCount,
                    cartItems = cartItemsList,
                    onUpdateQuantity = { product, newQty ->
                        if (newQty <= 0) {
                            posCart.remove(product.id)
                        } else {
                            posCart[product.id] = newQty
                        }
                    },
                    itemsSummary = itemsSummary,
                    currency = uiState.selectedCurrency,
                    exchangeRate = uiState.exchangeRateUsdToKhr,
                    paywayMerchantId = uiState.paywayMerchantId,
                    paywayApiKey = uiState.paywayApiKey,
                    paywayIsSandbox = uiState.paywayIsSandbox,
                    paymentQrUri = uiState.paymentQrUri,
                    paymentQrLabel = uiState.paymentQrLabel,
                    onDismiss = { isPosCheckoutOpen = false },
                    onConfirmSale = { paymentMethod, customerName, customerPhone, dueDate, note, subtotalUsd, discountType, discountValue, discountAmountUsd, taxRate, taxAmountUsd, splitDetails, itemDiscounts ->
                        val itemsToSell = posCart.mapNotNull { (prodId, qty) ->
                            uiState.products.find { it.id == prodId }?.let { it to qty }
                        }
                        val onSaleSuccess: (com.example.inventoryapp.data.local.entity.SalesOrderEntity) -> Unit = { order ->
                            posCart.clear()
                            isPosCartMinimized = false
                            isPosCheckoutOpen = false
                            receiptOrderToShow = order
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    when (paymentMethod) {
                                        PosPaymentMethod.COD -> "Recorded COD Tab for ${order.customerName} (Invoice #${order.invoiceNumber})"
                                        PosPaymentMethod.SPLIT -> "Split sale completed: Invoice #${order.invoiceNumber}"
                                        else -> "Sale completed: Invoice #${order.invoiceNumber}"
                                    }
                                )
                            }
                        }
                        if (posViewModel != null) {
                            posViewModel.processPosSale(
                                items = itemsToSell,
                                paymentMethod = paymentMethod,
                                customerName = customerName,
                                customerPhone = customerPhone,
                                dueDate = dueDate,
                                note = note,
                                subtotalUsd = subtotalUsd,
                                discountType = discountType,
                                discountValue = discountValue,
                                discountAmountUsd = discountAmountUsd,
                                taxRate = taxRate,
                                taxAmountUsd = taxAmountUsd,
                                splitDetails = splitDetails,
                                itemDiscounts = itemDiscounts,
                                onError = { err -> scope.launch { snackbarHostState.showSnackbar(err) } },
                                onSuccess = onSaleSuccess
                            )
                        } else {
                            viewModel.processPosSale(
                                items = itemsToSell,
                                paymentMethod = paymentMethod,
                                customerName = customerName,
                                customerPhone = customerPhone,
                                dueDate = dueDate,
                                note = note,
                                subtotalUsd = subtotalUsd,
                                discountType = discountType,
                                discountValue = discountValue,
                                discountAmountUsd = discountAmountUsd,
                                taxRate = taxRate,
                                taxAmountUsd = taxAmountUsd,
                                splitDetails = splitDetails,
                                itemDiscounts = itemDiscounts,
                                onSuccess = onSaleSuccess
                            )
                        }
                    }
                )
            }

            // Post-Sale Invoice & Digital Receipt Modal Bottom Sheet
            if (receiptOrderToShow != null) {
                PosInvoiceReceiptBottomSheet(
                    order = receiptOrderToShow!!,
                    currency = uiState.selectedCurrency,
                    exchangeRate = uiState.exchangeRateUsdToKhr,
                    onViewHistory = {
                        receiptOrderToShow = null
                        posOrdersInitialTab = 1
                        isPosUnpaidTabsOpen = true
                    },
                    onDismiss = { receiptOrderToShow = null }
                )
            }

            // POS Orders Management (Unpaid Debt Tabs, Sales History with Refund/Issue/Void/Restock, and Parked Carts)
            if (isPosUnpaidTabsOpen) {
                PosOrdersManagementBottomSheet(
                    unpaidOrders = unpaidOrders,
                    allOrders = allSalesOrders,
                    parkedCarts = parkedCarts,
                    exchangeRate = uiState.exchangeRateUsdToKhr,
                    currency = uiState.selectedCurrency,
                    initialTab = posOrdersInitialTab,
                    isDarkTheme = isDarkTheme,
                    onDismiss = { isPosUnpaidTabsOpen = false },
                    onSettleOrder = { orderId, method ->
                        val onSettled: () -> Unit = {
                            scope.launch {
                                snackbarHostState.showSnackbar("Customer tab settled and marked PAID!")
                            }
                        }
                        if (posViewModel != null) posViewModel.settleUnpaidTab(orderId, method, onSettled)
                        else viewModel.settleSalesOrder(orderId, method, onSettled)
                    },
                    onVoidOrder = { orderId, reason ->
                        val onVoided: () -> Unit = {
                            scope.launch {
                                snackbarHostState.showSnackbar("Sale voided and inventory automatically restocked!")
                            }
                        }
                        if (posViewModel != null) posViewModel.voidSalesOrder(orderId, reason, onVoided)
                        else viewModel.voidSalesOrder(orderId, reason, onVoided)
                    },
                    onProcessRefund = { orderId, returnedItems, issueType, conditionAnswer, reason, restockItems, refundMethod, proofImageUri, onUpdated ->
                        val onRefunded: (com.example.inventoryapp.data.local.entity.SalesOrderEntity) -> Unit = { updatedOrder ->
                            onUpdated(updatedOrder)
                            scope.launch {
                                snackbarHostState.showSnackbar("Refund & issue proof recorded for #${updatedOrder.invoiceNumber}")
                            }
                        }
                        if (posViewModel != null) {
                            posViewModel.processPosRefund(
                                orderId = orderId,
                                returnedItems = returnedItems,
                                issueType = issueType,
                                conditionAnswer = conditionAnswer,
                                reason = reason,
                                restockItems = restockItems,
                                refundMethod = refundMethod,
                                proofImageUri = proofImageUri,
                                onComplete = onRefunded
                            )
                        } else {
                            viewModel.processPosRefund(
                                orderId = orderId,
                                returnedItems = returnedItems,
                                issueType = issueType,
                                conditionAnswer = conditionAnswer,
                                reason = reason,
                                restockItems = restockItems,
                                refundMethod = refundMethod,
                                proofImageUri = proofImageUri,
                                onComplete = onRefunded
                            )
                        }
                    },
                    onResumeParkedCart = { parkedCart ->
                        try {
                            val jsonArray = org.json.JSONArray(parkedCart.itemsJson)
                            for (i in 0 until jsonArray.length()) {
                                val item = jsonArray.getJSONObject(i)
                                val prodId = item.optString("productId")
                                val qty = item.optInt("quantity", 0)
                                if (prodId.isNotBlank() && qty > 0) {
                                    posCart[prodId] = (posCart[prodId] ?: 0) + qty
                                }
                            }
                            if (posViewModel != null) posViewModel.deleteParkedCart(parkedCart.id)
                            else viewModel.deleteParkedCart(parkedCart.id)
                            isPosCartMinimized = false
                            scope.launch {
                                snackbarHostState.showSnackbar("Resumed parked order '${parkedCart.label}'")
                            }
                        } catch (e: Exception) {
                            android.util.Log.e("InventoryDashboard", "Failed to resume parked cart", e)
                        }
                    },
                    onDeleteParkedCart = { cartId ->
                        val onDeleted: () -> Unit = {
                            scope.launch {
                                snackbarHostState.showSnackbar("Parked order removed")
                            }
                        }
                        if (posViewModel != null) posViewModel.deleteParkedCart(cartId, onDeleted)
                        else viewModel.deleteParkedCart(cartId, onDeleted)
                    }
                )
            }

            // POS Hold / Park Active Cart Bottom Sheet
            if (isPosHoldCartOpen) {
                PosHoldCartBottomSheet(
                    cart = posCart,
                    products = uiState.products,
                    currency = uiState.selectedCurrency,
                    exchangeRate = uiState.exchangeRateUsdToKhr,
                    onDismiss = { isPosHoldCartOpen = false },
                    onConfirmHold = { label, note ->
                        val onParked: () -> Unit = {
                            posCart.clear()
                            isPosCartMinimized = false
                            isPosHoldCartOpen = false
                            scope.launch {
                                snackbarHostState.showSnackbar("Cart held as '$label'")
                            }
                        }
                        if (posViewModel != null) posViewModel.parkCart(label, note, posCart, uiState.products, onParked)
                        else viewModel.parkCart(label, note, posCart, uiState.products, onParked)
                    }
                )
            }

            // In-App Stock Alerts, Supplier & Activity Notifications Sheet
            if (isNotificationsOpen) {
                val lowStockProducts = uiState.products.filter { it.quantity <= it.reorderLevel }
                StockNotificationsDialog(
                    lowStockProducts = lowStockProducts,
                    recentTransactions = uiState.transactions,
                    purchaseOrders = uiState.orders,
                    suppliers = uiState.suppliers,
                    partnerRequests = incomingPartnerRequests,
                    isDarkTheme = isDarkTheme,
                    onDismiss = { isNotificationsOpen = false },
                    onRestock = { product, qty ->
                        adjustStockAction(product, qty, "STOCK_IN", "Restocked from alert notification")
                        scope.launch {
                            snackbarHostState.showSnackbar("Restocked +$qty units for '${product.name}'")
                        }
                    },
                    onOpenProduct = { product ->
                        isNotificationsOpen = false
                        viewingProductDetails = product
                    },
                    onOpenOrder = { order ->
                        isNotificationsOpen = false
                        scope.launch {
                            viewingOrderWithItems = loadOrderWithItemsAction(order.id)
                        }
                    },
                    onOpenPartnerRequests = {
                        isNotificationsOpen = false
                        isPartnerRequestsOpen = true
                    },
                    onOpenSuppliers = {
                        isNotificationsOpen = false
                        drawerDestination = DrawerDestination.SUPPLIERS
                    },
                    onViewAllCatalog = {
                        isNotificationsOpen = false
                        activeTab = 1
                        if (inventoryCatalogViewModel != null) inventoryCatalogViewModel.onCategorySelected("Low Stock")
                        else viewModel.onCategorySelected("Low Stock")
                    }
                )
            }

            // Available Stock BottomSheet (Swipe-up modal)
            if (isAvailableStockSheetOpen) {
                AvailableStockBottomSheet(
                    products = uiState.products,
                    isDarkTheme = isDarkTheme,
                    currency = uiState.selectedCurrency,
                    exchangeRate = uiState.exchangeRateUsdToKhr,
                    onDismiss = { isAvailableStockSheetOpen = false },
                    onProductClick = { product ->
                        isAvailableStockSheetOpen = false
                        viewingProductDetails = product
                    },
                    onRestockProduct = { product, delta ->
                        adjustStockAction(product, delta, "STOCK_IN", "Restock from Available Stock Sheet")
                        scope.launch {
                            snackbarHostState.showSnackbar("Restocked +$delta ${product.unit} for '${product.name}'")
                        }
                    }
                )
            }

            // Low Stock BottomSheet (Swipe-up modal)
            if (isLowStockSheetOpen) {
                LowStockBottomSheet(
                    products = uiState.products,
                    isDarkTheme = isDarkTheme,
                    onDismiss = { isLowStockSheetOpen = false },
                    onProductClick = { product ->
                        isLowStockSheetOpen = false
                        viewingProductDetails = product
                    },
                    onRestockProduct = { product, delta ->
                        adjustStockAction(product, delta, "STOCK_IN", "Restock from Low Stock Alerts")
                        scope.launch {
                            snackbarHostState.showSnackbar("Restocked +$delta ${product.unit} for '${product.name}'")
                        }
                    },
                    onRequestSupply = { product ->
                        isLowStockSheetOpen = false
                        handleRequestSupply(product)
                    }
                )
            }

            // Upcoming Expirations & Restocks BottomSheet
            if (isUpcomingSheetOpen) {
                UpcomingItemsBottomSheet(
                    products = uiState.products,
                    onDismiss = { isUpcomingSheetOpen = false },
                    onRestockProduct = { product, delta ->
                        adjustStockAction(product, delta, "STOCK_IN", "Restock from Upcoming Alerts")
                        scope.launch {
                            snackbarHostState.showSnackbar("Restocked +$delta ${product.unit} for '${product.name}'")
                        }
                    },
                    onProductClick = { product ->
                        isUpcomingSheetOpen = false
                        viewingProductDetails = product
                    },
                    onRequestSupply = { product ->
                        isUpcomingSheetOpen = false
                        handleRequestSupply(product)
                    }
                )
            }

            // Stock History BottomSheet (Swipe-up modal)
            if (isStockHistorySheetOpen) {
                StockHistoryBottomSheet(
                    transactions = uiState.transactions,
                    products = uiState.products,
                    isDarkTheme = isDarkTheme,
                    operatorLabel = localUser.fullName.ifBlank { userName },
                    onDismiss = { isStockHistorySheetOpen = false }
                )
            }

            // Stock Transfers BottomSheet (Swipe-up modal)
            if (isStockTransfersSheetOpen) {
                StockTransfersBottomSheet(
                    transactions = uiState.transactions,
                    products = uiState.products,
                    isDarkTheme = isDarkTheme,
                    onAddTransfer = {
                        isStockTransfersSheetOpen = false
                        showNewPoDialog = true
                    },
                    onDismiss = { isStockTransfersSheetOpen = false }
                )
            }

            // Product Details BottomSheet (High-res photo, Barcode generator, Profit margin, Batch adjustment, Edit/Delete)
            viewingProductDetails?.let { product ->
                val liveProduct = uiState.products.find { it.id == product.id } ?: product
                ProductDetailsBottomSheet(
                    product = liveProduct,
                    onDismiss = { viewingProductDetails = null },
                    onQuantityAdjust = { delta, note ->
                        val type = if (delta > 0) "STOCK_IN" else "STOCK_OUT"
                        adjustStockAction(liveProduct, delta, type, note)
                    },
                    onProductUpdated = { updatedProduct ->
                        if (inventoryCatalogViewModel != null) inventoryCatalogViewModel.updateProduct(updatedProduct)
                        else viewModel.updateProduct(updatedProduct)
                        scope.launch {
                            snackbarHostState.showSnackbar("Updated '${updatedProduct.name}' details")
                        }
                    },
                    onDeleteProduct = {
                        deleteProductAction(liveProduct)
                        viewingProductDetails = null
                        scope.launch {
                            snackbarHostState.showSnackbar("Deleted '${liveProduct.name}'")
                        }
                    },
                    onRequestSupply = handleRequestSupply,
                    currency = uiState.selectedCurrency,
                    exchangeRate = uiState.exchangeRateUsdToKhr
                )
            }

            // Stock In Detail Bottom Sheet (Progressive Disclosure Modal)
            viewingOrderWithItems?.let { currentOrderWithItems ->
                StockInDetailBottomSheet(
                    orderWithItems = currentOrderWithItems,
                    isDarkTheme = isDarkTheme,
                    onDismiss = { viewingOrderWithItems = null },
                    onAcceptOrder = { orderId ->
                        if (ordersViewModel != null) ordersViewModel.confirmOrder(orderId)
                        else viewModel.confirmOrder(orderId)
                        scope.launch {
                            snackbarHostState.showSnackbar("Order accepted & confirmed with supplier!")
                        }
                        viewingOrderWithItems = null
                    },
                    onReceiveOrder = { orderId ->
                        val isCodOrder = currentOrderWithItems.order.paymentMethod == com.example.inventoryapp.data.local.entity.SupplierPaymentMethod.COD
                        receiveOrderAction(orderId, isCodOrder) { success ->
                            if (success) {
                                scope.launch {
                                    val msg = if (isCodOrder) {
                                        "COD paid & inventory stocked successfully!"
                                    } else {
                                        "Shipment received & inventory stocked successfully!"
                                    }
                                    snackbarHostState.showSnackbar(msg)
                                }
                            }
                        }
                        viewingOrderWithItems = null
                    },
                    onPaySupplier = { orderId, method ->
                        val onPaid: (Boolean) -> Unit = { success ->
                            if (success) {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Supplier payment recorded via ${method.label}")
                                }
                            }
                        }
                        if (ordersViewModel != null) {
                            ordersViewModel.paySupplierOrder(orderId, method) { onPaid(it.isSuccess) }
                        } else {
                            viewModel.paySupplierOrder(orderId, method, onPaid)
                        }
                        viewingOrderWithItems = null
                    },
                    onReportIssue = {
                        val order = currentOrderWithItems.order
                        reportingIssueTarget = Triple(order.supplierId, order.supplierName, currentOrderWithItems)
                        viewingOrderWithItems = null
                    }
                )
            }

            reportingIssueTarget?.let { (supId, supName, orderData) ->
                ReportSupplierIssueBottomSheet(
                    supplierName = supName.ifBlank { "Supplier" },
                    orderNumber = orderData?.order?.orderNumber ?: "",
                    orderItems = orderData?.items ?: emptyList(),
                    isDarkTheme = isDarkTheme,
                    onDismiss = { reportingIssueTarget = null },
                    onSubmitIssue = { issueType, severity, itemName, qty, desc, proofUris ->
                        viewModel.reportSupplierIssue(
                            supplierId = supId,
                            supplierName = supName.ifBlank { "Supplier" },
                            middlemanId = localUser.id,
                            middlemanName = localUser.fullName.ifBlank { userName },
                            middlemanCode = localUser.uniqueCode,
                            orderId = orderData?.order?.id,
                            orderNumber = orderData?.order?.orderNumber ?: "",
                            issueType = issueType,
                            severity = severity,
                            affectedItemName = itemName,
                            affectedQuantity = qty,
                            description = desc,
                            proofImageUri = proofUris
                        ) { res ->
                            scope.launch {
                                if (res.isSuccess) {
                                    snackbarHostState.showSnackbar("Issue ${res.getOrNull()?.issueCode ?: ""} sent to $supName")
                                } else {
                                    snackbarHostState.showSnackbar("Failed to report issue")
                                }
                            }
                        }
                    }
                )
            }

            // New Purchase Order Dialog
            if (showNewPoDialog) {
                NewPurchaseOrderDialog(
                    initialSupplier = selectedSupplierForPo,
                    initialProduct = selectedProductForPo,
                    suppliers = uiState.suppliers.filter { it.isActive },
                    products = uiState.products,
                    isDarkTheme = isDarkTheme,
                    onDismiss = {
                        showNewPoDialog = false
                        selectedProductForPo = null
                    },
                    onSubmit = { sup, title, pic, items, note, estArrival, paymentMethod ->
                                                val buyerName = effectiveUser.fullName.ifBlank { localUser.fullName }.ifBlank { userName }
                        val resolvedPic = pic.trim().takeIf {
                            it.isNotBlank() && !it.equals(sup.name, ignoreCase = true) && !it.equals(sup.contactName, ignoreCase = true)
                        } ?: buyerName
                        val onCreated: (PurchaseOrderEntity?) -> Unit = { created ->
                            showNewPoDialog = false
                            selectedProductForPo = null
                            scope.launch {
                                snackbarHostState.showSnackbar("Purchase Order ${created?.orderNumber ?: ""} (${paymentMethod.label}) created!")
                            }
                        }
                        if (ordersViewModel != null) {
                            ordersViewModel.createOrder(
                                supplier = sup,
                                title = title,
                                picSender = resolvedPic,
                                items = items,
                                ownerNote = note,
                                estArrival = estArrival,
                                paymentMethod = paymentMethod,
                                middlemanId = localUser.id
                            ) { res ->
                                onCreated(res.getOrNull())
                            }
                        } else {
                            viewModel.createPurchaseOrder(
                                supplier = sup,
                                title = title,
                                picSender = resolvedPic,
                                items = items,
                                ownerNote = note,
                                estArrival = estArrival,
                                paymentMethod = paymentMethod,
                                middlemanId = localUser.id,
                                onComplete = onCreated
                            )
                        }
                    }
                )
            }

            // Quick Add Supplier Dialog
            if (showAddSupplierDialog) {
                SupplierAddEditDialog(
                    supplier = null,
                    isDarkTheme = isDarkTheme,
                    onDismiss = { showAddSupplierDialog = false },
                    onConfirm = { newSupplier ->
                        if (partnerViewModel != null) partnerViewModel.saveSupplier(newSupplier)
                        else viewModel.saveSupplier(newSupplier)
                        showAddSupplierDialog = false
                        scope.launch {
                            snackbarHostState.showSnackbar("Supplier '${newSupplier.name}' added successfully!")
                        }
                    }
                )
            }

            // Edit Profile Modal Bottom Sheet (Swipe-up bottom sheet)
            if (isEditProfileOpen) {
                EditProfileBottomSheet(
                    user = localUser,
                    isDarkTheme = isDarkTheme,
                    onDismiss = { isEditProfileOpen = false },
                    onSave = { _, _, _ -> },
                    onSaveAsync = { updatedName, updatedPhone, updatedCode, onResult ->
                        viewModel.updateUserProfile(
                            userId = localUser.id,
                            fullName = updatedName,
                            phoneNumber = updatedPhone,
                            uniqueCode = updatedCode
                        ) { success, error ->
                            onResult(success, error)
                            if (success) {
                                localUser = localUser.copy(
                                    fullName = updatedName,
                                    phoneNumber = updatedPhone,
                                    uniqueCode = updatedCode
                                )
                                isEditProfileOpen = false
                                scope.launch {
                                    snackbarHostState.showSnackbar("Profile updated successfully!")
                                }
                            } else {
                                scope.launch {
                                    snackbarHostState.showSnackbar(error ?: "Failed to update profile")
                                }
                            }
                        }
                    }
                )
            }

            // Connect Partner Modal Bottom Sheet
            if (isConnectPartnerOpen) {
                ConnectPartnerBottomSheet(
                    currentUser = effectiveUser,
                    partnerUiState = partnerUiState,
                    onSearch = { query ->
                        if (partnerViewModel != null) partnerViewModel.searchPartner(query, effectiveUser)
                        else viewModel.searchPartner(query, effectiveUser)
                    },
                    onClearSearch = {
                        if (partnerViewModel != null) partnerViewModel.clearPartnerSearch()
                        else viewModel.clearPartnerSearch()
                    },
                    onSendRequest = { target, note ->
                        val onSent: (Boolean) -> Unit = { success ->
                            if (success) {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Connection request sent to ${target.fullName}!")
                                }
                            }
                        }
                        if (partnerViewModel != null) partnerViewModel.sendConnectionRequest(effectiveUser, target, note, onSent)
                        else viewModel.sendConnectionRequest(effectiveUser, target, note, onSent)
                    },
                    onOpenRequests = {
                        isConnectPartnerOpen = false
                        isPartnerRequestsOpen = true
                    },
                    onDismiss = { isConnectPartnerOpen = false },
                    isDarkTheme = isDarkTheme,
                    pendingRequestsCount = pendingPartnerCount
                )
            }

            // Partner Requests & Manage Connections Modal Bottom Sheet
            if (isPartnerRequestsOpen) {
                PartnerRequestsBottomSheet(
                    currentUser = effectiveUser,
                    incomingRequests = incomingPartnerRequests,
                    sentRequests = sentPartnerRequests,
                    activeConnections = activePartnerConnections,
                    onAccept = { connectionId ->
                        val onDone: () -> Unit = {
                            scope.launch {
                                snackbarHostState.showSnackbar("Connected! Supplier added to your ordering directory.")
                            }
                        }
                        if (partnerViewModel != null) partnerViewModel.acceptConnection(connectionId) { onDone() }
                        else viewModel.acceptConnection(connectionId) { onDone() }
                    },
                    onDecline = { connectionId ->
                        val onDone: () -> Unit = {
                            scope.launch {
                                snackbarHostState.showSnackbar("Connection request declined")
                            }
                        }
                        if (partnerViewModel != null) partnerViewModel.declineConnection(connectionId) { onDone() }
                        else viewModel.declineConnection(connectionId) { onDone() }
                    },
                    onCancelSent = { connectionId ->
                        val onDone: () -> Unit = {
                            scope.launch {
                                snackbarHostState.showSnackbar("Request cancelled")
                            }
                        }
                        if (partnerViewModel != null) partnerViewModel.cancelConnectionRequest(connectionId) { onDone() }
                        else viewModel.cancelConnectionRequest(connectionId) { onDone() }
                    },
                    onDisconnect = { connectionId ->
                        val onDone: () -> Unit = {
                            scope.launch {
                                snackbarHostState.showSnackbar("Partner disconnected (order records kept)")
                            }
                        }
                        if (partnerViewModel != null) partnerViewModel.disconnectPartner(connectionId) { onDone() }
                        else viewModel.disconnectPartner(connectionId) { onDone() }
                    },
                    onOpenAddPartner = {
                        isPartnerRequestsOpen = false
                        isConnectPartnerOpen = true
                    },
                    onDismiss = { isPartnerRequestsOpen = false },
                    isDarkTheme = isDarkTheme
                )
            }

            // Confirm Product Delete Modal Bottom Sheet
            pendingDeleteProduct?.let { productToDelete ->
                val deleteSheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
                val sheetBg = if (isDarkTheme) AppDarkSurface else Color.White
                val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
                val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
                val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder
                val errBg = if (isDarkTheme) Color(0xFF7F1D1D).copy(alpha = 0.45f) else M3StatusErrorBg
                val errFg = if (isDarkTheme) Color(0xFFF87171) else M3StatusErrorFg
                ModalBottomSheet(
                    onDismissRequest = { pendingDeleteProduct = null },
                    sheetState = deleteSheetState,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    containerColor = sheetBg,
                    dragHandle = {
                        BottomSheetDefaults.DragHandle(
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                            width = 38.dp,
                            height = 4.dp,
                            color = if (isDarkTheme) textSecondary.copy(alpha = 0.4f) else M3DragHandle
                        )
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = errBg,
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = null,
                                    tint = errFg,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Delete Product?",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Are you sure you want to delete '${productToDelete.name}'? This action cannot be undone.",
                            fontSize = 13.5.sp,
                            color = textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(20.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { pendingDeleteProduct = null },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, borderCol),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Cancel", fontWeight = FontWeight.Bold, color = textPrimary)
                            }
                            Button(
                                onClick = {
                                    pendingDeleteProduct = null
                                    deleteProductAction(productToDelete)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Deleted '${productToDelete.name}'")
                                    }
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = M3StatusErrorFg,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Delete", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

/**
 * TAB 0: Executive Dashboard View
 * Highlights key operational metrics, quick actions, and low-stock inventory alerts.
 */
@Composable
private fun DashboardOverviewTab(
    uiState: DashboardUiState,
    isDarkTheme: Boolean = true,
    onScanClicked: () -> Unit,
    onAddProductClicked: () -> Unit,
    onNavigateToItems: () -> Unit,
    onNavigateToLowStock: () -> Unit,
    onNavigateToMoveSummary: () -> Unit,
    onNavigateToUpcoming: () -> Unit,
    onNavigateToQtyChanges: () -> Unit,
    onProductClick: (ProductEntity) -> Unit,
    onQuantityChange: (ProductEntity, Int) -> Unit,
    onClearScannedSku: () -> Unit,
    onImportOnlineProduct: (OnlineProductData) -> Unit,
    onRegisterNewProduct: (String, OnlineProductData?) -> Unit,
    onAddSupplier: () -> Unit = {},
    onRestockSupplier: (SupplierEntity) -> Unit = {},
    onViewAllSuppliers: () -> Unit = {},
    onOrderClick: (String) -> Unit = {},
    onActivityClick: (DashboardActivity) -> Unit = {},
    onConfirmOrder: (String) -> Unit = {},
    onReceiveOrder: (String) -> Unit = {},
    onRequestSupply: (ProductEntity) -> Unit = {}
) {
    var selectedActivityFilter by remember { mutableStateOf("Stock In") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Scanned SKU Banner (with online fetching state)
        if (uiState.scannedSku != null) {
            item(key = "scanned_banner", contentType = "scanned_banner") {
                ScannedSkuBanner(
                    scannedSku = uiState.scannedSku,
                    matchedItem = uiState.matchedProduct,
                    onlineProduct = uiState.onlineProduct,
                    isFetchingOnline = uiState.isFetchingOnline,
                    onClear = onClearScannedSku,
                    onViewProduct = { uiState.matchedProduct?.let { onProductClick(it) } ?: onNavigateToItems() },
                    onStockIn = { item -> onQuantityChange(item, 1) },
                    onStockOut = { item -> onQuantityChange(item, -1) },
                    onImportOnline = onImportOnlineProduct,
                    onAddNewProduct = onRegisterNewProduct,
                    currency = uiState.selectedCurrency,
                    exchangeRate = uiState.exchangeRateUsdToKhr,
                    isDarkTheme = isDarkTheme
                )
            }
        }

        // Signature Hero Gradient Card: Inventory Summary (Purple design display)
        item(key = "hero_summary", contentType = "hero_summary") {
            HeroInventorySummaryCard(uiState = uiState)
        }

        // 1. Overview Metric Horizontal Scroll Strip
        item(key = "operational_grid", contentType = "operational_grid") {
            OperationalCardsGrid(
                uiState = uiState,
                isDarkTheme = isDarkTheme,
                onNavigateToLowStock = onNavigateToLowStock,
                onNavigateToMoveSummary = onNavigateToMoveSummary,
                onNavigateToUpcoming = onNavigateToUpcoming,
                onNavigateToQtyChanges = onNavigateToQtyChanges
            )
        }

        // 2. Activity Feed Section (Header, Filter Strip, and Activity Cards)
        item(key = "incoming_section", contentType = "incoming_section") {
            IncomingGoodsSection(
                selectedFilter = selectedActivityFilter,
                transactions = uiState.transactions,
                orders = uiState.orders,
                products = uiState.products,
                isDarkTheme = isDarkTheme,
                onViewAll = onNavigateToMoveSummary,
                onOrderClick = onOrderClick,
                onActivityClick = onActivityClick,
                onConfirmOrder = onConfirmOrder,
                onAcceptOrder = onReceiveOrder
            )
        }
    }
}

private enum class StockStatusFilter {
    ALL,
    IN_STOCK,
    LOW_STOCK,
    OUT_OF_STOCK
}

private enum class CatalogViewMode {
    DETAILED,
    COMPACT,
    GRID
}

/**
 * TAB 1: Dedicated Full Items Catalog Screen
 * Focuses on search, category filtering, multi-criteria sorting, and item management.
 */
@Composable
private fun InventoryItemsCatalogTab(
    uiState: DashboardUiState,
    categoryList: List<String>,
    isDarkTheme: Boolean = false,
    onSearchChanged: (String) -> Unit,
    onCategorySelected: (String) -> Unit,
    onSubcategorySelected: (String) -> Unit,
    onSortChanged: (ProductSortOption) -> Unit,
    onScanClicked: () -> Unit,
    onAddProductClicked: () -> Unit,
    onProductClick: (ProductEntity) -> Unit,
    onQuantityChange: (ProductEntity, Int) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit,
    onClearScannedSku: () -> Unit,
    onImportOnlineProduct: (OnlineProductData) -> Unit,
    onRegisterNewProduct: (String, OnlineProductData?) -> Unit,
    onRequestSupply: (ProductEntity) -> Unit = {}
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var stockStatusFilter by remember { mutableStateOf(StockStatusFilter.ALL) }
    var catalogViewMode by rememberSaveable { mutableStateOf(CatalogViewMode.DETAILED) }

    val inStockCount = remember(uiState.filteredProducts) {
        uiState.filteredProducts.count { it.quantity > 0 }
    }
    val lowStockCount = remember(uiState.filteredProducts) {
        uiState.filteredProducts.count { it.quantity in 1..it.reorderLevel }
    }
    val outOfStockCount = remember(uiState.filteredProducts) {
        uiState.filteredProducts.count { it.quantity <= 0 }
    }
    val allCount = uiState.filteredProducts.size

    val displayedProducts = remember(uiState.filteredProducts, stockStatusFilter) {
        when (stockStatusFilter) {
            StockStatusFilter.ALL -> uiState.filteredProducts
            StockStatusFilter.IN_STOCK -> uiState.filteredProducts.filter { it.quantity > 0 }
            StockStatusFilter.LOW_STOCK -> uiState.filteredProducts.filter { it.quantity in 1..it.reorderLevel }
            StockStatusFilter.OUT_OF_STOCK -> uiState.filteredProducts.filter { it.quantity <= 0 }
        }
    }

    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        // Scanned SKU Matched Banner at top of Catalog (Instant feedback & tactile stepper)
        if (uiState.scannedSku != null) {
            ScannedSkuBanner(
                scannedSku = uiState.scannedSku,
                matchedItem = uiState.matchedProduct,
                onlineProduct = uiState.onlineProduct,
                isFetchingOnline = uiState.isFetchingOnline,
                onClear = onClearScannedSku,
                onViewProduct = { uiState.matchedProduct?.let { onProductClick(it) } },
                onStockIn = { item -> onQuantityChange(item, 1) },
                onStockOut = { item -> onQuantityChange(item, -1) },
                onImportOnline = onImportOnlineProduct,
                onAddNewProduct = onRegisterNewProduct,
                currency = uiState.selectedCurrency,
                exchangeRate = uiState.exchangeRateUsdToKhr,
                isDarkTheme = isDarkTheme
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        // 1. Sleek Search Bar with Scan Shortcut (Matching reference Image 3: Search 13 products, SKU... [barcode])
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = textSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                BasicTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChanged,
                    singleLine = true,
                    cursorBrush = SolidColor(AppPrimary),
                    textStyle = TextStyle(
                        color = textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = Modifier.weight(1f),
                    decorationBox = { innerTextField ->
                        if (uiState.searchQuery.isEmpty()) {
                            Text(
                                text = "Search ${uiState.products.size} ${if (uiState.products.size == 1) "product" else "products"}, SKU...",
                                color = textSecondary,
                                fontSize = 14.sp
                            )
                        }
                        innerTextField()
                    }
                )
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchChanged("") },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search",
                            tint = textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onScanClicked,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_pos_barcode),
                        contentDescription = "Scan SKU to Search",
                        tint = textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2. Unified Filter Strip (1 Row, tight spacing matching Image 2): [ All Stock (12) ˅ ] [ ⇅ Name ] [ 🔲 | ☰ | ⊞ ]
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Status Filter Dropdown Pill
            var isStatusFilterExpanded by remember { mutableStateOf(false) }
            Box {
                Surface(
                    onClick = { isStatusFilterExpanded = true },
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = when (stockStatusFilter) {
                                StockStatusFilter.ALL -> "All Stock ($allCount)"
                                StockStatusFilter.IN_STOCK -> "In Stock ($inStockCount)"
                                StockStatusFilter.LOW_STOCK -> "Low Stock ($lowStockCount)"
                                StockStatusFilter.OUT_OF_STOCK -> "Out of Stock ($outOfStockCount)"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = isStatusFilterExpanded,
                    onDismissRequest = { isStatusFilterExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("All Stock ($allCount)", fontWeight = FontWeight.Bold) },
                        onClick = { stockStatusFilter = StockStatusFilter.ALL; isStatusFilterExpanded = false }
                    )
                    DropdownMenuItem(
                        text = { Text("In Stock ($inStockCount)") },
                        onClick = { stockStatusFilter = StockStatusFilter.IN_STOCK; isStatusFilterExpanded = false }
                    )
                    DropdownMenuItem(
                        text = { Text("Low Stock ($lowStockCount)") },
                        onClick = { stockStatusFilter = StockStatusFilter.LOW_STOCK; isStatusFilterExpanded = false }
                    )
                    DropdownMenuItem(
                        text = { Text("Out of Stock ($outOfStockCount)") },
                        onClick = { stockStatusFilter = StockStatusFilter.OUT_OF_STOCK; isStatusFilterExpanded = false }
                    )
                }
            }

            // Sort Dropdown Pill
            Box {
                Surface(
                    onClick = { sortMenuExpanded = true },
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapVert,
                            contentDescription = "Sort",
                            tint = textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when (uiState.sortOption) {
                                ProductSortOption.NAME_ASC -> "Name"
                                ProductSortOption.STOCK_LOW_TO_HIGH -> "Stock ↑"
                                ProductSortOption.STOCK_HIGH_TO_LOW -> "Stock ↓"
                                ProductSortOption.PRICE_HIGH_TO_LOW -> "Price ↓"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                    }
                }

                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false }
                ) {
                    ProductSortOption.values().forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.displayName, fontWeight = if (uiState.sortOption == option) FontWeight.Bold else FontWeight.Normal) },
                            onClick = { onSortChanged(option); sortMenuExpanded = false }
                        )
                    }
                }
            }

            // 3-Mode View Switcher Segmented Pill
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isDarkTheme) AppDarkBackground else Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Card View
                    Surface(
                        onClick = { catalogViewMode = CatalogViewMode.DETAILED },
                        shape = RoundedCornerShape(10.dp),
                        color = if (catalogViewMode == CatalogViewMode.DETAILED) cardBg else Color.Transparent,
                        shadowElevation = 0.dp,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.CropPortrait,
                                contentDescription = "Card View",
                                tint = if (catalogViewMode == CatalogViewMode.DETAILED) textPrimary else textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // List View
                    Surface(
                        onClick = { catalogViewMode = CatalogViewMode.COMPACT },
                        shape = RoundedCornerShape(10.dp),
                        color = if (catalogViewMode == CatalogViewMode.COMPACT) cardBg else Color.Transparent,
                        shadowElevation = 0.dp,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Menu,
                                contentDescription = "List View",
                                tint = if (catalogViewMode == CatalogViewMode.COMPACT) textPrimary else textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Grid View
                    Surface(
                        onClick = { catalogViewMode = CatalogViewMode.GRID },
                        shape = RoundedCornerShape(10.dp),
                        color = if (catalogViewMode == CatalogViewMode.GRID) cardBg else Color.Transparent,
                        shadowElevation = 0.dp,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.GridView,
                                contentDescription = "Grid View",
                                tint = if (catalogViewMode == CatalogViewMode.GRID) textPrimary else textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 3. Category Filter Dropdown Pill (matches Supplier Items)
        var isCategoryFilterExpanded by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box {
                Surface(
                    onClick = { isCategoryFilterExpanded = true },
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Category,
                            contentDescription = null,
                            tint = textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (uiState.selectedCategory == "All") "Category: All" else uiState.selectedCategory,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (uiState.selectedCategory == "All") textPrimary else M3PrimaryPurple
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = isCategoryFilterExpanded,
                    onDismissRequest = { isCategoryFilterExpanded = false }
                ) {
                    categoryList.forEach { cat ->
                        val isSelected = uiState.selectedCategory == cat
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = cat,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) M3PrimaryPurple else textPrimary
                                )
                            },
                            onClick = {
                                onCategorySelected(cat)
                                isCategoryFilterExpanded = false
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Spacer(modifier = Modifier.height(10.dp))

        // 4. Products List / Empty State
        if (displayedProducts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = cardBg
                    ),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = AppPrimary.copy(alpha = 0.15f),
                            shape = CircleShape,
                            modifier = Modifier.size(68.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_inventory_box),
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp),
                                    tint = AppPrimary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No catalog products found",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (uiState.searchQuery.isNotBlank() || uiState.selectedCategory != "All" || stockStatusFilter != StockStatusFilter.ALL)
                                "No items match your filters or search query."
                            else "Your inventory is currently empty. Tap below to register your first product.",
                            style = MaterialTheme.typography.bodySmall,
                            color = textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = onAddProductClicked,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppPrimary,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add New Product", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            val productPairs = remember(displayedProducts, catalogViewMode) {
                if (catalogViewMode == CatalogViewMode.GRID) displayedProducts.chunked(2) else emptyList()
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(
                    if (catalogViewMode == CatalogViewMode.COMPACT) 8.dp else 12.dp
                ),
                contentPadding = PaddingValues(top = 4.dp, bottom = 120.dp)
            ) {
                when (catalogViewMode) {
                    CatalogViewMode.DETAILED -> {
                        items(
                            items = displayedProducts,
                            key = { item -> item.id },
                            contentType = { "detailed_product" }
                        ) { item ->
                            val isHighlighted = item.sku.equals(uiState.scannedSku, ignoreCase = true)
                            InventoryItemCard(
                                item = item,
                                isHighlighted = isHighlighted,
                                isDarkTheme = isDarkTheme,
                                currency = uiState.selectedCurrency,
                                exchangeRate = uiState.exchangeRateUsdToKhr,
                                onQuantityChange = { delta -> onQuantityChange(item, delta) },
                                onCardClick = { onProductClick(item) },
                                onDelete = { onDeleteProduct(item) },
                                onRequestSupply = { onRequestSupply(item) }
                            )
                        }
                    }
                    CatalogViewMode.COMPACT -> {
                        items(
                            items = displayedProducts,
                            key = { item -> item.id },
                            contentType = { "compact_product" }
                        ) { item ->
                            val isHighlighted = item.sku.equals(uiState.scannedSku, ignoreCase = true)
                            InventoryItemCompactRow(
                                item = item,
                                isHighlighted = isHighlighted,
                                isDarkTheme = isDarkTheme,
                                currency = uiState.selectedCurrency,
                                exchangeRate = uiState.exchangeRateUsdToKhr,
                                onQuantityChange = { delta -> onQuantityChange(item, delta) },
                                onCardClick = { onProductClick(item) },
                                onDelete = { onDeleteProduct(item) }
                            )
                        }
                    }
                    CatalogViewMode.GRID -> {
                        items(
                            items = productPairs,
                            key = { pair -> pair.joinToString("-") { it.id } },
                            contentType = { "grid_product_row" }
                        ) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                for (item in pair) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        val isHighlighted = item.sku.equals(uiState.scannedSku, ignoreCase = true)
                                        InventoryItemGridCard(
                                            item = item,
                                            isHighlighted = isHighlighted,
                                            isDarkTheme = isDarkTheme,
                                            currency = uiState.selectedCurrency,
                                            exchangeRate = uiState.exchangeRateUsdToKhr,
                                            onQuantityChange = { delta -> onQuantityChange(item, delta) },
                                            onCardClick = { onProductClick(item) }
                                        )
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.2f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(contentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.8f)
                )
            }
        }
    }
}

// =========================================================================
// DESIGN SYSTEM COMPONENTS
// =========================================================================

@Composable
private fun HeroInventorySummaryCard(
    uiState: DashboardUiState,
    modifier: Modifier = Modifier
) {
    var heroMode by remember { mutableStateOf("Stock") }
    val catCount = remember(uiState.products) {
        uiState.products.map { it.category.trim() }.filter { it.isNotBlank() }.distinct().size
    }

    val primaryVal = if (heroMode == "Stock") {
        CurrencyFormatter.format(uiState.totalInventoryValue, uiState.selectedCurrency, uiState.exchangeRateUsdToKhr)
    } else {
        CurrencyFormatter.format(uiState.totalSalesToday, uiState.selectedCurrency, uiState.exchangeRateUsdToKhr)
    }

    val equivalentVal = if (heroMode == "Stock") {
        CurrencyFormatter.formatEquivalentOnly(uiState.totalInventoryValue, uiState.selectedCurrency, uiState.exchangeRateUsdToKhr)
    } else {
        CurrencyFormatter.formatEquivalentOnly(uiState.totalSalesToday, uiState.selectedCurrency, uiState.exchangeRateUsdToKhr)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF6C63FF),
                            Color(0xFF7B6EFF),
                            Color(0xFF9B6DFF)
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column {
                // Top Row: Title + Stock/Sales Pill Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (heroMode == "Stock") "TOTAL INVENTORY VALUE" else "TOTAL SALES TODAY",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.85f),
                        letterSpacing = 0.5.sp
                    )

                    // Pill Toggle: [ Stock | Sales ]
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.22f)
                    ) {
                        Row(modifier = Modifier.padding(2.dp)) {
                            // Stock Tab
                            Surface(
                                onClick = { heroMode = "Stock" },
                                shape = RoundedCornerShape(999.dp),
                                color = if (heroMode == "Stock") Color.White else Color.Transparent
                            ) {
                                Text(
                                    text = "Stock",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (heroMode == "Stock") M3PrimaryPurple else Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }

                            // Sales Tab
                            Surface(
                                onClick = { heroMode = "Sales" },
                                shape = RoundedCornerShape(999.dp),
                                color = if (heroMode == "Sales") Color.White else Color.Transparent
                            ) {
                                Text(
                                    text = "Sales",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (heroMode == "Sales") M3PrimaryPurple else Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Primary Value
                Text(
                    text = primaryVal,
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = (-0.5).sp
                )

                // Equivalent Converted Value
                if (equivalentVal.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "≈ $equivalentVal",
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.20f))
                Spacer(Modifier.height(12.dp))

                // Footer follows active Stock | Sales mode
                val footerText = if (heroMode == "Stock") {
                    "${uiState.totalItemsCount} ${if (uiState.totalItemsCount == 1) "item" else "items"}  ·  $catCount ${if (catCount == 1) "category" else "categories"}"
                } else {
                    "Today's net sales  ·  ${uiState.totalSkus} ${if (uiState.totalSkus == 1) "SKU" else "SKUs"}"
                }
                Text(
                    text = footerText,
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun OperationalCardsGrid(
    uiState: DashboardUiState,
    isDarkTheme: Boolean = false,
    onNavigateToLowStock: () -> Unit,
    onNavigateToMoveSummary: () -> Unit,
    onNavigateToUpcoming: () -> Unit,
    onNavigateToQtyChanges: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    Column(modifier = modifier.fillMaxWidth()) {
        // Header Row: OVERVIEW (left) — Swipe → (right) (Matching Screenshot 2)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "OVERVIEW",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = textSecondary,
                letterSpacing = 0.8.sp
            )
            Text(
                text = "Swipe →",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = textSecondary
            )
        }

        // 1-Row Swipe Design Horizontal Scroll
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card 1: Available
            OverviewStripCard(
                label = "Available",
                labelColor = if (isDarkTheme) Color(0xFF2DD4BF) else Color(0xFF0F766E),
                value = "${uiState.totalItemsCount} ${if (uiState.totalItemsCount == 1) "Item" else "Items"}",
                isDarkTheme = isDarkTheme,
                onClick = onNavigateToQtyChanges
            )

            // Card 2: Pending
            val pendingOrdersCount = remember(uiState.orders) {
                uiState.orders.count { it.status == PurchaseOrderStatus.PENDING }
            }
            OverviewStripCard(
                label = "Pending",
                labelColor = if (isDarkTheme) Color(0xFFFBBF24) else M3StatusPendingFg,
                value = "$pendingOrdersCount ${if (pendingOrdersCount == 1) "Order" else "Orders"}",
                isDarkTheme = isDarkTheme,
                onClick = onNavigateToUpcoming
            )

            // Card 3: Transfers / Stock Logs
            val txCount = uiState.transactions.size
            OverviewStripCard(
                label = "Transfers",
                labelColor = if (isDarkTheme) AppPrimaryLight else M3PrimaryPurple,
                value = "$txCount ${if (txCount == 1) "Log" else "Logs"}",
                isDarkTheme = isDarkTheme,
                onClick = onNavigateToMoveSummary
            )

            // Card 4: Low Stock
            OverviewStripCard(
                label = "Low Stock",
                labelColor = if (isDarkTheme) Color(0xFFF87171) else M3StatusErrorFg,
                value = "${uiState.lowStockCount} ${if (uiState.lowStockCount == 1) "Item" else "Items"}",
                isDarkTheme = isDarkTheme,
                onClick = onNavigateToLowStock
            )
        }
    }
}

@Composable
private fun OverviewStripCard(
    label: String,
    labelColor: Color,
    value: String,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.width(145.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = labelColor
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = value,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Color(0xFF94A3B8),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Compact 2-row flex operational card matching the redesign specification:
 * - Top Row: Rounded square icon badge (36x36px, radius: 10dp) + Metric count (muted gray if zero, subtle tinted pill badge if active)
 * - Bottom Row: Bold card title + Right-pointing chevron (›)
 * - Helper text removed to reduce card height by ~45% and bring Stock In/Out above the fold.
 */
@Composable
private fun OperationalCard(
    title: String,
    count: Int,
    unit: String,
    icon: ImageVector,
    iconTint: Color,
    badgeBgColor: Color,
    badgeTextColor: Color,
    isDarkTheme: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isZero = count == 0
    val statText = "$count $unit"

    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    val textMuted = if (isDarkTheme) AppTextSecondaryDark else Color(0xFF94A3B8)

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Row: Rounded square icon badge (Left) + Metric count (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: 36x36px icon badge with 10px radius
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = iconTint.copy(alpha = if (isDarkTheme) 0.18f else 0.12f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Right: Metric Count (Zero: muted gray; Non-zero: tinted pill badge)
                if (isZero) {
                    Text(
                        text = statText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = textMuted.copy(alpha = 0.70f)
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = badgeBgColor
                    ) {
                        Text(
                            text = statText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeTextColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Bottom Row: Bold Card Title (Left) + Subtle Chevron (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = textMuted.copy(alpha = 0.50f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Visual model representing an activity card on the Dashboard, supporting both
 * real stock transactions and logistics requisition items.
 */
private enum class ActivityLifecycleState {
    INCOMING, CONFIRMED, COMPLETED
}

private fun cleanItemTitle(rawTitle: String): String {
    var title = rawTitle.trim()
    if (title.contains("•")) {
        title = title.substringAfterLast("•").trim()
    }
    title = title.replace(Regex("^PO-\\d{4}-\\d+\\s*[-•:]?\\s*", RegexOption.IGNORE_CASE), "")
    title = title.replace(Regex("^PO-\\d+\\s*[-•:]?\\s*", RegexOption.IGNORE_CASE), "")
    title = title.replace(Regex("^(Inbound Request|Cold-Chain Restock|Gourmet Pantry Inbound|Warehouse Restock)\\s*[-•:]?\\s*", RegexOption.IGNORE_CASE), "")
    title = title.replace(Regex("^Stock (In|Out):\\s*", RegexOption.IGNORE_CASE), "")
    title = title.replace(Regex("\\s+(Restock|Inbound|Outbound|Request|Batch)$", RegexOption.IGNORE_CASE), "")

    val lower = title.lowercase()
    return when {
        lower.contains("coca") || lower.contains("coke") -> "Coca-Cola"
        lower.contains("red bull") || lower.contains("redbull") -> "RedBull"
        lower.contains("nutella") -> "Nutella"
        lower.contains("pesto") || lower.contains("barilla") -> "Barilla"
        lower.contains("ketchup") || lower.contains("heinz") -> "Ketchup"
        lower.contains("oreo") -> "Oreo"
        lower.contains("salmon") -> "Salmon"
        lower.contains("lobster") -> "Lobster"
        lower.contains("crab") -> "Crab"
        lower.contains("prawn") || lower.contains("shrimp") -> "Prawns"
        lower.contains("wagyu") || lower.contains("ribeye") || (lower.contains("beef") && !lower.contains("pantry")) -> "Wagyu"
        lower.contains("tofu") -> "Tofu"
        lower.contains("carton") || lower.contains("box") -> "Boxes"
        lower.contains("heineken") || lower.contains("beer") -> "Heineken"
        lower.contains("coffee") -> "Coffee"
        lower.contains("tea") -> "Tea"
        lower.contains("milk") -> "Milk"
        lower.contains("bread") -> "Bread"
        lower.contains("rice") -> "Rice"
        lower.contains("apple") -> "Apple"
        lower.contains("banana") -> "Banana"
        lower.contains("orange") -> "Orange"
        else -> {
            var firstItem = title.split(Regex("[&,]")).first().trim()
            firstItem = firstItem.replace(Regex("\\s+(Cans?|Bottles?|Pack|Boxes|Pieces?|Bags?|Jar|Pcs)$", RegexOption.IGNORE_CASE), "").trim()
            val firstWord = firstItem.split(Regex("\\s+")).firstOrNull()?.trim() ?: "Item"
            firstWord.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "Item" }
        }
    }
}

private fun formatShortPoCode(orderNumber: String): String {
    val clean = orderNumber.trim()
    val match = Regex("PO-\\d{4}-(\\d+)").find(clean)
    return if (match != null) {
        "#PO-${match.groupValues[1]}"
    } else if (clean.startsWith("#")) {
        clean
    } else if (clean.isNotBlank()) {
        "#$clean"
    } else {
        "#PO-REF"
    }
}

private fun cleanSupplierName(rawSupplier: String): String {
    val clean = rawSupplier.trim()
    if (clean.isBlank()) return "Supplier"
    val stripped = clean
        .replace(Regex("\\s+(Supply|Supplier|Suppliers|Ltd|Inc|Co|Corporation|Logistics|Freight|Pte|LLC)$", RegexOption.IGNORE_CASE), "")
        .trim()
    val firstWord = stripped.split(Regex("\\s+")).firstOrNull()?.trim().orEmpty()
    return firstWord.replace(Regex("[^a-zA-Z0-9]"), "").ifBlank { clean.take(12) }
}

/**
 * Visual model representing an activity card on the Dashboard, supporting both
 * real stock transactions and logistics requisition items with minimal 3-column layout.
 */
private data class DashboardActivity(
    val id: String,
    val sku: String,
    val rawTitle: String,
    val cleanTitle: String,
    val metadataLine: String,
    val poNumber: String = "",
    val scheduleText: String = "",
    val statsText: String = "",
    val supplierShortName: String = "",
    val lifecycleState: ActivityLifecycleState,
    val quantityDeltaText: String,
    val isPositive: Boolean,
    val orderId: String? = null,
    val imageUri: String? = null,
    val supplierName: String? = null,
    val orderStatus: PurchaseOrderStatus? = null
)

@Composable
private fun ActivityFilterChips(
    selectedFilter: String,
    onFilterSelected: (String) -> Unit,
    isDarkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    val filters = listOf("All", "Stock In", "Stock Out")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        filters.forEach { filter ->
            val isSelected = selectedFilter == filter
            Surface(
                onClick = { onFilterSelected(filter) },
                shape = CircleShape,
                color = if (isSelected) {
                    Color(0xFF6C63FF)
                } else {
                    if (isDarkTheme) AppDarkSurface else Color.White
                },
                border = if (isSelected) {
                    null
                } else {
                    BorderStroke(
                        1.dp,
                        if (isDarkTheme) AppDarkOutline else Color(0xFFF1F5F9)
                    )
                },
                shadowElevation = 0.dp
            ) {
                Text(
                    text = filter,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (isSelected) {
                        Color.White
                    } else {
                        if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
                    },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun IncomingGoodsSection(
    selectedFilter: String,
    transactions: List<StockTransactionEntity>,
    orders: List<PurchaseOrderEntity> = emptyList(),
    products: List<ProductEntity> = emptyList(),
    isDarkTheme: Boolean = false,
    onViewAll: () -> Unit,
    onOrderClick: ((String) -> Unit)? = null,
    onActivityClick: ((DashboardActivity) -> Unit)? = null,
    onConfirmOrder: ((String) -> Unit)? = null,
    onAcceptOrder: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    // Collect all activities from real Room orders and transactions
    val allActivities = remember(transactions, orders, products) {
        val list = mutableListOf<DashboardActivity>()

        // 1. Live purchase orders from suppliers (Delivered / Confirmed / Pending / Received)
        val sortedOrders = orders.filter {
            it.status == PurchaseOrderStatus.DELIVERED ||
            it.status == PurchaseOrderStatus.CONFIRMED ||
            it.status == PurchaseOrderStatus.PENDING ||
            it.status == PurchaseOrderStatus.RECEIVED
        }.sortedWith(
            compareBy { po ->
                when (po.status) {
                    PurchaseOrderStatus.DELIVERED -> 0
                    PurchaseOrderStatus.CONFIRMED -> 1
                    PurchaseOrderStatus.PENDING -> 2
                    PurchaseOrderStatus.RECEIVED -> 3
                    else -> 4
                }
            }
        )

        val productsBySku = products.associateBy { it.sku.lowercase(Locale.ROOT) }
        val productsBySupplier = products.filter { !it.supplierId.isNullOrBlank() }.associateBy { it.supplierId!! }

        sortedOrders.forEach { po ->
            val lifecycleState = when (po.status) {
                PurchaseOrderStatus.PENDING -> ActivityLifecycleState.INCOMING
                PurchaseOrderStatus.CONFIRMED, PurchaseOrderStatus.DELIVERED -> ActivityLifecycleState.CONFIRMED
                PurchaseOrderStatus.RECEIVED -> ActivityLifecycleState.COMPLETED
                else -> ActivityLifecycleState.INCOMING
            }

            val cleanTitle = when {
                po.title.contains("•") -> po.title.substringAfter("•").trim().replace(PO_TITLE_SUFFIX_REGEX, "")
                else -> po.title.ifBlank { "Items from ${po.supplierName}" }
            }
            val shortPo = formatShortPoCode(po.orderNumber)
            val shortSupplier = po.supplierName
                .replace(SUPPLIER_SUFFIX_REGEX, "")
                .trim()
                .ifBlank { "Supplier" }

            val schedule = po.estArrival.ifBlank { "Pending schedule" }

            val stats = when {
                po.totalWeight.isNotBlank() -> "${po.totalQuantity} Units • ${po.totalWeight} • $${String.format(Locale.US, "%.2f", po.totalAmount)}"
                else -> "${po.totalQuantity} Units • $${String.format(Locale.US, "%.2f", po.totalAmount)}"
            }

            val metadataLine = "$shortPo • $shortSupplier • $schedule"

            // Auto-resolve product photo by supplier map or quick title/SKU match
            val matchedProduct = productsBySupplier[po.supplierId]
                ?: products.find { prod ->
                    po.title.contains(prod.name, ignoreCase = true) ||
                    po.title.contains(prod.sku, ignoreCase = true)
                }
            val resolvedImage = matchedProduct?.imageUri
                ?: ProductImageHelper.getAutoMatchedResourceUri(po.orderNumber, po.title, null, po.supplierName)

            list.add(
                DashboardActivity(
                    id = "order_${po.id}",
                    sku = po.orderNumber,
                    rawTitle = po.title,
                    cleanTitle = cleanTitle,
                    metadataLine = metadataLine,
                    poNumber = shortPo,
                    scheduleText = schedule,
                    statsText = stats,
                    supplierShortName = shortSupplier,
                    lifecycleState = lifecycleState,
                    quantityDeltaText = "+${po.totalQuantity}",
                    isPositive = true,
                    orderId = po.id,
                    imageUri = resolvedImage,
                    supplierName = po.supplierName,
                    orderStatus = po.status
                )
            )
        }

        // 2. Map real transactions (most recent on top)
        val timeFormat = DASHBOARD_TIME_FORMAT.get() ?: SimpleDateFormat("hh:mm a", Locale.US)
        transactions.forEach { tx ->
            val isPositive = tx.quantityDelta >= 0
            val cleanTitle = ProductImageHelper.cleanOneWordTitle(tx.productName)
            val shortTx = "#TX-${tx.id.takeLast(4).uppercase()}"
            val timeStr = timeFormat.format(Date(tx.timestamp))
            val metadataLine = "$shortTx • Warehouse • Today, $timeStr"
            val lifecycleState = ActivityLifecycleState.COMPLETED

            val matchedProduct = productsBySku[tx.sku.lowercase(Locale.ROOT)]
            val resolvedImage = matchedProduct?.imageUri
                ?: ProductImageHelper.getAutoMatchedResourceUri(tx.sku, tx.productName, null, null)

            list.add(
                DashboardActivity(
                    id = tx.id,
                    sku = tx.sku,
                    rawTitle = tx.productName,
                    cleanTitle = cleanTitle,
                    metadataLine = metadataLine,
                    poNumber = shortTx,
                    scheduleText = "Today, $timeStr",
                    statsText = "${if (isPositive) "+" else ""}${tx.quantityDelta} Units • Direct Transfer",
                    supplierShortName = "Warehouse",
                    lifecycleState = lifecycleState,
                    quantityDeltaText = "${if (isPositive) "+" else ""}${tx.quantityDelta}",
                    isPositive = isPositive,
                    orderId = null,
                    imageUri = resolvedImage,
                    supplierName = "Warehouse"
                )
            )
        }
        list
    }

    var activeSegment by remember { mutableStateOf("All") }

    val filteredActivities = remember(allActivities, activeSegment) {
        when (activeSegment) {
            "In" -> allActivities.filter { it.isPositive || it.lifecycleState != ActivityLifecycleState.COMPLETED }
            "Out" -> allActivities.filter { !it.isPositive }
            else -> allActivities // "All"
        }
    }

    // Supplier Dropdown filter state
    var selectedSupplierFilter by remember { mutableStateOf("All Suppliers") }
    var isSupplierMenuExpanded by remember { mutableStateOf(false) }

    val availableSuppliers = remember(filteredActivities) {
        val names = filteredActivities
            .mapNotNull { it.supplierName?.trim() }
            .filter { it.isNotBlank() && it != "Internal Warehouse" && it != "Warehouse" }
            .distinct()
        listOf("All Suppliers") + names
    }

    val activitiesAfterSupplierFilter = remember(filteredActivities, selectedSupplierFilter) {
        if (selectedSupplierFilter == "All Suppliers") {
            filteredActivities
        } else {
            filteredActivities.filter {
                it.supplierName?.equals(selectedSupplierFilter, ignoreCase = true) == true ||
                it.supplierShortName.equals(selectedSupplierFilter, ignoreCase = true)
            }
        }
    }

    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder

    Column(modifier = modifier.fillMaxWidth()) {
        // Section Header Row: Title on Left, View all > on Right (Matching Target Screenshot 2)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Activity",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary
                )
                Text(
                    text = "(${activitiesAfterSupplierFilter.size})",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = textSecondary
                )
            }

            TextButton(
                onClick = onViewAll,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "View all >",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Single-Row Filter Strip: [ All | In | Out ] on Left, [ All Suppliers ˅ ] on Right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Segmented Pill: [ All | In | Out ]
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isDarkTheme) AppDarkBackground else Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val segments = listOf("All", "In", "Out")
                    segments.forEach { seg ->
                        val isSelected = activeSegment == seg
                        Surface(
                            onClick = { activeSegment = seg },
                            shape = RoundedCornerShape(999.dp),
                            color = if (isSelected) cardBg else Color.Transparent,
                            shadowElevation = 0.dp
                        ) {
                            Text(
                                text = seg,
                                fontSize = 12.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) textPrimary else textSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Supplier Filter Pill Dropdown: [ All Suppliers ▾ ]
            Box {
                Surface(
                    onClick = { isSupplierMenuExpanded = true },
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedSupplierFilter,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Filter by supplier",
                            tint = textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = isSupplierMenuExpanded,
                    onDismissRequest = { isSupplierMenuExpanded = false },
                    modifier = Modifier.background(cardBg)
                ) {
                    availableSuppliers.forEach { supplierOption ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = supplierOption,
                                    color = if (supplierOption == selectedSupplierFilter) AppPrimary else textPrimary,
                                    fontWeight = if (supplierOption == selectedSupplierFilter) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                selectedSupplierFilter = supplierOption
                                isSupplierMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (activitiesAfterSupplierFilter.isEmpty()) {
            val emptyTitle = when (selectedFilter) {
                "Incoming" -> "All Goods Orders Processed"
                "Inbound" -> "No Inbound Shipments"
                "Outbound" -> "No Outbound Orders"
                else -> "No Inventory Activity Yet"
            }
            val emptyDesc = when (selectedFilter) {
                "Incoming" -> "No pending supplier or warehouse requisitions at this moment."
                "Inbound" -> "Scan or register an inbound shipment to track receiving stock."
                "Outbound" -> "No sales dispatches or outgoing transfers currently recorded."
                else -> "Scan items or record inventory movement to start tracking logs."
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = AppEmerald,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = emptyTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = emptyDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                activitiesAfterSupplierFilter.take(5).forEach { activity ->
                    GoodsReqCard(
                        activity = activity,
                        isDarkTheme = isDarkTheme,
                        onClick = {
                            if (onActivityClick != null) {
                                onActivityClick(activity)
                            } else if (activity.orderId != null) {
                                onOrderClick?.invoke(activity.orderId)
                            }
                        },
                        onReceive = {
                            if (activity.orderId != null) {
                                onAcceptOrder?.invoke(activity.orderId)
                            }
                        }
                    )
                }
            }
        }
    }
}

/**
 * Redesigned Middleman Stock In Card matching the modern 3-row layout:
 * - Row 1: Status Badge Pill (Incoming: warm amber, Confirmed: soft indigo) + #PO-XXXX • Due in X days
 * - Row 2: 54dp Product Thumbnail + Title (16sp bold) + Supplier Full Name + Stats (Units • SKUs • Amount)
 * - Row 3: Storefront Icon + Supplier Short Name on left + Solid Pill Action Button (Accept / Receive) on right
 */
@Composable
private fun GoodsReqCard(
    activity: DashboardActivity,
    isDarkTheme: Boolean = false,
    onClick: () -> Unit = {},
    onReceive: () -> Unit = {}
) {
    val status = activity.orderStatus
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    val (statusText, statusColor) = when (status) {
        PurchaseOrderStatus.PENDING -> Pair("Pending Supplier", AppAmber)
        PurchaseOrderStatus.CONFIRMED -> Pair("Confirmed", M3PrimaryPurple)
        PurchaseOrderStatus.DELIVERED -> Pair("Transit", M3SecondaryBlue)
        PurchaseOrderStatus.RECEIVED -> Pair("Received", AppEmerald)
        else -> when (activity.lifecycleState) {
            ActivityLifecycleState.INCOMING -> Pair("Incoming", AppAmber)
            ActivityLifecycleState.CONFIRMED -> Pair("Confirmed", M3PrimaryPurple)
            ActivityLifecycleState.COMPLETED -> Pair("Received", AppEmerald)
        }
    }

    val headerRightText = if (activity.poNumber.isNotBlank() && activity.scheduleText.isNotBlank()) {
        "${activity.poNumber} · ${activity.scheduleText}"
    } else {
        activity.metadataLine
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Row 1: Status (Left) + #PO-0844 · Due in 2d (Right) (Matching Screenshot 1)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = statusText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )

                Text(
                    text = headerRightText,
                    fontSize = 13.sp,
                    color = textSecondary
                )
            }

            Spacer(Modifier.height(10.dp))

            // Row 2: Title (Left) + Accept CTA Button (Right) (Matching Screenshot 1)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activity.cleanTitle,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = "${activity.supplierShortName.ifBlank { "Supplier" }} · ${activity.quantityDeltaText}",
                        fontSize = 13.5.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(12.dp))

                // Right: Action driven strictly by the persisted order status (no optimistic local state)
                when (status) {
                    PurchaseOrderStatus.DELIVERED -> {
                        Button(
                            onClick = onReceive,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = M3PrimaryPurple,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Receive & Stock In",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    PurchaseOrderStatus.RECEIVED -> {
                        Text(
                            text = "Done",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF16A34A)
                        )
                    }
                    PurchaseOrderStatus.PENDING -> Text(
                        text = "Awaiting Supplier",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textSecondary
                    )
                    PurchaseOrderStatus.CONFIRMED -> Text(
                        text = "Awaiting Dispatch",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textSecondary
                    )
                    else -> Text(
                        text = if (activity.lifecycleState == ActivityLifecycleState.COMPLETED) "Done" else "Awaiting",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (activity.lifecycleState == ActivityLifecycleState.COMPLETED) Color(0xFF16A34A) else textSecondary
                    )
                }
            }
        }
    }
}

/**
 * Interactive Dialog displayed when a scanned barcode does not exist in local inventory.
 * Prompts user to register it and supports one-tap auto-import if online product metadata was found.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductNotFoundDialog(
    scannedSku: String,
    onlineProduct: OnlineProductData?,
    isFetchingOnline: Boolean,
    onDismiss: () -> Unit,
    onAddProduct: () -> Unit,
    onAutoImport: (OnlineProductData) -> Unit
) {
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                width = 44.dp,
                height = 5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                shape = CircleShape,
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.SearchOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Product Not in Inventory",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = scannedSku,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "This item does not exist in your inventory database.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Would you like to register and add this product now?",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isFetchingOnline) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Searching online catalog...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (onlineProduct != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CloudDone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Online Product Match Found",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = onlineProduct.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${onlineProduct.brand.ifBlank { "General" }} • ${onlineProduct.category} • $${String.format(Locale.US, "%.2f", onlineProduct.suggestedPrice)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onlineProduct != null) {
                    Button(
                        onClick = { onAutoImport(onlineProduct) },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Auto-Import (+10)", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onAddProduct,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Customize", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Button(
                        onClick = onAddProduct,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Product", fontWeight = FontWeight.Bold)
                    }
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ScannedSkuBanner(
    scannedSku: String,
    matchedItem: ProductEntity?,
    onlineProduct: OnlineProductData?,
    isFetchingOnline: Boolean,
    onClear: () -> Unit,
    onStockIn: (ProductEntity) -> Unit = {},
    onStockOut: (ProductEntity) -> Unit = {},
    onViewProduct: (() -> Unit)? = null,
    onImportOnline: (OnlineProductData) -> Unit,
    onAddNewProduct: (String, OnlineProductData?) -> Unit,
    currency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    isDarkTheme: Boolean = false
) {
    // Auto-dismiss alert after 6 seconds (lasts comfortably longer)
    LaunchedEffect(scannedSku, matchedItem) {
        if (matchedItem != null) {
            delay(6000)
            onClear()
        }
    }

    if (matchedItem != null) {
        // Redesigned Minimal Matched Product Alert Card (App UI)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, AppPrimary.copy(alpha = 0.55f)),
            shadowElevation = 3.dp
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                // Top Header Row: [✓ Matched Product] + SKU Barcode + Close (✕)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = AppEmerald.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = AppEmerald,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Matched Product",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "#${matchedItem.sku}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = AppPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Product Core Info: Thumbnail + Title + Subtitle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (onViewProduct != null) Modifier.clickable { onViewProduct() } else Modifier),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProductThumbnail(
                        product = matchedItem,
                        modifier = Modifier.size(52.dp),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = matchedItem.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val catDisplay = if (matchedItem.subcategory.isNotBlank()) "${matchedItem.category} > ${matchedItem.subcategory}" else matchedItem.category
                        val subtitle = if (matchedItem.brand.isNotBlank()) "by ${matchedItem.brand} • $catDisplay" else catDisplay
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                Spacer(modifier = Modifier.height(10.dp))

                // Bottom Row: Stock Left & Price at Bottom Right ONLY
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Minimal stock pill: "● 10 Pcs"
                    Surface(
                        color = AppEmerald.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, AppEmerald.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(AppEmerald)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${matchedItem.quantity} ${matchedItem.unit}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Price placed at the bottom right!
                    Text(
                        text = CurrencyFormatter.format(matchedItem.sellingPrice, currency, exchangeRate),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppPrimary
                    )
                }
            }
        }
    } else {
        // Lookup / Unmatched State
        val containerColor = when {
            isFetchingOnline -> MaterialTheme.colorScheme.secondaryContainer
            onlineProduct != null -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.errorContainer
        }

        val contentColor = when {
            isFetchingOnline -> MaterialTheme.colorScheme.onSecondaryContainer
            onlineProduct != null -> AppPrimary
            else -> MaterialTheme.colorScheme.onErrorContainer
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            color = containerColor,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, contentColor.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(contentColor.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isFetchingOnline) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = contentColor
                            )
                        } else if (onlineProduct != null) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isFetchingOnline -> "Looking Up Barcode: $scannedSku"
                                onlineProduct != null -> "Identified: ${onlineProduct.name}"
                                else -> "Scanned SKU: $scannedSku"
                            },
                            fontWeight = FontWeight.Bold,
                            color = contentColor,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                isFetchingOnline -> "Searching global product databases & local storage..."
                                onlineProduct != null -> "${onlineProduct.brand} • ${onlineProduct.category} • Online catalog data fetched!"
                                else -> "Product not found in online catalog or local inventory."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = contentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                when {
                    isFetchingOnline -> {
                        // In progress
                    }
                    onlineProduct != null -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onImportOnline(onlineProduct) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Import", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }

                            FilledTonalButton(
                                onClick = { onAddNewProduct(scannedSku, onlineProduct) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Register", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    else -> {
                        Button(
                            onClick = { onAddNewProduct(scannedSku, null) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Register SKU", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

internal fun getCategoryIcon(category: String): ImageVector {
    return when (category.lowercase(Locale.ROOT)) {
        "electronics" -> Icons.Default.Devices
        "accessories" -> Icons.Default.Headphones
        "furniture" -> Icons.Default.Chair
        "hardware" -> Icons.Default.Build
        "grocery" -> Icons.Default.ShoppingBasket
        "other" -> Icons.Default.Category
        else -> Icons.Default.Category
    }
}

@Composable
private fun InventoryItemCard(
    item: ProductEntity,
    isHighlighted: Boolean,
    isDarkTheme: Boolean = false,
    currency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    onQuantityChange: (Int) -> Unit,
    onCardClick: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onRequestSupply: (() -> Unit)? = null
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    val isOutOfStock = item.quantity <= 0
    val isLowStock = item.quantity in 1..item.reorderLevel

    val stockPillBg = when {
        isOutOfStock -> if (isDarkTheme) AppRose.copy(alpha = 0.16f) else M3StatusErrorBg
        isLowStock -> if (isDarkTheme) AppAmber.copy(alpha = 0.16f) else M3StatusPendingBg
        else -> if (isDarkTheme) AppEmerald.copy(alpha = 0.16f) else M3StatusDoneBg
    }
    val stockPillTextColor = when {
        isOutOfStock -> if (isDarkTheme) Color(0xFFF87171) else M3StatusErrorFg
        isLowStock -> if (isDarkTheme) Color(0xFFFBBF24) else M3StatusPendingFg
        else -> if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
    }
    val stockPillLabel = when {
        isOutOfStock -> "Out of stock"
        isLowStock -> "${item.quantity} in stock"
        else -> "${item.quantity} in stock"
    }

    val skuLabel = if (item.sku.startsWith("#")) item.sku else "#${item.sku}"

    Surface(
        onClick = { onCardClick?.invoke() },
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isHighlighted) 2.dp else 1.dp,
            color = if (isHighlighted) AppPrimary else cardBorder
        ),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Scanned Highlight Banner inside card
            if (isHighlighted) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = AppPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SCANNED BARCODE MATCH",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = AppPrimary
                        )
                    }
                }
            }

            // ROW 1: 52dp Thumbnail + Title (16sp ExtraBold) & Category/SKU + Options (···)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                ProductThumbnail(
                    product = item,
                    modifier = Modifier.size(52.dp),
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = "${item.category.ifBlank { "General" }}  ·  $skuLabel",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = { onCardClick?.invoke() },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription = "Options",
                        tint = textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = cardBorder)
            Spacer(modifier = Modifier.height(10.dp))

            // ROW 2: Price ($120.00 / Kg) on Left, Stock Badge & Contextual Restock on Right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Selling Price
                Text(
                    text = "${CurrencyFormatter.format(item.sellingPrice, currency, exchangeRate)} / ${item.unit}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = textPrimary
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Contextual + Restock Pill Button (ONLY for Low or Out of Stock)
                    if (isLowStock || isOutOfStock) {
                        Surface(
                            onClick = { onRequestSupply?.invoke() ?: onQuantityChange(10) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (isDarkTheme) AppAmber.copy(alpha = 0.16f) else M3StatusPendingBg
                        ) {
                            Text(
                                text = "+ Restock",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color(0xFFFBBF24) else M3StatusPendingFg,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }

                    // Stock Status Badge Pill
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = stockPillBg
                    ) {
                        Text(
                            text = stockPillLabel,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = stockPillTextColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact high-density list item row (~58dp height).
 * Maximizes screen real estate so users can view 8-10 items at once without scrolling.
 */
@Composable
private fun InventoryItemCompactRow(
    item: ProductEntity,
    isHighlighted: Boolean,
    isDarkTheme: Boolean = false,
    currency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    onQuantityChange: (Int) -> Unit,
    onCardClick: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    val isLowStock = item.quantity <= item.reorderLevel
    val stockPillBg = when {
        item.quantity <= 0 -> if (isDarkTheme) AppRose.copy(alpha = 0.16f) else M3StatusErrorBg
        isLowStock -> if (isDarkTheme) AppAmber.copy(alpha = 0.16f) else M3StatusPendingBg
        else -> if (isDarkTheme) AppEmerald.copy(alpha = 0.16f) else M3StatusDoneBg
    }
    val stockPillTextColor = when {
        item.quantity <= 0 -> if (isDarkTheme) Color(0xFFF87171) else M3StatusErrorFg
        isLowStock -> if (isDarkTheme) Color(0xFFFBBF24) else M3StatusPendingFg
        else -> if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
    }
    val stockPillLabel = when {
        item.quantity <= 0 -> "0 stock"
        isLowStock -> "Low: ${item.quantity} ${item.unit}"
        else -> "${item.quantity} in stock"
    }

    val skuLabel = if (item.sku.startsWith("#")) item.sku else "#${item.sku}"

    Surface(
        onClick = { onCardClick?.invoke() },
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isHighlighted) 2.dp else 1.dp,
            color = if (isHighlighted) AppPrimary else cardBorder
        ),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 42dp Thumbnail
            ProductThumbnail(
                product = item,
                modifier = Modifier.size(42.dp),
                shape = RoundedCornerShape(10.dp)
            )

            Spacer(modifier = Modifier.width(10.dp))

            // Title & Category/SKU
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.category.ifBlank { "General" },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDarkTheme) Color(0xFFA5B4FC) else AppPrimary
                    )
                    Text(
                        text = " • $skuLabel",
                        fontSize = 11.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Price & Stock status badge
            Column(
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "${CurrencyFormatter.format(item.sellingPrice, currency, exchangeRate)} / ${item.unit}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    color = Color(0xFF10B981)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = stockPillBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(stockPillTextColor)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stockPillLabel,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = stockPillTextColor
                        )
                    }
                }
            }
        }
    }
}

/**
 * 2-Column Grid Card (~180dp height).
 * Provides an e-commerce catalog style view displaying 4-6 products per screen.
 */
@Composable
private fun InventoryItemGridCard(
    item: ProductEntity,
    isHighlighted: Boolean,
    isDarkTheme: Boolean = false,
    currency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    onQuantityChange: (Int) -> Unit,
    onCardClick: (() -> Unit)? = null
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    val isLowStock = item.quantity <= item.reorderLevel
    val stockPillBg = when {
        item.quantity <= 0 -> if (isDarkTheme) AppRose.copy(alpha = 0.16f) else M3StatusErrorBg
        isLowStock -> if (isDarkTheme) AppAmber.copy(alpha = 0.16f) else M3StatusPendingBg
        else -> if (isDarkTheme) AppEmerald.copy(alpha = 0.16f) else M3StatusDoneBg
    }
    val stockPillTextColor = when {
        item.quantity <= 0 -> if (isDarkTheme) Color(0xFFF87171) else M3StatusErrorFg
        isLowStock -> if (isDarkTheme) Color(0xFFFBBF24) else M3StatusPendingFg
        else -> if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
    }
    val stockPillLabel = when {
        item.quantity <= 0 -> "0 stock"
        isLowStock -> "Low: ${item.quantity}"
        else -> "${item.quantity} in stock"
    }

    Surface(
        onClick = { onCardClick?.invoke() },
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isHighlighted) 2.dp else 1.dp,
            color = if (isHighlighted) AppPrimary else cardBorder
        ),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            // Centered Image with subtle background
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isDarkTheme) AppDarkCard else M3BgLightAlt),
                contentAlignment = Alignment.Center
            ) {
                ProductThumbnail(
                    product = item,
                    modifier = Modifier.size(74.dp),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Category tag
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = if (isDarkTheme) AppPrimary.copy(alpha = 0.2f) else M3TonalBlueSurface
            ) {
                Text(
                    text = item.category.ifBlank { "General" },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDarkTheme) Color(0xFFA5B4FC) else AppPrimary,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Title
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Price & Stock
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = CurrencyFormatter.format(item.sellingPrice, currency, exchangeRate),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    color = Color(0xFF10B981)
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = stockPillBg
                ) {
                    Text(
                        text = stockPillLabel,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = stockPillTextColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InventorySettingsScreen(
    totalSkus: Int,
    totalItems: Int,
    selectedCurrency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    onSelectCurrency: (AppCurrency) -> Unit = {},
    onSaveExchangeRate: (Double) -> Unit = {},
    paywayMerchantId: String = "ec000002",
    paywayApiKey: String = "",
    paywayIsSandbox: Boolean = true,
    paymentQrUri: String = "",
    paymentQrLabel: String = "POS STORE",
    onSavePaymentQr: (qrUri: String, label: String) -> Unit = { _, _ -> },
    onSavePaywayConfig: (merchantId: String, apiKey: String, isSandbox: Boolean) -> Unit = { _, _, _ -> },
    currentUser: UserEntity? = null,
    suppliers: List<SupplierEntity> = emptyList(),
    products: List<ProductEntity> = emptyList(),
    orders: List<PurchaseOrderEntity> = emptyList(),
    isDarkTheme: Boolean = false,
    onClearAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showEditRateSheet by remember { mutableStateOf(false) }
    var showPayWayConfigSheet by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var backendUrlInput by remember { mutableStateOf(LocalBackendClient.getBaseUrl(context)) }
    var backendStatusText by remember { mutableStateOf("Not checked") }
    var isBackendConnected by remember { mutableStateOf(false) }
    var isBackendBusy by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp)
    ) {
        Text(
            text = "Manage your local inventory storage and system preferences",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Currency & Exchange Rate Setting Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (isDarkTheme) AppDarkSurface else Color.White
            ),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                if (isDarkTheme) AppDarkOutline else M3CardBorder
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = AppPrimary.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CurrencyExchange,
                                contentDescription = null,
                                tint = AppPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Currency & Exchange Rate",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
                        )
                        Text(
                            text = "Choose display currency & configure conversion rate",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    color = if (isDarkTheme) AppDarkOutline else M3CardBorder
                )
                Spacer(modifier = Modifier.height(14.dp))

                // Active Currency Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Active Currency",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
                        )
                        Text(
                            text = "Prices show in ${selectedCurrency.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
                        )
                    }
                    CurrencySelectorPill(
                        currentCurrency = selectedCurrency,
                        onCurrencySelected = onSelectCurrency,
                        isDarkTheme = isDarkTheme
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Exchange Rate Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "USD to KHR Rate",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
                        )
                        val formattedRate = NumberFormat.getNumberInstance(Locale.US).format(exchangeRate.toLong())
                        Text(
                            text = "1 USD = $formattedRate KHR (៛)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) AppPrimaryLight else AppPrimary
                        )
                        Text(
                            text = "Default: 1 USD = 4,000 KHR",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
                        )
                    }

                    OutlinedButton(
                        onClick = { showEditRateSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AppPrimary.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppPrimary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Change", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ABA PayWay Gateway Setting Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (isDarkTheme) AppDarkSurface else Color.White
            ),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                if (isDarkTheme) AppDarkOutline else M3CardBorder
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (paymentQrUri.isNotBlank()) Color.White else if (isDarkTheme) AppDarkCard else M3TonalBlueSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (isDarkTheme) AppDarkOutline else M3CardBorder),
                        modifier = Modifier.size(48.dp)
                    ) {
                        if (paymentQrUri.isNotBlank()) {
                            AsyncImage(
                                model = paymentQrUri,
                                contentDescription = "Payment QR",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(3.dp)
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.QrCode2,
                                    contentDescription = null,
                                    tint = if (isDarkTheme) AppPrimaryLight else M3PrimaryPurple,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Payment QR",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
                        )
                        Text(
                            text = if (paymentQrUri.isNotBlank()) {
                                "${paymentQrLabel.ifBlank { "POS STORE" }} · Ready at checkout"
                            } else {
                                "Upload your bank / KHQR image"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (paymentQrUri.isNotBlank()) {
                                if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
                            } else if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
                        )
                    }
                    Button(
                        onClick = { showPayWayConfigSheet = true },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.2f) else M3TonalBlueSurface,
                            contentColor = if (isDarkTheme) AppPrimaryLight else M3PrimaryPurple
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (paymentQrUri.isNotBlank()) "Change" else "Upload",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Local FastAPI + SQLite Backend Sync Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (isDarkTheme) AppDarkSurface else Color.White
            ),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, if (isDarkTheme) AppDarkOutline else M3CardBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Local Backend (SQLite)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
                        )
                        Text(
                            text = backendStatusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isBackendConnected) {
                                if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
                            } else if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isBackendConnected) {
                            if (isDarkTheme) AppEmerald.copy(alpha = 0.16f) else M3StatusDoneBg
                        } else {
                            if (isDarkTheme) AppPrimary.copy(alpha = 0.2f) else M3TonalBlueSurface
                        }
                    ) {
                        Text(
                            text = if (isBackendConnected) "Online" else "Offline",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isBackendConnected) {
                                if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
                            } else if (isDarkTheme) AppPrimaryLight else M3PrimaryPurple,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = backendUrlInput,
                    onValueChange = { backendUrlInput = it },
                    label = { Text("Server URL", fontSize = 12.sp) },
                    placeholder = { Text("http://10.0.2.2:8000", fontSize = 13.sp, color = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary,
                        unfocusedTextColor = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary,
                        focusedBorderColor = M3PrimaryPurple,
                        unfocusedBorderColor = if (isDarkTheme) AppDarkOutline else M3CardBorder,
                        focusedLabelColor = if (isDarkTheme) AppPrimaryLight else M3PrimaryPurple,
                        unfocusedLabelColor = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted,
                        focusedContainerColor = if (isDarkTheme) AppDarkCard else M3BgLightAlt,
                        unfocusedContainerColor = if (isDarkTheme) AppDarkCard else M3BgLightAlt,
                        cursorColor = M3PrimaryPurple
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clean = LocalBackendClient.setBaseUrl(context, backendUrlInput)
                            backendUrlInput = clean
                            isBackendBusy = true
                            scope.launch {
                                val res = LocalBackendClient.checkHealth(clean, context = context)
                                isBackendConnected = res.isConnected
                                backendStatusText = res.message
                                isBackendBusy = false
                            }
                        },
                        enabled = !isBackendBusy,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, M3PrimaryPurple.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = M3PrimaryPurple),
                        modifier = Modifier.weight(1f).height(40.dp)
                    ) {
                        Text("Test", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            val clean = LocalBackendClient.setBaseUrl(context, backendUrlInput)
                            backendUrlInput = clean
                            isBackendBusy = true
                            backendStatusText = "Syncing..."
                            scope.launch {
                                val res = LocalBackendClient.pushLocalData(
                                    baseUrl = clean,
                                    currentUser = currentUser,
                                    suppliers = suppliers,
                                    products = products,
                                    orders = orders,
                                    context = context
                                )
                                isBackendConnected = res.isSuccess
                                backendStatusText = res.message
                                isBackendBusy = false
                                android.widget.Toast.makeText(context, res.message, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = !isBackendBusy,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = M3PrimaryPurple),
                        modifier = Modifier.weight(1f).height(40.dp)
                    ) {
                        if (isBackendBusy) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else {
                            Text("Sync Now", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Local Storage (Room DB)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$totalSkus SKUs registered • $totalItems items in stock",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Clear Database",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Permanently remove all products, stock quantities, and activity audit history logs from this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = { showConfirmDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear All Inventory Data", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showEditRateSheet) {
        EditExchangeRateBottomSheet(
            currentRate = exchangeRate,
            isDarkTheme = isDarkTheme,
            onSaveRate = { newRate ->
                onSaveExchangeRate(newRate)
                showEditRateSheet = false
            },
            onDismiss = { showEditRateSheet = false }
        )
    }

    if (showPayWayConfigSheet) {
        EditPayWaySettingsBottomSheet(
            currentQrUri = paymentQrUri,
            currentQrLabel = paymentQrLabel,
            isDarkTheme = isDarkTheme,
            onSaveQr = { uri, label ->
                onSavePaymentQr(uri, label)
                showPayWayConfigSheet = false
            },
            onDismiss = { showPayWayConfigSheet = false }
        )
    }

    if (showConfirmDialog) {
        val clearSheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showConfirmDialog = false },
            sheetState = clearSheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = {
                BottomSheetDefaults.DragHandle(
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    width = 44.dp,
                    height = 5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Clear All Data?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "This will permanently delete all inventory items and activity logs from this device. This action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showConfirmDialog = false },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            onClearAllData()
                            showConfirmDialog = false
                        },
                        modifier = Modifier.weight(1.3f).height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Clear Everything", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
