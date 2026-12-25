package com.example.inventoryapp.feature.supplier
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderStatus
import com.example.inventoryapp.core.theme.*
import com.example.inventoryapp.core.util.ProductThumbnail
import java.util.Locale

/**
 * Supplier Order Display Card matching design reference:
 * - Row 1 (Header): Status badge pill on left (Incoming / Confirmed / In Delivery / Completed),
 *                   #PO-XXXX • Due in 2 days / Tomorrow, 10 AM / Today, 2:30 PM on right.
 * - Row 2 (Body): 52x52 rounded product/brand thumbnail on left,
 *                 Column on right: Line 1 (Clean Title), Line 2 (Supplier Name), Line 3 (Specs: Qty Unit • Weight/SKU • Price).
 * - Row 3 (Footer): Person in Charge (👤 Name) on left,
 *                   State-specific Action Button on right (Accept / Dispatch 🚚 / Track / Done).
 */
@Composable
fun SupplierDashboardCard(
    order: PurchaseOrderEntity,
    isDarkTheme: Boolean = false,
    onAccept: () -> Unit,
    onReject: () -> Unit = {},
    onSend: () -> Unit,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {},
    onView: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    val cleanTitle = remember(order.title, order.supplierName) {
        cleanSupplierOrderTitle(order.title.ifBlank { "Items from ${order.supplierName}" })
    }

    val shortPo = remember(order.orderNumber) { formatShortPoCode(order.orderNumber) }
    val eta = remember(order.estArrival, order.orderNumber) { formatOrderEta(order) }
    val poLine = "$shortPo • $eta"

    val displaySupplier = remember(order.supplierName) {
        order.supplierName.ifBlank { "Supplier" }
    }

    val specsBreakdown = remember(order) { formatOrderBreakdown(order) }

    val picName = remember(order.picSender) {
        order.picSender.ifBlank { "Unassigned" }
    }

    // 1. Status badge pill styling (Purple & Blue M3 tokens)
    val (statusLabel, statusBg, statusFg) = when (order.status) {
        PurchaseOrderStatus.PENDING -> Triple(
            "Pending",
            if (isDarkTheme) AppAmber.copy(alpha = 0.2f) else M3StatusPendingBg,
            if (isDarkTheme) Color(0xFFFCD34D) else M3StatusPendingFg
        )
        PurchaseOrderStatus.CONFIRMED -> Triple(
            "Confirmed",
            if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.24f) else M3StatusConfirmedBg,
            if (isDarkTheme) AppPrimaryLight else M3StatusConfirmedFg
        )
        PurchaseOrderStatus.DELIVERED -> Triple(
            "Transit",
            if (isDarkTheme) M3SecondaryBlue.copy(alpha = 0.24f) else M3StatusTransitBg,
            if (isDarkTheme) Color(0xFFC4B5FD) else M3StatusTransitFg
        )
        PurchaseOrderStatus.RECEIVED -> Triple(
            "Done",
            if (isDarkTheme) AppEmerald.copy(alpha = 0.2f) else M3StatusDoneBg,
            if (isDarkTheme) Color(0xFF6EE7B7) else M3StatusDoneFg
        )
        PurchaseOrderStatus.REJECTED -> Triple(
            "Rejected",
            if (isDarkTheme) AppRose.copy(alpha = 0.2f) else M3StatusErrorBg,
            if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
        )
        PurchaseOrderStatus.CANCELLED -> Triple(
            "Cancelled",
            if (isDarkTheme) AppDarkCard else M3StatusErrorBg,
            if (isDarkTheme) AppTextSecondaryDark else M3StatusErrorFg
        )
    }

    Surface(
        onClick = onView,
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Row 1: Header (Status Badge on left, #PO-XXXX • ETA on right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusBg
                ) {
                    Text(
                        text = statusLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = poLine,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isDarkTheme) Color(0xFF8E95AF) else Color(0xFF64748B)
                )
            }

            // Row 2: Middle (52dp Thumbnail on left, 3-line info on right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProductThumbnail(
                    sku = order.orderNumber,
                    name = cleanTitle,
                    category = null,
                    imageUri = null,
                    supplier = order.supplierName,
                    modifier = Modifier.size(52.dp),
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = cleanTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = displaySupplier,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 12.5.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = specsBreakdown,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 12.5.sp,
                        color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Row 3: Footer (Person in Charge on left, Action Button on right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = if (isDarkTheme) Color(0xFF8E95AF) else Color(0xFF64748B),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = picName,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isDarkTheme) Color(0xFF8E95AF) else Color(0xFF64748B)
                    )
                }

                // Right: State-Specific Full-Pill Action Button
                when (order.status) {
                    PurchaseOrderStatus.PENDING -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onReject,
                                shape = RoundedCornerShape(999.dp),
                                color = if (isDarkTheme) AppRose.copy(alpha = 0.2f) else M3StatusErrorBg,
                                modifier = Modifier.defaultMinSize(minWidth = 72.dp, minHeight = 40.dp)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Reject",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color(0xFFFECACA) else M3StatusErrorFg
                                    )
                                }
                            }
                            Surface(
                                onClick = onAccept,
                                shape = RoundedCornerShape(999.dp),
                                color = M3PrimaryPurple,
                                modifier = Modifier.defaultMinSize(minWidth = 76.dp, minHeight = 40.dp)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Accept",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                    PurchaseOrderStatus.CONFIRMED -> {
                        Surface(
                            onClick = onSend,
                            shape = RoundedCornerShape(999.dp),
                            color = M3PrimaryPurple,
                            modifier = Modifier.defaultMinSize(minWidth = 84.dp, minHeight = 40.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Dispatch",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Icon(
                                    imageVector = Icons.Default.LocalShipping,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    PurchaseOrderStatus.DELIVERED -> {
                        Surface(
                            onClick = onView,
                            shape = RoundedCornerShape(999.dp),
                            color = if (isDarkTheme) M3SecondaryBlue.copy(alpha = 0.24f) else M3TonalBlueSurface,
                            modifier = Modifier.defaultMinSize(minWidth = 76.dp, minHeight = 40.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "View",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFFC4B5FD) else M3SecondaryBlue
                                )
                            }
                        }
                    }
                    PurchaseOrderStatus.RECEIVED -> {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isDarkTheme) AppEmerald.copy(alpha = 0.2f) else M3StatusDoneBg,
                            modifier = Modifier.defaultMinSize(minWidth = 76.dp, minHeight = 40.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Done",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
                                )
                            }
                        }
                    }
                    else -> {
                        Surface(
                            onClick = onView,
                            shape = RoundedCornerShape(999.dp),
                            color = if (isDarkTheme) AppDarkCard else M3TonalBlueSurface,
                            modifier = Modifier.defaultMinSize(minWidth = 76.dp, minHeight = 40.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "View",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFFC4B5FD) else M3SecondaryBlue
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val SUPPLIER_REGEX_PO_YEAR = Regex("^PO-\\d{4}-\\d+\\s*[-•:]?\\s*", RegexOption.IGNORE_CASE)
private val SUPPLIER_REGEX_PO_SHORT = Regex("^PO-\\d+\\s*[-•:]?\\s*", RegexOption.IGNORE_CASE)
private val SUPPLIER_REGEX_PREFIX = Regex("^(Inbound Request|Cold-Chain Restock|Gourmet Pantry Inbound|Warehouse Restock)\\s*[-•:]?\\s*", RegexOption.IGNORE_CASE)
private val SUPPLIER_REGEX_STOCK = Regex("^Stock (In|Out):\\s*", RegexOption.IGNORE_CASE)
private val SUPPLIER_REGEX_SUFFIX = Regex("\\s+(Restock|Inbound|Outbound|Request|Batch)$", RegexOption.IGNORE_CASE)

fun cleanSupplierOrderTitle(rawTitle: String): String {
    var title = rawTitle.trim()
    if (title.contains("•")) {
        title = title.substringAfterLast("•").trim()
    }
    title = title.replace(SUPPLIER_REGEX_PO_YEAR, "")
    title = title.replace(SUPPLIER_REGEX_PO_SHORT, "")
    title = title.replace(SUPPLIER_REGEX_PREFIX, "")
    title = title.replace(SUPPLIER_REGEX_STOCK, "")
    title = title.replace(SUPPLIER_REGEX_SUFFIX, "").trim()
    return title.ifBlank { "Goods Order" }
}

fun formatOrderEta(order: PurchaseOrderEntity): String {
    val est = order.estArrival.trim()
    return est.ifBlank { "TBD" }
}

fun formatOrderBreakdown(order: PurchaseOrderEntity): String {
    val qty = order.totalQuantity.coerceAtLeast(0)
    val titleLower = order.title.lowercase()
    val unit = when {
        titleLower.contains("coca-cola cans") || titleLower.contains("cans") -> "Cans"
        titleLower.contains("nutella") || titleLower.contains("pesto") || titleLower.contains("jars") -> "Jars"
        titleLower.contains("bottles") -> "Bottles"
        titleLower.contains("boxes") -> "Boxes"
        else -> "Units"
    }
    val part1 = "$qty $unit"
    val part2 = order.totalWeight.trim().ifBlank { null }
    val part3 = String.format(Locale.US, "$%.2f", order.totalAmount.coerceAtLeast(0.0))

    return listOfNotNull(part1, part2, part3).joinToString(" • ")
}

fun formatShortPoCode(orderNumber: String): String {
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
