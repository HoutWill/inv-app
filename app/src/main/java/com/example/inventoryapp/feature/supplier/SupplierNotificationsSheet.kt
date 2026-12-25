package com.example.inventoryapp.feature.supplier
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderStatus
import com.example.inventoryapp.data.local.entity.SupplierIssueEntity
import com.example.inventoryapp.data.local.entity.SupplierIssueStatus
import com.example.inventoryapp.core.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private data class SupplierNotificationItemData(
    val id: String,
    val title: String,
    val details: String,
    val timeAgo: String,
    val timestamp: Long,
    val categoryLabel: String,
    val filterGroup: Int, // 1 = Issues, 2 = Pending, 3 = Transit, 4 = Completed
    val initials: String,
    val avatarBgColor: Color,
    val avatarFgColor: Color,
    val badgeIcon: ImageVector,
    val badgeBgColor: Color,
    val defaultUnread: Boolean,
    val issueRef: SupplierIssueEntity? = null,
    val orderRef: PurchaseOrderEntity? = null
)

/**
 * Supplier Notifications Modal Bottom Sheet, redesigned to match Middleman StockNotificationsDialog:
 * - Header: "Notifications" title, "X issues · Y orders" subtitle, circular 40dp X close button
 * - Filter dropdown pill: "All (N) ˅"
 * - Subheader row: "Today" / "Recent" on left, "X updates" on right
 * - List rows: pastel initials avatar + overlay status badge + inline Title — Details + purple time · category + unread dot + More (···)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplierNotificationsSheet(
    orders: List<PurchaseOrderEntity>,
    issues: List<SupplierIssueEntity> = emptyList(),
    isDarkTheme: Boolean = false,
    onOpenIssues: () -> Unit = {},
    onOpenOrder: (PurchaseOrderEntity) -> Unit = {},
    onDismiss: () -> Unit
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
    val chipBg = if (isDarkTheme) AppDarkBackground else M3BgLightAlt

    val notificationItems = remember(orders, issues) {
        val list = mutableListOf<SupplierNotificationItemData>()

        // 1. Open / In-Progress / Replacement-Sent Middleman Issues
        issues.filter {
            it.status == SupplierIssueStatus.OPEN ||
                it.status == SupplierIssueStatus.ACKNOWLEDGED ||
                it.status == SupplierIssueStatus.REPLACEMENT_SENT
        }.forEach { issue ->
            val ts = if (issue.updatedAt > 0L) issue.updatedAt else issue.createdAt
            val initials = extractInitials(issue.middlemanName, "IS")
            val isOpen = issue.status == SupplierIssueStatus.OPEN
            val isReplacement = issue.status == SupplierIssueStatus.REPLACEMENT_SENT
            list.add(
                SupplierNotificationItemData(
                    id = "issue_${issue.id}",
                    title = "${issue.issueCode} ${issue.issueType}",
                    details = "${issue.middlemanName} · ${issue.description.ifBlank { "Issue reported" }}",
                    timeAgo = formatRelativeTime(ts),
                    timestamp = ts,
                    categoryLabel = when {
                        isOpen -> "Issue"
                        isReplacement -> "Replacement"
                        else -> "Progress"
                    },
                    filterGroup = 1,
                    initials = initials,
                    avatarBgColor = when {
                        isOpen -> if (isDarkTheme) AppRose.copy(alpha = 0.22f) else M3StatusErrorBg
                        isReplacement -> if (isDarkTheme) M3SecondaryBlue.copy(alpha = 0.25f) else M3StatusTransitBg
                        else -> if (isDarkTheme) AppAmber.copy(alpha = 0.22f) else M3StatusPendingBg
                    },
                    avatarFgColor = when {
                        isOpen -> if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
                        isReplacement -> if (isDarkTheme) AppPrimaryLight else M3StatusTransitFg
                        else -> if (isDarkTheme) Color(0xFFFCD34D) else M3StatusPendingFg
                    },
                    badgeIcon = if (isReplacement) Icons.Default.LocalShipping else Icons.Default.ReportProblem,
                    badgeBgColor = when {
                        isOpen -> AppRose
                        isReplacement -> M3SecondaryBlue
                        else -> AppAmber
                    },
                    defaultUnread = true,
                    issueRef = issue
                )
            )
        }

        // 2. Purchase Orders (Pending, Confirmed, In Transit, Received)
        orders.filter { it.status != PurchaseOrderStatus.CANCELLED }.forEach { po ->
            val ts = if (po.updatedAt > 0L) po.updatedAt else po.createdAt
            val initials = extractInitials(po.supplierName, "PO")
            val qtyLabel = "${po.totalQuantity} units"
            val amountLabel = "$${String.format(Locale.US, "%.2f", po.totalAmount)}"

            when (po.status) {
                PurchaseOrderStatus.PENDING -> list.add(
                    SupplierNotificationItemData(
                        id = "po_${po.id}",
                        title = "${po.orderNumber} Pending",
                        details = "${po.title.ifBlank { "Restock order" }} · $qtyLabel · $amountLabel",
                        timeAgo = formatRelativeTime(ts),
                        timestamp = ts,
                        categoryLabel = "Order",
                        filterGroup = 2,
                        initials = initials,
                        avatarBgColor = if (isDarkTheme) AppAmber.copy(alpha = 0.22f) else M3StatusPendingBg,
                        avatarFgColor = if (isDarkTheme) Color(0xFFFCD34D) else M3StatusPendingFg,
                        badgeIcon = Icons.Default.AddShoppingCart,
                        badgeBgColor = AppAmber,
                        defaultUnread = true,
                        orderRef = po
                    )
                )

                PurchaseOrderStatus.CONFIRMED -> list.add(
                    SupplierNotificationItemData(
                        id = "po_${po.id}",
                        title = "${po.orderNumber} Confirmed",
                        details = "${po.title.ifBlank { "Ready to dispatch" }} · $qtyLabel",
                        timeAgo = formatRelativeTime(ts),
                        timestamp = ts,
                        categoryLabel = "Confirmed",
                        filterGroup = 2,
                        initials = initials,
                        avatarBgColor = if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.24f) else M3StatusConfirmedBg,
                        avatarFgColor = if (isDarkTheme) AppPrimaryLight else M3StatusConfirmedFg,
                        badgeIcon = Icons.Default.CheckCircle,
                        badgeBgColor = M3PrimaryPurple,
                        defaultUnread = true,
                        orderRef = po
                    )
                )

                PurchaseOrderStatus.DELIVERED -> list.add(
                    SupplierNotificationItemData(
                        id = "po_${po.id}",
                        title = "${po.orderNumber} Transit",
                        details = listOfNotNull(
                            po.carrierName.ifBlank { po.picSender.ifBlank { null } },
                            po.trackingNumber.ifBlank { null }?.let { "Tracking $it" }
                        ).joinToString(" · ").ifBlank { "$qtyLabel en route" },
                        timeAgo = formatRelativeTime(ts),
                        timestamp = ts,
                        categoryLabel = "Transit",
                        filterGroup = 3,
                        initials = initials,
                        avatarBgColor = if (isDarkTheme) M3SecondaryBlue.copy(alpha = 0.25f) else M3StatusTransitBg,
                        avatarFgColor = if (isDarkTheme) Color(0xFFC4B5FD) else M3StatusTransitFg,
                        badgeIcon = Icons.Default.LocalShipping,
                        badgeBgColor = M3SecondaryBlue,
                        defaultUnread = true,
                        orderRef = po
                    )
                )

                PurchaseOrderStatus.RECEIVED -> list.add(
                    SupplierNotificationItemData(
                        id = "po_${po.id}",
                        title = "${po.orderNumber} Received",
                        details = "Inspected & stocked · $qtyLabel",
                        timeAgo = formatRelativeTime(ts),
                        timestamp = ts,
                        categoryLabel = "Completed",
                        filterGroup = 4,
                        initials = initials,
                        avatarBgColor = if (isDarkTheme) AppEmerald.copy(alpha = 0.22f) else M3StatusDoneBg,
                        avatarFgColor = if (isDarkTheme) Color(0xFF6EE7B7) else M3StatusDoneFg,
                        badgeIcon = Icons.Default.CheckCircle,
                        badgeBgColor = AppEmerald,
                        defaultUnread = false,
                        orderRef = po
                    )
                )

                PurchaseOrderStatus.REJECTED -> list.add(
                    SupplierNotificationItemData(
                        id = "po_${po.id}",
                        title = "${po.orderNumber} Rejected",
                        details = po.supplierNote.ifBlank { "Order declined" },
                        timeAgo = formatRelativeTime(ts),
                        timestamp = ts,
                        categoryLabel = "Rejected",
                        filterGroup = 4,
                        initials = initials,
                        avatarBgColor = if (isDarkTheme) AppRose.copy(alpha = 0.22f) else M3StatusErrorBg,
                        avatarFgColor = if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg,
                        badgeIcon = Icons.Default.Close,
                        badgeBgColor = AppRose,
                        defaultUnread = false,
                        orderRef = po
                    )
                )

                PurchaseOrderStatus.CANCELLED -> Unit
            }
        }

        list.sortedByDescending { it.timestamp }
    }

    val issueCount = notificationItems.count { it.filterGroup == 1 }
    val pendingCount = notificationItems.count { it.filterGroup == 2 }
    val transitCount = notificationItems.count { it.filterGroup == 3 }
    val completedCount = notificationItems.count { it.filterGroup == 4 }
    val orderCount = pendingCount + transitCount + completedCount

    val filterOptions = listOf(
        "All (${notificationItems.size})",
        "Issues ($issueCount)",
        "Pending ($pendingCount)",
        "Transit ($transitCount)",
        "Completed ($completedCount)"
    )

    val filteredNotifications = remember(notificationItems, selectedFilterIndex) {
        if (selectedFilterIndex == 0) notificationItems
        else notificationItems.filter { it.filterGroup == selectedFilterIndex }
    }

    val sectionLabel = remember(filteredNotifications) {
        val now = System.currentTimeMillis()
        val hasToday = filteredNotifications.any { now - it.timestamp < TimeUnit.DAYS.toMillis(1) }
        if (hasToday || filteredNotifications.isEmpty()) "Today" else "Recent"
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
                color = if (isDarkTheme) AppDarkOutline else M3DragHandle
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
                        text = "$issueCount issues · $orderCount orders",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                    )
                }

                // Close (X) Button (40dp min touch target)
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

            // Dropdown Filter Selector: "All (N) ˅"
            Box(modifier = Modifier.fillMaxWidth()) {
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
                            color = textPrimary,
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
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
                                    color = if (selectedFilterIndex == index) M3PrimaryPurple else textPrimary,
                                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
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

            // Subheader: "Today" — "X updates"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = sectionLabel,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary
                )
                Text(
                    text = if (filteredNotifications.size == 1) "1 update" else "${filteredNotifications.size} updates",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = textSecondary,
                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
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
                        val isUnread = item.defaultUnread && item.id !in readIds
                        SupplierNotificationCardRow(
                            item = item,
                            isUnread = isUnread,
                            unreadBg = unreadBg,
                            bgCard = bgCard,
                            borderCol = borderCol,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            onItemClick = {
                                readIds = readIds + item.id
                                onDismiss()
                                when {
                                    item.issueRef != null -> onOpenIssues()
                                    item.orderRef != null -> onOpenOrder(item.orderRef)
                                }
                            },
                            onMarkRead = { readIds = readIds + item.id }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SupplierNotificationCardRow(
    item: SupplierNotificationItemData,
    isUnread: Boolean,
    unreadBg: Color,
    bgCard: Color,
    borderCol: Color,
    textPrimary: Color,
    textSecondary: Color,
    onItemClick: () -> Unit,
    onMarkRead: () -> Unit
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
                            color = item.avatarFgColor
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
                            tint = Color.White,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            // Middle Content Column
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Bold,
                                color = textPrimary,
                                fontSize = 13.5.sp
                            )
                        ) {
                            append(item.title)
                        }
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Normal,
                                color = textSecondary,
                                fontSize = 13.sp
                            )
                        ) {
                            append(" — ${item.details}")
                        }
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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

            Spacer(Modifier.width(6.dp))

            // Right Actions: Purple Unread Dot + More Options (···)
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(bgCard)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Open", fontSize = 14.sp, color = textPrimary) },
                            onClick = {
                                menuExpanded = false
                                onItemClick()
                            }
                        )
                        if (isUnread) {
                            DropdownMenuItem(
                                text = { Text("Mark as read", fontSize = 14.sp, color = textPrimary) },
                                onClick = {
                                    menuExpanded = false
                                    onMarkRead()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun extractInitials(name: String, fallback: String): String {
    return name.trim()
        .split(WHITESPACE_REGEX)
        .mapNotNull { it.firstOrNull()?.toString() }
        .take(2)
        .joinToString("")
        .ifBlank { fallback }
        .uppercase(Locale.ROOT)
}

private val WHITESPACE_REGEX = Regex("\\s+")

private val DATE_FORMAT_TL = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMM d", Locale.US)
}

private fun formatRelativeTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Now"
    val diffMs = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val mins = TimeUnit.MILLISECONDS.toMinutes(diffMs)
    val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    return when {
        mins < 1 -> "Just now"
        mins < 60 -> "${mins}m ago"
        hours < 24 -> "${hours}h ago"
        days == 1L -> "Yesterday"
        days < 7 -> "${days}d ago"
        else -> DATE_FORMAT_TL.get()?.format(Date(timestampMs)) ?: "Earlier"
    }
}
