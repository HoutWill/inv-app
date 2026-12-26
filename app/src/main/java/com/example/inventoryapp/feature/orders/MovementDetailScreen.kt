package com.example.inventoryapp.feature.orders
import androidx.compose.ui.graphics.luminance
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderItemEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderStatus
import com.example.inventoryapp.core.theme.*
import com.example.inventoryapp.core.util.BarcodeGenerator
import com.example.inventoryapp.core.util.GeneratedCodeImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Detail Movement Screen displaying order tracking, scannable QR code (on pure white quiet zone),
 * supplier details, goods manifest, and physical receipt actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovementDetailScreen(
    order: PurchaseOrderEntity,
    items: List<PurchaseOrderItemEntity>,
    onBack: () -> Unit,
    onReceiveOrder: (String) -> Unit,
    onRejectOrder: (String) -> Unit,
    isDarkTheme: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showRejectConfirmDialog by remember { mutableStateOf(false) }
    var rejectReason by remember { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }

    val bgColor = if (isDarkTheme) AppDarkBackground else M3BgLight
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val innerBg = if (isDarkTheme) AppDarkCard else M3BgLightAlt
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val accentText = if (isDarkTheme) AppPrimaryLight else AppPrimary
    val errFg = if (isDarkTheme) Color(0xFFF87171) else M3StatusErrorFg

    val formattedDate = remember(order.createdAt) {
        SimpleDateFormat("EEE, d MMM hh:mm a", Locale.getDefault()).format(Date(order.createdAt))
    }

    val (statusLabel, statusBg, statusFg) = when (order.status) {
        PurchaseOrderStatus.PENDING -> Triple(
            "Pending Review",
            if (isDarkTheme) AppAmber.copy(alpha = 0.16f) else M3StatusPendingBg,
            if (isDarkTheme) Color(0xFFFBBF24) else M3StatusPendingFg
        )
        PurchaseOrderStatus.CONFIRMED -> Triple(
            "Confirmed",
            if (isDarkTheme) AppPrimary.copy(alpha = 0.2f) else M3StatusConfirmedBg,
            if (isDarkTheme) AppPrimaryLight else M3StatusConfirmedFg
        )
        PurchaseOrderStatus.DELIVERED -> Triple(
            "Transit",
            if (isDarkTheme) M3SecondaryBlue.copy(alpha = 0.2f) else M3StatusTransitBg,
            if (isDarkTheme) Color(0xFFC4B5FD) else M3StatusTransitFg
        )
        PurchaseOrderStatus.RECEIVED -> Triple(
            "Received & Stocked",
            if (isDarkTheme) AppEmerald.copy(alpha = 0.16f) else M3StatusDoneBg,
            if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
        )
        PurchaseOrderStatus.REJECTED -> Triple(
            "Rejected",
            if (isDarkTheme) AppRose.copy(alpha = 0.16f) else M3StatusErrorBg,
            errFg
        )
        PurchaseOrderStatus.CANCELLED -> Triple(
            "Cancelled",
            if (isDarkTheme) AppDarkCard else Color(0xFFF3F4F6),
            textSecondary
        )
    }

    Scaffold(
        containerColor = bgColor,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Detail Movement",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = cardBg
                )
            )
        },
        bottomBar = {
            if (order.status == PurchaseOrderStatus.DELIVERED || order.status == PurchaseOrderStatus.CONFIRMED) {
                Surface(
                    color = cardBg,
                    tonalElevation = 0.dp,
                    shadowElevation = if (isDarkTheme) 0.dp else 4.dp,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showRejectConfirmDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, errFg.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = errFg)
                        ) {
                            Text(text = "Reject", fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = {
                                isProcessing = true
                                onReceiveOrder(order.id)
                            },
                            enabled = !isProcessing,
                            modifier = Modifier
                                .weight(2f)
                                .height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = M3PrimaryPurple,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isProcessing) "Stocking..." else "Receive & Stock In",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Main Top Movement Card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cardBg,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // Status Badge
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = statusBg
                    ) {
                        Text(
                            text = statusLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Title & QR Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = order.title.ifBlank { "${order.orderNumber} - Inbound delivery" },
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            lineHeight = 24.sp,
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(Modifier.width(16.dp))

                        // Scannable QR Code intentionally kept on pure white quiet zone
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, borderCol)
                        ) {
                            GeneratedCodeImage(
                                content = order.orderNumber,
                                isQr = true,
                                quietPadding = 3.dp,
                                widthPx = 320,
                                heightPx = 320,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        BarcodeGenerator.shareLabelPng(
                                            context = context,
                                            content = order.orderNumber,
                                            title = order.title.ifBlank { order.orderNumber },
                                            isQr = true
                                        )
                                    }
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    HorizontalDivider(color = borderCol)
                    Spacer(Modifier.height(16.dp))

                    // Order ID with Copy
                    MovementInfoRow(
                        label = "Order ID",
                        labelColor = textSecondary,
                        valueContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Order ID", order.orderNumber))
                                    Toast.makeText(context, "Order ID copied to clipboard", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text(
                                    text = order.orderNumber,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = textPrimary
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy",
                                    tint = accentText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    )

                    Spacer(Modifier.height(14.dp))

                    // Supplier From
                    MovementInfoRow(
                        label = "Supplier From",
                        labelColor = textSecondary,
                        valueContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(AppRose),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = order.supplierName.ifBlank { "S" }.take(1).uppercase(),
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = order.supplierName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary
                                )
                            }
                        }
                    )

                    Spacer(Modifier.height(14.dp))

                    // Movement Type Badge
                    MovementInfoRow(
                        label = "Movement Type",
                        labelColor = textSecondary,
                        valueContent = {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDarkTheme) AppPrimary.copy(alpha = 0.2f) else M3TonalBlueSurface
                            ) {
                                Text(
                                    text = order.movementType,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentText,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    )

                    Spacer(Modifier.height(14.dp))

                    // PIC Sender
                    MovementInfoRow(
                        label = "PIC Sender",
                        labelColor = textSecondary,
                        valueContent = {
                            Text(
                                text = order.picSender.ifBlank { "Unassigned" },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = textPrimary
                            )
                        }
                    )

                    Spacer(Modifier.height(14.dp))

                    // Total Weight / Total Qty
                    MovementInfoRow(
                        label = "Total Weight",
                        labelColor = textSecondary,
                        valueContent = {
                            Text(
                                text = order.totalWeight.ifBlank { "${order.totalQuantity} Units" },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary
                            )
                        }
                    )

                    Spacer(Modifier.height(14.dp))

                    // Created Date
                    MovementInfoRow(
                        label = "Created Date",
                        labelColor = textSecondary,
                        valueContent = {
                            Text(
                                text = formattedDate,
                                fontSize = 13.sp,
                                color = textSecondary
                            )
                        }
                    )
                }
            }

            // Inbound Items Manifest
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardBg,
                shadowElevation = 0.dp,
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Shipment Manifest (${items.size} SKUs)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )

                    Spacer(Modifier.height(12.dp))

                    if (items.isEmpty()) {
                        Text(
                            text = "No items detailed in manifest",
                            fontSize = 13.sp,
                            color = textSecondary
                        )
                    } else {
                        items.forEachIndexed { index, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.productName,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "SKU: ${item.sku} • $${String.format(Locale.US, "%.2f", item.unitCost)} / unit",
                                        fontSize = 12.sp,
                                        color = textSecondary
                                    )
                                }
                                Text(
                                    text = "+${item.quantity}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentText
                                )
                            }
                            if (index < items.size - 1) {
                                HorizontalDivider(color = borderCol.copy(alpha = 0.6f))
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = borderCol)
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Total Valuation", fontSize = 14.sp, color = textSecondary)
                        Text(
                            text = "$${String.format(Locale.US, "%.2f", order.totalAmount)}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentText
                        )
                    }
                }
            }

            // Notes Section
            if (order.ownerNote.isNotBlank() || order.supplierNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, borderCol),
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (order.ownerNote.isNotBlank()) {
                            Text(text = "Owner Note", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = textSecondary)
                            Text(text = order.ownerNote, fontSize = 13.sp, color = textPrimary)
                            Spacer(Modifier.height(8.dp))
                        }
                        if (order.supplierNote.isNotBlank()) {
                            Text(text = "Supplier Dispatch Note", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = textSecondary)
                            Text(text = order.supplierNote, fontSize = 13.sp, color = textPrimary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(30.dp))
        }
    }

    if (showRejectConfirmDialog) {
        val rejectSheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showRejectConfirmDialog = false },
            sheetState = rejectSheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = cardBg,
            dragHandle = {
                BottomSheetDefaults.DragHandle(
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    width = 44.dp,
                    height = 5.dp,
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Reject Inbound Delivery",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                Text(
                    text = "Please enter reason for rejecting this inbound shipment:",
                    style = MaterialTheme.typography.bodySmall,
                    color = textSecondary
                )
                OutlinedTextField(
                    value = rejectReason,
                    onValueChange = { rejectReason = it },
                    placeholder = { Text("Damaged goods / wrong manifest / expired", color = textSecondary) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = textPrimary,
                        unfocusedTextColor = textPrimary,
                        focusedBorderColor = M3PrimaryPurple,
                        unfocusedBorderColor = borderCol,
                        focusedContainerColor = innerBg,
                        unfocusedContainerColor = innerBg,
                        cursorColor = M3PrimaryPurple
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showRejectConfirmDialog = false },
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel", color = textPrimary)
                    }
                    Button(
                        onClick = {
                            showRejectConfirmDialog = false
                            onRejectOrder(order.id)
                        },
                        modifier = Modifier.weight(1.3f).height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = M3StatusErrorFg)
                    ) {
                        Text("Reject Shipment", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MovementInfoRow(
    label: String,
    labelColor: Color,
    valueContent: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = labelColor
        )
        valueContent()
    }
}
