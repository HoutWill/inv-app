package com.example.inventoryapp.ui.dashboard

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderStatus
import com.example.inventoryapp.ui.theme.*
import com.example.inventoryapp.util.AppCurrency
import com.example.inventoryapp.util.CurrencyFormatter
import com.example.inventoryapp.util.ProductThumbnail

/**
 * Pinduoduo-Inspired "My Orders" Order Tracking Screen.
 * Single Clean Status Filter Bar with Live Counts (No Duplicate Sub-Filter Row).
 */
@Composable
fun MiddlemanTrackingScreen(
    orders: List<PurchaseOrderEntity>,
    onBack: () -> Unit,
    onScanClicked: () -> Unit,
    onOrderClick: (String) -> Unit,
    onReceiveOrder: (String) -> Unit,
    onReportIssue: (PurchaseOrderEntity) -> Unit,
    isDarkTheme: Boolean = false,
    currency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0: All, 1: Pending, 2: Confirmed, 3: Transit, 4: Delivered

    val inTransitCount = remember(orders) { orders.count { it.status == PurchaseOrderStatus.DELIVERED } }
    val pendingCount = remember(orders) { orders.count { it.status == PurchaseOrderStatus.PENDING } }
    val confirmedCount = remember(orders) { orders.count { it.status == PurchaseOrderStatus.CONFIRMED } }
    val deliveredCount = remember(orders) { orders.count { it.status == PurchaseOrderStatus.RECEIVED } }

    val primaryTabs = listOf(
        "All (${orders.size})",
        "Pending ($pendingCount)",
        "Confirmed ($confirmedCount)",
        "Transit ($inTransitCount)",
        "Delivered ($deliveredCount)"
    )

    val filteredOrders = remember(orders, searchQuery, selectedTab) {
        orders.filter { order ->
            val matchesStatus = when (selectedTab) {
                1 -> order.status == PurchaseOrderStatus.PENDING
                2 -> order.status == PurchaseOrderStatus.CONFIRMED
                3 -> order.status == PurchaseOrderStatus.DELIVERED
                4 -> order.status == PurchaseOrderStatus.RECEIVED
                else -> true
            }

            val matchesQuery = searchQuery.isBlank() ||
                    order.orderNumber.contains(searchQuery, ignoreCase = true) ||
                    order.trackingNumber.contains(searchQuery, ignoreCase = true) ||
                    order.supplierName.contains(searchQuery, ignoreCase = true) ||
                    order.title.contains(searchQuery, ignoreCase = true)

            matchesStatus && matchesQuery
        }.sortedByDescending { it.updatedAt }
    }

    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDarkTheme) AppDarkBackground else M3BgLight)
    ) {
        // Top App Bar
        Surface(
            color = cardBg,
            shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = textPrimary
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "My Orders",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = M3StatusDoneFg,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "Verified POs · Fast restock & support",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = M3StatusDoneFg
                            )
                        }
                    }

                    IconButton(onClick = onScanClicked, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.QrCodeScanner,
                            contentDescription = "Scan Barcode",
                            tint = textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Single Unified Status Tab Bar with Live Counts
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    primaryTabs.forEachIndexed { index, title ->
                        val isSelected = selectedTab == index
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable { selectedTab = index }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = title,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (isSelected) M3PrimaryPurple else textSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .height(2.5.dp)
                                    .width(if (isSelected) 28.dp else 0.dp)
                                    .background(M3PrimaryPurple, shape = CircleShape)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Orders List
        if (filteredOrders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 60.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.LocalShipping,
                        contentDescription = null,
                        tint = textSecondary,
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "No orders in this status",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)
            ) {
                items(filteredOrders, key = { it.id }) { order ->
                    PinduoduoOrderCard(
                        order = order,
                        isDarkTheme = isDarkTheme,
                        currency = currency,
                        exchangeRate = exchangeRate,
                        onOrderClick = { onOrderClick(order.id) },
                        onReceiveOrder = { onReceiveOrder(order.id) },
                        onReportRefund = { onReportIssue(order) }
                    )
                }
            }
        }
    }
}

/**
 * Pinduoduo-Inspired Structured Order Card Component:
 * - Supplier Header Row
 * - Product Item Body + Green Assurance Badges
 * - PO ID + Payment Line
 * - Action Buttons Row (More, Refunds, Track, Primary #EA580C CTA)
 * - Live Courier Bottom Strip
 */
