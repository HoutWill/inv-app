package com.example.inventoryapp.feature.inventory
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.PartnerConnectionWithUser
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderStatus
import com.example.inventoryapp.data.local.entity.StockTransactionEntity
import com.example.inventoryapp.data.local.entity.SupplierEntity
import com.example.inventoryapp.core.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val NOTIF_DATE_FORMAT = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMM d", Locale.US)
}

private val NOTIF_WHITESPACE_REGEX = Regex("\\s+")

data class NotificationItemData(
    val id: String,
    val title: String,
    val details: String,
    val timestampMs: Long,
    val timeAgo: String,
    val categoryLabel: String,
    val initials: String,
    val avatarBgColor: Color,
    val avatarTextColor: Color,
    val badgeIcon: ImageVector,
    val badgeBgColor: Color,
    val badgeTintColor: Color,
    val productRef: ProductEntity? = null,
    val orderRef: PurchaseOrderEntity? = null,
    val isPartnerRequest: Boolean = false
)

private fun formatRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    if (timestampMs <= 0L) return "Unknown"
    val diffMs = (nowMs - timestampMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        days < 7 -> "${days}d ago"
        else -> {
            val fmt = NOTIF_DATE_FORMAT.get() ?: SimpleDateFormat("MMM d", Locale.US)
            fmt.format(Date(timestampMs))
        }
    }
}

private fun initialsFromName(name: String, fallback: String): String {
    return name.trim().split(NOTIF_WHITESPACE_REGEX)
        .mapNotNull { it.firstOrNull()?.toString() }
        .take(2)
        .joinToString("")
        .ifBlank { fallback }
        .uppercase(Locale.ROOT)
}

