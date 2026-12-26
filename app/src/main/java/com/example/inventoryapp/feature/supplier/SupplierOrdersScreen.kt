package com.example.inventoryapp.feature.supplier
import androidx.compose.ui.graphics.luminance
import android.widget.Toast
import com.example.inventoryapp.feature.dashboard.DrawerEdgeSwipeZone
import com.example.inventoryapp.feature.dashboard.EditProfileBottomSheet
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.R
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderStatus
import com.example.inventoryapp.data.local.entity.SupplierIssueStatus
import com.example.inventoryapp.data.local.entity.UserEntity
import com.example.inventoryapp.data.repository.OrderWithItems
import com.example.inventoryapp.core.components.PortalEmptyState
import com.example.inventoryapp.core.components.PortalOverviewCardItem
import com.example.inventoryapp.core.components.PortalOverviewSwipeRow
import com.example.inventoryapp.core.components.PortalSearchBar
import com.example.inventoryapp.core.components.PortalSummaryItem
import com.example.inventoryapp.core.components.PortalSummaryStrip
import com.example.inventoryapp.feature.dashboard.InventoryViewModel
import com.example.inventoryapp.feature.dashboard.InventoryViewModelFactory
import com.example.inventoryapp.feature.partner.ConnectPartnerBottomSheet
import com.example.inventoryapp.feature.partner.PartnerRequestsBottomSheet
import com.example.inventoryapp.feature.scanner.BarcodeScannerScreen
import com.example.inventoryapp.core.theme.*
import kotlinx.coroutines.launch
import java.util.Locale

private val SUPPLIER_WHITESPACE_REGEX = Regex("\\s+")

enum class SupplierScannerTarget {
    NONE,
    GENERAL_SCAN,
    CATALOG_SKU_SCAN,
    DISPATCH_TRACKING_SCAN,
    PACKING_CHECKLIST_SCAN
}

