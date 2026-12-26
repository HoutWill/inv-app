package com.example.inventoryapp.feature.pos
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.inventoryapp.data.local.entity.PosPaymentMethod
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.core.theme.*
import com.example.inventoryapp.core.util.AppCurrency
import com.example.inventoryapp.core.util.CurrencyFormatter
import com.example.inventoryapp.core.util.ProductImageHelper
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

/**
 * Sequential Checkout Steps:
 * 1. ITEM_SUMMARY: Review items in cart, adjust quantities, verify subtotal.
 * 2. PAYMENT_SELECTION: Choose payment method (ABA KHQR, Cash, COD) matching Figma guidelines.
 * 3. PAYMENT_PROCESSING: Process payment (PayWay 2.11 QR, Cash Tender, COD Debt).
 */
enum class PosCheckoutStep {
    ITEM_SUMMARY,
    PAYMENT_SELECTION,
    PAYMENT_PROCESSING
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosCheckoutBottomSheet(
    totalAmountUsd: Double,
    itemCount: Int,
    cartItems: List<Pair<ProductEntity, Int>> = emptyList(),
    onUpdateQuantity: (ProductEntity, Int) -> Unit = { _, _ -> },
    itemsSummary: String = "",
    currency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    paywayMerchantId: String = "ec000002",
    paywayApiKey: String = "",
    paywayIsSandbox: Boolean = true,
    paymentQrUri: String = "",
    paymentQrLabel: String = "POS STORE",
    onDismiss: () -> Unit,
    onConfirmSale: (
        paymentMethod: PosPaymentMethod,
        customerName: String,
        customerPhone: String,
        dueDate: Long?,
        note: String,
        subtotalUsd: Double,
        discountType: String,
        discountValue: Double,
        discountAmountUsd: Double,
        taxRate: Double,
        taxAmountUsd: Double,
        splitDetails: String,
        itemDiscounts: Map<String, Double>
    ) -> Unit
) {
    var isProcessing by remember { mutableStateOf(false) }
    var currentStep by remember { mutableStateOf(PosCheckoutStep.ITEM_SUMMARY) }
    var selectedMethod by remember { mutableStateOf<PosPaymentMethod?>(null) }

    val sheetState = rememberSafeModalBottomSheetState(
        skipPartiallyExpanded = true,
        extraConfirmValueChange = { targetValue ->
            if (targetValue == SheetValue.Hidden) {
                // Prevent accidental swipe-down dismiss on payment selection & payment processing screens.
                // Make it stay!
                !isProcessing && currentStep == PosCheckoutStep.ITEM_SUMMARY
            } else {
                true
            }
        }
    )

    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var dueDaysOption by remember { mutableIntStateOf(14) }
    var note by remember { mutableStateOf("") }

    // Tax & Discount Engine Calculations (Per-Item + Bill-Level)
    val computedSubtotalUsd = if (cartItems.isNotEmpty()) {
        cartItems.sumOf { it.first.sellingPrice * it.second }
    } else {
        totalAmountUsd
    }

    var itemDiscounts by remember { mutableStateOf<Map<String, LineItemDiscount>>(emptyMap()) }
    var isPerItemDiscountMode by remember { mutableStateOf(false) }
    var discountType by remember { mutableStateOf("NONE") } // "NONE", "PERCENT_5", "PERCENT_10", "PERCENT_15", "PERCENT_20", "PERCENT_CUSTOM", "FIXED"
    var customDiscountValueText by remember { mutableStateOf("") }
    var isVatEnabled by remember { mutableStateOf(false) }

    val itemDiscountsUsdMap = remember(cartItems, itemDiscounts, isPerItemDiscountMode) {
        if (!isPerItemDiscountMode) emptyMap()
        else cartItems.mapNotNull { (prod, qty) ->
            val disc = itemDiscounts[prod.id]?.computeUsd(prod.sellingPrice * qty) ?: 0.0
            if (disc > 0.0) prod.id to disc else null
        }.toMap()
    }

    val itemDiscountsTotalUsd = remember(itemDiscountsUsdMap) {
        itemDiscountsUsdMap.values.sum()
    }

    val billDiscountAmountUsd = remember(computedSubtotalUsd, discountType, customDiscountValueText, isPerItemDiscountMode) {
        if (isPerItemDiscountMode) 0.0
        else when (discountType) {
            "PERCENT_5" -> computedSubtotalUsd * 0.05
            "PERCENT_10" -> computedSubtotalUsd * 0.10
            "PERCENT_15" -> computedSubtotalUsd * 0.15
            "PERCENT_20" -> computedSubtotalUsd * 0.20
            "PERCENT_CUSTOM" -> {
                val pct = (customDiscountValueText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
                computedSubtotalUsd * (pct / 100.0)
            }
            "FIXED" -> {
                val fixed = customDiscountValueText.toDoubleOrNull() ?: 0.0
                fixed.coerceIn(0.0, computedSubtotalUsd)
            }
            else -> 0.0
        }
    }

    val discountAmountUsd = (if (isPerItemDiscountMode) itemDiscountsTotalUsd else billDiscountAmountUsd)
        .coerceAtMost(computedSubtotalUsd)

    val effectiveDiscountType = if (isPerItemDiscountMode) {
        if (itemDiscountsTotalUsd > 0.0) "ITEM" else "NONE"
    } else discountType

    val discountValue = if (isPerItemDiscountMode) {
        itemDiscountsTotalUsd
    } else when (discountType) {
        "PERCENT_5" -> 5.0
        "PERCENT_10" -> 10.0
        "PERCENT_15" -> 15.0
        "PERCENT_20" -> 20.0
        "PERCENT_CUSTOM", "FIXED" -> customDiscountValueText.toDoubleOrNull() ?: 0.0
        else -> 0.0
    }

    val taxableAmount = (computedSubtotalUsd - discountAmountUsd).coerceAtLeast(0.0)
    val taxRate = if (isVatEnabled) 0.10 else 0.0
    val taxAmountUsd = if (isVatEnabled) taxableAmount * taxRate else 0.0
    val finalTotalUsd = (taxableAmount + taxAmountUsd).coerceAtLeast(0.0)

    val safeExchangeRate = if (exchangeRate > 0.0) exchangeRate else CurrencyFormatter.DEFAULT_EXCHANGE_RATE
    val defaultTender = if (currency == AppCurrency.USD) {
        String.format(Locale.US, "%.2f", finalTotalUsd)
    } else {
        "${CurrencyFormatter.toKhr(finalTotalUsd, safeExchangeRate)}"
    }
    var cashTenderedText by remember(finalTotalUsd, currency, safeExchangeRate) { mutableStateOf(defaultTender) }
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val sheetBg = if (isDarkTheme) AppDarkSurface else Color.White
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder

    ModalBottomSheet(
        onDismissRequest = {
            // Tapping outside scrim or backdrop will NOT dismiss during payment method selection or processing!
            // Make it stay! Only allow dismissal from Item Summary.
            if (!isProcessing && currentStep == PosCheckoutStep.ITEM_SUMMARY) {
                onDismiss()
            }
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            if (currentStep == PosCheckoutStep.ITEM_SUMMARY) {
                BottomSheetDefaults.DragHandle(
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    width = 44.dp,
                    height = 5.dp,
                    color = if (isDarkTheme) AppDarkOutline else M3DragHandle
                )
            } else {
                // Fixed static indicator on payment method & processing to indicate locked stay mode
                Box(
                    modifier = Modifier
                        .padding(top = 10.dp, bottom = 4.dp)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background((if (isDarkTheme) AppDarkOutline else M3DragHandle).copy(alpha = 0.55f))
                )
            }
        },
        containerColor = sheetBg,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 24.dp)
    ) {
        // Intercept back button INSIDE bottom sheet dialog to navigate backwards through multi-step checkout
        BackHandler(enabled = true) {
            when (currentStep) {
                PosCheckoutStep.PAYMENT_PROCESSING -> {
                    currentStep = PosCheckoutStep.PAYMENT_SELECTION
                }
                PosCheckoutStep.PAYMENT_SELECTION -> {
                    currentStep = PosCheckoutStep.ITEM_SUMMARY
                }
                PosCheckoutStep.ITEM_SUMMARY -> {
                    onDismiss()
                }
            }
        }

        // Locked height prevents M3 AnchoredDraggableState recalculation glitches
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Header Bar with dynamic back navigation and title
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    when (currentStep) {
                        PosCheckoutStep.ITEM_SUMMARY -> {
                            // Close/Dismiss button
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close Checkout",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = "Cart Summary",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Step 1 of 2: Review items in cart",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        PosCheckoutStep.PAYMENT_SELECTION -> {
                            // Back to Item Summary
                            IconButton(
                                onClick = { currentStep = PosCheckoutStep.ITEM_SUMMARY },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Item Summary",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = "Payment Method",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Step 2 of 2: Choose payment option",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        PosCheckoutStep.PAYMENT_PROCESSING -> {
                            // Back to Payment Selection
                            IconButton(
                                onClick = { currentStep = PosCheckoutStep.PAYMENT_SELECTION },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Payment Selection",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = when (selectedMethod) {
                                        PosPaymentMethod.ABA_KHQR -> "ABA KHQR"
                                        PosPaymentMethod.CARD -> "Credit/Debit Card"
                                        PosPaymentMethod.ALIPAY -> "Alipay"
                                        PosPaymentMethod.WECHAT -> "WeChat Pay"
                                        PosPaymentMethod.CASH -> "Cash Payment"
                                        PosPaymentMethod.COD -> "Cash on Delivery"
                                        PosPaymentMethod.SPLIT -> "Split Payment"
                                        else -> "Payment"
                                    },
                                    fontSize = 17.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tap arrow to choose another method",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Total Pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AppPrimary.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AppPrimary.copy(alpha = 0.35f))
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = CurrencyFormatter.format(finalTotalUsd, currency, exchangeRate),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppPrimary
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(top = 6.dp),
                thickness = 1.dp,
                color = borderCol
            )

            // Stable screen transition between Steps without displacement gestures
            Crossfade(
                targetState = currentStep,
                animationSpec = tween(150),
                label = "CheckoutStepTransition",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .consumeBottomSheetNestedDismiss()
            ) { step ->
                when (step) {
                    // ==========================================
                    // STEP 1: ITEM SUMMARY (REVIEW CART)
                    // ==========================================
                    PosCheckoutStep.ITEM_SUMMARY -> {
                        ItemSummaryView(
                            cartItems = cartItems,
                            isPerItemDiscountMode = isPerItemDiscountMode,
                            onDiscountModeChange = { perItem ->
                                isPerItemDiscountMode = perItem
                                if (perItem) {
                                    discountType = "NONE"
                                    customDiscountValueText = ""
                                } else {
                                    itemDiscounts = emptyMap()
                                }
                            },
                            itemDiscounts = itemDiscounts,
                            onItemDiscountChange = { productId, discount ->
                                itemDiscounts = if (discount == null || discount.valueText.isBlank()) {
                                    itemDiscounts - productId
                                } else {
                                    itemDiscounts + (productId to discount)
                                }
                            },
                            subtotalUsd = computedSubtotalUsd,
                            discountType = discountType,
                            effectiveDiscountType = effectiveDiscountType,
                            onDiscountTypeChange = { discountType = it },
                            customDiscountText = customDiscountValueText,
                            onCustomDiscountTextChange = { customDiscountValueText = it },
                            isVatEnabled = isVatEnabled,
                            onToggleVat = { isVatEnabled = it },
                            discountAmountUsd = discountAmountUsd,
                            taxAmountUsd = taxAmountUsd,
                            finalTotalUsd = finalTotalUsd,
                            currency = currency,
                            exchangeRate = safeExchangeRate,
                            onUpdateQuantity = onUpdateQuantity,
                            onProceedToPayment = {
                                currentStep = PosCheckoutStep.PAYMENT_SELECTION
                            }
                        )
                    }

                    // ==========================================
                    // STEP 2: PAYMENT METHOD SELECTION (FIGMA)
                    // ==========================================
                    PosCheckoutStep.PAYMENT_SELECTION -> {
                        PaymentSelectionView(
                            totalAmountUsd = finalTotalUsd,
                            currency = currency,
                            exchangeRate = exchangeRate,
                            itemCount = itemCount,
                            onSelectMethod = { method ->
                                selectedMethod = method
                                currentStep = PosCheckoutStep.PAYMENT_PROCESSING
                            }
                        )
                    }

                    // ==========================================
                    // STEP 3: PAYMENT PROCESSING (ABA / CASH / COD / SPLIT)
                    // ==========================================
                    PosCheckoutStep.PAYMENT_PROCESSING -> {
                        when (selectedMethod) {
                            PosPaymentMethod.ABA_KHQR -> {
                                AbaKhqrPaymentView(
                                    totalAmountUsd = finalTotalUsd,
                                    currency = currency,
                                    exchangeRate = safeExchangeRate,
                                    paymentQrUri = paymentQrUri,
                                    paymentQrLabel = paymentQrLabel,
                                    isProcessing = isProcessing,
                                    onConfirmPaid = {
                                        if (!isProcessing && paymentQrUri.isNotBlank()) {
                                            isProcessing = true
                                            onConfirmSale(
                                                PosPaymentMethod.ABA_KHQR,
                                                "Walk-in Customer",
                                                "",
                                                null,
                                                note,
                                                computedSubtotalUsd,
                                                effectiveDiscountType,
                                                discountValue,
                                                discountAmountUsd,
                                                taxRate,
                                                taxAmountUsd,
                                                "",
                                                itemDiscountsUsdMap
                                            )
                                        }
                                    }
                                )
                            }
                            PosPaymentMethod.CASH -> {
                                CashPaymentView(
                                    totalAmountUsd = finalTotalUsd,
                                    cashTenderedText = cashTenderedText,
                                    onTenderChange = { cashTenderedText = it },
                                    isProcessing = isProcessing,
                                    currency = currency,
                                    exchangeRate = safeExchangeRate,
                                    onConfirmPaid = {
                                        if (!isProcessing) {
                                            isProcessing = true
                                            onConfirmSale(
                                                PosPaymentMethod.CASH,
                                                "Walk-in Customer",
                                                "",
                                                null,
                                                note,
                                                computedSubtotalUsd,
                                                effectiveDiscountType,
                                                discountValue,
                                                discountAmountUsd,
                                                taxRate,
                                                taxAmountUsd,
                                                "",
                                                itemDiscountsUsdMap
                                            )
                                        }
                                    }
                                )
                            }
                            PosPaymentMethod.COD -> {
                                CodPaymentView(
                                    totalAmountUsd = finalTotalUsd,
                                    currency = currency,
                                    exchangeRate = safeExchangeRate,
                                    customerName = customerName,
                                    customerPhone = customerPhone,
                                    dueDaysOption = dueDaysOption,
                                    note = note,
                                    onNameChange = { customerName = it },
                                    onPhoneChange = { customerPhone = it },
                                    onDaysChange = { dueDaysOption = it },
                                    onNoteChange = { note = it },
                                    isProcessing = isProcessing,
                                    onConfirmPaid = {
                                        if (!isProcessing) {
                                            isProcessing = true
                                            val dueTimestamp = System.currentTimeMillis() + (dueDaysOption * 86_400_000L)
                                            onConfirmSale(
                                                PosPaymentMethod.COD,
                                                customerName,
                                                customerPhone,
                                                dueTimestamp,
                                                note,
                                                computedSubtotalUsd,
                                                effectiveDiscountType,
                                                discountValue,
                                                discountAmountUsd,
                                                taxRate,
                                                taxAmountUsd,
                                                "",
                                                itemDiscountsUsdMap
                                            )
                                        }
                                    }
                                )
                            }
                            PosPaymentMethod.SPLIT -> {
                                SplitPaymentView(
                                    totalAmountUsd = finalTotalUsd,
                                    currency = currency,
                                    exchangeRate = safeExchangeRate,
                                    isProcessing = isProcessing,
                                    onConfirmSplit = { splitDetails ->
                                        if (!isProcessing) {
                                            isProcessing = true
                                            onConfirmSale(
                                                PosPaymentMethod.SPLIT,
                                                "Walk-in Customer",
                                                "",
                                                null,
                                                note,
                                                computedSubtotalUsd,
                                                effectiveDiscountType,
                                                discountValue,
                                                discountAmountUsd,
                                                taxRate,
                                                taxAmountUsd,
                                                splitDetails,
                                                itemDiscountsUsdMap
                                            )
                                        }
                                    }
                                )
                            }
                            else -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "This payment method is unavailable. Please select Cash, ABA KHQR, or Split Payment.",
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Step 1: Item Summary View
 * Displays all cart items with images, unit prices, quantity steppers, and line totals.
 * Includes prominent CTA to confirm summary and advance to payment selection.
 */
private data class LineItemDiscount(
    val isPercent: Boolean = true,
    val valueText: String = ""
) {
    fun computeUsd(lineSubtotal: Double): Double {
        val v = valueText.toDoubleOrNull() ?: return 0.0
        if (v <= 0.0 || lineSubtotal <= 0.0) return 0.0
        return if (isPercent) lineSubtotal * (v.coerceIn(0.0, 100.0) / 100.0)
        else v.coerceIn(0.0, lineSubtotal)
    }

    fun shortLabel(): String {
        val v = valueText.toDoubleOrNull() ?: return ""
        if (v <= 0.0) return ""
        val numStr = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.2f", v)
        return if (isPercent) "-$numStr%" else "-$$numStr"
    }
}

@Composable
private fun ItemSummaryView(
    cartItems: List<Pair<ProductEntity, Int>>,
    isPerItemDiscountMode: Boolean,
    onDiscountModeChange: (Boolean) -> Unit,
    itemDiscounts: Map<String, LineItemDiscount>,
    onItemDiscountChange: (String, LineItemDiscount?) -> Unit,
    subtotalUsd: Double,
    discountType: String,
    effectiveDiscountType: String,
    onDiscountTypeChange: (String) -> Unit,
    customDiscountText: String,
    onCustomDiscountTextChange: (String) -> Unit,
    isVatEnabled: Boolean,
    onToggleVat: (Boolean) -> Unit,
    discountAmountUsd: Double,
    taxAmountUsd: Double,
    finalTotalUsd: Double,
    currency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    onUpdateQuantity: (ProductEntity, Int) -> Unit,
    onProceedToPayment: () -> Unit
) {
    val totalPieces = cartItems.sumOf { it.second }
    var expandedDiscountItemId by remember { mutableStateOf<String?>(null) }
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val tonalBg = if (isDarkTheme) AppDarkCard else M3TonalBlueSurface
    val tonalFg = if (isDarkTheme) AppPrimaryLight else M3PrimaryPurple
    val doneBg = if (isDarkTheme) AppEmerald.copy(alpha = 0.22f) else M3StatusDoneBg
    val doneFg = if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
    val errFg = if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val fieldColors = posTextFieldColors(isDarkTheme)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        if (cartItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.ShoppingCart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Your cart is empty",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Scrollable Item List & Financial Engine
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "ORDER ITEMS (${cartItems.size} products • $totalPieces pcs)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                )

                cartItems.forEach { (product, qty) ->
                    val rawLineTotalUsd = product.sellingPrice * qty
                    val itemDisc = if (isPerItemDiscountMode) itemDiscounts[product.id] else null
                    val itemDiscUsd = itemDisc?.computeUsd(rawLineTotalUsd) ?: 0.0
                    val lineTotalUsd = (rawLineTotalUsd - itemDiscUsd).coerceAtLeast(0.0)
                    val isDiscExpanded = isPerItemDiscountMode && expandedDiscountItemId == product.id

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(
                            1.dp,
                            if (isDiscExpanded || itemDiscUsd > 0.0) M3PrimaryPurple.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Product Image
                                val imageModel = remember(product.sku, product.name, product.category, product.imageUri) {
                                    ProductImageHelper.getProductImageModel(
                                        sku = product.sku,
                                        name = product.name,
                                        category = product.category,
                                        imageUri = product.imageUri
                                    )
                                }
                                AsyncImage(
                                    model = imageModel,
                                    contentDescription = product.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )

                                Spacer(Modifier.width(12.dp))

                                // Name, Unit Price & Per-Item Discount Chip
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = product.name,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${CurrencyFormatter.format(product.sellingPrice, currency, exchangeRate)} / ${product.unit.ifBlank { "unit" }}",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isPerItemDiscountMode) {
                                        Spacer(Modifier.height(4.dp))
                                        val discBadgeLabel = itemDisc?.shortLabel().orEmpty().ifBlank { "Add discount" }
                                        Surface(
                                            onClick = {
                                                expandedDiscountItemId = if (isDiscExpanded) null else product.id
                                            },
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (itemDiscUsd > 0.0) doneBg else tonalBg
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.LocalOffer,
                                                    contentDescription = null,
                                                    tint = if (itemDiscUsd > 0.0) doneFg else tonalFg,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Text(
                                                    text = discBadgeLabel,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (itemDiscUsd > 0.0) doneFg else tonalFg
                                                )
                                            }
                                        }
                                    }
                                }

                                // Stepper Controls
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clickable { onUpdateQuantity(product, qty - 1) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (qty == 1) Icons.Default.DeleteOutline else Icons.Default.Remove,
                                                contentDescription = "Reduce",
                                                tint = if (qty == 1) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "$qty",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )

                                    Surface(
                                        shape = CircleShape,
                                        color = AppPrimary.copy(alpha = if (qty < product.quantity) 1f else 0.4f),
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clickable(enabled = qty < product.quantity) {
                                                onUpdateQuantity(product, qty + 1)
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = "Increase",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.width(10.dp))

                                // Line Total (shows original struck through when item discount applied)
                                Column(horizontalAlignment = Alignment.End) {
                                    if (itemDiscUsd > 0.0) {
                                        Text(
                                            text = CurrencyFormatter.format(rawLineTotalUsd, currency, exchangeRate),
                                            fontSize = 10.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textDecoration = TextDecoration.LineThrough
                                        )
                                    }
                                    Text(
                                        text = CurrencyFormatter.format(lineTotalUsd, currency, exchangeRate),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (itemDiscUsd > 0.0) doneFg else tonalFg
                                    )
                                }
                            }

                            // Expandable Inline Per-Item Discount Editor
                            AnimatedVisibility(visible = isDiscExpanded) {
                                val current = itemDisc ?: LineItemDiscount()
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HorizontalDivider(color = borderCol)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        // % | $ Toggle
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = tonalBg
                                        ) {
                                            Row(modifier = Modifier.padding(2.dp)) {
                                                listOf(true to "%", false to "$").forEach { (pctMode, sym) ->
                                                    val active = current.isPercent == pctMode
                                                    Surface(
                                                        onClick = {
                                                            onItemDiscountChange(product.id, current.copy(isPercent = pctMode))
                                                        },
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = if (active) M3PrimaryPurple else Color.Transparent
                                                    ) {
                                                        Text(
                                                            text = sym,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (active) Color.White else tonalFg,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        OutlinedTextField(
                                            value = current.valueText,
                                            onValueChange = { txt ->
                                                val clean = sanitizeDecimalInput(txt, maxDecimals = 2)
                                                onItemDiscountChange(product.id, current.copy(valueText = clean))
                                            },
                                            placeholder = {
                                                Text(
                                                    if (current.isPercent) "0%" else "$0.00",
                                                    fontSize = 12.5.sp
                                                )
                                            },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            colors = fieldColors,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        )

                                        if (current.valueText.isNotBlank()) {
                                            TextButton(
                                                onClick = { onItemDiscountChange(product.id, null) },
                                                contentPadding = PaddingValues(horizontal = 8.dp)
                                            ) {
                                                Text("Clear", fontSize = 12.sp, color = errFg, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    // Quick Preset Chips
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("5", "10", "20").forEach { preset ->
                                            val active = current.isPercent && current.valueText == preset
                                            Surface(
                                                onClick = {
                                                    onItemDiscountChange(
                                                        product.id,
                                                        LineItemDiscount(isPercent = true, valueText = preset)
                                                    )
                                                },
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (active) M3PrimaryPurple else tonalBg
                                            ) {
                                                Text(
                                                    text = "$preset%",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (active) Color.White else tonalFg,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                // -----------------------------------------------------------
                // TAX & DISCOUNT ENGINE
                // -----------------------------------------------------------

                // 1. Unified Discount Card (Whole Bill | Per Item toggle — one discount at a time)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.LocalOffer,
                                    contentDescription = null,
                                    tint = AppPrimary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "DISCOUNT",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppPrimary,
                                    letterSpacing = 0.8.sp
                                )
                            }
                            if (discountAmountUsd > 0.0) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = doneBg
                                ) {
                                    Text(
                                        text = "-${CurrencyFormatter.format(discountAmountUsd, currency, exchangeRate)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = doneFg,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        // Mode Toggle: Whole Bill | Per Item
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tonalBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(3.dp)) {
                                listOf(false to "Whole Bill", true to "Per Item").forEach { (perItem, label) ->
                                    val selected = isPerItemDiscountMode == perItem
                                    Surface(
                                        onClick = {
                                            onDiscountModeChange(perItem)
                                            expandedDiscountItemId = null
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (selected) M3PrimaryPurple else Color.Transparent,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) Color.White else tonalFg
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        if (isPerItemDiscountMode) {
                            Text(
                                text = "Tap 'Add discount' on any item above to apply % or $ off.",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            // Preset chips wrapped cleanly so "Flat $" is never clipped
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val discountPresets = listOf(
                                    "NONE" to "None",
                                    "PERCENT_5" to "5%",
                                    "PERCENT_10" to "10%",
                                    "PERCENT_15" to "15%",
                                    "PERCENT_20" to "20%",
                                    "PERCENT_CUSTOM" to "Custom %",
                                    "FIXED" to "Flat $"
                                )

                                discountPresets.forEach { (typeKey, label) ->
                                    val isSelected = discountType == typeKey
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSelected) AppPrimary else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) AppPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                        ),
                                        modifier = Modifier.clickable { onDiscountTypeChange(typeKey) }
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            if (discountType == "PERCENT_CUSTOM" || discountType == "FIXED") {
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = customDiscountText,
                                    onValueChange = { onCustomDiscountTextChange(sanitizeDecimalInput(it, maxDecimals = 2)) },
                                    label = { Text(if (discountType == "PERCENT_CUSTOM") "Enter Discount Percentage (%)" else "Enter Discount Amount ($)") },
                                    leadingIcon = {
                                        Text(
                                            text = if (discountType == "PERCENT_CUSTOM") "%" else "$",
                                            fontWeight = FontWeight.Bold,
                                            color = AppPrimary
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // 2. Tax / VAT Toggle Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = AppPrimary.copy(alpha = 0.12f),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.ReceiptLong,
                                        contentDescription = null,
                                        tint = AppPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Cambodia VAT (10%)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isVatEnabled) "+${CurrencyFormatter.format(taxAmountUsd, currency, exchangeRate)} tax added"
                                           else "Standard Value Added Tax",
                                    fontSize = 11.sp,
                                    color = if (isVatEnabled) AppPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = isVatEnabled,
                            onCheckedChange = onToggleVat,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AppPrimary
                            )
                        )
                    }
                }

                // 3. Breakdown Calculation Box
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Subtotal
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Subtotal", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = CurrencyFormatter.format(subtotalUsd, currency, exchangeRate),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        // Discount (if any)
                        if (discountAmountUsd > 0.0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Discount (${formatDiscountTypeLabel(effectiveDiscountType, customDiscountText)})",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = doneFg
                                )
                                Text(
                                    text = "-${CurrencyFormatter.format(discountAmountUsd, currency, exchangeRate)}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = doneFg
                                )
                            }
                        }

                        // VAT Tax (if enabled)
                        if (isVatEnabled && taxAmountUsd > 0.0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "VAT (10%)",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "+${CurrencyFormatter.format(taxAmountUsd, currency, exchangeRate)}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppPrimary
                                )
                            }
                        }

                        // Items Count
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Items Count", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${cartItems.size} products ($totalPieces pcs)",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            thickness = 1.dp,
                            color = borderCol
                        )

                        // Grand Total
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Total Payable", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                val equiv = CurrencyFormatter.formatEquivalentOnly(finalTotalUsd, currency, exchangeRate)
                                if (equiv.isNotBlank()) {
                                    Text(
                                        text = "≈ $equiv",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = CurrencyFormatter.format(finalTotalUsd, currency, exchangeRate),
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Black,
                                color = AppPrimary
                            )
                        }
                    }
                }
            }

            // Bottom CTA Button: Proceed to Payment
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(top = 10.dp, bottom = 6.dp),
                color = Color.Transparent
            ) {
                Button(
                    onClick = onProceedToPayment,
                    enabled = cartItems.isNotEmpty(),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Confirm & Proceed to Payment",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = CurrencyFormatter.format(finalTotalUsd, currency, exchangeRate),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Step 2: Payment Method Selection View
 * Strictly implements the Figma Merchant Integration Guideline:
 * - Circular logo badge (46dp)
 * - Method Title (15.5sp Bold)
 * - Subtitle description (#697386)
 * - Trailing rounded chevron pill (>)
 */
@Composable
private fun PaymentSelectionView(
    totalAmountUsd: Double,
    currency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    itemCount: Int,
    onSelectMethod: (PosPaymentMethod) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Select Payment Method",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // 1. ABA KHQR (Official PayWay 2.11 Mockup)
        PaymentMethodCard(
            title = "ABA KHQR",
            subtitle = "Scan to pay with any banking app",
            logoContent = { AbaKhqrLogoBadge() },
            onClick = { onSelectMethod(PosPaymentMethod.ABA_KHQR) }
        )

        // 2. Cash
        PaymentMethodCard(
            title = "Cash",
            subtitle = "Pay directly at register with USD or KHR",
            logoContent = {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF10B981)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Payments,
                        contentDescription = "Cash",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            },
            onClick = { onSelectMethod(PosPaymentMethod.CASH) }
        )

        // 3. Split Payment
        PaymentMethodCard(
            title = "Split Payment",
            subtitle = "Split bill across multiple tenders (Cash, KHQR)",
            logoContent = {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CallSplit,
                        contentDescription = "Split",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            },
            onClick = { onSelectMethod(PosPaymentMethod.SPLIT) }
        )

        Spacer(Modifier.height(6.dp))

        // Order Summary Reminder Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "ORDER SUMMARY",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "$itemCount items in cart",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = CurrencyFormatter.format(totalAmountUsd, currency, exchangeRate),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppPrimary
                )
            }
        }
    }
}

/**
 * Step 3: Split Payment View
 * Allows dividing the total payable bill across multiple tenders (Cash, KHQR, Card, etc.)
 */
private data class SplitTenderEntry(
    val id: String = UUID.randomUUID().toString(),
    val method: PosPaymentMethod,
    val amountUsd: Double
)

@Composable
private fun SplitPaymentView(
    totalAmountUsd: Double,
    currency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    isProcessing: Boolean = false,
    onConfirmSplit: (splitDetails: String) -> Unit
) {
    val tenders = remember { mutableStateListOf<SplitTenderEntry>() }
    var selectedMethodForNewTender by remember { mutableStateOf(PosPaymentMethod.CASH) }
    val safeRate = if (exchangeRate > 0.0) exchangeRate else CurrencyFormatter.DEFAULT_EXCHANGE_RATE

    val totalPaidUsd = tenders.sumOf { it.amountUsd }
    val remainingDueUsd = (totalAmountUsd - totalPaidUsd).coerceAtLeast(0.0)
    val remainingDueKhr = CurrencyFormatter.toKhr(remainingDueUsd, safeRate)
    var tenderAmountInput by remember(remainingDueUsd, currency, safeRate) {
        val defaultInput = when {
            remainingDueUsd <= 0.01 -> if (currency == AppCurrency.USD) "0.00" else "0"
            currency == AppCurrency.USD -> String.format(Locale.US, "%.2f", remainingDueUsd)
            else -> "$remainingDueKhr"
        }
        mutableStateOf(defaultInput)
    }

    val isFullyPaid = totalAmountUsd <= 0.0 ||
        remainingDueUsd <= 0.01 ||
        (currency == AppCurrency.KHR && remainingDueKhr <= 1L)
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val fieldColors = posTextFieldColors(isDarkTheme)
    val successFg = if (isDarkTheme) Color(0xFF34D399) else Color(0xFF059669)
    val errFg = if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
    val accentFg = if (isDarkTheme) AppPrimaryLight else AppPrimary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Balance Overview Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "TOTAL BILL DUE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = CurrencyFormatter.format(totalAmountUsd, currency, exchangeRate),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isFullyPaid) AppEmerald.copy(alpha = if (isDarkTheme) 0.22f else 0.15f) else AppPrimary.copy(alpha = if (isDarkTheme) 0.22f else 0.15f)
                    ) {
                        Text(
                            text = if (isFullyPaid) "FULLY TENDERED" else "PARTIALLY PAID",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isFullyPaid) successFg else accentFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Progress Bar
                val progress = if (totalAmountUsd > 0) (totalPaidUsd / totalAmountUsd).toFloat().coerceIn(0f, 1f) else 1f
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (isFullyPaid) Color(0xFF10B981) else AppPrimary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Paid: ${CurrencyFormatter.format(totalPaidUsd, currency, exchangeRate)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = successFg
                    )
                    Text(
                        text = "Remaining: ${CurrencyFormatter.format(remainingDueUsd, currency, safeRate)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (!isFullyPaid) errFg else successFg
                    )
                }
            }
        }

        // List of Added Split Tenders
        if (tenders.isNotEmpty()) {
            Text(
                text = "APPLIED TENDERS (${tenders.size})",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.8.sp
            )

            tenders.forEachIndexed { index, tender ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = when (tender.method) {
                                    PosPaymentMethod.CASH -> Color(0xFF10B981)
                                    PosPaymentMethod.ABA_KHQR -> Color(0xFF005E7B)
                                    PosPaymentMethod.CARD -> Color(0xFF0E5268)
                                    PosPaymentMethod.ALIPAY -> Color(0xFF1677FF)
                                    PosPaymentMethod.WECHAT -> Color(0xFF07C160)
                                    else -> AppPrimary
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = when (tender.method) {
                                            PosPaymentMethod.CASH -> Icons.Outlined.Payments
                                            PosPaymentMethod.ABA_KHQR -> Icons.Default.QrCode2
                                            PosPaymentMethod.CARD -> Icons.Outlined.CreditCard
                                            else -> Icons.Outlined.AccountBalanceWallet
                                        },
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Tender #${index + 1}: ${tender.method.name.replace('_', ' ')}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = CurrencyFormatter.format(tender.amountUsd, currency, exchangeRate),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = { tenders.removeAt(index) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Remove tender",
                                tint = Color(0xFFEF4444),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Add Tender Form (only if remaining balance > 0)
        if (!isFullyPaid) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                border = BorderStroke(1.dp, AppPrimary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "ADD SPLIT TENDER",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppPrimary,
                        letterSpacing = 0.8.sp
                    )

                    // Method Selector Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val availableSplitMethods = listOf(
                            PosPaymentMethod.CASH to "Cash",
                            PosPaymentMethod.ABA_KHQR to "KHQR",
                            PosPaymentMethod.CARD to "Card",
                            PosPaymentMethod.ALIPAY to "Alipay",
                            PosPaymentMethod.WECHAT to "WeChat"
                        )
                        availableSplitMethods.forEach { (m, label) ->
                            val isSelected = selectedMethodForNewTender == m
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) AppPrimary else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) AppPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                ),
                                modifier = Modifier.clickable { selectedMethodForNewTender = m }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    // Tender Amount Input
                    OutlinedTextField(
                        value = tenderAmountInput,
                        onValueChange = {
                            tenderAmountInput = sanitizeDecimalInput(
                                input = it,
                                maxDecimals = if (currency == AppCurrency.KHR) 0 else 2
                            )
                        },
                        label = { Text("Tender Amount (${currency.symbol})") },
                        leadingIcon = { Text(currency.symbol, fontWeight = FontWeight.Bold, color = accentFg) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (currency == AppCurrency.KHR) KeyboardType.Number else KeyboardType.Decimal
                        ),
                        colors = fieldColors,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Add Tender Button
                    val inputRaw = tenderAmountInput.toDoubleOrNull() ?: 0.0
                    val inputUsd = if (currency == AppCurrency.USD) inputRaw else (inputRaw / safeRate)
                    val clampedInputUsd = if (currency == AppCurrency.KHR && abs(inputRaw - remainingDueKhr.toDouble()) <= 1.0) {
                        remainingDueUsd
                    } else {
                        inputUsd.coerceIn(0.0, remainingDueUsd)
                    }
                    Button(
                        onClick = {
                            val validAmt = if (currency == AppCurrency.KHR && abs(inputRaw - remainingDueKhr.toDouble()) <= 1.0) {
                                remainingDueUsd
                            } else {
                                inputUsd.coerceIn(0.01, remainingDueUsd)
                            }
                            tenders.add(SplitTenderEntry(method = selectedMethodForNewTender, amountUsd = validAmt))
                        },
                        enabled = inputRaw > 0.0 && remainingDueUsd > 0.01,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Add ${selectedMethodForNewTender.name.replace('_', ' ')} Tender (${CurrencyFormatter.format(clampedInputUsd, currency, safeRate)})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Finalize Split Payment CTA
        Button(
            onClick = {
                val jsonArray = JSONArray()
                tenders.forEach { t ->
                    jsonArray.put(
                        JSONObject().apply {
                            put("method", t.method.name)
                            put("amountUsd", String.format(Locale.US, "%.2f", t.amountUsd).toDouble())
                        }
                    )
                }
                onConfirmSplit(jsonArray.toString())
            },
            enabled = isFullyPaid && !isProcessing,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isFullyPaid) "Complete Split Sale (${CurrencyFormatter.format(totalAmountUsd, currency, safeRate)})"
                else "Pay Remaining ${CurrencyFormatter.format(remainingDueUsd, currency, safeRate)} to Complete",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

/**
 * Step 3A: Official ABA PayWay 2.11 Dynamic KHQR Payment View
 */
@Composable
private fun AbaKhqrPaymentView(
    totalAmountUsd: Double,
    currency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    paymentQrUri: String = "",
    paymentQrLabel: String = "POS STORE",
    isProcessing: Boolean,
    onConfirmPaid: () -> Unit
) {
    val hasQr = paymentQrUri.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Simple KHQR Card showing the shop's uploaded QR image
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, M3CardBorder),
            modifier = Modifier.width(280.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = Color(0xFFE11D48),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "KHQR",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            letterSpacing = 2.sp
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = paymentQrLabel.ifBlank { "POS STORE" },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = M3TextPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = CurrencyFormatter.format(totalAmountUsd, currency, exchangeRate),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    color = M3TextPrimary
                )
                val equiv = CurrencyFormatter.formatEquivalentOnly(totalAmountUsd, currency, exchangeRate)
                if (equiv.isNotBlank()) {
                    Text(
                        text = "≈ $equiv",
                        fontSize = 12.sp,
                        color = M3TextMuted,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, M3CardBorder),
                    modifier = Modifier.size(216.dp)
                ) {
                    if (paymentQrUri.isNotBlank()) {
                        AsyncImage(
                            model = paymentQrUri,
                            contentDescription = "Payment QR Code",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .background(M3TonalBlueSurface, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.QrCode2,
                                    contentDescription = null,
                                    tint = M3PrimaryPurple,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "No payment QR set",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = M3TextPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Add your QR image in Settings → Payment QR",
                                fontSize = 11.5.sp,
                                color = M3TextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }

        Spacer(Modifier.height(16.dp))

        if (!hasQr) {
            val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
            val errBg = if (isDarkTheme) AppRose.copy(alpha = 0.16f) else M3StatusErrorBg
            val errFg = if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = errBg,
                border = BorderStroke(1.dp, errFg.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = errFg,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Upload your bank / KHQR image in Settings → Payment QR before confirming KHQR payments.",
                        fontSize = 12.sp,
                        color = errFg,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // Single direct Confirm Paid button — disabled until a shop QR is configured
        Button(
            onClick = onConfirmPaid,
            enabled = !isProcessing && hasQr,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = M3PrimaryPurple),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            if (isProcessing) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (hasQr) "Confirm Paid" else "Set Payment QR First",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Step 3B: Cash Tender & Live Change Calculation View
 */
@Composable
private fun CashPaymentView(
    totalAmountUsd: Double,
    cashTenderedText: String,
    onTenderChange: (String) -> Unit,
    isProcessing: Boolean,
    currency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    onConfirmPaid: () -> Unit
) {
    val safeRate = if (exchangeRate > 0.0) exchangeRate else CurrencyFormatter.DEFAULT_EXCHANGE_RATE
    val totalAmountInCurrency = if (currency == AppCurrency.USD) {
        totalAmountUsd
    } else {
        CurrencyFormatter.toKhr(totalAmountUsd, safeRate).toDouble()
    }
    val tendered = cashTenderedText.toDoubleOrNull() ?: 0.0
    val tolerance = if (currency == AppCurrency.USD) 0.005 else 0.5
    val shortfall = (totalAmountInCurrency - tendered).coerceAtLeast(0.0)
    val isShort = shortfall > tolerance
    val change = (tendered - totalAmountInCurrency).coerceAtLeast(0.0)
    val changeUsd = if (currency == AppCurrency.USD) change else (change / safeRate)
    val shortfallUsd = if (currency == AppCurrency.USD) shortfall else (shortfall / safeRate)
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val fieldColors = posTextFieldColors(isDarkTheme)
    val errBg = if (isDarkTheme) AppRose.copy(alpha = 0.16f) else M3StatusErrorBg
    val errFg = if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
    val successFg = if (isDarkTheme) Color(0xFF34D399) else Color(0xFF059669)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Fast Cash Tender:", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val quickAmounts = if (currency == AppCurrency.USD) {
                listOf(totalAmountUsd, 5.0, 10.0, 20.0, 50.0).distinct()
            } else {
                val totalKhr = CurrencyFormatter.toKhr(totalAmountUsd, safeRate).toDouble()
                listOf(totalKhr, 10000.0, 20000.0, 50000.0, 100000.0).distinct()
            }
            quickAmounts.forEach { amt ->
                val amtFormatted = if (currency == AppCurrency.USD) {
                    String.format(Locale.US, "%.2f", amt)
                } else {
                    "${amt.toLong()}"
                }
                val isChosen = cashTenderedText == amtFormatted
                val displayLabel = if (currency == AppCurrency.USD) {
                    "$${String.format(Locale.US, if (amt % 1.0 == 0.0) "%.0f" else "%.2f", amt)}"
                } else {
                    "${NumberFormat.getNumberInstance(Locale.US).format(amt.toLong())} ៛"
                }
                Surface(
                    onClick = {
                        onTenderChange(amtFormatted)
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isChosen) Color(0xFF10B981) else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = displayLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isChosen) Color.White else MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        OutlinedTextField(
            value = cashTenderedText,
            onValueChange = {
                onTenderChange(
                    sanitizeDecimalInput(
                        input = it,
                        maxDecimals = if (currency == AppCurrency.KHR) 0 else 2
                    )
                )
            },
            label = { Text("Cash Received (${currency.symbol})") },
            prefix = { Text("${currency.symbol} ") },
            keyboardOptions = KeyboardOptions(
                keyboardType = if (currency == AppCurrency.KHR) KeyboardType.Number else KeyboardType.Decimal
            ),
            isError = isShort,
            colors = fieldColors,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Change Due or Remaining Shortfall Banner
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isShort) errBg else AppEmerald.copy(alpha = if (isDarkTheme) 0.18f else 0.12f),
            border = BorderStroke(
                1.dp,
                if (isShort) errFg.copy(alpha = 0.35f) else AppEmerald.copy(alpha = 0.35f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isShort) "Remaining Due:" else "Change Due:",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isShort) errFg else successFg
                )
                Text(
                    text = CurrencyFormatter.format(if (isShort) shortfallUsd else changeUsd, currency, safeRate),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = if (isShort) errFg else successFg
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = onConfirmPaid,
            enabled = !isProcessing && !isShort,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            if (isProcessing) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isShort) {
                            "Short ${CurrencyFormatter.format(shortfallUsd, currency, safeRate)}"
                        } else {
                            "Complete Cash Sale (${CurrencyFormatter.format(totalAmountUsd, currency, safeRate)})"
                        },
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Step 3C: COD (Cash on Delivery) / Customer Debt Form
 */
@Composable
private fun CodPaymentView(
    totalAmountUsd: Double,
    customerName: String,
    customerPhone: String,
    dueDaysOption: Int,
    note: String,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onDaysChange: (Int) -> Unit,
    onNoteChange: (String) -> Unit,
    isProcessing: Boolean,
    currency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    onConfirmPaid: () -> Unit
) {
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val fieldColors = posTextFieldColors(isDarkTheme)
    val amberFg = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFD97706)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = AppAmber.copy(alpha = if (isDarkTheme) 0.16f else 0.12f),
            border = BorderStroke(1.dp, AppAmber.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Info, contentDescription = null, tint = amberFg, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Item stock will be deducted now. Customer debt will be recorded in Unpaid Tabs.",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        OutlinedTextField(
            value = customerName,
            onValueChange = onNameChange,
            label = { Text("Customer Name *") },
            placeholder = { Text("e.g. John Doe, Coffee Shop A") },
            colors = fieldColors,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = customerPhone,
            onValueChange = onPhoneChange,
            label = { Text("Phone / Telegram / WhatsApp") },
            placeholder = { Text("+855 12 345 678") },
            colors = fieldColors,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Text("Payment Due In:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(7, 14, 30).forEach { days ->
                val isSelected = dueDaysOption == days
                FilterChip(
                    selected = isSelected,
                    onClick = { onDaysChange(days) },
                    label = { Text("$days Days", fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFFD97706),
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        OutlinedTextField(
            value = note,
            onValueChange = onNoteChange,
            label = { Text("Delivery Address / Reference (Optional)") },
            colors = fieldColors,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = onConfirmPaid,
            enabled = !isProcessing && customerName.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            if (isProcessing) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Confirm COD Tab (${CurrencyFormatter.format(totalAmountUsd, currency, exchangeRate)})",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Reusable Payment Method Card strictly following Figma Mockup:
 * - Circular logo badge (46.dp)
 * - Bold title (15.5.sp)
 * - Subtitle (#697386) or custom Subtitle Content (Card brand badges)
 * - Trailing rounded chevron pill (>)
 */
@Composable
private fun PaymentMethodCard(
    title: String,
    subtitle: String? = null,
    subtitleContent: (@Composable () -> Unit)? = null,
    logoContent: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circular Logo Badge (46.dp)
            logoContent()

            Spacer(Modifier.width(16.dp))

            // Title + Subtitle or SubtitleContent
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                if (subtitleContent != null) {
                    subtitleContent()
                } else if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            // Trailing rounded chevron pill (Figma next_arrow)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun posTextFieldColors(isDarkTheme: Boolean): TextFieldColors {
    val bg = if (isDarkTheme) AppDarkCard else M3BgLightAlt
    val border = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val fg = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    val muted = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight
    val accent = if (isDarkTheme) AppPrimaryLight else M3PrimaryPurple
    val errFg = if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = M3PrimaryPurple,
        unfocusedBorderColor = border,
        focusedContainerColor = bg,
        unfocusedContainerColor = bg,
        focusedTextColor = fg,
        unfocusedTextColor = fg,
        focusedLabelColor = accent,
        unfocusedLabelColor = muted,
        focusedPlaceholderColor = muted.copy(alpha = 0.65f),
        unfocusedPlaceholderColor = muted.copy(alpha = 0.65f),
        errorBorderColor = errFg,
        errorLabelColor = errFg,
        cursorColor = M3PrimaryPurple
    )
}

/**
 * Strict single-decimal sanitizer for currency and percentage inputs.
 * Prevents malformed multi-dot values like "10.5.2".
 */
private fun sanitizeDecimalInput(input: String, maxDecimals: Int = 2): String {
    val sb = StringBuilder()
    var hasDot = false
    var decimalsAfterDot = 0
    for (c in input) {
        when {
            c.isDigit() -> {
                if (hasDot) {
                    if (decimalsAfterDot < maxDecimals) {
                        sb.append(c)
                        decimalsAfterDot++
                    }
                } else {
                    sb.append(c)
                }
            }
            c == '.' && !hasDot && maxDecimals > 0 -> {
                hasDot = true
                sb.append(c)
            }
        }
    }
    return sb.toString()
}

private fun formatDiscountTypeLabel(effectiveType: String, customText: String): String =
    when (effectiveType) {
        "ITEM" -> "Per-Item"
        "PERCENT_5" -> "5%"
        "PERCENT_10" -> "10%"
        "PERCENT_15" -> "15%"
        "PERCENT_20" -> "20%"
        "PERCENT_CUSTOM" -> {
            val v = customText.toDoubleOrNull() ?: 0.0
            if (v > 0.0) {
                val formatted = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.2f", v)
                "$formatted%"
            } else {
                "Custom %"
            }
        }
        "FIXED" -> "Flat $"
        "NONE", "" -> "Applied"
        else -> effectiveType.replace('_', ' ')
    }

/**
 * Authentic ABA KHQR circular brand logo badge (Figma Node 1:1972):
 * - Circular shape (CircleShape)
 * - Upper navy section (#005E7B) with white "ABA" and red accent dot
 * - Lower red section (#EB2227) with white bold "KHQR"
 */
@Composable
private fun AbaKhqrLogoBadge() {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(Color(0xFF005E7B))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Upper: ABA brand (60% height)
            Box(
                modifier = Modifier
                    .weight(0.60f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = "ABA",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "’",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFFEB2227)
                    )
                }
            }

            // Lower: KHQR red banner (40% height)
            Box(
                modifier = Modifier
                    .weight(0.40f)
                    .fillMaxWidth()
                    .background(Color(0xFFEB2227)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "KHQR",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = 0.8.sp
                )
            }
        }
    }
}
