package com.example.inventoryapp.ui.dashboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.ui.theme.*
import com.example.inventoryapp.util.BarcodeGenerator
import com.example.inventoryapp.util.GeneratedCodeImage
import com.example.inventoryapp.util.AppCurrency
import com.example.inventoryapp.util.CurrencyFormatter
import com.example.inventoryapp.util.ProductThumbnail
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

/**
 * Redesigned Product Details Bottom Sheet (Matte Minimalist Style).
 * Matches Screenshot 3:
 * - Header: [Edit] pill button on left; [Delete] trash icon + Close (X) button on right.
 * - Hero Section: Thumbnail, Name, Category chip, Location, and Stock Status Badge.
 * - Primary Price Hierarchy: Focal Selling Price + KHR equivalent + profit margin pill badge.
 * - Unified Financials Card: Unit Cost | Margin | Asset Value with vertical dividers.
 * - Quick Stock Adjustment Card: -5, -1, +1, +5, +10 pill buttons + custom adjustment with note.
 * - Collapsible Barcode Footer: Show/hide scannable barcode + Copy SKU.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailsBottomSheet(
    product: ProductEntity,
    onDismiss: () -> Unit,
    onQuantityAdjust: (delta: Int, note: String) -> Unit,
    onProductUpdated: (ProductEntity) -> Unit,
    onDeleteProduct: () -> Unit,
    onRequestSupply: ((ProductEntity) -> Unit)? = null,
    currency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    var isEditMode by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showBarcode by remember { mutableStateOf(false) }
    var showCustomAdjustmentDialog by remember { mutableStateOf(false) }
    var customAdjustmentText by remember { mutableStateOf("") }
    var customAdjustmentNote by remember { mutableStateOf("") }

    val isDarkTheme = isSystemInDarkTheme()
    val bgCard = if (isDarkTheme) Color(0xFF1C1C1E) else Color(0xFFFAFAF8)
    val cardSurface = if (isDarkTheme) Color(0xFF2C2C2E) else Color.White
    val chipBg = if (isDarkTheme) AppDarkBackground else Color(0xFFF1F5F9)
    val borderCol = if (isDarkTheme) Color(0xFF38383A) else Color(0xFFE5E5DF)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF141413)
    val textSecondary = if (isDarkTheme) Color(0xFFA1A1AA) else Color(0xFF6B6B66)

    // Stock Status Badge
    val isOutOfStock = product.quantity <= 0
    val isLowStock = product.quantity in 1..product.reorderLevel
    val stockBadgeBg = when {
        isOutOfStock -> Color(0xFFFCE8E6)
        isLowStock -> Color(0xFFFEF7E0)
        else -> Color(0xFFE8F5E9)
    }
    val stockBadgeText = when {
        isOutOfStock -> Color(0xFFC5221F)
        isLowStock -> Color(0xFFB06000)
        else -> Color(0xFF137333)
    }
    val stockLabel = when {
        isOutOfStock -> "Out of stock"
        isLowStock -> "${product.quantity} ${product.unit} (Low)"
        else -> "${product.quantity} in stock"
    }

    // Financial Calculations
    val margin = (product.sellingPrice - product.costPrice).coerceAtLeast(0.0)
    val assetValue = product.quantity * product.costPrice
    val profitPercent = if (product.sellingPrice > 0) {
        ((margin / product.sellingPrice) * 100).toInt()
    } else 0
    val khrValue = (product.sellingPrice * exchangeRate).toInt()

    if (isEditMode) {
        EditProductBottomSheet(
            product = product,
            isDarkTheme = isDarkTheme,
            onDismiss = { isEditMode = false },
            onSave = { updated ->
                onProductUpdated(updated)
                isEditMode = false
                Toast.makeText(context, "Product details saved!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = bgCard,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                width = 38.dp,
                height = 4.dp,
                color = textSecondary.copy(alpha = 0.3f)
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Header Row: [Edit] pill button on left; [Delete] & [Close] on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Edit Pill Button
                Surface(
                    onClick = { isEditMode = true },
                    shape = RoundedCornerShape(999.dp),
                    color = cardSurface,
                    border = BorderStroke(1.dp, borderCol)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit",
                            tint = textPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Edit",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Delete Trash Icon Button
                    Surface(
                        onClick = { showDeleteConfirmDialog = true },
                        shape = CircleShape,
                        color = Color(0xFFFCE8E6),
                        border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.3f)),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Delete",
                                tint = Color(0xFFC5221F),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Close (X) Icon Button
                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = cardSurface,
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
            }

            // Hero Section: Thumbnail, Product Name, Category & Location, Stock Badge & SKU
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                ProductThumbnail(
                    product = product,
                    modifier = Modifier.size(64.dp),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${product.category.uppercase(Locale.ROOT)} · ${product.location.ifBlank { "Warehouse A" }}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = textSecondary,
                        letterSpacing = 0.5.sp
                    )

                    Spacer(Modifier.height(3.dp))

                    Text(
                        text = product.name,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        lineHeight = 24.sp
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Stock Status Badge
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = stockBadgeBg
                        ) {
                            Text(
                                text = stockLabel,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = stockBadgeText,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }

                        // SKU + Copy
                        Surface(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("SKU", product.sku))
                                Toast.makeText(context, "Copied SKU: ${product.sku}", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Transparent
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = if (product.sku.startsWith("#")) product.sku else "#${product.sku}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textSecondary
                                )
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy SKU",
                                    tint = textSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Unified Financials Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardSurface,
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Top Row: Selling Price + Profit Badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Selling Price",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = textSecondary
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = String.format(Locale.US, "$%.2f", product.sellingPrice),
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = textPrimary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "≈ ${String.format(Locale.US, "%,d", khrValue)}៛",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textSecondary,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                        }

                        if (profitPercent > 0) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFFE8F5E9)
                            ) {
                                Text(
                                    text = "$profitPercent% profit",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF137333),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = borderCol)
                    Spacer(Modifier.height(12.dp))

                    // Bottom Row: 3 Equal Columns (Unit Cost | Margin | Asset Value)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Unit Cost",
                                fontSize = 11.5.sp,
                                color = textSecondary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = String.format(Locale.US, "$%.2f", product.costPrice),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )
                        }

                        VerticalDivider(
                            modifier = Modifier
                                .height(32.dp)
                                .padding(horizontal = 8.dp),
                            color = borderCol
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Margin",
                                fontSize = 11.5.sp,
                                color = textSecondary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = String.format(Locale.US, "+$%.2f", margin),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF137333)
                            )
                        }

                        VerticalDivider(
                            modifier = Modifier
                                .height(32.dp)
                                .padding(horizontal = 8.dp),
                            color = borderCol
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Asset Value",
                                fontSize = 11.5.sp,
                                color = textSecondary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = String.format(Locale.US, "$%,.2f", assetValue),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Quick Stock Adjustment Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardSurface,
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Adjust Stock",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )

                        Text(
                            text = "${product.quantity} ${product.unit}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Pills Row: [-5] [-1] [+1] [+5] [+10]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // -5 Pill
                        Surface(
                            onClick = { onQuantityAdjust(-5, "Stock decrement -5") },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFCE8E6),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = "-5", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFC5221F))
                            }
                        }

                        // -1 Pill
                        Surface(
                            onClick = { onQuantityAdjust(-1, "Stock decrement -1") },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFCE8E6),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = "-1", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFC5221F))
                            }
                        }

                        // +1 Pill
                        Surface(
                            onClick = { onQuantityAdjust(1, "Quick restock +1") },
                            shape = RoundedCornerShape(12.dp),
                            color = chipBg,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = "+1", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = textPrimary)
                            }
                        }

                        // +5 Pill
                        Surface(
                            onClick = { onQuantityAdjust(5, "Quick restock +5") },
                            shape = RoundedCornerShape(12.dp),
                            color = chipBg,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = "+5", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = textPrimary)
                            }
                        }

                        // +10 Pill (Matte Black CTA)
                        Surface(
                            onClick = { onQuantityAdjust(10, "Quick restock +10") },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDarkTheme) AppPrimary else Color.Black,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = "+10", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    TextButton(
                        onClick = { showCustomAdjustmentDialog = true },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            text = "+ Custom adjustment with note",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textSecondary
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Collapsible Barcode Footer Button
            Surface(
                onClick = { showBarcode = !showBarcode },
                shape = RoundedCornerShape(999.dp),
                color = cardSurface,
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.QrCode,
                        contentDescription = "Show Barcode",
                        tint = textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (showBarcode) "Hide barcode" else "Show barcode",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                }
            }

            // Expanded Barcode Display
            AnimatedVisibility(
                visible = showBarcode,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    var showQrMode by remember(product.id) { mutableStateOf(false) }
                    var resolvedFormatLabel by remember(product.sku, showQrMode) {
                        mutableStateOf(
                            if (showQrMode) "QR CODE"
                            else BarcodeGenerator.formatLabel(BarcodeGenerator.resolveBarcodeFormat(product.sku))
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Mode Toggle: Barcode | QR
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFFF3F4F6),
                                modifier = Modifier.padding(bottom = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    listOf(false to "Barcode", true to "QR Code").forEach { (isQrOption, label) ->
                                        val selected = showQrMode == isQrOption
                                        Surface(
                                            onClick = { showQrMode = isQrOption },
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (selected) Color.White else Color.Transparent,
                                            shadowElevation = if (selected) 1.dp else 0.dp
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) M3PrimaryPurple else Color(0xFF6B7280),
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            GeneratedCodeImage(
                                content = product.sku,
                                isQr = showQrMode,
                                quietPadding = 6.dp,
                                onFormatResolved = { resolvedFormatLabel = it },
                                modifier = if (showQrMode) {
                                    Modifier.size(164.dp)
                                } else {
                                    Modifier
                                        .fillMaxWidth(0.92f)
                                        .height(84.dp)
                                }
                            )

                            Spacer(Modifier.height(8.dp))

                            Text(
                                text = product.sku,
                                fontSize = 15.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E2235)
                            )

                            Text(
                                text = resolvedFormatLabel,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp,
                                color = Color(0xFF7A829D)
                            )

                            Spacer(Modifier.height(10.dp))

                            Surface(
                                onClick = {
                                    BarcodeGenerator.shareLabelPng(
                                        context = context,
                                        content = product.sku,
                                        title = product.name,
                                        isQr = showQrMode
                                    )
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = M3TonalBlueSurface
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = "Share label",
                                        tint = M3PrimaryPurple,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Share Label",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = M3PrimaryPurple
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Delete Confirmation Dialog
    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text(text = "Delete Product?", fontWeight = FontWeight.Bold) },
            text = { Text(text = "Are you sure you want to delete '${product.name}'? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDeleteProduct()
                        onDismiss()
                    }
                ) {
                    Text(text = "Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text(text = "Cancel")
                }
            }
        )
    }

    // Custom Adjustment Dialog
    if (showCustomAdjustmentDialog) {
        AlertDialog(
            onDismissRequest = { showCustomAdjustmentDialog = false },
            title = { Text("Custom Stock Adjustment", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customAdjustmentText,
                        onValueChange = { customAdjustmentText = it },
                        label = { Text("Quantity Delta (e.g. +15 or -3)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customAdjustmentNote,
                        onValueChange = { customAdjustmentNote = it },
                        label = { Text("Adjustment Note / Reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val delta = customAdjustmentText.toIntOrNull() ?: 0
                        if (delta != 0) {
                            onQuantityAdjust(delta, customAdjustmentNote.ifBlank { "Custom adjustment" })
                            showCustomAdjustmentDialog = false
                            customAdjustmentText = ""
                            customAdjustmentNote = ""
                        }
                    }
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomAdjustmentDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Edit Product Bottom Sheet matching Screenshot 4.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProductBottomSheet(
    product: ProductEntity,
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (ProductEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(product) { mutableStateOf(product.name) }
    var category by remember(product) { mutableStateOf(product.category) }
    var location by remember(product) { mutableStateOf(product.location.ifBlank { "Warehouse A" }) }
    var sellingPriceText by remember(product) { mutableStateOf(String.format(Locale.US, "%.2f", product.sellingPrice)) }
    var costPriceText by remember(product) { mutableStateOf(String.format(Locale.US, "%.2f", product.costPrice)) }
    var lowAtText by remember(product) { mutableStateOf(product.reorderLevel.toString()) }
    var subcategory by remember(product) { mutableStateOf(product.subcategory) }
    var brand by remember(product) { mutableStateOf(product.brand) }
    var imageUri by remember(product) { mutableStateOf(product.imageUri) }

    var isMoreDetailsExpanded by remember { mutableStateOf(false) }

    val bgCard = if (isDarkTheme) AppDarkSurface else Color(0xFFFAFAF8)
    val cardSurface = if (isDarkTheme) AppDarkBackground else Color.White
    val borderCol = if (isDarkTheme) AppDarkOutline else Color(0xFFE5E5DF)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF141413)
    val textSecondary = if (isDarkTheme) Color(0xFFA1A1AA) else Color(0xFF6B6B66)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = bgCard,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                width = 38.dp,
                height = 4.dp,
                color = textSecondary.copy(alpha = 0.35f)
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Header Row: Thumbnail + Edit Product Title + Remove photo + Close (X)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.size(48.dp)) {
                        ProductThumbnail(
                            product = product,
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color.Black,
                            modifier = Modifier
                                .size(18.dp)
                                .align(Alignment.BottomEnd)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = "Photo",
                                    tint = Color.White,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                    }

                    Column {
                        Text(
                            text = "Edit Product",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                        if (!imageUri.isNullOrBlank()) {
                            Text(
                                text = "Remove photo",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFC5221F),
                                modifier = Modifier.clickable { imageUri = null }
                            )
                        }
                    }
                }

                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = cardSurface,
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

            // Single Grouped Card Form
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardSurface,
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    // Row 1: Name
                    FormCell(
                        label = "NAME",
                        value = name,
                        onValueChange = { name = it },
                        textPrimary = textPrimary,
                        textSecondary = textSecondary
                    )

                    HorizontalDivider(color = borderCol)

                    // Row 2: Category (Col 1) | Location (Col 2)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.weight(1f)) {
                            FormCell(
                                label = "CATEGORY",
                                value = category,
                                onValueChange = { category = it },
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )
                        }

                        VerticalDivider(modifier = Modifier.height(60.dp), color = borderCol)

                        Box(modifier = Modifier.weight(1f)) {
                            FormCell(
                                label = "LOCATION",
                                value = location,
                                onValueChange = { location = it },
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )
                        }
                    }

                    HorizontalDivider(color = borderCol)

                    // Row 3: Sell ($) | Cost ($) | Low At
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.weight(1f)) {
                            FormCell(
                                label = "SELL ($)",
                                value = sellingPriceText,
                                onValueChange = { sellingPriceText = it },
                                keyboardType = KeyboardType.Number,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )
                        }

                        VerticalDivider(modifier = Modifier.height(60.dp), color = borderCol)

                        Box(modifier = Modifier.weight(1f)) {
                            FormCell(
                                label = "COST ($)",
                                value = costPriceText,
                                onValueChange = { costPriceText = it },
                                keyboardType = KeyboardType.Number,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )
                        }

                        VerticalDivider(modifier = Modifier.height(60.dp), color = borderCol)

                        Box(modifier = Modifier.weight(1f)) {
                            FormCell(
                                label = "LOW AT",
                                value = lowAtText,
                                onValueChange = { lowAtText = it },
                                keyboardType = KeyboardType.Number,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Progressive Disclosure: + More Details Toggle
            TextButton(
                onClick = { isMoreDetailsExpanded = !isMoreDetailsExpanded },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (isMoreDetailsExpanded) "- Hide extra details" else "+ More details (subcategory, brand)",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = textSecondary
                )
            }

            AnimatedVisibility(visible = isMoreDetailsExpanded) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardSurface,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.weight(1f)) {
                            FormCell(
                                label = "SUBCATEGORY",
                                value = subcategory,
                                onValueChange = { subcategory = it },
                                placeholder = "Optional",
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )
                        }

                        VerticalDivider(modifier = Modifier.height(60.dp), color = borderCol)

                        Box(modifier = Modifier.weight(1f)) {
                            FormCell(
                                label = "BRAND / SUPPLIER",
                                value = brand,
                                onValueChange = { brand = it },
                                placeholder = "Optional",
                                textPrimary = textPrimary,
                                textSecondary = textSecondary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Primary CTA: Full Width Matte Black Button
            Button(
                onClick = {
                    val updated = product.copy(
                        name = name.trim().ifBlank { product.name },
                        category = category.trim().ifBlank { product.category },
                        location = location.trim().ifBlank { product.location },
                        sellingPrice = sellingPriceText.toDoubleOrNull() ?: product.sellingPrice,
                        costPrice = costPriceText.toDoubleOrNull() ?: product.costPrice,
                        reorderLevel = lowAtText.toIntOrNull() ?: product.reorderLevel,
                        subcategory = subcategory.trim(),
                        brand = brand.trim(),
                        imageUri = imageUri,
                        updatedAt = System.currentTimeMillis()
                    )
                    onSave(updated)
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDarkTheme) AppPrimary else Color.Black,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = "Save Changes",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun FormCell(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    textPrimary: Color,
    textSecondary: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = textSecondary,
            letterSpacing = 0.5.sp
        )
        Spacer(Modifier.height(2.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = TextStyle(
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary
            ),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            singleLine = true,
            cursorBrush = SolidColor(AppPrimary),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { innerTextField ->
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Normal,
                        color = textSecondary.copy(alpha = 0.5f)
                    )
                }
                innerTextField()
            }
        )
    }
}