/**
 * Supplier Portal Main Coordinator Screen.
 * Orchestrates Orders, Catalog, Freight Shipments, Vendor Analytics, and Settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplierOrdersScreen(
    user: UserEntity,
    orders: List<PurchaseOrderEntity> = emptyList(),
    products: List<ProductEntity> = emptyList(),
    isDarkTheme: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    onToggleTheme: () -> Unit = {},
    onConfirmOrder: (String, String?) -> Unit = { _, _ -> },
    onRejectOrder: (String, String) -> Unit = { _, _ -> },
    onMarkDelivered: (orderId: String, trackingNumber: String?, carrier: String?, estArrival: String?, totalWeight: String?, note: String?) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateOrder: (orderId: String, title: String, quantity: Int, price: Double) -> Unit = { _, _, _, _ -> },
    onDeleteOrder: (String) -> Unit = {},
    onAddProduct: (ProductEntity) -> Unit = {},
    onUpdateProduct: (ProductEntity) -> Unit = {},
    onDeleteProduct: (ProductEntity) -> Unit = {},
    onLoadOrderDetails: suspend (String) -> OrderWithItems? = { null },
    onLogout: () -> Unit = {},
    onSwitchToMiddleman: (() -> Unit)? = null,
    viewModel: InventoryViewModel? = null,
    supplierViewModel: SupplierViewModel? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val effectiveViewModel = viewModel ?: androidx.lifecycle.viewmodel.compose.viewModel(
        factory = InventoryViewModelFactory(context.applicationContext as android.app.Application)
    )

    LaunchedEffect(user.id, supplierViewModel) {
        supplierViewModel?.bindSupplier(user.id)
    }

    val supplierUiState = supplierViewModel?.uiState?.collectAsState()?.value
    val activeSupplierState = supplierUiState?.takeIf { it.activeSupplierId == user.id }

    val partnerUiState by effectiveViewModel.partnerUiState.collectAsState()
    val useLegacySupplierFlows = supplierViewModel == null
    val incomingRequestsFlow = remember(user.id, useLegacySupplierFlows) {
        if (useLegacySupplierFlows) effectiveViewModel.observeIncomingRequests(user.id)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }
    val sentRequestsFlow = remember(user.id) { effectiveViewModel.observeSentRequests(user.id) }
    val activeConnectionsFlow = remember(user.id, useLegacySupplierFlows) {
        if (useLegacySupplierFlows) effectiveViewModel.observeActiveConnections(user.id)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }
    val pendingPartnerCountFlow = remember(user.id, useLegacySupplierFlows) {
        if (useLegacySupplierFlows) effectiveViewModel.observePendingIncomingCount(user.id)
        else kotlinx.coroutines.flow.flowOf(0)
    }
    val supplierIssuesFlow = remember(user.id, useLegacySupplierFlows) {
        if (useLegacySupplierFlows) effectiveViewModel.observeIssuesForSupplier(user.id)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }

    val legacyIncomingPartnerRequests by incomingRequestsFlow.collectAsState(initial = emptyList())
    val sentPartnerRequests by sentRequestsFlow.collectAsState(initial = emptyList())
    val legacyActivePartnerConnections by activeConnectionsFlow.collectAsState(initial = emptyList())
    val legacyPendingPartnerCount by pendingPartnerCountFlow.collectAsState(initial = 0)
    val legacySupplierIssues by supplierIssuesFlow.collectAsState(initial = emptyList())

    val resolvedOrders = activeSupplierState?.orders ?: orders
    val scopedFallbackProducts = remember(products, user.id) {
        products.filter { it.supplierId == user.id }
    }
    val resolvedProducts = activeSupplierState?.catalogProducts ?: scopedFallbackProducts
    val supplierIssues = activeSupplierState?.issues ?: legacySupplierIssues
    val incomingPartnerRequests = activeSupplierState?.incomingPartnerRequests ?: legacyIncomingPartnerRequests
    val activePartnerConnections = activeSupplierState?.activeConnections ?: legacyActivePartnerConnections
    val pendingPartnerCount = activeSupplierState?.pendingPartnerCount ?: legacyPendingPartnerCount
    val legacyOpenIssuesCount = remember(supplierIssues) {
        supplierIssues.count {
            it.status == SupplierIssueStatus.OPEN ||
                it.status == SupplierIssueStatus.ACKNOWLEDGED ||
                it.status == SupplierIssueStatus.REPLACEMENT_SENT
        }
    }
    val openIssuesCount = activeSupplierState?.openIssuesCount ?: legacyOpenIssuesCount
    val middlemanUsers by effectiveViewModel.middlemanUsers.collectAsState()

    fun handleConfirmOrder(orderId: String, orderNumber: String, note: String? = null) {
        if (supplierViewModel != null) {
            supplierViewModel.confirmOrder(orderId, note) { res ->
                if (res.isSuccess) {
                    Toast.makeText(context, "Order $orderNumber Accepted!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, res.exceptionOrNull()?.message ?: "Failed to confirm order", Toast.LENGTH_LONG).show()
                }
            }
        } else {
            onConfirmOrder(orderId, note)
            Toast.makeText(context, "Order $orderNumber Accepted!", Toast.LENGTH_SHORT).show()
        }
    }

    fun handleRejectOrder(orderId: String, orderNumber: String, reason: String = "Rejected by supplier") {
        if (supplierViewModel != null) {
            supplierViewModel.rejectOrder(orderId, reason) { res ->
                if (res.isSuccess) {
                    Toast.makeText(context, "Order $orderNumber Rejected.", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, res.exceptionOrNull()?.message ?: "Failed to reject order", Toast.LENGTH_LONG).show()
                }
            }
        } else {
            onRejectOrder(orderId, reason)
            Toast.makeText(context, "Order $orderNumber Rejected.", Toast.LENGTH_SHORT).show()
        }
    }

    fun handleDispatchOrder(
        orderId: String,
        orderNumber: String,
        tracking: String?,
        carrier: String?,
        eta: String?,
        weight: String?,
        note: String?
    ) {
        if (supplierViewModel != null) {
            supplierViewModel.dispatchOrder(orderId, tracking, carrier, eta, weight, note) { res ->
                if (res.isSuccess) {
                    Toast.makeText(context, "Dispatched $orderNumber via ${carrier.orEmpty().ifBlank { "carrier" }}!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, res.exceptionOrNull()?.message ?: "Failed to dispatch order", Toast.LENGTH_LONG).show()
                }
            }
        } else {
            onMarkDelivered(orderId, tracking, carrier, eta, weight, note)
            Toast.makeText(context, "Dispatched $orderNumber via ${carrier.orEmpty().ifBlank { "carrier" }}!", Toast.LENGTH_SHORT).show()
        }
    }

    suspend fun handleLoadOrderDetails(orderId: String): OrderWithItems? {
        return if (supplierViewModel != null) supplierViewModel.loadOrderDetails(orderId)
        else onLoadOrderDetails(orderId)
    }

    fun handleAdjustStock(prod: ProductEntity, delta: Int, note: String) {
        if (supplierViewModel != null) {
            supplierViewModel.adjustCatalogStock(prod, delta, note)
        } else {
            val type = if (delta > 0) "STOCK_IN" else "STOCK_OUT"
            effectiveViewModel.adjustStock(prod, delta, type, note)
        }
    }

    var isConnectPartnerOpen by remember { mutableStateOf(false) }
    var isPartnerRequestsOpen by remember { mutableStateOf(false) }
    var isEditProfileOpen by remember { mutableStateOf(false) }
    var issueMiddlemanFilter by remember { mutableStateOf<String?>(null) }

    // Active View Tab:
    // 0: Home (Orders), 1: Items (Wholesale Catalog), 2: Stats (Analytics), 3: Settings, 4: Middlemen List, 5: Issues from Middleman
    var activeViewTab by remember { mutableIntStateOf(0) }
    var selectedFilterIndex by remember { mutableIntStateOf(0) }

    // Drawer, Modals & Dialogs State
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var showNotificationSheet by remember { mutableStateOf(false) }
    var orderToEdit by remember { mutableStateOf<PurchaseOrderEntity?>(null) }
    var orderToDelete by remember { mutableStateOf<PurchaseOrderEntity?>(null) }
    var productToDelete by remember { mutableStateOf<ProductEntity?>(null) }
    var orderToDispatch by remember { mutableStateOf<PurchaseOrderEntity?>(null) }
    var orderToViewDetails by remember { mutableStateOf<PurchaseOrderEntity?>(null) }
    var detailedOrderWithItems by remember { mutableStateOf<OrderWithItems?>(null) }

    // Live Scanner & Search State
    var scannerTarget by remember { mutableStateOf(SupplierScannerTarget.NONE) }
    var scannedSkuForCatalog by remember { mutableStateOf("") }
    var scannedTrackingForDispatch by remember { mutableStateOf("") }
    var scannedSkuForPacking by remember { mutableStateOf<String?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var isSortAscending by remember { mutableStateOf(false) }

    // Catalog Modals
    var showAddCatalogItemDialog by remember { mutableStateOf(false) }
    var catalogItemToEdit by remember { mutableStateOf<ProductEntity?>(null) }
    var productToRestock by remember { mutableStateOf<ProductEntity?>(null) }
    var showQuickAddChoiceSheet by remember { mutableStateOf(false) }

    // Metrics calculations (exclude REJECTED/CANCELLED from total order value)
    val totalValue = remember(resolvedOrders) {
        resolvedOrders
            .filter { it.status != PurchaseOrderStatus.REJECTED && it.status != PurchaseOrderStatus.CANCELLED }
            .sumOf { it.totalAmount }
    }
    val inTransitCount = remember(resolvedOrders) { resolvedOrders.count { it.status == PurchaseOrderStatus.DELIVERED } }
    val pendingCount = remember(resolvedOrders) { resolvedOrders.count { it.status == PurchaseOrderStatus.PENDING } }
    val confirmedCount = remember(resolvedOrders) { resolvedOrders.count { it.status == PurchaseOrderStatus.CONFIRMED } }
    val completedCount = remember(resolvedOrders) { resolvedOrders.count { it.status == PurchaseOrderStatus.RECEIVED } }

    var selectedMiddlemanFilter by remember { mutableStateOf<String?>(null) }
    var showMiddlemenDropdown by remember { mutableStateOf(false) }
    var showSortDropdown by remember { mutableStateOf(false) }

    val middlemanDirectory = remember(middlemanUsers, activePartnerConnections, resolvedOrders, supplierIssues) {
        buildMiddlemanDirectory(
            middlemanUsers = middlemanUsers,
            activeConnections = activePartnerConnections,
            orders = resolvedOrders,
            issues = supplierIssues
        )
    }

    val availableMiddlemen = remember(resolvedOrders, middlemanDirectory) {
        val list = mutableListOf<String>()
        middlemanDirectory.forEach {
            if (it.displayName.isNotBlank() && !list.contains(it.displayName)) {
                list.add(it.displayName)
            }
        }
        resolvedOrders.forEach {
            val pic = it.picSender.trim()
            if (pic.isNotBlank() && !list.contains(pic)) {
                list.add(pic)
            }
        }
        list
    }

    var showStatusDropdown by remember { mutableStateOf(false) }

    val filterTabsList = remember(resolvedOrders.size, pendingCount, confirmedCount, inTransitCount, completedCount) {
        listOf(
            "All (${resolvedOrders.size})",
            "Pending ($pendingCount)",
            "Confirmed ($confirmedCount)",
            "Transit ($inTransitCount)",
            "Done ($completedCount)"
        )
    }

    val filteredOrders = remember(resolvedOrders, selectedFilterIndex, isSortAscending, searchQuery, selectedMiddlemanFilter) {
        val list = when (selectedFilterIndex) {
            1 -> resolvedOrders.filter { it.status == PurchaseOrderStatus.PENDING }
            2 -> resolvedOrders.filter { it.status == PurchaseOrderStatus.CONFIRMED }
            3 -> resolvedOrders.filter { it.status == PurchaseOrderStatus.DELIVERED }
            4 -> resolvedOrders.filter { it.status == PurchaseOrderStatus.RECEIVED }
            else -> resolvedOrders
        }.filter {
            if (searchQuery.isBlank()) true
            else it.orderNumber.contains(searchQuery, ignoreCase = true) || it.title.contains(searchQuery, ignoreCase = true)
        }.filter {
            if (selectedMiddlemanFilter == null) true
            else {
                val filterVal = selectedMiddlemanFilter!!
                val middlemanName = it.picSender.ifBlank { "Unknown" }
                middlemanName.contains(filterVal, ignoreCase = true) ||
                    filterVal.contains(middlemanName, ignoreCase = true)
            }
        }

        if (isSortAscending) {
            list.sortedBy { it.createdAt }
        } else {
            list.sortedWith(compareByDescending<PurchaseOrderEntity> {
                when (it.status) {
                    PurchaseOrderStatus.PENDING -> 3
                    PurchaseOrderStatus.CONFIRMED -> 2
                    PurchaseOrderStatus.DELIVERED -> 1
                    else -> 0
                }
            }.thenByDescending { it.createdAt })
        }
    }

    val filteredCatalogProducts = remember(resolvedProducts, searchQuery, isSortAscending) {
        val list = if (searchQuery.isBlank()) resolvedProducts
        else resolvedProducts.filter {
            it.name.contains(searchQuery, ignoreCase = true) || it.sku.contains(searchQuery, ignoreCase = true)
        }
        if (isSortAscending) list.sortedBy { it.costPrice } else list.sortedByDescending { it.updatedAt }
    }

    val existingSkus = remember(resolvedProducts) { resolvedProducts.map { it.sku }.toSet() }

    val initials = remember(user.fullName) {
        val parts = user.fullName.trim().split(SUPPLIER_WHITESPACE_REGEX).filter { it.isNotEmpty() }
        if (parts.size >= 2) {
            "${parts[0].first().uppercase()}${parts[1].first().uppercase()}"
        } else {
            user.fullName.trim().take(2).uppercase().ifBlank { "SP" }
        }
    }

    // Camera Barcode Scanner View Overlay with Full Contextual Target Dispatch
    if (scannerTarget != SupplierScannerTarget.NONE) {
        BarcodeScannerScreen(
            onBarcodeScanned = { scanned ->
                val clean = scanned.trim()
                when (scannerTarget) {
                    SupplierScannerTarget.GENERAL_SCAN -> {
                        scannerTarget = SupplierScannerTarget.NONE
                        // Check if matches order number or tracking
                        val matchedOrder = resolvedOrders.find {
                            it.orderNumber.contains(clean, ignoreCase = true) ||
                            (it.trackingNumber.isNotBlank() && it.trackingNumber.contains(clean, ignoreCase = true))
                        }
                        if (matchedOrder != null) {
                            orderToViewDetails = matchedOrder
                            scope.launch {
                                detailedOrderWithItems = handleLoadOrderDetails(matchedOrder.id)
                            }
                            Toast.makeText(context, "Matched Order: ${matchedOrder.orderNumber}", Toast.LENGTH_SHORT).show()
                        } else {
                            // Check if matches catalog product
                            val matchedProd = resolvedProducts.find { it.sku.contains(clean, ignoreCase = true) }
                            if (matchedProd != null) {
                                catalogItemToEdit = matchedProd
                                Toast.makeText(context, "Matched Catalog Item: ${matchedProd.name}", Toast.LENGTH_SHORT).show()
                            } else {
                                // Neither order nor catalog -> offer to register into wholesale catalog
                                scannedSkuForCatalog = clean
                                showAddCatalogItemDialog = true
                                Toast.makeText(context, "SKU '$clean' scanned. Add to Wholesale Catalog?", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                    SupplierScannerTarget.CATALOG_SKU_SCAN -> {
                        scannerTarget = SupplierScannerTarget.NONE
                        scannedSkuForCatalog = clean
                        showAddCatalogItemDialog = true
                        Toast.makeText(context, "Scanned SKU: $clean", Toast.LENGTH_SHORT).show()
                    }
                    SupplierScannerTarget.DISPATCH_TRACKING_SCAN -> {
                        scannerTarget = SupplierScannerTarget.NONE
                        scannedTrackingForDispatch = clean
                        Toast.makeText(context, "Waybill Scanned: $clean", Toast.LENGTH_SHORT).show()
                    }
                    SupplierScannerTarget.PACKING_CHECKLIST_SCAN -> {
                        scannerTarget = SupplierScannerTarget.NONE
                        scannedSkuForPacking = clean
                    }
                    SupplierScannerTarget.NONE -> {}
                }
            },
            onClose = {
                when (scannerTarget) {
                    SupplierScannerTarget.CATALOG_SKU_SCAN -> showAddCatalogItemDialog = true
                    else -> {}
                }
                scannerTarget = SupplierScannerTarget.NONE
            }
        )
        return
    }

    val bgMain = if (isDarkTheme) AppDarkBackground else AppLightBackground
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            SupplierDrawerSheet(
                userName = user.fullName.replace(" (Supplier)", ""),
                initials = initials,
                activeViewTab = activeViewTab,
                onTabSelected = { tab ->
                    activeViewTab = tab
                    scope.launch { drawerState.close() }
                },
                ordersCount = resolvedOrders.size,
                catalogCount = resolvedProducts.size,
                shipmentsCount = inTransitCount,
                middlemenCount = middlemanDirectory.size,
                openIssuesCount = openIssuesCount,
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                onCloseDrawer = { scope.launch { drawerState.close() } },
                onLogout = onLogout,
                onSwitchToMiddleman = onSwitchToMiddleman,
                onOpenShipments = {
                    scope.launch { drawerState.close() }
                    activeViewTab = 6
                },
                onOpenNotifications = {
                    scope.launch { drawerState.close() }
                    showNotificationSheet = true
                },
                pendingPartnerRequestsCount = pendingPartnerCount,
                onOpenPartnerNetwork = {
                    scope.launch { drawerState.close() }
                    isPartnerRequestsOpen = true
                },
                onEditProfile = {
                    scope.launch { drawerState.close() }
                    isEditProfileOpen = true
                }
            )
        }
    ) {
        var isBarsVisible by remember { mutableStateOf(true) }
        val nestedScrollConnection = remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    // Scrolling down (finger moves upward): hide bars to maximize screen estate
                    if (available.y < -12f) {
                        if (isBarsVisible) isBarsVisible = false
                    } else if (available.y > 12f) {
                        // Scrolling up (finger moves downward): reveal bars smoothly
                        if (!isBarsVisible) isBarsVisible = true
                    }
                    return Offset.Zero
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgMain)
                .nestedScroll(nestedScrollConnection)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Pinned Top App Bar (avoids Column height-animation relayout jank during LazyColumn scroll)
                SupplierTopBar(
                    userName = user.fullName.replace(" (Supplier)", ""),
                    initials = initials,
                    activeViewTab = activeViewTab,
                    ordersCount = resolvedOrders.size,
                    catalogCount = resolvedProducts.size,
                    shipmentsCount = inTransitCount,
                    pendingNotificationCount = pendingCount + openIssuesCount,
                    isDarkTheme = isDarkTheme,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onToggleTheme = onToggleTheme,
                    onOpenNotifications = { showNotificationSheet = true },
                    onOpenScanner = { scannerTarget = SupplierScannerTarget.GENERAL_SCAN },
                    onQuickAdd = null,
                    showTitleAndLogo = false,
                    pendingPartnerRequestsCount = pendingPartnerCount,
                    onOpenPartnerNetwork = { isPartnerRequestsOpen = true }
                )

                // Main Content Switching by Tab
                when (activeViewTab) {
                    0 -> {
                        // TAB 0: Clean Minimal Wholesale Orders & Catalog View (Home)
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(top = 10.dp, bottom = 170.dp)
                        ) {
                            // 1. Single Display-Only Hero Info Card (matches Middleman Home card, non-clickable)
                            item {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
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
                                            Text(
                                                text = "TOTAL ORDER VALUE",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White.copy(alpha = 0.85f),
                                                letterSpacing = 0.5.sp
                                            )
                                            Spacer(Modifier.height(10.dp))
                                            Text(
                                                text = "$${String.format(Locale.US, "%,.2f", totalValue)}",
                                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                                fontSize = 34.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                letterSpacing = (-0.5).sp
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = "$pendingCount pending  ·  $inTransitCount transit  ·  ${middlemanDirectory.size} ${if (middlemanDirectory.size == 1) "buyer" else "buyers"}",
                                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color.White.copy(alpha = 0.88f)
                                            )
                                        }
                                    }
                                }
                            }

                            // 2. Shared Search Bar with Barcode Scan (below hero card)
                            item {
                                PortalSearchBar(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    placeholder = "Search orders, SKU, buyer...",
                                    isDarkTheme = isDarkTheme,
                                    onScanClick = { scannerTarget = SupplierScannerTarget.GENERAL_SCAN }
                                )
                            }

                            // 2b. Display-only Alert Summary for Open Middleman Issue Reports
                            if (openIssuesCount > 0) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isDarkTheme) AppRose.copy(alpha = 0.16f) else Color(0xFFFEF2F2),
                                        border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.38f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = Color(0xFFEF4444).copy(alpha = 0.16f),
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.ReportProblem,
                                                        contentDescription = null,
                                                        tint = Color(0xFFEF4444),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = "$openIssuesCount Open Issue${if (openIssuesCount > 1) "s" else ""} from Middleman",
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                                )
                                                Text(
                                                    text = "Check the Report tab in the bottom bar for details",
                                                    fontSize = 11.5.sp,
                                                    color = textSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3. Compact Dropdown Filter Row (Status + Middleman + Sort — no clipped scrolling chips)
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Status Dropdown Pill
                                    Box(modifier = Modifier.weight(1f)) {
                                        val activeStatusLabel = when (selectedFilterIndex) {
                                            1 -> "Pending ($pendingCount)"
                                            2 -> "Confirmed ($confirmedCount)"
                                            3 -> "Transit ($inTransitCount)"
                                            4 -> "Done ($completedCount)"
                                            else -> "Status: All"
                                        }
                                        Surface(
                                            onClick = { showStatusDropdown = true },
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (selectedFilterIndex != 0) M3PrimaryPurple.copy(alpha = 0.12f) else cardBg,
                                            border = BorderStroke(1.dp, if (selectedFilterIndex != 0) M3PrimaryPurple else (if (isDarkTheme) AppDarkOutline else M3CardBorder)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = activeStatusLabel,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (selectedFilterIndex != 0) M3PrimaryPurple else textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Icon(
                                                    imageVector = Icons.Default.ArrowDropDown,
                                                    contentDescription = null,
                                                    tint = textSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = showStatusDropdown,
                                            onDismissRequest = { showStatusDropdown = false },
                                            modifier = Modifier.background(if (isDarkTheme) AppDarkSurface else Color.White)
                                        ) {
                                            filterTabsList.forEachIndexed { index, label ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            label,
                                                            color = textPrimary,
                                                            fontWeight = if (selectedFilterIndex == index) FontWeight.Bold else FontWeight.Normal
                                                        )
                                                    },
                                                    onClick = {
                                                        selectedFilterIndex = index
                                                        showStatusDropdown = false
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    // Middlemen Dropdown Pill
                                    Box(modifier = Modifier.weight(1.1f)) {
                                        Surface(
                                            onClick = { showMiddlemenDropdown = true },
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (selectedMiddlemanFilter != null) M3PrimaryPurple.copy(alpha = 0.12f) else cardBg,
                                            border = BorderStroke(1.dp, if (selectedMiddlemanFilter != null) M3PrimaryPurple else (if (isDarkTheme) AppDarkOutline else M3CardBorder)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = selectedMiddlemanFilter ?: "Middlemen",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (selectedMiddlemanFilter != null) M3PrimaryPurple else textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Icon(
                                                    imageVector = Icons.Default.ArrowDropDown,
                                                    contentDescription = null,
                                                    tint = textSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = showMiddlemenDropdown,
                                            onDismissRequest = { showMiddlemenDropdown = false },
                                            modifier = Modifier.background(if (isDarkTheme) AppDarkSurface else Color.White)
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("All Middlemen", color = textPrimary) },
                                                onClick = {
                                                    selectedMiddlemanFilter = null
                                                    showMiddlemenDropdown = false
                                                }
                                            )
                                            availableMiddlemen.forEach { middleman ->
                                                DropdownMenuItem(
                                                    text = { Text(middleman, color = textPrimary) },
                                                    onClick = {
                                                        selectedMiddlemanFilter = middleman
                                                        showMiddlemenDropdown = false
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    // Sort Dropdown Pill
                                    Box {
                                        Surface(
                                            onClick = { showSortDropdown = true },
                                            shape = RoundedCornerShape(999.dp),
                                            color = cardBg,
                                            border = BorderStroke(1.dp, if (isDarkTheme) AppDarkOutline else M3CardBorder)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.SwapVert,
                                                    contentDescription = "Sort",
                                                    tint = textSecondary,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = if (isSortAscending) "Oldest" else "Recent",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = textPrimary
                                                )
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = showSortDropdown,
                                            onDismissRequest = { showSortDropdown = false },
                                            modifier = Modifier.background(if (isDarkTheme) AppDarkSurface else Color.White)
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Recent", color = textPrimary) },
                                                onClick = {
                                                    isSortAscending = false
                                                    showSortDropdown = false
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Oldest", color = textPrimary) },
                                                onClick = {
                                                    isSortAscending = true
                                                    showSortDropdown = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // 4. Section Header: Orders (N)
                            item {
                                val sectionTitle = when (selectedFilterIndex) {
                                    1 -> "Pending (${filteredOrders.size})"
                                    2 -> "Confirmed (${filteredOrders.size})"
                                    3 -> "Transit (${filteredOrders.size})"
                                    4 -> "Done (${filteredOrders.size})"
                                    else -> "Orders (${filteredOrders.size})"
                                }
                                Text(
                                    text = sectionTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = textPrimary,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }

                            // 5. Orders List Items
                            if (filteredOrders.isEmpty()) {
                                item {
                                    PortalEmptyState(
                                        icon = Icons.Default.LocalShipping,
                                        title = "No orders yet",
                                        subtitle = "Purchase order requests from connected middlemen will appear here.",
                                        isDarkTheme = isDarkTheme
                                    )
                                }
                            } else {
                                items(
                                    items = filteredOrders,
                                    key = { it.id },
                                    contentType = { "supplier_order" }
                                ) { order ->
                                    SupplierDashboardCard(
                                        order = order,
                                        isDarkTheme = isDarkTheme,
                                        onAccept = {
                                            handleConfirmOrder(order.id, order.orderNumber, null)
                                        },
                                        onReject = {
                                            handleRejectOrder(order.id, order.orderNumber, "Rejected by supplier")
                                        },
                                        onSend = {
                                            orderToDispatch = order
                                        },
                                        onEdit = { orderToEdit = order },
                                        onDelete = { orderToDelete = order },
                                        onView = {
                                            orderToViewDetails = order
                                            scope.launch {
                                                detailedOrderWithItems = handleLoadOrderDetails(order.id)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    1 -> {
                        // TAB 1: Dedicated Wholesale Catalog Tab
                        SupplierCatalogTab(
                            products = resolvedProducts,
                            isDarkTheme = isDarkTheme,
                            isSortAscending = isSortAscending,
                            onToggleSort = { isSortAscending = !isSortAscending },
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            onAddProduct = {
                                scannedSkuForCatalog = ""
                                showAddCatalogItemDialog = true
                            },
                            onEditProduct = { catalogItemToEdit = it },
                            onDeleteProduct = { productToDelete = it },
                            onRestockProduct = { prod -> productToRestock = prod },
                            onQuantityChange = { prod, delta ->
                                val actualDelta = if (prod.quantity + delta < 0) -prod.quantity else delta
                                if (actualDelta != 0) {
                                    handleAdjustStock(prod, actualDelta, "Supplier catalog adjustment")
                                }
                            },
                            onScanClicked = {
                                scannerTarget = SupplierScannerTarget.CATALOG_SKU_SCAN
                            }
                        )
                    }
                    2 -> {
                        // TAB 2: Vendor Analytics & Performance Screen (Stats)
                        SupplierAnalyticsScreen(
                            orders = resolvedOrders,
                            products = resolvedProducts,
                            isDarkTheme = isDarkTheme
                        )
                    }
                    3 -> {
                        // TAB 3: Supplier Profile & Settings
                        SupplierSettingsScreen(
                            user = user,
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = onToggleTheme,
                            onLogout = onLogout
                        )
                    }
                    4 -> {
                        // TAB 4: Middleman List / Directory
                        SupplierMiddlemenScreen(
                            middlemen = middlemanDirectory,
                            orders = resolvedOrders,
                            issues = supplierIssues,
                            pendingPartnerRequestsCount = pendingPartnerCount,
                            incomingRequests = incomingPartnerRequests,
                            isDarkTheme = isDarkTheme,
                            onOpenConnectPartner = { isConnectPartnerOpen = true },
                            onAcceptRequest = { connId ->
                                if (supplierViewModel != null) {
                                    supplierViewModel.acceptPartnerRequest(connId) {
                                        Toast.makeText(context, "Partner request accepted", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    effectiveViewModel.acceptConnection(connId) {
                                        Toast.makeText(context, "Partner request accepted", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onDeclineRequest = { connId ->
                                if (supplierViewModel != null) {
                                    supplierViewModel.declinePartnerRequest(connId) {
                                        Toast.makeText(context, "Partner request declined", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    effectiveViewModel.declineConnection(connId) {
                                        Toast.makeText(context, "Partner request declined", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onDisconnectPartner = { connId ->
                                if (supplierViewModel != null) {
                                    supplierViewModel.disconnectPartner(connId) {
                                        Toast.makeText(context, "Partner disconnected", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    effectiveViewModel.disconnectPartner(connId) {
                                        Toast.makeText(context, "Partner disconnected", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onViewOrdersForMiddleman = { mmName ->
                                selectedMiddlemanFilter = mmName
                                selectedFilterIndex = 0
                                activeViewTab = 0
                            },
                            onViewIssuesForMiddleman = { mmName ->
                                issueMiddlemanFilter = mmName
                                activeViewTab = 5
                            }
                        )
                    }
                    5 -> {
                        // TAB 5: Report Issues from Middleman
                        SupplierIssuesScreen(
                            issues = supplierIssues,
                            initialMiddlemanFilter = issueMiddlemanFilter,
                            isDarkTheme = isDarkTheme,
                            onUpdateIssueStatus = { issueId, newStatus, response ->
                                if (supplierViewModel != null) {
                                    supplierViewModel.updateIssueStatus(issueId, newStatus, response)
                                } else {
                                    effectiveViewModel.updateSupplierIssueStatus(issueId, newStatus, response)
                                }
                            },
                            onFilterOrdersByMiddleman = { mmName ->
                                selectedMiddlemanFilter = mmName
                                selectedFilterIndex = 0
                                activeViewTab = 0
                            },
                            onViewOrderByNumber = { poNumber ->
                                val match = resolvedOrders.find { it.orderNumber.equals(poNumber, ignoreCase = true) }
                                if (match != null) {
                                    orderToViewDetails = match
                                } else {
                                    searchQuery = poNumber
                                    selectedFilterIndex = 0
                                    activeViewTab = 0
                                }
                            }
                        )
                    }
                    6 -> {
                        // TAB 6: Supplier Outbound Freight & Order Tracking
                        androidx.activity.compose.BackHandler { activeViewTab = 0 }
                        SupplierTrackingScreen(
                            orders = resolvedOrders,
                            isDarkTheme = isDarkTheme,
                            onViewOrder = { order -> orderToViewDetails = order },
                            onConfirmOrder = { order ->
                                handleConfirmOrder(order.id, order.orderNumber, null)
                            },
                            onDispatchOrder = { order -> orderToDispatch = order }
                        )
                    }
                }
            }


            // NOTE: Catalog tab (activeViewTab == 1) renders its own FAB inside CatalogItemsScreenComponent
            // to avoid duplicate overlapping '+' buttons.

            // Floating Bottom Navigation Dock with draw-phase hide/show on scroll
            val supplierBarProgress by animateFloatAsState(
                targetValue = if (isBarsVisible) 1f else 0f,
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                label = "SupplierBottomBarVisibility"
            )
            SupplierBottomBar(
                activeViewTab = activeViewTab,
                onTabSelected = { tab ->
                    if (tab == 5) {
                        issueMiddlemanFilter = null
                    }
                    activeViewTab = tab
                    isBarsVisible = true
                },
                onScanClicked = {
                    scannerTarget = SupplierScannerTarget.GENERAL_SCAN
                },
                openIssuesCount = openIssuesCount,
                middlemenCount = middlemanDirectory.size,
                onOpenMenu = {
                    scope.launch { drawerState.open() }
                },
                isDarkTheme = isDarkTheme,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
                    .graphicsLayer {
                        val p = supplierBarProgress
                        alpha = p
                        translationY = (1f - p) * size.height
                    }
            )

            // Left edge swipe zone to open navigation drawer without triggering Android system back
            DrawerEdgeSwipeZone(
                drawerState = drawerState,
                scope = scope,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(top = 80.dp, bottom = 90.dp)
            )
        }
    }

    // Modal 1: Supplier Notifications Sheet
    if (showNotificationSheet) {
        SupplierNotificationsSheet(
            orders = resolvedOrders,
            issues = supplierIssues,
            isDarkTheme = isDarkTheme,
            onOpenIssues = {
                issueMiddlemanFilter = null
                activeViewTab = 5
            },
            onOpenOrder = { order ->
                orderToViewDetails = order
                scope.launch {
                    detailedOrderWithItems = handleLoadOrderDetails(order.id)
                }
            },
            onDismiss = { showNotificationSheet = false }
        )
    }

    // Modal: Connect Partner (Middleman) Bottom Sheet
    if (isConnectPartnerOpen) {
        ConnectPartnerBottomSheet(
            currentUser = user,
            partnerUiState = partnerUiState,
            onSearch = { query -> effectiveViewModel.searchPartner(query, user) },
            onClearSearch = { effectiveViewModel.clearPartnerSearch() },
            onSendRequest = { target, note ->
                effectiveViewModel.sendConnectionRequest(user, target, note) { success ->
                    if (success) {
                        Toast.makeText(context, "Connection request sent to ${target.fullName}!", Toast.LENGTH_SHORT).show()
                    }
                }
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

    // Modal: Edit Profile Bottom Sheet
    if (isEditProfileOpen) {
        EditProfileBottomSheet(
            user = user,
            isDarkTheme = isDarkTheme,
            onDismiss = { isEditProfileOpen = false },
            onSave = { updatedName, updatedPhone, updatedCode ->
                effectiveViewModel.updateUserProfile(
                    userId = user.id,
                    fullName = if (updatedName.contains("(Supplier)")) updatedName else "$updatedName (Supplier)",
                    phoneNumber = updatedPhone,
                    uniqueCode = updatedCode
                ) { success, _ ->
                    if (success) {
                        isEditProfileOpen = false
                        Toast.makeText(context, "Profile updated successfully!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    // Modal: Partner Requests & Manage Connections Bottom Sheet
    if (isPartnerRequestsOpen) {
        PartnerRequestsBottomSheet(
            currentUser = user,
            incomingRequests = incomingPartnerRequests,
            sentRequests = sentPartnerRequests,
            activeConnections = activePartnerConnections,
            onAccept = { connectionId ->
                if (supplierViewModel != null) {
                    supplierViewModel.acceptPartnerRequest(connectionId) {
                        Toast.makeText(context, "Connected with Middleman!", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    effectiveViewModel.acceptConnection(connectionId) {
                        Toast.makeText(context, "Connected with Middleman!", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDecline = { connectionId ->
                if (supplierViewModel != null) {
                    supplierViewModel.declinePartnerRequest(connectionId) {
                        Toast.makeText(context, "Request declined", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    effectiveViewModel.declineConnection(connectionId) {
                        Toast.makeText(context, "Request declined", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onCancelSent = { connectionId ->
                effectiveViewModel.cancelConnectionRequest(connectionId) {
                    Toast.makeText(context, "Request cancelled", Toast.LENGTH_SHORT).show()
                }
            },
            onDisconnect = { connectionId ->
                if (supplierViewModel != null) {
                    supplierViewModel.disconnectPartner(connectionId) {
                        Toast.makeText(context, "Partner disconnected", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    effectiveViewModel.disconnectPartner(connectionId) {
                        Toast.makeText(context, "Partner disconnected", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onOpenAddPartner = {
                isPartnerRequestsOpen = false
                isConnectPartnerOpen = true
            },
            onDismiss = { isPartnerRequestsOpen = false },
            isDarkTheme = isDarkTheme
        )
    }

    // Modal 2: Detailed Order Breakdown & Packing Slip Sheet
    orderToViewDetails?.let { order ->
        val linkedOrderIssues = supplierIssues.filter {
            it.orderId == order.id || (it.orderNumber.isNotBlank() && it.orderNumber == order.orderNumber)
        }
        SupplierOrderDetailSheet(
            order = order,
            orderWithItems = detailedOrderWithItems,
            linkedIssues = linkedOrderIssues,
            isDarkTheme = isDarkTheme,
            packedItemSku = scannedSkuForPacking,
            onDismiss = {
                orderToViewDetails = null
                detailedOrderWithItems = null
                scannedSkuForPacking = null
            },
            onSend = {
                orderToViewDetails = null
                orderToDispatch = order
            },
            onAccept = {
                handleConfirmOrder(order.id, order.orderNumber, null)
            },
            onReject = {
                handleRejectOrder(order.id, order.orderNumber, "Rejected by supplier")
            },
            onRequestScanToPack = {
                scannerTarget = SupplierScannerTarget.PACKING_CHECKLIST_SCAN
            },
            onEditOrder = {
                val target = orderToViewDetails
                orderToViewDetails = null
                orderToEdit = target
            },
            onDeleteOrder = {
                val target = orderToViewDetails
                orderToViewDetails = null
                orderToDelete = target
            },
            onInspectIssue = { issue ->
                orderToViewDetails = null
                issueMiddlemanFilter = issue.middlemanName
                activeViewTab = 5
            }
        )
    }

    // Modal 3: Dispatch Outbound Freight Dialog
    orderToDispatch?.let { order ->
        DispatchOutboundDialog(
            order = order,
            initialTracking = scannedTrackingForDispatch,
            isDarkTheme = isDarkTheme,
            onDismiss = {
                orderToDispatch = null
                scannedTrackingForDispatch = ""
            },
            onRequestScanTracking = {
                scannerTarget = SupplierScannerTarget.DISPATCH_TRACKING_SCAN
            },
            onConfirmDispatch = { tracking, carrier, eta, weight, note ->
                handleDispatchOrder(order.id, order.orderNumber, tracking, carrier, eta, weight, note)
                orderToDispatch = null
                scannedTrackingForDispatch = ""
            }
        )
    }

    // Modal 5: Edit Order Dialog
    orderToEdit?.let { order ->
        EditOrderDialog(
            order = order,
            isDarkTheme = isDarkTheme,
            onDismiss = { orderToEdit = null },
            onSave = { title, qty, price ->
                onUpdateOrder(order.id, title, qty, price)
                orderToEdit = null
                Toast.makeText(context, "Updated ${order.orderNumber}!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Modal 6: Delete Order Confirmation Bottom Sheet (No AlertDialog!)
    orderToDelete?.let { order ->
        DeleteOrderBottomSheet(
            order = order,
            isDarkTheme = isDarkTheme,
            onDismiss = { orderToDelete = null },
            onConfirmDelete = {
                onDeleteOrder(order.id)
                orderToDelete = null
                Toast.makeText(context, "Order deleted.", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Modal 6b: Delete Product Confirmation Bottom Sheet (No AlertDialog!)
    productToDelete?.let { prod ->
        DeleteProductBottomSheet(
            product = prod,
            isDarkTheme = isDarkTheme,
            onDismiss = { productToDelete = null },
            onConfirmDelete = {
                if (supplierViewModel != null) {
                    supplierViewModel.deleteCatalogProduct(prod) { ok ->
                        if (ok) {
                            Toast.makeText(context, "Removed ${prod.name}", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Failed to remove ${prod.name}", Toast.LENGTH_LONG).show()
                        }
                    }
                } else {
                    onDeleteProduct(prod)
                    Toast.makeText(context, "Removed ${prod.name}", Toast.LENGTH_SHORT).show()
                }
                productToDelete = null
            }
        )
    }

    // Modal 7: Add Catalog Item Dialog
    if (showAddCatalogItemDialog) {
        AddCatalogProductDialog(
            initialSku = scannedSkuForCatalog,
            existingSkus = existingSkus,
            isDarkTheme = isDarkTheme,
            onDismiss = {
                showAddCatalogItemDialog = false
                scannedSkuForCatalog = ""
            },
            onRequestScanSku = {
                showAddCatalogItemDialog = false
                scannerTarget = SupplierScannerTarget.CATALOG_SKU_SCAN
            },
            onSave = { rawProd ->
                val newProd = if (rawProd.supplierId.isNullOrBlank()) rawProd.copy(supplierId = user.id) else rawProd
                when {
                    supplierViewModel != null -> {
                        supplierViewModel.addCatalogProduct(newProd) { success, err ->
                            if (success) {
                                showAddCatalogItemDialog = false
                                scannedSkuForCatalog = ""
                                Toast.makeText(context, "Added '${newProd.name}' to Wholesale Catalog!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, err ?: "Failed to add product", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                    viewModel != null -> {
                        viewModel.addProduct(newProd) { success, err ->
                            if (success) {
                                showAddCatalogItemDialog = false
                                scannedSkuForCatalog = ""
                                Toast.makeText(context, "Added '${newProd.name}' to Wholesale Catalog!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, err ?: "Failed to add product", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                    else -> {
                        onAddProduct(newProd)
                        showAddCatalogItemDialog = false
                        scannedSkuForCatalog = ""
                        Toast.makeText(context, "Added '${newProd.name}' to Wholesale Catalog!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    // Modal 8: Edit Catalog Item Dialog
    catalogItemToEdit?.let { prod ->
        EditCatalogProductDialog(
            product = prod,
            existingSkus = existingSkus,
            isDarkTheme = isDarkTheme,
            onDismiss = { catalogItemToEdit = null },
            onSave = { updatedProd ->
                if (supplierViewModel != null) {
                    supplierViewModel.updateCatalogProduct(updatedProd) { ok ->
                        if (ok) {
                            catalogItemToEdit = null
                            Toast.makeText(context, "Updated '${updatedProd.name}'!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Failed to update '${updatedProd.name}'", Toast.LENGTH_LONG).show()
                        }
                    }
                } else {
                    onUpdateProduct(updatedProd)
                    catalogItemToEdit = null
                    Toast.makeText(context, "Updated '${updatedProd.name}'!", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    // Modal 9: Quick Restock Quantity Dialog
    productToRestock?.let { prod ->
        RestockProductDialog(
            product = prod,
            isDarkTheme = isDarkTheme,
            onDismiss = { productToRestock = null },
            onRestockConfirmed = { qtyToAdd ->
                handleAdjustStock(prod, qtyToAdd, "Supplier catalog restock")
                productToRestock = null
                Toast.makeText(context, "Restocked +$qtyToAdd ${prod.unit} of ${prod.name}!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Modal 10: Top Bar Quick Actions Bottom Sheet
    if (showQuickAddChoiceSheet) {
        SupplierQuickActionSheet(
            isDarkTheme = isDarkTheme,
            onDismiss = { showQuickAddChoiceSheet = false },
            onAddProduct = {
                showQuickAddChoiceSheet = false
                scannedSkuForCatalog = ""
                showAddCatalogItemDialog = true
            },
            onScan = {
                showQuickAddChoiceSheet = false
                scannerTarget = SupplierScannerTarget.GENERAL_SCAN
            }
        )
    }
}

/**
 * Bottom Sheet opened by the top-bar '+' button, giving instant access to:
 * - Add Wholesale Product to catalog
 * - Scan Item Barcode
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplierQuickActionSheet(
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onAddProduct: () -> Unit,
    onScan: () -> Unit
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cardBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = if (isDarkTheme) AppDarkOutline else Color(0xFFCBD5E1)
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Quick Actions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            // Action 1: Add New Product to Catalog
            QuickActionOptionCard(
                title = "Add Wholesale Product",
                subtitle = "Register a new product, SKU, and wholesale price",
                icon = Icons.Default.AddBox,
                isDarkTheme = isDarkTheme,
                onClick = onAddProduct
            )

            // Action 2: Scan Barcode
            QuickActionOptionCard(
                title = "Scan Barcode / SKU",
                subtitle = "Scan physical item to look up, pack, or register",
                icon = Icons.Default.QrCodeScanner,
                isDarkTheme = isDarkTheme,
                onClick = onScan
            )
        }
    }
}

@Composable
private fun QuickActionOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight
    val cardBorder = if (isDarkTheme) AppDarkOutline else Color(0xFFE2E8F0)
    val cardBg = if (isDarkTheme) AppDarkBackground else Color(0xFFF8FAFC)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AppPrimary.copy(alpha = 0.15f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = AppPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = textSecondary
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Metric summary card matching the Behance "Supply Chain Mastery" reference mockup.
 * Displays value ("4 Items", "32 Items", etc.) with a clean label underneath.
 */