@Composable
private fun PinduoduoOrderCard(
    order: PurchaseOrderEntity,
    isDarkTheme: Boolean,
    currency: AppCurrency,
    exchangeRate: Double,
    onOrderClick: () -> Unit,
    onReceiveOrder: () -> Unit,
    onReportRefund: () -> Unit
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val innerBg = if (isDarkTheme) AppDarkBackground else Color(0xFFF8FAFC)
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    val (statusText, statusColor) = when (order.status) {
        PurchaseOrderStatus.DELIVERED -> Pair("In Delivery", Color(0xFFEA580C))
        PurchaseOrderStatus.CONFIRMED -> Pair("Confirmed by Supplier", Color(0xFF7871F8))
        PurchaseOrderStatus.RECEIVED -> Pair("Completed & Received", Color(0xFF16A34A))
        PurchaseOrderStatus.REJECTED -> Pair("Rejected", Color(0xFFDC2626))
        PurchaseOrderStatus.CANCELLED -> Pair("Cancelled", textSecondary)
        else -> Pair("Pending Supplier Confirmation", Color(0xFFD97706))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Row 1: Supplier Header + Chevron > + Status Text on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOrderClick() }
                ) {
                    Surface(
                        shape = CircleShape,
                        color = M3PrimaryPurple,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = order.supplierName.take(1).uppercase(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    Text(
                        text = order.supplierName.ifBlank { "Wholesale Supplier" },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.width(4.dp))

                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Text(
                    text = statusText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
            }

            Spacer(Modifier.height(10.dp))

            // Row 2: Product Thumbnail + Details + Variant/Weight + Price & Qty
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOrderClick() },
                verticalAlignment = Alignment.Top
            ) {
                // Product Thumbnail
                ProductThumbnail(
                    sku = order.orderNumber,
                    name = order.title,
                    category = "Wholesale",
                    imageUri = null,
                    modifier = Modifier.size(60.dp),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = order.title.ifBlank { "Wholesale Restock Batch" },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(3.dp))

                    Text(
                        text = "Variant: Master Case · ${order.totalWeight.ifBlank { "12 cartons" }}",
                        fontSize = 11.5.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(6.dp))

                    // Green Assurance Badges
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xFF16A34A).copy(alpha = 0.10f)
                        ) {
                            Text(
                                text = "Verified PO",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF16A34A),
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xFF16A34A).copy(alpha = 0.10f)
                        ) {
                            Text(
                                text = "7-day return",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF16A34A),
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CurrencyFormatter.format(order.totalAmount, currency, exchangeRate),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary
                    )
                    Text(
                        text = "x${order.totalQuantity}",
                        fontSize = 12.sp,
                        color = textSecondary
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Row 3: #PO ID on left + Paid Info on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#${order.orderNumber}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = textSecondary
                )

                Text(
                    text = "Total (${order.totalQuantity} items): Paid ${CurrencyFormatter.format(order.totalAmount, currency, exchangeRate)} (Free shipping)",
                    fontSize = 12.sp,
                    color = textSecondary
                )
            }

            Spacer(Modifier.height(12.dp))

            // Row 4: Action Buttons (More | Refunds | Track | Primary #EA580C CTA)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOrderClick,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, cardBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("More", fontSize = 12.sp, color = textSecondary)
                }

                OutlinedButton(
                    onClick = onReportRefund,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, cardBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("Refunds", fontSize = 12.sp, color = textPrimary, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = onOrderClick,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, cardBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("Track", fontSize = 12.sp, color = textPrimary, fontWeight = FontWeight.SemiBold)
                }

                Spacer(Modifier.weight(1f))

                // Primary Action Button (#EA580C Orange CTA)
                val (primaryLabel, primaryAction) = when (order.status) {
                    PurchaseOrderStatus.DELIVERED -> Pair("Order received") { onReceiveOrder() }
                    PurchaseOrderStatus.RECEIVED -> Pair("Reorder") { onOrderClick() }
                    else -> Pair("Confirm PO") { onOrderClick() }
                }

                Button(
                    onClick = primaryAction,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEA580C),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text(
                        text = primaryLabel,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Bottom Live Courier Strip
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = innerBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalShipping,
                        contentDescription = null,
                        tint = Color(0xFFEA580C),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when (order.status) {
                            PurchaseOrderStatus.DELIVERED -> "Live: Courier ${order.picSender.ifBlank { "Express Freight" }} in transit with tracking ${order.trackingNumber}"
                            PurchaseOrderStatus.RECEIVED -> "Completed: Item delivered and inspected into warehouse on-hand stock."
                            else -> "Processing: Supplier preparing shipment dispatch."
                        },
                        fontSize = 11.5.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
