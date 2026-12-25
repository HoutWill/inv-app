package com.example.inventoryapp.feature.orders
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderStatus
import com.example.inventoryapp.data.local.entity.SupplierPaymentStatus
import com.example.inventoryapp.core.theme.*
import com.example.inventoryapp.core.util.AppCurrency
import com.example.inventoryapp.core.util.CurrencyFormatter
import com.example.inventoryapp.core.util.ProductThumbnail

/**
 * Middleman "My Orders" Order Tracking Screen.
 * - Clean Purple M3 styling (no #EA580C orange)
 * - Status tabs aligned to PO lifecycle: All / Pending / Confirmed / Transit (DELIVERED) / Received (RECEIVED)
 * - Search bar filtering by PO number, tracking number, supplier name, title, or carrier
 * - Accurate payment status badge (never claims "Paid" on UNPAID orders)
 * - Real `order.carrierName` on courier strip
 * - Cancel PO action for PENDING orders with swipe-up confirmation ModalBottomSheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiddlemanTrackingScreen(
    orders: List<PurchaseOrderEntity>,
    onBack: () -> Unit,
    onScanClicked: () -> Unit,
    onOrderClick: (String) -> Unit,
    onReceiveOrder: (String) -> Unit,
    onReportIssue: (PurchaseOrderEntity) -> Unit,
    onCancelOrder: ((String) -> Unit)? = null,
    isDarkTheme: Boolean = false,
    currency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0: All, 1: Pending, 2: Confirmed, 3: Transit, 4: Received
    var pendingCancelOrder by remember { mutableStateOf<PurchaseOrderEntity?>(null) }

    val transitCount = remember(orders) { orders.count { it.status == PurchaseOrderStatus.DELIVERED } }
    val pendingCount = remember(orders) { orders.count { it.status == PurchaseOrderStatus.PENDING } }
    val confirmedCount = remember(orders) { orders.count { it.status == PurchaseOrderStatus.CONFIRMED } }
    val receivedCount = remember(orders) { orders.count { it.status == PurchaseOrderStatus.RECEIVED } }

    val primaryTabs = listOf(
        "All (${orders.size})",
        "Pending ($pendingCount)",
        "Confirmed ($confirmedCount)",
        "Transit ($transitCount)",
        "Received ($receivedCount)"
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
                order.title.contains(searchQuery, ignoreCase = true) ||
                order.carrierName.contains(searchQuery, ignoreCase = true)

            matchesStatus && matchesQuery
        }.sortedByDescending { it.updatedAt }
    }

    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val innerBg = if (isDarkTheme) AppDarkCard else M3BgLightAlt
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
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, cardBorder.copy(alpha = 0.5f)),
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
                                tint = if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "Purchase orders & restock tracking",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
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

        // Search Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = "Search PO, supplier, tracking, or carrier...",
                        fontSize = 13.sp,
                        color = textSecondary
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search",
                                tint = textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary,
                    focusedBorderColor = M3PrimaryPurple,
                    unfocusedBorderColor = cardBorder,
                    focusedContainerColor = cardBg,
                    unfocusedContainerColor = innerBg
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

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
                        text = if (searchQuery.isNotBlank()) "No orders match \"$searchQuery\"" else "No orders in this status",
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
                    MiddlemanOrderCard(
                        order = order,
                        isDarkTheme = isDarkTheme,
                        currency = currency,
                        exchangeRate = exchangeRate,
                        onOrderClick = { onOrderClick(order.id) },
                        onReceiveOrder = { onReceiveOrder(order.id) },
                        onReportIssue = { onReportIssue(order) },
                        onCancelRequest = if (onCancelOrder != null && order.status == PurchaseOrderStatus.PENDING) {
                            { pendingCancelOrder = order }
                        } else null
                    )
                }
            }
        }
    }

    // Cancel PO confirmation swipe-up sheet
    pendingCancelOrder?.let { targetOrder ->
        val cancelSheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { pendingCancelOrder = null },
            sheetState = cancelSheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = cardBg,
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
                    color = if (isDarkTheme) Color(0xFF7F1D1D).copy(alpha = 0.45f) else M3StatusErrorBg,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Cancel,
                            contentDescription = null,
                            tint = if (isDarkTheme) Color(0xFFF87171) else M3StatusErrorFg,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Cancel ${targetOrder.orderNumber}?",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "This pending purchase order to ${targetOrder.supplierName.ifBlank { "supplier" }} will be cancelled.",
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
                        onClick = { pendingCancelOrder = null },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Keep PO", fontWeight = FontWeight.Bold, color = textPrimary)
                    }
                    Button(
                        onClick = {
                            val id = targetOrder.id
                            pendingCancelOrder = null
                            onCancelOrder?.invoke(id)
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
                        Text("Cancel PO", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MiddlemanOrderCard(
    order: PurchaseOrderEntity,
    isDarkTheme: Boolean,
    currency: AppCurrency,
    exchangeRate: Double,
    onOrderClick: () -> Unit,
    onReceiveOrder: () -> Unit,
    onReportIssue: () -> Unit,
    onCancelRequest: (() -> Unit)? = null
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val innerBg = if (isDarkTheme) AppDarkBackground else M3BgLightAlt
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    val (statusText, statusColor) = when (order.status) {
        PurchaseOrderStatus.DELIVERED -> Pair("Transit", if (isDarkTheme) Color(0xFFC4B5FD) else M3StatusTransitFg)
        PurchaseOrderStatus.CONFIRMED -> Pair("Confirmed", if (isDarkTheme) Color(0xFFA5B4FC) else M3StatusConfirmedFg)
        PurchaseOrderStatus.RECEIVED -> Pair("Received", if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg)
        PurchaseOrderStatus.REJECTED -> Pair("Rejected", if (isDarkTheme) Color(0xFFF87171) else M3StatusErrorFg)
        PurchaseOrderStatus.CANCELLED -> Pair("Cancelled", textSecondary)
        else -> Pair("Pending", if (isDarkTheme) Color(0xFFFBBF24) else M3StatusPendingFg)
    }

    val isPaid = order.paymentStatus == SupplierPaymentStatus.PAID
    val paymentBadgeBg = if (isPaid) {
        if (isDarkTheme) Color(0xFF064E3B).copy(alpha = 0.45f) else M3StatusDoneBg
    } else {
        if (isDarkTheme) Color(0xFF78350F).copy(alpha = 0.45f) else M3StatusPendingBg
    }
    val paymentBadgeFg = if (isPaid) {
        if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
    } else {
        if (isDarkTheme) Color(0xFFFBBF24) else M3StatusPendingFg
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 0.dp,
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
                                text = order.supplierName.ifBlank { "S" }.take(1).uppercase(),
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

            // Row 2: Product Thumbnail + Details + Price & Qty
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOrderClick() },
                verticalAlignment = Alignment.Top
            ) {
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
                        text = buildString {
                            append(order.movementType.ifBlank { "Goods Inbound" })
                            if (order.totalWeight.isNotBlank()) {
                                append(" · ${order.totalWeight}")
                            }
                        },
                        fontSize = 11.5.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(6.dp))

                    // Real Payment Status Badge
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = paymentBadgeBg
                        ) {
                            Text(
                                text = order.paymentStatus.label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = paymentBadgeFg,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isDarkTheme) AppDarkCard else M3TonalBlueSurface
                        ) {
                            Text(
                                text = order.paymentMethod.name.replace("_", " "),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) AppPrimaryLight else M3PrimaryPurple,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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

            // Row 3: #PO ID on left + Total + accurate Payment Status on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#${order.orderNumber}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = M3SecondaryBlue
                )

                Text(
                    text = "${order.totalQuantity} units · ${order.paymentStatus.label} ${CurrencyFormatter.format(order.totalAmount, currency, exchangeRate)}",
                    fontSize = 12.sp,
                    color = textSecondary
                )
            }

            Spacer(Modifier.height(12.dp))

            // Row 4: Action Buttons (More | Report | Cancel PO if PENDING | Primary Purple CTA)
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
                    modifier = Modifier.height(40.dp)
                ) {
                    Text("More", fontSize = 12.sp, color = textSecondary)
                }

                if (onCancelRequest != null) {
                    OutlinedButton(
                        onClick = onCancelRequest,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, M3StatusErrorFg.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(40.dp)
                    ) {
                        Text(
                            text = "Cancel PO",
                            fontSize = 12.sp,
                            color = if (isDarkTheme) Color(0xFFF87171) else M3StatusErrorFg,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onReportIssue,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, cardBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(40.dp)
                    ) {
                        Text("Report", fontSize = 12.sp, color = textPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(Modifier.weight(1f))

                // Primary Action Button (M3PrimaryPurple)
                when (order.status) {
                    PurchaseOrderStatus.DELIVERED -> {
                        Button(
                            onClick = onReceiveOrder,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = M3PrimaryPurple,
                                contentColor = Color.White
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text("Receive", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    PurchaseOrderStatus.CONFIRMED -> {
                        Button(
                            onClick = onReceiveOrder,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = M3PrimaryPurple,
                                contentColor = Color.White
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text("Receive", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    PurchaseOrderStatus.RECEIVED -> {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isDarkTheme) Color(0xFF064E3B).copy(alpha = 0.45f) else M3StatusDoneBg,
                            modifier = Modifier.height(40.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = "Received",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
                                )
                            }
                        }
                    }
                    else -> {
                        Button(
                            onClick = onOrderClick,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = M3PrimaryPurple,
                                contentColor = Color.White
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text("Details", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Bottom Courier / Status Strip (uses order.carrierName, NOT picSender)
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
                        imageVector = Icons.Outlined.LocalShipping,
                        contentDescription = null,
                        tint = M3PrimaryPurple,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when (order.status) {
                            PurchaseOrderStatus.DELIVERED -> buildString {
                                append("Carrier: ${order.carrierName.ifBlank { "Courier pending" }}")
                                if (order.trackingNumber.isNotBlank()) {
                                    append(" · Tracking ${order.trackingNumber}")
                                }
                            }
                            PurchaseOrderStatus.RECEIVED -> "Received and stocked into warehouse inventory."
                            PurchaseOrderStatus.CONFIRMED -> "Confirmed by supplier — awaiting dispatch."
                            PurchaseOrderStatus.REJECTED -> order.supplierNote.ifBlank { "Rejected by supplier." }
                            PurchaseOrderStatus.CANCELLED -> "Order cancelled."
                            else -> "Awaiting supplier confirmation."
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