@Composable
fun SupplierMetricCard(
    value: String,
    label: String,
    isDarkTheme: Boolean,
    accentColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (accentColor != null) accentColor.copy(alpha = 0.4f)
        else if (isDarkTheme) AppDarkOutline else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val textPrimary = accentColor ?: if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = value,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = textSecondary
            )
        }
    }
}

@Composable
fun EmptyZeroState(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isDarkTheme: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = M3PrimaryPurple.copy(alpha = 0.65f),
                modifier = Modifier.size(48.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = textSecondary
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onAction,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = M3PrimaryPurple),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = actionLabel.removePrefix("+").trim().removePrefix("+").trim(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Swipe-Up Confirmation BottomSheet for deleting a purchase order.
 * Strictly complies with the user rule: Always Use Swipe-Up Modal Bottom Sheets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeleteOrderBottomSheet(
    order: PurchaseOrderEntity,
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight

    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cardBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = if (isDarkTheme) AppDarkOutline else Color(0xFFCBD5E1)
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEF4444).copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = Color(0xFFEF4444),
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Delete ${order.orderNumber}?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Are you sure you want to remove this purchase order? This action cannot be undone.",
                style = MaterialTheme.typography.bodyMedium,
                color = textSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = "Delete Order",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            TextButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text(
                    text = "Cancel",
                    color = textSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

/**
 * Swipe-Up Confirmation BottomSheet for deleting a catalog product.
 * Strictly complies with the user rule: Always Use Swipe-Up Modal Bottom Sheets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeleteProductBottomSheet(
    product: ProductEntity,
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight

    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cardBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = if (isDarkTheme) AppDarkOutline else Color(0xFFCBD5E1)
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEF4444).copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = Color(0xFFEF4444),
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Remove ${product.name}?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Are you sure you want to remove this item from your wholesale catalog? This cannot be undone.",
                style = MaterialTheme.typography.bodyMedium,
                color = textSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = "Delete Item",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            TextButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text(
                    text = "Cancel",
                    color = textSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }
        }
    }
}
