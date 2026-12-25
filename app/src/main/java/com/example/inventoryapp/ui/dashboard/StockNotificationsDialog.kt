package com.example.inventoryapp.ui.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderStatus
import com.example.inventoryapp.data.local.entity.StockTransactionEntity
import com.example.inventoryapp.data.local.entity.SupplierEntity
import com.example.inventoryapp.ui.theme.*
import java.util.Locale

data class NotificationItemData(
    val id: String,
    val title: String,
    val details: String,
    val timeAgo: String,
    val categoryLabel: String,
    val initials: String,
    val avatarBgColor: Color,
    val badgeIcon: ImageVector,
    val badgeBgColor: Color,
    val badgeTintColor: Color,
    val isUnread: Boolean = true,
    val productRef: ProductEntity? = null,
    val orderRef: PurchaseOrderEntity? = null
)

/**
 * Redesigned Notifications & Alerts Bottom Sheet.
 * Matching the exact visual layout:
 * - Header: "Notifications" title, "X stock · Y supplier" subtitle, circular X close button
 * - Filter dropdown pill: "All (9) ˅"
 * - Subheader row: "Today" on left, "X updates" on right
 * - List rows: Avatar circle with initials + overlay badge icon + Title — Details line + Time in blue · Category + Blue unread dot + More Options (···)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockNotificationsDialog(
    lowStockProducts: List<ProductEntity>,
    recentTransactions: List<StockTransactionEntity>,
    purchaseOrders: List<PurchaseOrderEntity> = emptyList(),
    suppliers: List<SupplierEntity> = emptyList(),
    isDarkTheme: Boolean = isSystemInDarkTheme(),
    onDismiss: () -> Unit,
    onRestock: (ProductEntity, Int) -> Unit,
    onOpenOrder: (PurchaseOrderEntity) -> Unit = {},
    onOpenSuppliers: () -> Unit = {},
    onViewAllCatalog: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedFilterIndex by remember { mutableIntStateOf(0) }
    var isDropdownExpanded by remember { mutableStateOf(false) }

    val bgCard = if (isDarkTheme) AppDarkSurface else Color.White
    val unreadBg = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFF0F7FF)
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else Color(0xFF64748B)
    val borderCol = if (isDarkTheme) AppDarkOutline else Color(0xFFE2E8F0)
    val chipBg = if (isDarkTheme) AppDarkBackground else Color(0xFFF1F5F9)

    // Build notification data items
    val notificationItems = remember(lowStockProducts, purchaseOrders, recentTransactions) {
        val list = mutableListOf<NotificationItemData>()

        // 1. Out of Stock & Low Stock Items
        lowStockProducts.forEach { p ->
            val isOutOfStock = p.quantity <= 0
            val initials = p.name.split(" ").mapNotNull { it.firstOrNull()?.toString() }.take(2).joinToString("").ifBlank { "P" }.uppercase(Locale.ROOT)

            list.add(
                NotificationItemData(
                    id = "prod_${p.id}",
                    title = p.name,
                    details = if (isOutOfStock) "Out of stock · 0 left (reorder at ${p.reorderLevel})" else "Low stock · ${p.quantity} left (reorder at ${p.reorderLevel})",
                    timeAgo = if (isOutOfStock) "10m ago" else "45m ago",
                    categoryLabel = if (isOutOfStock) "Out of Stock" else "Low Stock",
                    initials = initials,
                    avatarBgColor = if (isOutOfStock) Color(0xFFFFE4E6) else Color(0xFFFEF3C7),
                    badgeIcon = if (isOutOfStock) Icons.Default.Warning else Icons.Default.Inventory2,
                    badgeBgColor = if (isOutOfStock) Color(0xFFEF4444) else Color(0xFFF59E0B),
                    badgeTintColor = Color.White,
                    isUnread = true,
                    productRef = p
                )
            )
        }

        // 2. Supplier Orders (Purchase Orders)
        purchaseOrders.filter { it.status != PurchaseOrderStatus.CANCELLED }.forEach { po ->
            val initials = po.supplierName.split(" ").mapNotNull { it.firstOrNull()?.toString() }.take(2).joinToString("").ifBlank { "PO" }.uppercase(Locale.ROOT)
            val statusLabel = when (po.status) {
                PurchaseOrderStatus.DELIVERED -> "Shipped"
                PurchaseOrderStatus.CONFIRMED -> "Confirmed"
                PurchaseOrderStatus.RECEIVED -> "Received"
                PurchaseOrderStatus.PENDING -> "Pending"
                PurchaseOrderStatus.REJECTED -> "Rejected"
                else -> "Update"
            }

            list.add(
                NotificationItemData(
                    id = "po_${po.id}",
                    title = "${po.orderNumber} $statusLabel",
                    details = "${po.supplierName} · ${po.totalQuantity} cartons dispatched",
                    timeAgo = "2m ago",
                    categoryLabel = "Order",
                    initials = initials,
                    avatarBgColor = Color(0xFFDCFCE7),
                    badgeIcon = Icons.Default.LocalShipping,
                    badgeBgColor = Color(0xFF10B981),
                    badgeTintColor = Color.White,
                    isUnread = true,
                    orderRef = po
                )
            )
        }

        // 3. Pricing Updates / Activity
        if (lowStockProducts.isNotEmpty()) {
            val p = lowStockProducts.first()
            list.add(
                NotificationItemData(
                    id = "price_${p.id}",
                    title = "Price update on ${p.name}",
                    details = "Wholesale dropped to $${String.format(Locale.US, "%.2f", p.costPrice)}/unit",
                    timeAgo = "18m ago",
                    categoryLabel = "Pricing",
                    initials = "PU",
                    avatarBgColor = Color(0xFFE0F2FE),
                    badgeIcon = Icons.Default.LocalOffer,
                    badgeBgColor = Color(0xFF7871F8),
                    badgeTintColor = Color.White,
                    isUnread = true
                )
            )
        }

        list
    }

    val stockAlertCount = notificationItems.count { it.categoryLabel == "Out of Stock" || it.categoryLabel == "Low Stock" }
    val supplierAlertCount = notificationItems.count { it.categoryLabel == "Order" }
    val pricingCount = notificationItems.count { it.categoryLabel == "Pricing" }

    val filteredNotifications = remember(notificationItems, selectedFilterIndex) {
        when (selectedFilterIndex) {
            1 -> notificationItems.filter { it.categoryLabel == "Out of Stock" || it.categoryLabel == "Low Stock" }
            2 -> notificationItems.filter { it.categoryLabel == "Order" }
            3 -> notificationItems.filter { it.categoryLabel == "Pricing" }
            else -> notificationItems
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = bgCard,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                width = 38.dp,
                height = 4.dp,
                color = textSecondary.copy(alpha = 0.35f)
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
        ) {
            // Header Row: Title & Subtitle + Close (X) Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Notifications",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        letterSpacing = (-0.3).sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "$stockAlertCount stock · $supplierAlertCount supplier",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary
                    )
                }

                // Close (X) Button
                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = chipBg,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Dropdown Filter Selector: "All (9) ˅"
            Box(modifier = Modifier.fillMaxWidth()) {
                val filterOptions = listOf(
                    "All (${notificationItems.size})",
                    "Stock Alerts ($stockAlertCount)",
                    "Supplier Updates ($supplierAlertCount)",
                    "Pricing Updates ($pricingCount)"
                )

                Surface(
                    onClick = { isDropdownExpanded = true },
                    shape = RoundedCornerShape(14.dp),
                    color = bgCard,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = filterOptions[selectedFilterIndex],
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )

                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Select Filter",
                            tint = textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = isDropdownExpanded,
                    onDismissRequest = { isDropdownExpanded = false },
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .background(bgCard)
                ) {
                    filterOptions.forEachIndexed { index, option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option,
                                    fontSize = 14.sp,
                                    fontWeight = if (selectedFilterIndex == index) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedFilterIndex == index) AppPrimary else textPrimary
                                )
                            },
                            onClick = {
                                selectedFilterIndex = index
                                isDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Subheader: "Today" — "7 updates"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Today",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary
                )
                Text(
                    text = "${filteredNotifications.size} updates",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = textSecondary
                )
            }

            // Notification List
            if (filteredNotifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsNone,
                            contentDescription = null,
                            tint = textSecondary,
                            modifier = Modifier.size(42.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "No notifications in this category",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    items(filteredNotifications, key = { it.id }) { item ->
                        NotificationCardRow(
                            item = item,
                            unreadBg = unreadBg,
                            bgCard = bgCard,
                            borderCol = borderCol,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            onItemClick = {
                                if (item.productRef != null) {
                                    onRestock(item.productRef, 10)
                                } else if (item.orderRef != null) {
                                    onOpenOrder(item.orderRef)
                                }
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun NotificationCardRow(
    item: NotificationItemData,
    unreadBg: Color,
    bgCard: Color,
    borderCol: Color,
    textPrimary: Color,
    textSecondary: Color,
    onItemClick: () -> Unit
) {
    Surface(
        onClick = onItemClick,
        shape = RoundedCornerShape(16.dp),
        color = if (item.isUnread) unreadBg else bgCard,
        border = BorderStroke(1.dp, borderCol.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Avatar Circle with Overlay Badge
            Box(
                modifier = Modifier.size(46.dp),
                contentAlignment = Alignment.BottomEnd
            ) {
                // Main Initials Avatar Circle
                Surface(
                    shape = CircleShape,
                    color = item.avatarBgColor,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = item.initials,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF1E293B)
                        )
                    }
                }

                // Overlay Badge Icon on bottom right
                Surface(
                    shape = CircleShape,
                    color = item.badgeBgColor,
                    border = BorderStroke(1.5.dp, bgCard),
                    modifier = Modifier.size(18.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = item.badgeIcon,
                            contentDescription = null,
                            tint = item.badgeTintColor,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            // Middle Content Column
            Column(modifier = Modifier.weight(1f)) {
                // Line 1: Title — Details
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = " — ${item.details}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(3.dp))

                // Line 2: Time (Blue) · Category (Muted Gray)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.timeAgo,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF7871F8) // Bright Purple
                    )
                    Text(
                        text = "  ·  ",
                        fontSize = 11.5.sp,
                        color = textSecondary
                    )
                    Text(
                        text = item.categoryLabel,
                        fontSize = 11.5.sp,
                        color = textSecondary
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            // Right Actions: Blue Unread Dot + More Options (···)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (item.isUnread) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF7871F8),
                        modifier = Modifier.size(8.dp)
                    ) {}
                }

                IconButton(
                    onClick = { /* More Options */ },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription = "More Options",
                        tint = textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
