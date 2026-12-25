package com.example.inventoryapp.feature.supplier
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderStatus
import com.example.inventoryapp.core.components.PortalDropdownPill
import com.example.inventoryapp.core.components.PortalEmptyState
import com.example.inventoryapp.core.components.PortalSearchBar
import com.example.inventoryapp.core.components.PortalSectionHeader
import com.example.inventoryapp.feature.orders.OrderTrackingCard
import com.example.inventoryapp.core.theme.*
import com.example.inventoryapp.core.util.AppCurrency
import com.example.inventoryapp.core.util.CurrencyFormatter

/**
 * Simple, unified Supplier Dispatch & Tracking screen built on shared PortalComponents.
 * Opens directly with search + status filter dropdown (counts inline), matching Items & Report.
 */
@Composable
fun SupplierTrackingScreen(
    orders: List<PurchaseOrderEntity>,
    isDarkTheme: Boolean = false,
    onViewOrder: (PurchaseOrderEntity) -> Unit = {},
    onConfirmOrder: (PurchaseOrderEntity) -> Unit = {},
    onDispatchOrder: (PurchaseOrderEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilterIndex by remember { mutableIntStateOf(0) }

    val transitCount = remember(orders) { orders.count { it.status == PurchaseOrderStatus.DELIVERED } }
    val readyCount = remember(orders) { orders.count { it.status == PurchaseOrderStatus.CONFIRMED } }
    val pendingCount = remember(orders) { orders.count { it.status == PurchaseOrderStatus.PENDING } }
    val receivedCount = remember(orders) { orders.count { it.status == PurchaseOrderStatus.RECEIVED } }

    val filterOptions = listOf(
        "All (${orders.size})",
        "Transit ($transitCount)",
        "Ready ($readyCount)",
        "Pending ($pendingCount)",
        "Received ($receivedCount)"
    )

    val filteredOrders = remember(orders, searchQuery, selectedFilterIndex) {
        orders.filter { order ->
            val matchesStatus = when (selectedFilterIndex) {
                1 -> order.status == PurchaseOrderStatus.DELIVERED
                2 -> order.status == PurchaseOrderStatus.CONFIRMED
                3 -> order.status == PurchaseOrderStatus.PENDING
                4 -> order.status == PurchaseOrderStatus.RECEIVED
                else -> true
            }
            val matchesQuery = searchQuery.isBlank() ||
                order.orderNumber.contains(searchQuery, ignoreCase = true) ||
                order.trackingNumber.contains(searchQuery, ignoreCase = true) ||
                order.title.contains(searchQuery, ignoreCase = true) ||
                order.picSender.contains(searchQuery, ignoreCase = true) ||
                order.carrierName.contains(searchQuery, ignoreCase = true)

            matchesStatus && matchesQuery
        }.sortedByDescending { it.updatedAt }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PortalSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search PO #, tracking, buyer...",
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
                PortalDropdownPill(
                    label = filterOptions[selectedFilterIndex],
                    options = filterOptions,
                    selectedIndex = selectedFilterIndex,
                    onSelected = { selectedFilterIndex = it },
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.widthIn(min = 124.dp)
                )
            }
        }

        item {
            PortalSectionHeader(
                title = "Shipments (${filteredOrders.size})",
                isDarkTheme = isDarkTheme
            )
        }

        if (filteredOrders.isEmpty()) {
            item {
                PortalEmptyState(
                    icon = Icons.Default.LocalShipping,
                    title = "No shipments",
                    subtitle = "Confirmed middleman orders will show here for dispatch and tracking.",
                    isDarkTheme = isDarkTheme
                )
            }
        } else {
            items(filteredOrders, key = { it.id }) { order ->
                OrderTrackingCard(
                    order = order,
                    partnerLabel = "Middleman",
                    partnerName = order.picSender.ifBlank { "Middleman" },
                    stepLabels = listOf("Ordered", "Confirmed", "Dispatched", "Received"),
                    isDarkTheme = isDarkTheme,
                    currency = AppCurrency.USD,
                    exchangeRate = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
                    primaryActionLabel = when (order.status) {
                        PurchaseOrderStatus.PENDING -> "Confirm"
                        PurchaseOrderStatus.CONFIRMED -> "Dispatch"
                        else -> "Details"
                    },
                    primaryActionIcon = when (order.status) {
                        PurchaseOrderStatus.PENDING -> Icons.Default.CheckCircle
                        PurchaseOrderStatus.CONFIRMED -> Icons.Default.LocalShipping
                        else -> null
                    },
                    primaryActionColor = when (order.status) {
                        PurchaseOrderStatus.CONFIRMED -> M3SecondaryBlue
                        else -> M3PrimaryPurple
                    },
                    onPrimaryAction = {
                        when (order.status) {
                            PurchaseOrderStatus.PENDING -> onConfirmOrder(order)
                            PurchaseOrderStatus.CONFIRMED -> onDispatchOrder(order)
                            else -> onViewOrder(order)
                        }
                    },
                    onCardClick = { onViewOrder(order) }
                )
            }
        }
    }
}
