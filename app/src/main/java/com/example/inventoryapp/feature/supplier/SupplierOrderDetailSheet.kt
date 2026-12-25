package com.example.inventoryapp.feature.supplier
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderStatus
import com.example.inventoryapp.data.local.entity.SupplierIssueEntity
import com.example.inventoryapp.data.local.entity.SupplierPaymentStatus
import com.example.inventoryapp.data.repository.OrderWithItems
import com.example.inventoryapp.core.theme.*
import java.util.Locale

/**
 * Stripe/Linear-style PO Detail Bottom Sheet:
 * - Compact copyable PO header + status pill + 40dp actions
 * - 4-step horizontal mini stepper (Pending -> Confirmed -> Transit -> Received)
 * - Single grouped 2x2 metadata card with hairline dividers
 * - Flat SKU packing checklist with tabular numerals
 * - Sticky bottom action bar pinned below scroll area
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplierOrderDetailSheet(
    order: PurchaseOrderEntity,
    orderWithItems: OrderWithItems?,
    linkedIssues: List<SupplierIssueEntity> = emptyList(),
    isDarkTheme: Boolean = false,
    packedItemSku: String? = null,
    onDismiss: () -> Unit,
    onSend: () -> Unit,
    onAccept: () -> Unit,
    onReject: (() -> Unit)? = null,
    onRequestScanToPack: () -> Unit = {},
    onEditOrder: (() -> Unit)? = null,
    onDeleteOrder: (() -> Unit)? = null,
    onInspectIssue: ((SupplierIssueEntity) -> Unit)? = null
) {
    val context = LocalContext.current
    val items = orderWithItems?.items ?: emptyList()

    val sheetBg = if (isDarkTheme) AppDarkSurface else M3BgLight
    val cardBg = if (isDarkTheme) AppDarkCard else Color.White
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val itemCheckedBg = if (isDarkTheme) AppEmerald.copy(alpha = 0.14f) else M3StatusDoneBg

    val (statusLabel, statusBg, statusFg) = when (order.status) {
        PurchaseOrderStatus.PENDING -> Triple(
            "Pending",
            if (isDarkTheme) AppAmber.copy(alpha = 0.2f) else M3StatusPendingBg,
            if (isDarkTheme) Color(0xFFFCD34D) else M3StatusPendingFg
        )
        PurchaseOrderStatus.CONFIRMED -> Triple(
            "Confirmed",
            if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.28f) else M3StatusConfirmedBg,
            if (isDarkTheme) AppPrimaryLight else M3StatusConfirmedFg
        )
        PurchaseOrderStatus.DELIVERED -> Triple(
            "Transit",
            if (isDarkTheme) M3SecondaryBlue.copy(alpha = 0.28f) else M3StatusTransitBg,
            if (isDarkTheme) Color(0xFFC4B5FD) else M3StatusTransitFg
        )
        PurchaseOrderStatus.RECEIVED -> Triple(
            "Received",
            if (isDarkTheme) AppEmerald.copy(alpha = 0.22f) else M3StatusDoneBg,
            if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
        )
        PurchaseOrderStatus.REJECTED -> Triple(
            "Rejected",
            if (isDarkTheme) AppRose.copy(alpha = 0.22f) else M3StatusErrorBg,
            if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
        )
        PurchaseOrderStatus.CANCELLED -> Triple(
            "Cancelled",
            if (isDarkTheme) AppRose.copy(alpha = 0.22f) else M3StatusErrorBg,
            if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
        )
    }

    val activeStep = when (order.status) {
        PurchaseOrderStatus.PENDING -> 0
        PurchaseOrderStatus.CONFIRMED -> 1
        PurchaseOrderStatus.DELIVERED -> 2
        PurchaseOrderStatus.RECEIVED -> 3
        else -> -1
    }

    val packedItemsMap = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(packedItemSku) {
        if (!packedItemSku.isNullOrBlank()) {
            val matched = items.find { it.sku.equals(packedItemSku, ignoreCase = true) }
            if (matched != null) {
                packedItemsMap[matched.id] = true
                Toast.makeText(context, "Packed: ${matched.productName}", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Barcode '$packedItemSku' is not in this PO", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)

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
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Scrollable body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Compact Header: PO# (copyable) + Status Pill + 40dp actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("PO Number", order.orderNumber))
                                Toast.makeText(context, "Copied ${order.orderNumber}", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Text(
                                text = order.orderNumber,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = M3SecondaryBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy PO",
                                tint = M3SecondaryBlue,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        Surface(shape = CircleShape, color = statusBg) {
                            Text(
                                text = statusLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusFg,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onEditOrder != null && order.status != PurchaseOrderStatus.RECEIVED && order.status != PurchaseOrderStatus.CANCELLED) {
                            IconButton(onClick = onEditOrder, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit Order", tint = textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (onDeleteOrder != null && order.status == PurchaseOrderStatus.PENDING) {
                            IconButton(onClick = onDeleteOrder, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete Order", tint = M3StatusErrorFg, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = textSecondary, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                // 2. 4-Step Horizontal Mini Stepper
                if (activeStep >= 0) {
                    val steps = listOf("Pending", "Confirmed", "Transit", "Received")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        steps.forEachIndexed { idx, label ->
                            val reached = idx <= activeStep
                            val isCurrent = idx == activeStep
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(if (isCurrent) 10.dp else 8.dp)
                                        .background(
                                            color = if (reached) M3PrimaryPurple else borderCol,
                                            shape = CircleShape
                                        )
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = label,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    color = if (reached) textPrimary else textSecondary
                                )
                            }
                            if (idx < steps.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(bottom = 16.dp, start = 4.dp, end = 4.dp)
                                        .height(2.dp)
                                        .background(if (idx < activeStep) M3PrimaryPurple else borderCol)
                                )
                            }
                        }
                    }
                }

                // 3. Single Unified 2x2 Grouped Metadata Card
                val isOrderPaid = order.paymentStatus == SupplierPaymentStatus.PAID
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("BUYER / CONTACT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = textSecondary, letterSpacing = 0.5.sp)
                                Spacer(Modifier.height(2.dp))
                                Text(order.picSender.ifBlank { "Middleman" }, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("PAYMENT TERMS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = textSecondary, letterSpacing = 0.5.sp)
                                Spacer(Modifier.height(2.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = if (isOrderPaid) {
                                        if (isDarkTheme) AppEmerald.copy(alpha = 0.22f) else M3StatusDoneBg
                                    } else {
                                        if (isDarkTheme) AppAmber.copy(alpha = 0.2f) else M3StatusPendingBg
                                    }
                                ) {
                                    Text(
                                        text = if (isOrderPaid) "PAID" else order.paymentMethod.label,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isOrderPaid) {
                                            if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
                                        } else {
                                            if (isDarkTheme) Color(0xFFFCD34D) else M3StatusPendingFg
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = borderCol)
                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ETA / WINDOW", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = textSecondary, letterSpacing = 0.5.sp)
                                Spacer(Modifier.height(2.dp))
                                Text(order.estArrival.ifBlank { "1-2 business days" }, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("TRACKING #", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = textSecondary, letterSpacing = 0.5.sp)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = order.trackingNumber.ifBlank { "Pending" },
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = if (order.trackingNumber.isNotBlank()) M3SecondaryBlue else textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (order.supplierNote.isNotBlank()) {
                            HorizontalDivider(color = borderCol)
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("NOTE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = textSecondary, letterSpacing = 0.5.sp)
                                Spacer(Modifier.height(2.dp))
                                Text(order.supplierNote, fontSize = 12.5.sp, color = textPrimary)
                            }
                        }
                    }
                }

                // 4. SKU Breakdown Header + Scan to Pack pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Items (${if (items.isEmpty()) 1 else items.size})",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                    Surface(
                        onClick = onRequestScanToPack,
                        shape = CircleShape,
                        color = if (isDarkTheme) M3SecondaryBlue.copy(alpha = 0.22f) else M3TonalBlueSurface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = if (isDarkTheme) AppPrimaryLight else M3SecondaryBlue, modifier = Modifier.size(14.dp))
                            Text("Scan", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (isDarkTheme) AppPrimaryLight else M3SecondaryBlue)
                        }
                    }
                }

                // Grouped Flat SKU List Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        if (items.isEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(order.title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = textPrimary)
                                    Text("${order.totalQuantity} units", fontSize = 12.sp, color = textSecondary)
                                }
                                Text(
                                    text = "$${String.format(Locale.US, "%.2f", order.totalAmount)}",
                                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                            }
                        } else {
                            items.forEachIndexed { idx, item ->
                                val isPacked = packedItemsMap[item.id] ?: false
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isPacked) itemCheckedBg else Color.Transparent)
                                        .clickable { packedItemsMap[item.id] = !isPacked }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isPacked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (isPacked) M3StatusDoneFg else textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.productName, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = "${item.quantity} x $${String.format(Locale.US, "%.2f", item.unitCost)} · ${item.sku}",
                                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                            fontSize = 11.5.sp,
                                            color = textSecondary
                                        )
                                    }
                                    Text(
                                        text = "$${String.format(Locale.US, "%.2f", item.unitCost * item.quantity)}",
                                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPacked) M3StatusDoneFg else textPrimary
                                    )
                                }
                                if (idx < items.lastIndex) {
                                    HorizontalDivider(color = borderCol)
                                }
                            }
                        }

                        HorizontalDivider(color = borderCol)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Total (${order.totalQuantity} units)", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = textSecondary)
                            Text(
                                text = "$${String.format(Locale.US, "%.2f", order.totalAmount)}",
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )
                        }
                    }
                }

                // Linked Issues (if any)
                if (linkedIssues.isNotEmpty()) {
                    linkedIssues.forEach { issue ->
                        Surface(
                            onClick = { onInspectIssue?.invoke(issue) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDarkTheme) AppRose.copy(alpha = 0.2f) else M3StatusErrorBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.ReportProblem,
                                    contentDescription = null,
                                    tint = if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${issue.issueCode} • ${issue.issueType}",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
                                    )
                                    Text(issue.description, fontSize = 11.5.sp, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // 5. Pinned Sticky Bottom Action Bar
            HorizontalDivider(color = borderCol)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardBg)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                when (order.status) {
                    PurchaseOrderStatus.PENDING -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (onReject != null) {
                                OutlinedButton(
                                    onClick = {
                                        onReject()
                                        onDismiss()
                                    },
                                    shape = CircleShape,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isDarkTheme) Color(0xFFFCA5A5).copy(alpha = 0.6f) else M3StatusErrorFg.copy(alpha = 0.5f)
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (isDarkTheme) AppRose.copy(alpha = 0.16f) else M3StatusErrorBg,
                                        contentColor = if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
                                    ),
                                    modifier = Modifier.weight(1f).height(50.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Reject", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }
                            }
                            Button(
                                onClick = {
                                    onAccept()
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = M3PrimaryPurple, contentColor = Color.White),
                                shape = CircleShape,
                                modifier = Modifier.weight(if (onReject != null) 1.35f else 1f).height(50.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Accept Order", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }
                    }
                    PurchaseOrderStatus.CONFIRMED -> {
                        Button(
                            onClick = {
                                onDismiss()
                                onSend()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = M3SecondaryBlue, contentColor = Color.White),
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Dispatch Shipment", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                    PurchaseOrderStatus.DELIVERED -> {
                        Surface(
                            shape = CircleShape,
                            color = if (isDarkTheme) M3SecondaryBlue.copy(alpha = 0.22f) else M3TonalBlueSurface,
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "Awaiting middleman receipt",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) AppPrimaryLight else M3SecondaryBlue
                                )
                            }
                        }
                    }
                    PurchaseOrderStatus.RECEIVED -> {
                        Surface(
                            shape = CircleShape,
                            color = if (isDarkTheme) AppEmerald.copy(alpha = 0.22f) else M3StatusDoneBg,
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Done",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
                                )
                            }
                        }
                    }
                    else -> {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Text("Close", fontWeight = FontWeight.Bold, color = textPrimary)
                        }
                    }
                }
            }
        }
    }
}