/**
 * Notifications & Alerts Bottom Sheet driven strictly by real Room data:
 * - Low stock & out-of-stock products (real `updatedAt` timestamps; opens product details on tap)
 * - Purchase order status updates (real `updatedAt` timestamps & accurate status descriptions)
 * - Pending incoming partner connection requests (real `createdAt` timestamps)
 * - Working `MoreHoriz` menu (40dp target) with Mark as read/unread and Open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockNotificationsDialog(
    lowStockProducts: List<ProductEntity>,
    recentTransactions: List<StockTransactionEntity>,
    purchaseOrders: List<PurchaseOrderEntity> = emptyList(),
    suppliers: List<SupplierEntity> = emptyList(),
    partnerRequests: List<PartnerConnectionWithUser> = emptyList(),
    isDarkTheme: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    onDismiss: () -> Unit,
    onRestock: (ProductEntity, Int) -> Unit,
    onOpenProduct: (ProductEntity) -> Unit = {},
    onOpenOrder: (PurchaseOrderEntity) -> Unit = {},
    onOpenPartnerRequests: () -> Unit = {},
    onOpenSuppliers: () -> Unit = {},
    onViewAllCatalog: () -> Unit
) {
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedFilterIndex by remember { mutableIntStateOf(0) }
    var isDropdownExpanded by remember { mutableStateOf(false) }
    var readIds by remember { mutableStateOf(setOf<String>()) }

    val bgCard = if (isDarkTheme) AppDarkSurface else Color.White
    val unreadBg = if (isDarkTheme) AppDarkCard else M3TonalBlueSurfaceAlt
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val chipBg = if (isDarkTheme) AppDarkBackground else Color(0xFFF1F5F9)

    val notificationItems = remember(lowStockProducts, purchaseOrders, partnerRequests, isDarkTheme) {
        val now = System.currentTimeMillis()
        val list = mutableListOf<NotificationItemData>()

        // 1. Incoming Partner Requests
        partnerRequests.forEach { req ->
            val partnerName = req.partnerUser.fullName.ifBlank { req.partnerUser.uniqueCode }
            list.add(
                NotificationItemData(
                    id = "partner_${req.connection.id}",
                    title = partnerName,
                    details = if (req.connection.requestNote.isNotBlank()) {
                        "Partner request · \"${req.connection.requestNote}\""
                    } else {
                        "Sent a partner connection request (${req.partnerUser.uniqueCode})"
                    },
                    timestampMs = req.connection.createdAt,
                    timeAgo = formatRelativeTime(req.connection.createdAt, now),
                    categoryLabel = "Partner",
                    initials = initialsFromName(partnerName, "PR"),
                    avatarBgColor = if (isDarkTheme) Color(0xFF312E81).copy(alpha = 0.6f) else M3TonalBlueSurface,
                    avatarTextColor = if (isDarkTheme) AppPrimaryLight else M3PrimaryPurple,
                    badgeIcon = Icons.Outlined.PersonAdd,
                    badgeBgColor = M3PrimaryPurple,
                    badgeTintColor = Color.White,
                    isPartnerRequest = true
                )
            )
        }

        // 2. Out of Stock & Low Stock Items
        lowStockProducts.forEach { p ->
            val isOutOfStock = p.quantity <= 0
            list.add(
                NotificationItemData(
                    id = "prod_${p.id}",
                    title = p.name,
                    details = if (isOutOfStock) {
                        "Out of stock · 0 left (reorder at ${p.reorderLevel})"
                    } else {
                        "Low stock · ${p.quantity} left (reorder at ${p.reorderLevel})"
                    },
                    timestampMs = p.updatedAt,
                    timeAgo = formatRelativeTime(p.updatedAt, now),
                    categoryLabel = if (isOutOfStock) "Out of Stock" else "Low Stock",
                    initials = initialsFromName(p.name, "P"),
                    avatarBgColor = when {
                        isOutOfStock && isDarkTheme -> Color(0xFF7F1D1D).copy(alpha = 0.55f)
                        isOutOfStock -> M3StatusErrorBg
                        isDarkTheme -> Color(0xFF78350F).copy(alpha = 0.55f)
                        else -> M3StatusPendingBg
                    },
                    avatarTextColor = when {
                        isOutOfStock && isDarkTheme -> Color(0xFFF87171)
                        isOutOfStock -> M3StatusErrorFg
                        isDarkTheme -> Color(0xFFFBBF24)
                        else -> M3StatusPendingFg
                    },
                    badgeIcon = if (isOutOfStock) Icons.Default.Warning else Icons.Outlined.Inventory2,
                    badgeBgColor = if (isOutOfStock) M3StatusErrorFg else AppAmber,
                    badgeTintColor = Color.White,
                    productRef = p
                )
            )
        }

        // 3. Supplier Orders (Purchase Orders) with accurate status-specific copy
        purchaseOrders
            .filter { it.status != PurchaseOrderStatus.CANCELLED }
            .forEach { po ->
                val (statusLabel, details, badgeColor, badgeIcon) = when (po.status) {
                    PurchaseOrderStatus.DELIVERED -> Quad(
                        "Transit",
                        buildString {
                            append(po.supplierName.ifBlank { "Supplier" })
                            append(" · ${po.totalQuantity} units in transit")
                            if (po.carrierName.isNotBlank()) append(" via ${po.carrierName}")
                        },
                        M3SecondaryBlue,
                        Icons.Outlined.LocalShipping
                    )
                    PurchaseOrderStatus.CONFIRMED -> Quad(
                        "Confirmed",
                        "${po.supplierName.ifBlank { "Supplier" }} · ${po.totalQuantity} units confirmed",
                        M3PrimaryPurple,
                        Icons.Outlined.CheckCircle
                    )
                    PurchaseOrderStatus.RECEIVED -> Quad(
                        "Received",
                        "${po.supplierName.ifBlank { "Supplier" }} · ${po.totalQuantity} units received into stock",
                        AppEmerald,
                        Icons.Outlined.Inventory2
                    )
                    PurchaseOrderStatus.REJECTED -> Quad(
                        "Rejected",
                        "${po.supplierName.ifBlank { "Supplier" }} · order rejected",
                        M3StatusErrorFg,
                        Icons.Outlined.Cancel
                    )
                    else -> Quad(
                        "Pending",
                        "${po.supplierName.ifBlank { "Supplier" }} · ${po.totalQuantity} units awaiting confirmation",
                        AppAmber,
                        Icons.Outlined.Schedule
                    )
                }

                list.add(
                    NotificationItemData(
                        id = "po_${po.id}",
                        title = "${po.orderNumber} $statusLabel",
                        details = details,
                        timestampMs = po.updatedAt,
                        timeAgo = formatRelativeTime(po.updatedAt, now),
                        categoryLabel = "Order",
                        initials = initialsFromName(po.supplierName, "PO"),
                        avatarBgColor = if (isDarkTheme) Color(0xFF064E3B).copy(alpha = 0.55f) else M3StatusDoneBg,
                        avatarTextColor = if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg,
                        badgeIcon = badgeIcon,
                        badgeBgColor = badgeColor,
                        badgeTintColor = Color.White,
                        orderRef = po
                    )
                )
            }

        list.sortedByDescending { it.timestampMs }
    }

    val stockAlertCount = notificationItems.count { it.categoryLabel == "Out of Stock" || it.categoryLabel == "Low Stock" }
    val orderAlertCount = notificationItems.count { it.categoryLabel == "Order" }
    val partnerAlertCount = notificationItems.count { it.categoryLabel == "Partner" }

    val filteredNotifications = remember(notificationItems, selectedFilterIndex) {
        when (selectedFilterIndex) {
            1 -> notificationItems.filter { it.categoryLabel == "Out of Stock" || it.categoryLabel == "Low Stock" }
            2 -> notificationItems.filter { it.categoryLabel == "Order" }
            3 -> notificationItems.filter { it.categoryLabel == "Partner" }
            else -> notificationItems
        }
    }

    val openItemAction: (NotificationItemData) -> Unit = { item ->
        readIds = readIds + item.id
        when {
            item.isPartnerRequest -> onOpenPartnerRequests()
            item.productRef != null -> onOpenProduct(item.productRef)
            item.orderRef != null -> onOpenOrder(item.orderRef)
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
                color = if (isDarkTheme) textSecondary.copy(alpha = 0.4f) else M3DragHandle
            )
        },
        tonalElevation = 0.dp,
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
                        text = "$stockAlertCount stock · $orderAlertCount orders · $partnerAlertCount partners",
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
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Dropdown Filter Selector
            Box(modifier = Modifier.fillMaxWidth()) {
                val filterOptions = listOf(
                    "All (${notificationItems.size})",
                    "Stock Alerts ($stockAlertCount)",
                    "Orders ($orderAlertCount)",
                    "Partner Requests ($partnerAlertCount)"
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
                    containerColor = bgCard,
                    modifier = Modifier.fillMaxWidth(0.9f)
                ) {
                    filterOptions.forEachIndexed { index, option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option,
                                    fontSize = 14.sp,
                                    fontWeight = if (selectedFilterIndex == index) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedFilterIndex == index) M3PrimaryPurple else textPrimary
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

            // Subheader with unread count and optional Mark all read
            val unreadCount = filteredNotifications.count { it.id !in readIds }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Updates",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (unreadCount > 0) {
                        TextButton(
                            onClick = { readIds = readIds + filteredNotifications.map { it.id } },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.heightIn(min = 32.dp)
                        ) {
                            Text(
                                text = "Mark all read",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = M3PrimaryPurple
                            )
                        }
                    }
                    Text(
                        text = "${filteredNotifications.size} updates",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary
                    )
                }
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
                        .consumeBottomSheetNestedDismiss()
                ) {
                    items(filteredNotifications, key = { it.id }) { item ->
                        val isUnread = item.id !in readIds
                        NotificationCardRow(
                            item = item,
                            isUnread = isUnread,
                            unreadBg = unreadBg,
                            bgCard = bgCard,
                            borderCol = borderCol,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            onItemClick = { openItemAction(item) },
                            onToggleRead = {
                                readIds = if (isUnread) readIds + item.id else readIds - item.id
                            },
                            onOpen = { openItemAction(item) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun NotificationCardRow(
    item: NotificationItemData,
    isUnread: Boolean,
    unreadBg: Color,
    bgCard: Color,
    borderCol: Color,
    textPrimary: Color,
    textSecondary: Color,
    onItemClick: () -> Unit,
    onToggleRead: () -> Unit,
    onOpen: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        onClick = onItemClick,
        shape = RoundedCornerShape(16.dp),
        color = if (isUnread) unreadBg else bgCard,
        border = BorderStroke(1.dp, borderCol.copy(alpha = 0.6f)),
        shadowElevation = 0.dp,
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
                            color = item.avatarTextColor
                        )
                    }
                }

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
                Text(
                    text = "${item.title} — ${item.details}",
                    fontSize = 13.sp,
                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium,
                    color = textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 17.sp
                )

                Spacer(Modifier.height(3.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.timeAgo,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = M3PrimaryPurple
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

            Spacer(Modifier.width(4.dp))

            // Right Actions: Unread Dot + Working More Options Menu (40dp target)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (isUnread) {
                    Surface(
                        shape = CircleShape,
                        color = M3PrimaryPurple,
                        modifier = Modifier.size(8.dp)
                    ) {}
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreHoriz,
                            contentDescription = "More Options",
                            tint = textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = bgCard
                    ) {
                        DropdownMenuItem(
                            text = { Text("Open", color = textPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.OpenInNew,
                                    contentDescription = null,
                                    tint = M3PrimaryPurple,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onOpen()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isUnread) "Mark as read" else "Mark as unread",
                                    color = textPrimary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isUnread) Icons.Outlined.Done else Icons.Outlined.MarkEmailUnread,
                                    contentDescription = null,
                                    tint = textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleRead()
                            }
                        )
                    }
                }
            }
        }
    }
}
