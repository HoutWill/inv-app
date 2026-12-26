package com.example.inventoryapp.feature.pos

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.example.inventoryapp.core.util.AppCurrency
import com.example.inventoryapp.core.util.CurrencyFormatter
import com.example.inventoryapp.core.util.StockNotificationHelper
import com.example.inventoryapp.data.local.AppDatabase
import com.example.inventoryapp.data.local.entity.ParkedCartEntity
import com.example.inventoryapp.data.local.entity.PosPaymentMethod
import com.example.inventoryapp.data.local.entity.PosPaymentStatus
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.data.local.entity.SalesOrderEntity
import com.example.inventoryapp.data.local.entity.SalesOrderLineItem
import com.example.inventoryapp.data.local.entity.StockTransactionEntity
import com.example.inventoryapp.data.local.entity.parseReturnedQuantitiesMap
import com.example.inventoryapp.data.local.entity.parseSalesOrderLineItems
import com.example.inventoryapp.data.prefs.AppSessionStore
import com.example.inventoryapp.data.prefs.SessionStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "PosViewModel"
private const val PREFS_NAME = "nawano_settings"
private const val KEY_PAYMENT_QR_URI = "payment_qr_uri"
private const val KEY_PAYMENT_QR_LABEL = "payment_qr_label"
private const val DEFAULT_QR_LABEL = "POS STORE"

private val POS_INVOICE_DATE_FORMAT = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMdd", Locale.US)
}

/**
 * Abstraction over local Payment QR image & label persistence so [PosViewModel]
 * stays JVM-unit-testable while sharing the same SharedPreferences keys as legacy settings.
 */
interface PosPaymentQrStore {
    fun getPaymentQrUri(): String
    fun getPaymentQrLabel(): String
    fun setPaymentQr(uri: String, label: String)
}

class SharedPrefsPaymentQrStore(context: Context) : PosPaymentQrStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getPaymentQrUri(): String =
        prefs.getString(KEY_PAYMENT_QR_URI, "") ?: ""

    override fun getPaymentQrLabel(): String =
        prefs.getString(KEY_PAYMENT_QR_LABEL, DEFAULT_QR_LABEL) ?: DEFAULT_QR_LABEL

    override fun setPaymentQr(uri: String, label: String) {
        prefs.edit()
            .putString(KEY_PAYMENT_QR_URI, uri.trim())
            .putString(KEY_PAYMENT_QR_LABEL, label.trim().ifBlank { DEFAULT_QR_LABEL })
            .apply()
    }
}

/**
 * Immutable UI state snapshot for the POS register, checkout, orders, refunds, and QR settings.
 */
data class PosUiState(
    val allOrders: List<SalesOrderEntity> = emptyList(),
    val unpaidOrders: List<SalesOrderEntity> = emptyList(),
    val unpaidOrdersCount: Int = 0,
    val parkedCarts: List<ParkedCartEntity> = emptyList(),
    val parkedCartsCount: Int = 0,
    val totalSalesToday: Double = 0.0,
    val selectedCurrency: AppCurrency = AppCurrency.USD,
    val exchangeRateUsdToKhr: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    val paymentQrUri: String = "",
    val paymentQrLabel: String = DEFAULT_QR_LABEL,
    val isProcessing: Boolean = false,
    val lastError: String? = null
)

