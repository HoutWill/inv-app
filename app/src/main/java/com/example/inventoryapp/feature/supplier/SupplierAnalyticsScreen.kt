package com.example.inventoryapp.feature.supplier
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.DateRange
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
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderStatus
import com.example.inventoryapp.core.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class SupplierAnalyticsDateFilter(val label: String) {
    THIS_MONTH("This Month"),
    THIS_WEEK("This Week"),
    TODAY("Today"),
    ALL_TIME("All Time")
}

private enum class AnalyticsStatusFilter(val label: String) {
    ALL("All Orders"),
    PENDING("Pending"),
    CONFIRMED("Confirmed"),
    DELIVERED("Transit"),
    RECEIVED("Received")
}

/**
 * Minimal Supplier Analytics screen matching the 3-screen Material 3 mockup:
 * 1. Main Analytics: Title + Date Range pill + Filter pill + flat 2x2 KPI grid + Weekly Activity 7-bar chart
 * 2. Filter ModalBottomSheet: Reset, Period/Buyer/Status dropdowns, full-pill Apply CTA
 * 3. Select Dates ModalBottomSheet: Month calendar with purple start/end & tonal blue range strip
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplierAnalyticsScreen(
    orders: List<PurchaseOrderEntity>,
    products: List<ProductEntity>,
    isDarkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bgCard = if (isDarkTheme) AppDarkSurface else Color.White
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textMuted = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    // Active filter state
    var selectedPeriod by remember { mutableStateOf(SupplierAnalyticsDateFilter.THIS_MONTH) }
    var selectedBuyer by remember { mutableStateOf<String?>(null) }
    var selectedStatus by remember { mutableStateOf(AnalyticsStatusFilter.ALL) }

    // Custom date range (epoch ms at day boundaries, inclusive start / end)
    var rangeStartMillis by remember {
        mutableStateOf<Long?>(null)
    }
    var rangeEndMillis by remember {
        mutableStateOf<Long?>(null)
    }

    var showFilterSheet by remember { mutableStateOf(false) }
    var showDateSheet by remember { mutableStateOf(false) }

    val availableBuyers = remember(orders) {
        orders.map { it.picSender.trim() }.filter { it.isNotBlank() }.distinct().sorted()
    }

    // Human-readable date pill label
    val monthDayFormat = remember { SimpleDateFormat("MMM d", Locale.US) }
    val dayOnlyFormat = remember { SimpleDateFormat("d", Locale.US) }
    val datePillLabel = remember(selectedPeriod, rangeStartMillis, rangeEndMillis) {
        val s = rangeStartMillis
        val e = rangeEndMillis
        if (s != null && e != null) {
            val sc = Calendar.getInstance().apply { timeInMillis = s }
            val ec = Calendar.getInstance().apply { timeInMillis = e }
            if (sc.get(Calendar.MONTH) == ec.get(Calendar.MONTH) && sc.get(Calendar.YEAR) == ec.get(Calendar.YEAR)) {
                "${monthDayFormat.format(sc.time)} – ${dayOnlyFormat.format(ec.time)}"
            } else {
                "${monthDayFormat.format(sc.time)} – ${monthDayFormat.format(ec.time)}"
            }
        } else if (s != null) {
            monthDayFormat.format(Calendar.getInstance().apply { timeInMillis = s }.time)
        } else {
            selectedPeriod.label
        }
    }

    // Real working filter computation (remember-cached for smooth 4GB RAM scrolling)
    val filteredOrders = remember(orders, selectedPeriod, selectedBuyer, selectedStatus, rangeStartMillis, rangeEndMillis) {
        val nowCal = Calendar.getInstance()
        val (minTime, maxTime) = if (rangeStartMillis != null) {
            val start = startOfDay(rangeStartMillis!!)
            val end = endOfDay(rangeEndMillis ?: rangeStartMillis!!)
            start to end
        } else {
            when (selectedPeriod) {
                SupplierAnalyticsDateFilter.TODAY -> startOfDay(nowCal.timeInMillis) to endOfDay(nowCal.timeInMillis)
                SupplierAnalyticsDateFilter.THIS_WEEK -> {
                    val cal = startOfMondayWeek(nowCal)
                    cal.timeInMillis to Long.MAX_VALUE
                }
                SupplierAnalyticsDateFilter.THIS_MONTH -> {
                    val cal = (nowCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
                    startOfDay(cal.timeInMillis) to Long.MAX_VALUE
                }
                SupplierAnalyticsDateFilter.ALL_TIME -> 0L to Long.MAX_VALUE
            }
        }

        orders.filter { order ->
            val matchesDate = order.createdAt in minTime..maxTime
            val matchesBuyer = selectedBuyer == null || order.picSender.equals(selectedBuyer, ignoreCase = true)
            val matchesStatus = when (selectedStatus) {
                AnalyticsStatusFilter.ALL -> true
                AnalyticsStatusFilter.PENDING -> order.status == PurchaseOrderStatus.PENDING
                AnalyticsStatusFilter.CONFIRMED -> order.status == PurchaseOrderStatus.CONFIRMED
                AnalyticsStatusFilter.DELIVERED -> order.status == PurchaseOrderStatus.DELIVERED
                AnalyticsStatusFilter.RECEIVED -> order.status == PurchaseOrderStatus.RECEIVED
            }
            matchesDate && matchesBuyer && matchesStatus
        }
    }

    val activeOrders = remember(filteredOrders) {
        filteredOrders.filter {
            it.status != PurchaseOrderStatus.REJECTED && it.status != PurchaseOrderStatus.CANCELLED
        }
    }
    val revenue = remember(activeOrders) { activeOrders.sumOf { it.totalAmount } }
    val orderCount = filteredOrders.size
    val totalUnits = remember(activeOrders) { activeOrders.sumOf { it.totalQuantity } }
    val fulfilledRate = remember(activeOrders) {
        if (activeOrders.isEmpty()) 0
        else {
            val done = activeOrders.count {
                it.status == PurchaseOrderStatus.RECEIVED || it.status == PurchaseOrderStatus.DELIVERED
            }
            ((done.toDouble() / activeOrders.size.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        }
    }

    // Pure Compose 7-bar weekly activity math (Monday-anchored, locale-independent)
    val dayLabels = remember { listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") }
    val (dailyCounts, highlightIdx) = remember(activeOrders) {
        val nowCal = Calendar.getInstance()
        val todayIdx = (nowCal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        val weekStartCal = startOfMondayWeek(nowCal)
        val counts = IntArray(7) { idx ->
            val dayStart = (weekStartCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, idx) }.timeInMillis
            val dayEnd = (weekStartCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, idx + 1) }.timeInMillis
            activeOrders.count { it.createdAt in dayStart until dayEnd }
        }
        val peak = counts.indices.maxByOrNull { counts[it] } ?: todayIdx
        counts to (if ((counts.maxOrNull() ?: 0) > 0) peak else todayIdx)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp)
    ) {
        // 1. Header Title
        item {
            Text(
                text = "Analytics",
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        // 2. Date Range & Filter Pills
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { showDateSheet = true },
                    shape = CircleShape,
                    color = if (rangeStartMillis != null) M3PrimaryPurple.copy(alpha = 0.12f) else bgCard,
                    border = BorderStroke(1.dp, if (rangeStartMillis != null) M3PrimaryPurple else borderCol)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DateRange,
                            contentDescription = "Select Dates",
                            tint = if (rangeStartMillis != null) M3PrimaryPurple else textPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = datePillLabel,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (rangeStartMillis != null) M3PrimaryPurple else textPrimary
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                val hasActiveFilter = selectedBuyer != null || selectedStatus != AnalyticsStatusFilter.ALL
                Surface(
                    onClick = { showFilterSheet = true },
                    shape = CircleShape,
                    color = if (hasActiveFilter) M3PrimaryPurple.copy(alpha = 0.12f) else bgCard,
                    border = BorderStroke(1.dp, if (hasActiveFilter) M3PrimaryPurple else borderCol)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = "Filter",
                            tint = if (hasActiveFilter) M3PrimaryPurple else textPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = selectedBuyer ?: "All Buyers",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasActiveFilter) M3PrimaryPurple else textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // 3. Minimal Flat 2x2 KPI Grid (label + bold tabular figure)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CleanAnalyticsKpiCard(
                        label = "Revenue",
                        value = "$${String.format(Locale.US, "%,.2f", revenue)}",
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier.weight(1f)
                    )
                    CleanAnalyticsKpiCard(
                        label = "Orders",
                        value = "$orderCount",
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CleanAnalyticsKpiCard(
                        label = "Units",
                        value = String.format(Locale.US, "%,d", totalUnits),
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier.weight(1f)
                    )
                    CleanAnalyticsKpiCard(
                        label = "Fulfilled",
                        value = "$fulfilledRate%",
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Clean Weekly Activity 7-Bar Chart (Pure Compose Row + Box, zero chart library)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = bgCard,
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Weekly Activity",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                    Spacer(Modifier.height(18.dp))

                    val maxCount = (dailyCounts.maxOrNull() ?: 0).coerceAtLeast(1)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(136.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        dayLabels.forEachIndexed { idx, day ->
                            val count = dailyCounts[idx]
                            val ratio = if (count == 0) 0.14f else (count.toFloat() / maxCount.toFloat()).coerceIn(0.2f, 1f)
                            val isPeak = idx == highlightIdx
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(26.dp)
                                        .fillMaxHeight(ratio)
                                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                        .background(
                                            if (isPeak) M3PrimaryPurple
                                            else if (isDarkTheme) AppDarkCard
                                            else M3TonalBlueSurface
                                        )
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = day,
                                    fontSize = 11.sp,
                                    fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isPeak) textPrimary else textMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Filter ModalBottomSheet (Screen 2 in mockup)
    if (showFilterSheet) {
        AnalyticsFilterBottomSheet(
            initialPeriod = selectedPeriod,
            initialBuyer = selectedBuyer,
            initialStatus = selectedStatus,
            availableBuyers = availableBuyers,
            isDarkTheme = isDarkTheme,
            onDismiss = { showFilterSheet = false },
            onApply = { period, buyer, status ->
                if (period != selectedPeriod) {
                    rangeStartMillis = null
                    rangeEndMillis = null
                }
                selectedPeriod = period
                selectedBuyer = buyer
                selectedStatus = status
                showFilterSheet = false
            }
        )
    }

    // Select Dates Calendar Range ModalBottomSheet (Screen 3 in mockup)
    if (showDateSheet) {
        SelectDateRangeBottomSheet(
            initialStartMillis = rangeStartMillis,
            initialEndMillis = rangeEndMillis,
            isDarkTheme = isDarkTheme,
            onDismiss = { showDateSheet = false },
            onClear = {
                rangeStartMillis = null
                rangeEndMillis = null
                showDateSheet = false
            },
            onApply = { start, end ->
                rangeStartMillis = start
                rangeEndMillis = end
                showDateSheet = false
            }
        )
    }
}

@Composable
private fun CleanAnalyticsKpiCard(
    label: String,
    value: String,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val bgCard = if (isDarkTheme) AppDarkSurface else Color.White
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textMuted = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgCard,
        border = BorderStroke(1.dp, borderCol),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                color = textMuted
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnalyticsFilterBottomSheet(
    initialPeriod: SupplierAnalyticsDateFilter,
    initialBuyer: String?,
    initialStatus: AnalyticsStatusFilter,
    availableBuyers: List<String>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onApply: (SupplierAnalyticsDateFilter, String?, AnalyticsStatusFilter) -> Unit
) {
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBg = if (isDarkTheme) AppDarkSurface else Color.White
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textMuted = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    var draftPeriod by remember { mutableStateOf(initialPeriod) }
    var draftBuyer by remember { mutableStateOf(initialBuyer) }
    var draftStatus by remember { mutableStateOf(initialStatus) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                width = 36.dp,
                height = 4.dp,
                color = if (isDarkTheme) AppDarkOutline else M3DragHandle
            )
        },
        modifier = Modifier.navigationBarsPadding().imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Filter", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                TextButton(
                    onClick = {
                        draftPeriod = SupplierAnalyticsDateFilter.THIS_MONTH
                        draftBuyer = null
                        draftStatus = AnalyticsStatusFilter.ALL
                    }
                ) {
                    Text("Reset", color = M3PrimaryPurple, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                }
            }

            FilterSelectBox(
                label = "Period",
                value = draftPeriod.label,
                options = SupplierAnalyticsDateFilter.entries.map { it.label },
                onOptionSelected = { idx -> draftPeriod = SupplierAnalyticsDateFilter.entries[idx] },
                cardBg = sheetBg,
                borderCol = borderCol,
                textPrimary = textPrimary,
                textMuted = textMuted
            )

            val buyerOptions = remember(availableBuyers) { listOf("All Buyers") + availableBuyers }
            FilterSelectBox(
                label = "Buyer",
                value = draftBuyer ?: "All Buyers",
                options = buyerOptions,
                onOptionSelected = { idx -> draftBuyer = if (idx == 0) null else buyerOptions[idx] },
                cardBg = sheetBg,
                borderCol = borderCol,
                textPrimary = textPrimary,
                textMuted = textMuted
            )

            FilterSelectBox(
                label = "Status",
                value = draftStatus.label,
                options = AnalyticsStatusFilter.entries.map { it.label },
                onOptionSelected = { idx -> draftStatus = AnalyticsStatusFilter.entries[idx] },
                cardBg = sheetBg,
                borderCol = borderCol,
                textPrimary = textPrimary,
                textMuted = textMuted
            )

            Spacer(Modifier.height(6.dp))

            Button(
                onClick = { onApply(draftPeriod, draftBuyer, draftStatus) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = M3PrimaryPurple, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Apply", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun FilterSelectBox(
    label: String,
    value: String,
    options: List<String>,
    onOptionSelected: (Int) -> Unit,
    cardBg: Color,
    borderCol: Color,
    textPrimary: Color,
    textMuted: Color
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(14.dp),
            color = cardBg,
            border = BorderStroke(1.dp, borderCol),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(label, fontSize = 11.sp, color = textMuted)
                    Spacer(Modifier.height(2.dp))
                    Text(value, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = textPrimary)
                }
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = textMuted, modifier = Modifier.size(20.dp))
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(cardBg)
        ) {
            options.forEachIndexed { idx, opt ->
                DropdownMenuItem(
                    text = { Text(opt, color = textPrimary, fontWeight = if (opt == value) FontWeight.Bold else FontWeight.Normal) },
                    onClick = {
                        onOptionSelected(idx)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectDateRangeBottomSheet(
    initialStartMillis: Long?,
    initialEndMillis: Long?,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onClear: () -> Unit,
    onApply: (Long?, Long?) -> Unit
) {
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBg = if (isDarkTheme) AppDarkSurface else Color.White
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textMuted = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    var displayMonth by remember {
        mutableStateOf(
            Calendar.getInstance().apply {
                if (initialStartMillis != null) timeInMillis = initialStartMillis
                set(Calendar.DAY_OF_MONTH, 1)
            }
        )
    }
    var startMillis by remember { mutableStateOf(initialStartMillis?.let { startOfDay(it) }) }
    var endMillis by remember { mutableStateOf(initialEndMillis?.let { startOfDay(it) }) }

    val monthYearFmt = remember { SimpleDateFormat("MMMM yyyy", Locale.US) }
    val previewFmt = remember { SimpleDateFormat("MMM d", Locale.US) }
    val previewText = remember(startMillis, endMillis) {
        val s = startMillis
        val e = endMillis
        when {
            s != null && e != null -> "${previewFmt.format(s)} – ${previewFmt.format(e)}"
            s != null -> previewFmt.format(s)
            else -> "Any date"
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                width = 36.dp,
                height = 4.dp,
                color = if (isDarkTheme) AppDarkOutline else M3DragHandle
            )
        },
        modifier = Modifier.navigationBarsPadding().imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Select Dates", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                Text(previewText, fontSize = 13.sp, color = textMuted)
            }

            Spacer(Modifier.height(16.dp))

            // Month Nav
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        displayMonth = (displayMonth.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month", tint = textPrimary)
                }
                Text(
                    text = monthYearFmt.format(displayMonth.time),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                IconButton(
                    onClick = {
                        displayMonth = (displayMonth.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Next month", tint = textPrimary)
                }
            }

            Spacer(Modifier.height(8.dp))

            // Day-of-week header
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                    Text(
                        text = d,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Calendar Grid
            val firstDayOffset = displayMonth.get(Calendar.DAY_OF_WEEK) - 1
            val daysInMonth = displayMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
            val totalCells = ((firstDayOffset + daysInMonth + 6) / 7) * 7
            val rows = totalCells / 7

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (r in 0 until rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (c in 0 until 7) {
                            val cellIndex = r * 7 + c
                            val dayNum = cellIndex - firstDayOffset + 1
                            if (dayNum < 1 || dayNum > daysInMonth) {
                                Spacer(modifier = Modifier.weight(1f).height(40.dp))
                            } else {
                                val cellMillis = remember(displayMonth, dayNum) {
                                    startOfDay((displayMonth.clone() as Calendar).apply {
                                        set(Calendar.DAY_OF_MONTH, dayNum)
                                    }.timeInMillis)
                                }
                                val isStart = startMillis != null && cellMillis == startMillis
                                val isEnd = endMillis != null && cellMillis == endMillis
                                val inRange = startMillis != null && endMillis != null &&
                                    cellMillis > startMillis!! && cellMillis < endMillis!!
                                val isEndpoint = isStart || isEnd
                                val rangeBg = if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.25f) else M3TonalBlueSurface

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .background(
                                            color = if (inRange) rangeBg else Color.Transparent,
                                            shape = RoundedCornerShape(0.dp)
                                        )
                                        .clickable {
                                            val s = startMillis
                                            val e = endMillis
                                            when {
                                                s == null || e != null -> {
                                                    startMillis = cellMillis
                                                    endMillis = null
                                                }
                                                cellMillis < s -> {
                                                    endMillis = s
                                                    startMillis = cellMillis
                                                }
                                                else -> endMillis = cellMillis
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(
                                                color = if (isEndpoint) M3PrimaryPurple else Color.Transparent,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$dayNum",
                                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                            fontSize = 13.5.sp,
                                            fontWeight = if (isEndpoint || inRange) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isEndpoint) Color.White else textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Footer: Clear + Apply
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        startMillis = null
                        endMillis = null
                        onClear()
                    },
                    modifier = Modifier.weight(0.7f).height(48.dp)
                ) {
                    Text("Clear", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = textMuted)
                }

                Button(
                    onClick = { onApply(startMillis, endMillis) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = M3PrimaryPurple, contentColor = Color.White),
                    modifier = Modifier.weight(1.3f).height(48.dp)
                ) {
                    Text("Apply", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun startOfMondayWeek(reference: Calendar): Calendar = (reference.clone() as Calendar).apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
    val daysSinceMonday = (get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
    add(Calendar.DAY_OF_YEAR, -daysSinceMonday)
}

private fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun endOfDay(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    set(Calendar.HOUR_OF_DAY, 23)
    set(Calendar.MINUTE, 59)
    set(Calendar.SECOND, 59)
    set(Calendar.MILLISECOND, 999)
}.timeInMillis