/**
 * Focused MVVM ViewModel for the POS feature (`feature/pos`).
 *
 * Responsibilities:
 * - Atomic sales checkout (`processPosSale`) inside Room `withTransaction` with per-item
 *   discount persistence (`itemsJson`), live USD/KHR exchange rate, and inventory ledger updates.
 * - Order void/cancel (`voidSalesOrder`) guarding against double-restock on refunded orders.
 * - Full/partial item-level refunds (`processPosRefund`) capped to remaining returnable quantity
 *   using persisted net line prices.
 * - Parked/held carts (`parkCart`, `deleteParkedCart`, `clearAllParkedCarts`).
 * - Unpaid tab settlement (`settleUnpaidTab`).
 * - Reactive `totalSalesToday` (net of `refundedAmountUsd`), currency/rate prefs, and Payment QR config.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PosViewModel(
    private val database: AppDatabase,
    private val sessionStore: AppSessionStore,
    private val paymentQrStore: PosPaymentQrStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main,
    defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val onLowStockAlert: ((productName: String, sku: String, remainingQty: Int, reorderLevel: Int) -> Unit)? = null
) : ViewModel() {

    private val _activeOwnerId = MutableStateFlow("")
    val activeOwnerId: StateFlow<String> = _activeOwnerId.asStateFlow()

    fun bindOwner(ownerId: String) {
        if (_activeOwnerId.value != ownerId) {
            _activeOwnerId.value = ownerId
        }
    }

    private val _selectedCurrency = MutableStateFlow(AppCurrency.USD)
    val selectedCurrency: StateFlow<AppCurrency> = _selectedCurrency.asStateFlow()

    private val _exchangeRateUsdToKhr = MutableStateFlow(CurrencyFormatter.DEFAULT_EXCHANGE_RATE)
    val exchangeRateUsdToKhr: StateFlow<Double> = _exchangeRateUsdToKhr.asStateFlow()

    private val _paymentQrUri = MutableStateFlow(paymentQrStore.getPaymentQrUri())
    val paymentQrUri: StateFlow<String> = _paymentQrUri.asStateFlow()

    private val _paymentQrLabel = MutableStateFlow(paymentQrStore.getPaymentQrLabel())
    val paymentQrLabel: StateFlow<String> = _paymentQrLabel.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    private val _lastError = MutableStateFlow<String?>(null)

    val allSalesOrders: StateFlow<List<SalesOrderEntity>> = _activeOwnerId
        .flatMapLatest { id ->
            if (id.isBlank()) flowOf(emptyList())
            else database.salesOrderDao().getOrdersForOwner(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unpaidSalesOrders: StateFlow<List<SalesOrderEntity>> = _activeOwnerId
        .flatMapLatest { id ->
            if (id.isBlank()) flowOf(emptyList())
            else database.salesOrderDao().getUnpaidOrdersForOwner(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unpaidSalesOrdersCount: StateFlow<Int> = _activeOwnerId
        .flatMapLatest { id ->
            if (id.isBlank()) flowOf(0)
            else database.salesOrderDao().getUnpaidOrdersCountForOwner(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val parkedCarts: StateFlow<List<ParkedCartEntity>> = _activeOwnerId
        .flatMapLatest { id ->
            if (id.isBlank()) flowOf(emptyList())
            else database.parkedCartDao().getParkedCartsForOwner(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val parkedCartsCount: StateFlow<Int> = _activeOwnerId
        .flatMapLatest { id ->
            if (id.isBlank()) flowOf(0)
            else database.parkedCartDao().getParkedCartsCountForOwner(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val settingsFlow = combine(
        _selectedCurrency,
        _exchangeRateUsdToKhr,
        _paymentQrUri,
        _paymentQrLabel
    ) { currency, rate, qrUri, qrLabel ->
        PosSettingsSnapshot(currency, rate, qrUri, qrLabel)
    }

    private val transientFlow = combine(
        _isProcessing,
        _lastError
    ) { processing, error ->
        processing to error
    }

    val uiState: StateFlow<PosUiState> = combine(
        allSalesOrders,
        unpaidSalesOrders,
        parkedCarts,
        settingsFlow,
        transientFlow
    ) { allOrders, unpaid, parked, settings, (processing, error) ->
        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val salesTodayNet = allOrders
            .filter { it.createdAt >= todayStart && it.paymentStatus != PosPaymentStatus.CANCELLED }
            .sumOf { (it.totalAmountUsd - it.refundedAmountUsd).coerceAtLeast(0.0) }

        PosUiState(
            allOrders = allOrders,
            unpaidOrders = unpaid,
            unpaidOrdersCount = unpaid.size,
            parkedCarts = parked,
            parkedCartsCount = parked.size,
            totalSalesToday = salesTodayNet,
            selectedCurrency = settings.currency,
            exchangeRateUsdToKhr = settings.exchangeRate,
            paymentQrUri = settings.qrUri,
            paymentQrLabel = settings.qrLabel,
            isProcessing = processing,
            lastError = error
        )
    }
        .flowOn(defaultDispatcher)
        .distinctUntilChanged()
        .catch { e ->
            logError("Error combining PosUiState", e)
            emit(PosUiState(lastError = e.message))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PosUiState())

    init {
        viewModelScope.launch(ioDispatcher) {
            sessionStore.selectedCurrency.collect { code ->
                _selectedCurrency.value = if (code.equals("KHR", ignoreCase = true)) {
                    AppCurrency.KHR
                } else {
                    AppCurrency.USD
                }
            }
        }
        viewModelScope.launch(ioDispatcher) {
            sessionStore.exchangeRateUsdToKhr.collect { rate ->
                if (rate.isFinite() && rate > 0.0) {
                    _exchangeRateUsdToKhr.value = rate
                }
            }
        }
    }

    fun clearError() {
        _lastError.value = null
    }

    fun setSelectedCurrency(currency: AppCurrency) {
        _selectedCurrency.value = currency
        viewModelScope.launch(ioDispatcher) {
            sessionStore.setSelectedCurrency(currency.name)
        }
    }

    fun setExchangeRate(rateUsdToKhr: Double) {
        if (!rateUsdToKhr.isFinite() || rateUsdToKhr <= 0.0) return
        _exchangeRateUsdToKhr.value = rateUsdToKhr
        viewModelScope.launch(ioDispatcher) {
            sessionStore.setExchangeRateUsdToKhr(rateUsdToKhr)
        }
    }

    fun setPaymentQr(imageUri: String, label: String) {
        val cleanUri = imageUri.trim()
        val cleanLabel = label.trim().ifBlank { DEFAULT_QR_LABEL }
        _paymentQrUri.value = cleanUri
        _paymentQrLabel.value = cleanLabel
        paymentQrStore.setPaymentQr(cleanUri, cleanLabel)
    }

    fun processPosSale(
        items: List<Pair<ProductEntity, Int>>,
        paymentMethod: PosPaymentMethod,
        customerName: String,
        customerPhone: String = "",
        dueDate: Long? = null,
        note: String = "",
        subtotalUsd: Double = items.sumOf { it.first.sellingPrice * it.second },
        discountType: String = "NONE",
        discountValue: Double = 0.0,
        discountAmountUsd: Double = 0.0,
        taxRate: Double = 0.0,
        taxAmountUsd: Double = 0.0,
        splitDetails: String = "",
        itemDiscounts: Map<String, Double> = emptyMap(),
        onError: (String) -> Unit = {},
        onSuccess: (SalesOrderEntity) -> Unit = {}
    ) {
        viewModelScope.launch(ioDispatcher) {
            if (items.isEmpty()) {
                fail("Cannot checkout with an empty cart", onError)
                return@launch
            }
            val invalidItem = items.firstOrNull { it.second <= 0 }
            if (invalidItem != null) {
                fail("Invalid quantity (${invalidItem.second}) for ${invalidItem.first.name}", onError)
                return@launch
            }
            val safeSubtotalUsd = subtotalUsd.takeIf { it.isFinite() && it >= 0.0 } ?: run {
                fail("Invalid subtotal amount", onError)
                return@launch
            }
            if (!discountAmountUsd.isFinite() || discountAmountUsd < 0.0 || discountAmountUsd > safeSubtotalUsd + 0.01) {
                fail("Discount amount is out of bounds", onError)
                return@launch
            }
            if (!taxRate.isFinite() || taxRate < 0.0 || !taxAmountUsd.isFinite() || taxAmountUsd < 0.0) {
                fail("Invalid tax values", onError)
                return@launch
            }

            _isProcessing.value = true
            _lastError.value = null

            val clampedDiscountUsd = discountAmountUsd.coerceIn(0.0, safeSubtotalUsd)
            val totalUsd = (safeSubtotalUsd - clampedDiscountUsd + taxAmountUsd).coerceAtLeast(0.0)
            val exchangeRate = _exchangeRateUsdToKhr.value.takeIf { it.isFinite() && it > 0.0 }
                ?: CurrencyFormatter.DEFAULT_EXCHANGE_RATE
            val totalKhr = CurrencyFormatter.toKhr(totalUsd, exchangeRate)
            val itemCount = items.sumOf { it.second }
            val itemsSummary = items.joinToString(", ") { "${it.second}x ${it.first.name}" }
            val datePart = POS_INVOICE_DATE_FORMAT.get()?.format(Date()) ?: "0000"
            val randomSuffix = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
            val invoiceNo = "INV-$datePart-$randomSuffix"

            val jsonArray = JSONArray()
            for ((prod, qty) in items) {
                val grossLineTotal = (prod.sellingPrice * qty).coerceAtLeast(0.0)
                val lineDiscountUsd = (itemDiscounts[prod.id] ?: 0.0)
                    .takeIf { it.isFinite() }?.coerceIn(0.0, grossLineTotal) ?: 0.0
                val netLineTotalUsd = (grossLineTotal - lineDiscountUsd).coerceAtLeast(0.0)
                val netUnitPrice = if (qty > 0) netLineTotalUsd / qty else prod.sellingPrice
                jsonArray.put(
                    JSONObject().apply {
                        put("productId", prod.id)
                        put("sku", prod.sku)
                        put("name", prod.name)
                        put("quantity", qty)
                        put("unitPrice", prod.sellingPrice)
                        put("lineDiscountUsd", lineDiscountUsd)
                        put("netUnitPrice", netUnitPrice)
                        put("netLineTotalUsd", netLineTotalUsd)
                    }
                )
            }

            val isPayLater = paymentMethod == PosPaymentMethod.PAY_LATER || paymentMethod == PosPaymentMethod.COD
            val now = System.currentTimeMillis()
            val order = SalesOrderEntity(
                invoiceNumber = invoiceNo,
                customerName = if (isPayLater) {
                    customerName.ifBlank { "Customer (COD Tab)" }
                } else {
                    customerName.ifBlank { "Walk-in Customer" }
                },
                customerPhone = customerPhone,
                totalAmountUsd = totalUsd,
                totalAmountKhr = totalKhr,
                paidAmountUsd = if (isPayLater) 0.0 else totalUsd,
                remainingAmountUsd = if (isPayLater) totalUsd else 0.0,
                paymentStatus = if (isPayLater) PosPaymentStatus.UNPAID else PosPaymentStatus.PAID,
                paymentMethod = paymentMethod,
                dueDate = dueDate,
                note = note,
                itemsSummary = itemsSummary,
                itemsJson = jsonArray.toString(),
                itemCount = itemCount,
                subtotalUsd = safeSubtotalUsd,
                discountType = discountType,
                discountValue = discountValue,
                discountAmountUsd = clampedDiscountUsd,
                taxRate = taxRate,
                taxAmountUsd = taxAmountUsd,
                splitDetails = splitDetails,
                createdAt = now,
                settledAt = if (isPayLater) null else now,
                ownerId = _activeOwnerId.value
            )

            val lowStockAlerts = mutableListOf<Triple<String, String, Pair<Int, Int>>>()
            try {
                val saleOwnerId = order.ownerId.ifBlank { _activeOwnerId.value }
                database.withTransaction {
                    database.salesOrderDao().insertOrder(order)
                    for ((prod, qty) in items) {
                        val prodScopeOwner = prod.ownerId.ifBlank { saleOwnerId }
                        val current = database.productDao().getProductById(prod.id)
                            ?: (if (prodScopeOwner.isNotBlank()) {
                                database.productDao().getProductBySkuForOwner(prod.sku, prodScopeOwner)
                            } else {
                                database.productDao().getProductBySku(prod.sku)
                            })
                            ?: throw IllegalStateException("Product '${prod.name}' no longer exists")
                        val newQty = (current.quantity - qty).coerceAtLeast(0)
                        val actualDelta = newQty - current.quantity
                        database.productDao().updateProduct(
                            current.copy(quantity = newQty, updatedAt = now)
                        )
                        database.stockTransactionDao().insertTransaction(
                            StockTransactionEntity(
                                productId = current.id,
                                sku = current.sku,
                                productName = current.name,
                                transactionType = if (isPayLater) "POS_SALE_PAY_LATER" else "POS_SALE",
                                quantityDelta = actualDelta,
                                previousQuantity = current.quantity,
                                newQuantity = newQty,
                                note = "POS ${order.invoiceNumber} (${order.paymentMethod})",
                                ownerId = current.ownerId.ifBlank { saleOwnerId }
                            )
                        )
                        if (actualDelta < 0 && current.quantity > current.reorderLevel && newQty <= current.reorderLevel) {
                            lowStockAlerts.add(Triple(current.name, current.sku, newQty to current.reorderLevel))
                        }
                    }
                }
                val alertCallback = onLowStockAlert
                if (alertCallback != null && lowStockAlerts.isNotEmpty()) {
                    lowStockAlerts.forEach { (name, sku, qtyAndThreshold) ->
                        alertCallback(name, sku, qtyAndThreshold.first, qtyAndThreshold.second)
                    }
                }
                _isProcessing.value = false
                withContext(mainDispatcher) { onSuccess(order) }
            } catch (e: Exception) {
                logError("Failed to process POS sale transaction", e)
                _isProcessing.value = false
                fail(e.message ?: "Failed to save POS sale", onError)
            }
        }
    }

    fun voidSalesOrder(
        orderId: String,
        reason: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch(ioDispatcher) {
            _isProcessing.value = true
            _lastError.value = null
            try {
                val voided = database.withTransaction {
                    val order = database.salesOrderDao().getOrderById(orderId) ?: return@withTransaction false
                    if (order.paymentStatus == PosPaymentStatus.CANCELLED ||
                        order.paymentStatus == PosPaymentStatus.REFUNDED ||
                        order.paymentStatus == PosPaymentStatus.PARTIALLY_REFUNDED
                    ) {
                        return@withTransaction false
                    }

                    val now = System.currentTimeMillis()
                    database.salesOrderDao().updateOrder(
                        order.copy(
                            paymentStatus = PosPaymentStatus.CANCELLED,
                            cancelReason = reason,
                            cancelledAt = now
                        )
                    )

                    if (order.itemsJson.isNotBlank()) {
                        val scopeOwnerId = order.ownerId.ifBlank { _activeOwnerId.value }
                        val jsonArray = JSONArray(order.itemsJson)
                        for (i in 0 until jsonArray.length()) {
                            val itemObj = jsonArray.getJSONObject(i)
                            val prodId = itemObj.optString("productId")
                            val sku = itemObj.optString("sku")
                            val qty = itemObj.optInt("quantity", 0)
                            if (qty > 0) {
                                val product = (if (prodId.isNotBlank()) database.productDao().getProductById(prodId) else null)
                                    ?: (if (sku.isNotBlank()) {
                                        if (scopeOwnerId.isNotBlank()) {
                                            database.productDao().getProductBySkuForOwner(sku, scopeOwnerId)
                                        } else {
                                            database.productDao().getProductBySku(sku)
                                        }
                                    } else null)
                                if (product != null) {
                                    val restoredQty = product.quantity + qty
                                    database.productDao().updateProduct(
                                        product.copy(quantity = restoredQty, updatedAt = now)
                                    )
                                    database.stockTransactionDao().insertTransaction(
                                        StockTransactionEntity(
                                            productId = product.id,
                                            sku = product.sku,
                                            productName = product.name,
                                            transactionType = "POS_VOID_RESTOCK",
                                            quantityDelta = qty,
                                            previousQuantity = product.quantity,
                                            newQuantity = restoredQty,
                                            note = "Restock: Void sale ${order.invoiceNumber} ($reason)",
                                            ownerId = product.ownerId.ifBlank { scopeOwnerId }
                                        )
                                    )
                                }
                            }
                        }
                    }
                    true
                }
                _isProcessing.value = false
                if (voided) {
                    withContext(mainDispatcher) { onComplete() }
                }
            } catch (e: Exception) {
                logError("Failed to void sales order $orderId", e)
                _isProcessing.value = false
                _lastError.value = e.message ?: "Failed to void sales order"
            }
        }
    }

    fun processPosRefund(
        orderId: String,
        returnedItems: List<SalesOrderLineItem>,
        issueType: String,
        conditionAnswer: String,
        reason: String,
        restockItems: Boolean,
        refundMethod: String,
        proofImageUri: String,
        onComplete: (SalesOrderEntity) -> Unit = {}
    ) {
        viewModelScope.launch(ioDispatcher) {
            _isProcessing.value = true
            _lastError.value = null
            try {
                val updatedOrder = database.withTransaction {
                    val order = database.salesOrderDao().getOrderById(orderId) ?: return@withTransaction null
                    if (order.paymentStatus == PosPaymentStatus.CANCELLED ||
                        order.paymentStatus == PosPaymentStatus.REFUNDED
                    ) {
                        return@withTransaction null
                    }
                    val positiveInputs = returnedItems.filter { it.quantity > 0 }
                    if (positiveInputs.isEmpty()) return@withTransaction null

                    val allLineItems = parseSalesOrderLineItems(order)
                    val purchasedByKey = mutableMapOf<String, Int>()
                    allLineItems.forEach { line ->
                        val key = line.productId.ifBlank { line.name }
                        purchasedByKey[key] = (purchasedByKey[key] ?: 0) + line.quantity
                    }

                    // Parse persisted net unit prices for per-item discounted orders.
                    val netUnitPriceByKey = mutableMapOf<String, Double>()
                    if (order.itemsJson.isNotBlank()) {
                        runCatching {
                            val arr = JSONArray(order.itemsJson)
                            for (i in 0 until arr.length()) {
                                val obj = arr.getJSONObject(i)
                                val key = obj.optString("productId").ifBlank { obj.optString("name") }
                                if (key.isNotBlank()) {
                                    val qty = obj.optInt("quantity", 0)
                                    val netUnit = when {
                                        obj.has("netUnitPrice") && !obj.isNull("netUnitPrice") ->
                                            obj.optDouble("netUnitPrice", -1.0)
                                        obj.has("netLineTotalUsd") && qty > 0 ->
                                            obj.optDouble("netLineTotalUsd", -1.0) / qty
                                        obj.has("lineDiscountUsd") && qty > 0 -> {
                                            val gross = obj.optDouble("unitPrice", 0.0) * qty
                                            val disc = obj.optDouble("lineDiscountUsd", 0.0).coerceIn(0.0, gross)
                                            (gross - disc) / qty
                                        }
                                        else -> -1.0
                                    }
                                    if (netUnit >= 0.0 && netUnit.isFinite()) {
                                        netUnitPriceByKey[key] = netUnit
                                    }
                                }
                            }
                        }
                    }

                    val existingReturnedMap = parseReturnedQuantitiesMap(order.returnedItemsJson)
                    val newReturnedMap = existingReturnedMap.toMutableMap()

                    val validReturns = mutableListOf<SalesOrderLineItem>()
                    for (item in positiveInputs) {
                        val key = item.productId.ifBlank { item.name }
                        val purchased = purchasedByKey[key] ?: item.quantity
                        val alreadyReturned = newReturnedMap[key] ?: 0
                        val remainingReturnable = (purchased - alreadyReturned).coerceAtLeast(0)
                        val cappedQty = item.quantity.coerceAtMost(remainingReturnable)
                        if (cappedQty > 0) {
                            newReturnedMap[key] = alreadyReturned + cappedQty
                            val effectiveUnitPrice = netUnitPriceByKey[key] ?: item.unitPriceUsd
                            validReturns.add(item.copy(quantity = cappedQty, unitPriceUsd = effectiveUnitPrice))
                        }
                    }
                    if (validReturns.isEmpty()) return@withTransaction null

                    val totalPurchasedQty = allLineItems.sumOf { it.quantity }.coerceAtLeast(order.itemCount.coerceAtLeast(1))
                    val totalReturnedQty = allLineItems.sumOf { line ->
                        val key = line.productId.ifBlank { line.name }
                        (newReturnedMap[key] ?: 0).coerceAtMost(line.quantity)
                    }
                    val isFullReturn = totalReturnedQty >= totalPurchasedQty

                    val rawReturnedNetSubtotalUsd = validReturns.sumOf { it.lineTotalUsd }
                    val effectiveNetBase = allLineItems.sumOf { line ->
                        val key = line.productId.ifBlank { line.name }
                        (netUnitPriceByKey[key] ?: line.unitPriceUsd) * line.quantity
                    }.takeIf { it > 0.0 }
                        ?: order.subtotalUsd.takeIf { it > 0.0 }
                        ?: order.totalAmountUsd.coerceAtLeast(0.01)
                    val ratioToGrandTotal = (order.totalAmountUsd / effectiveNetBase).coerceAtLeast(0.0)
                    val computedRefundUsd = rawReturnedNetSubtotalUsd * ratioToGrandTotal

                    val maxRefundablePaid = (order.paidAmountUsd - order.refundedAmountUsd).coerceAtLeast(0.0)
                    val actualRefundUsd = when (order.paymentStatus) {
                        PosPaymentStatus.PAID, PosPaymentStatus.PARTIALLY_REFUNDED -> {
                            if (isFullReturn) maxRefundablePaid else computedRefundUsd.coerceIn(0.0, maxRefundablePaid)
                        }
                        PosPaymentStatus.PARTIAL -> {
                            if (isFullReturn) maxRefundablePaid
                            else (computedRefundUsd - order.remainingAmountUsd).coerceAtLeast(0.0).coerceAtMost(maxRefundablePaid)
                        }
                        else -> 0.0
                    }

                    val mergedArr = JSONArray()
                    if (order.returnedItemsJson.isNotBlank()) {
                        runCatching {
                            val oldArr = JSONArray(order.returnedItemsJson)
                            for (i in 0 until oldArr.length()) mergedArr.put(oldArr.getJSONObject(i))
                        }
                    }
                    validReturns.forEach { item ->
                        mergedArr.put(
                            JSONObject().apply {
                                put("productId", item.productId)
                                put("sku", item.sku)
                                put("name", item.name)
                                put("quantity", item.quantity)
                                put("unitPrice", item.unitPriceUsd)
                                put("issueType", issueType)
                                put("restocked", restockItems)
                            }
                        )
                    }

                    val updatedRefundedTotal = order.refundedAmountUsd + actualRefundUsd
                    val updatedRemainingUsd = if (order.paymentStatus == PosPaymentStatus.UNPAID ||
                        order.paymentStatus == PosPaymentStatus.PARTIAL
                    ) {
                        if (isFullReturn) 0.0 else (order.remainingAmountUsd - computedRefundUsd).coerceAtLeast(0.0)
                    } else {
                        order.remainingAmountUsd
                    }

                    val newStatus = when {
                        isFullReturn && order.paymentStatus == PosPaymentStatus.UNPAID && order.paidAmountUsd <= 0.0 ->
                            PosPaymentStatus.CANCELLED
                        isFullReturn && order.paymentStatus == PosPaymentStatus.PARTIAL ->
                            PosPaymentStatus.REFUNDED
                        isFullReturn || (maxRefundablePaid > 0.0 && updatedRefundedTotal >= order.paidAmountUsd - 0.005) ->
                            PosPaymentStatus.REFUNDED
                        else -> PosPaymentStatus.PARTIALLY_REFUNDED
                    }

                    val now = System.currentTimeMillis()
                    val nextOrder = order.copy(
                        paymentStatus = newStatus,
                        refundedAmountUsd = updatedRefundedTotal,
                        remainingAmountUsd = updatedRemainingUsd,
                        refundIssueType = issueType,
                        refundConditionAnswer = conditionAnswer,
                        refundReason = reason,
                        refundRestockAction = if (restockItems) "RESTOCK" else "DAMAGED",
                        refundMethod = refundMethod,
                        refundProofImageUri = proofImageUri.ifBlank { order.refundProofImageUri },
                        returnedItemsJson = mergedArr.toString(),
                        refundedAt = now,
                        cancelReason = if (newStatus == PosPaymentStatus.CANCELLED) "$issueType: $reason" else order.cancelReason,
                        cancelledAt = if (newStatus == PosPaymentStatus.CANCELLED) now else order.cancelledAt
                    )
                    database.salesOrderDao().updateOrder(nextOrder)

                    val scopeOwnerId = order.ownerId.ifBlank { _activeOwnerId.value }
                    var productsByName: Map<String, ProductEntity>? = null
                    for (ret in validReturns) {
                        val product = (if (ret.productId.isNotBlank()) database.productDao().getProductById(ret.productId) else null)
                            ?: (if (ret.sku.isNotBlank()) {
                                if (scopeOwnerId.isNotBlank()) {
                                    database.productDao().getProductBySkuForOwner(ret.sku, scopeOwnerId)
                                } else {
                                    database.productDao().getProductBySku(ret.sku)
                                }
                            } else null)
                            ?: run {
                                if (productsByName == null) {
                                    val scopedProducts = if (scopeOwnerId.isNotBlank()) {
                                        database.productDao().getProductsForOwner(scopeOwnerId).first()
                                    } else {
                                        database.productDao().getAllProducts().first()
                                    }
                                    productsByName = scopedProducts.associateBy { it.name.lowercase(Locale.ROOT) }
                                }
                                productsByName?.get(ret.name.lowercase(Locale.ROOT))
                            }

                        if (product != null) {
                            val txOwnerId = product.ownerId.ifBlank { scopeOwnerId }
                            if (restockItems) {
                                val restoredQty = product.quantity + ret.quantity
                                database.productDao().updateProduct(
                                    product.copy(quantity = restoredQty, updatedAt = now)
                                )
                                database.stockTransactionDao().insertTransaction(
                                    StockTransactionEntity(
                                        productId = product.id,
                                        sku = product.sku,
                                        productName = product.name,
                                        transactionType = "POS_RETURN_RESTOCK",
                                        quantityDelta = ret.quantity,
                                        previousQuantity = product.quantity,
                                        newQuantity = restoredQty,
                                        note = "Return restock (${order.invoiceNumber}): $issueType - $reason",
                                        ownerId = txOwnerId
                                    )
                                )
                            } else {
                                database.stockTransactionDao().insertTransaction(
                                    StockTransactionEntity(
                                        productId = product.id,
                                        sku = product.sku,
                                        productName = product.name,
                                        transactionType = "POS_RETURN_DAMAGED",
                                        quantityDelta = 0,
                                        previousQuantity = product.quantity,
                                        newQuantity = product.quantity,
                                        note = "Return write-off (${order.invoiceNumber}, ${ret.quantity}x): $issueType ($conditionAnswer) - $reason",
                                        ownerId = txOwnerId
                                    )
                                )
                            }
                        }
                    }

                    nextOrder
                }
                _isProcessing.value = false
                if (updatedOrder != null) {
                    withContext(mainDispatcher) { onComplete(updatedOrder) }
                }
            } catch (e: Exception) {
                logError("Failed to process POS refund for $orderId", e)
                _isProcessing.value = false
                _lastError.value = e.message ?: "Failed to process refund"
            }
        }
    }

    fun parkCart(
        label: String,
        note: String,
        cart: Map<String, Int>,
        products: List<ProductEntity>,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch(ioDispatcher) {
            val productsById = products.associateBy { it.id }
            val jsonArray = JSONArray()
            var totalAmount = 0.0
            var totalCount = 0
            cart.forEach { (prodId, qty) ->
                val product = productsById[prodId]
                if (product != null && qty > 0) {
                    jsonArray.put(
                        JSONObject().apply {
                            put("productId", product.id)
                            put("sku", product.sku)
                            put("name", product.name)
                            put("quantity", qty)
                            put("unitPrice", product.sellingPrice)
                        }
                    )
                    totalAmount += product.sellingPrice * qty
                    totalCount += qty
                }
            }
            if (totalCount <= 0) return@launch

            val parkedCart = ParkedCartEntity(
                label = label.ifBlank { "Parked Order #${System.currentTimeMillis() % 1000}" },
                note = note,
                itemsJson = jsonArray.toString(),
                totalAmountUsd = totalAmount,
                itemCount = totalCount,
                ownerId = _activeOwnerId.value
            )
            database.parkedCartDao().insertParkedCart(parkedCart)
            withContext(mainDispatcher) { onComplete() }
        }
    }

    fun deleteParkedCart(id: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch(ioDispatcher) {
            database.parkedCartDao().deleteParkedCartById(id)
            withContext(mainDispatcher) { onComplete() }
        }
    }

    fun clearAllParkedCarts(onComplete: () -> Unit = {}) {
        viewModelScope.launch(ioDispatcher) {
            val uid = _activeOwnerId.value
            if (uid.isNotBlank()) {
                database.parkedCartDao().clearParkedCartsForOwner(uid)
            } else {
                database.parkedCartDao().clearAllParkedCarts()
            }
            withContext(mainDispatcher) { onComplete() }
        }
    }

    fun settleUnpaidTab(
        orderId: String,
        paymentMethod: PosPaymentMethod = PosPaymentMethod.CASH,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch(ioDispatcher) {
            val settled = database.withTransaction {
                val order = database.salesOrderDao().getOrderById(orderId) ?: return@withTransaction false
                if (order.paymentStatus == PosPaymentStatus.PAID ||
                    order.paymentStatus == PosPaymentStatus.CANCELLED ||
                    order.paymentStatus == PosPaymentStatus.REFUNDED
                ) {
                    return@withTransaction false
                }
                database.salesOrderDao().updateOrder(
                    order.copy(
                        paidAmountUsd = order.totalAmountUsd,
                        remainingAmountUsd = 0.0,
                        paymentStatus = PosPaymentStatus.PAID,
                        paymentMethod = paymentMethod,
                        settledAt = System.currentTimeMillis()
                    )
                )
                true
            }
            if (settled) {
                withContext(mainDispatcher) { onComplete() }
            }
        }
    }

    private suspend fun fail(message: String, onError: (String) -> Unit) {
        logWarn(message)
        _lastError.value = message
        withContext(mainDispatcher) { onError(message) }
    }

    private fun logWarn(msg: String) {
        runCatching { Log.w(TAG, msg) }
    }

    private fun logError(msg: String, t: Throwable) {
        runCatching { Log.e(TAG, msg, t) }
    }

    private data class PosSettingsSnapshot(
        val currency: AppCurrency,
        val exchangeRate: Double,
        val qrUri: String,
        val qrLabel: String
    )
}

/**
 * Factory creating [PosViewModel] backed by the singleton Room [AppDatabase],
 * [SessionStore], and [SharedPrefsPaymentQrStore].
 */
class PosViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PosViewModel::class.java)) {
            val db = AppDatabase.getDatabase(application)
            val sessionStore = SessionStore(application)
            val qrStore = SharedPrefsPaymentQrStore(application)
            return PosViewModel(
                database = db,
                sessionStore = sessionStore,
                paymentQrStore = qrStore,
                onLowStockAlert = { productName, sku, remainingQty, reorderLevel ->
                    StockNotificationHelper.notifyLowStock(
                        context = application,
                        productName = productName,
                        sku = sku,
                        remainingQty = remainingQty,
                        reorderLevel = reorderLevel
                    )
                }
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
