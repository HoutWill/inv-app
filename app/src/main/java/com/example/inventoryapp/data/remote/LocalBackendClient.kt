package com.example.inventoryapp.data.remote

import android.content.Context
import com.example.inventoryapp.data.local.entity.ParkedCartEntity
import com.example.inventoryapp.data.local.entity.PartnerConnectionEntity
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderItemEntity
import com.example.inventoryapp.data.local.entity.SalesOrderEntity
import com.example.inventoryapp.data.local.entity.StockTransactionEntity
import com.example.inventoryapp.data.local.entity.SupplierEntity
import com.example.inventoryapp.data.local.entity.SupplierIssueEntity
import com.example.inventoryapp.data.local.entity.UserEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class BackendHealthResult(
    val isConnected: Boolean,
    val message: String
)

data class BackendSyncResult(
    val isSuccess: Boolean,
    val message: String,
    val syncedCount: Int = 0,
    val failedCount: Int = 0,
    val skippedCount: Int = 0,
    val errors: List<String> = emptyList()
)

/**
 * Lightweight zero-dependency HTTP client for the local FastAPI + SQLite backend (`backend/`).
 * Uses HttpURLConnection + org.json so no extra Gradle dependencies are required.
 */
object LocalBackendClient {

    private const val PREFS_NAME = "nawano_settings"
    private const val KEY_BASE_URL = "backend_base_url"
    private const val KEY_TOKEN = "backend_jwt_token"
    private const val MAX_INLINE_ERRORS = 3

    // Android Emulator routes 10.0.2.2 -> host PC localhost:8000.
    // On a physical phone, change this in Settings to http://<PC_LAN_IP>:8000
    const val DEFAULT_BASE_URL = "http://10.0.2.2:8000"

    @Volatile
    private var cachedToken: String? = null

    private val ISO_FORMAT = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
    }

    fun getBaseUrl(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        cachedToken = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }
        return (prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL)
            .trim()
            .trimEnd('/')
            .ifBlank { DEFAULT_BASE_URL }
    }

    fun setBaseUrl(context: Context, rawUrl: String): String {
        val clean = rawUrl.trim().trimEnd('/').ifBlank { DEFAULT_BASE_URL }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BASE_URL, clean)
            .apply()
        return clean
    }

    fun getToken(context: Context): String? {
        val token = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TOKEN, null)
            ?.takeIf { it.isNotBlank() }
        cachedToken = token
        return token
    }

    fun saveToken(context: Context, token: String?) {
        val normalized = token?.trim()?.takeIf { it.isNotBlank() }
        cachedToken = normalized
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .apply {
                if (normalized == null) remove(KEY_TOKEN) else putString(KEY_TOKEN, normalized)
            }
            .commit()
    }

    private fun resolveToken(token: String?, context: Context?): String? = when {
        token != null -> token.trim().takeIf { it.isNotBlank() }
        context != null -> getToken(context)
        else -> cachedToken
    }

    suspend fun checkHealth(
        baseUrl: String,
        token: String? = null,
        context: Context? = null
    ): BackendHealthResult = withContext(Dispatchers.IO) {
        try {
            val clean = baseUrl.trim().trimEnd('/')
            val resolvedToken = resolveToken(token, context)
            val (code, body) = request("GET", "$clean/health", null, token = resolvedToken, timeoutMs = 4000)
            if (code in 200..299) {
                val json = runCatching { JSONObject(body) }.getOrNull()
                val db = json?.optString("database", "sqlite") ?: "sqlite"
                BackendHealthResult(true, "Connected ($db)")
            } else {
                BackendHealthResult(false, "HTTP $code")
            }
        } catch (e: Exception) {
            BackendHealthResult(false, e.message ?: "Server unreachable")
        }
    }

    /**
     * Pushes local Room records to the local FastAPI SQLite DB in strict FK dependency order:
     * suppliers -> users -> partner_connections -> products -> purchase_orders ->
     * purchase_order_items -> stock_transactions -> supplier_issues -> sales_orders -> parked_carts.
     * Safe to run repeatedly (PATCH first, POST only on 404).
     */
    suspend fun pushLocalData(
        baseUrl: String,
        currentUser: UserEntity?,
        suppliers: List<SupplierEntity>,
        products: List<ProductEntity>,
        orders: List<PurchaseOrderEntity>,
        purchaseOrderItems: List<PurchaseOrderItemEntity> = emptyList(),
        partnerConnections: List<PartnerConnectionEntity> = emptyList(),
        supplierIssues: List<SupplierIssueEntity> = emptyList(),
        stockTransactions: List<StockTransactionEntity> = emptyList(),
        salesOrders: List<SalesOrderEntity> = emptyList(),
        parkedCarts: List<ParkedCartEntity> = emptyList(),
        token: String? = null,
        context: Context? = null
    ): BackendSyncResult = withContext(Dispatchers.IO) {
        val clean = baseUrl.trim().trimEnd('/')
        val resolvedToken = resolveToken(token, context)
        val health = checkHealth(clean, token = resolvedToken)
        if (!health.isConnected) {
            return@withContext BackendSyncResult(false, "Offline: ${health.message}")
        }

        var syncedCount = 0
        var failedCount = 0
        var skippedCount = 0
        val errorCounts = linkedMapOf<String, Int>()

        fun recordResult(label: String, result: UpsertResult) {
            when (result) {
                UpsertResult.Success -> syncedCount++
                UpsertResult.Skipped -> skippedCount++
                is UpsertResult.Failure -> {
                    failedCount++
                    val key = "$label: HTTP ${result.code}"
                    errorCounts[key] = (errorCounts[key] ?: 0) + 1
                }
            }
        }

        fun formatErrors(): List<String> = errorCounts.entries.map { (key, count) ->
            if (count > 1) "$key (x$count)" else key
        }

        try {
            // 1. Suppliers
            val validSupplierIds = mutableSetOf<String>()
            suppliers.forEach { sup ->
                val payload = JSONObject().apply {
                    put("id", sup.id)
                    put("name", sup.name)
                    put("contact_name", sup.contactName)
                    put("phone", sup.phone)
                    put("email", sup.email)
                    put("address", sup.address)
                    put("note", sup.note)
                    put("is_active", sup.isActive)
                }
                val res = upsert("$clean/api/v1/suppliers", sup.id, payload, resolvedToken)
                if (res == UpsertResult.Success) validSupplierIds.add(sup.id)
                recordResult("supplier", res)
            }

            // 2. Current User (never push placeholder "local-sync" password_hash)
            if (currentUser != null) {
                val patchPayload = JSONObject().apply {
                    put("id", currentUser.id)
                    put("full_name", currentUser.fullName)
                    put("email", currentUser.email)
                    put("role", currentUser.role.name)
                    put("phone_number", currentUser.phoneNumber)
                    put("unique_code", currentUser.uniqueCode)
                    if (!currentUser.supplierId.isNullOrBlank() && currentUser.supplierId in validSupplierIds) {
                        put("supplier_id", currentUser.supplierId)
                    }
                }
                val realHash = currentUser.passwordHash.trim()
                val canCreate = realHash.isNotEmpty() && realHash != "local-sync"
                val postPayload = if (canCreate) {
                    JSONObject(patchPayload.toString()).apply {
                        put("password_hash", realHash)
                    }
                } else {
                    null
                }
                val res = upsert(
                    collectionUrl = "$clean/api/v1/users",
                    id = currentUser.id,
                    patchPayload = patchPayload,
                    postPayload = postPayload,
                    token = resolvedToken
                )
                recordResult("user", res)
            }

            // 3. Partner Connections (depends on users)
            partnerConnections.forEach { pc ->
                val payload = JSONObject().apply {
                    put("id", pc.id)
                    put("requester_id", pc.requesterId)
                    put("receiver_id", pc.receiverId)
                    put("requester_role", pc.requesterRole.name)
                    put("receiver_role", pc.receiverRole.name)
                    put("status", pc.status.name)
                    put("request_note", pc.requestNote)
                }
                recordResult(
                    "partner_connection",
                    upsert("$clean/api/v1/partner-connections", pc.id, payload, resolvedToken)
                )
            }

            // 4. Products (depends on suppliers)
            val validProductIds = mutableSetOf<String>()
            products.forEach { p ->
                val payload = JSONObject().apply {
                    put("id", p.id)
                    put("sku", p.sku)
                    put("name", p.name)
                    put("category", p.category)
                    put("subcategory", p.subcategory)
                    put("brand", p.brand)
                    put("cost_price", formatDecimal(p.costPrice))
                    put("selling_price", formatDecimal(p.sellingPrice))
                    put("quantity", p.quantity.coerceAtLeast(0))
                    put("unit", p.unit)
                    put("reorder_level", p.reorderLevel.coerceAtLeast(0))
                    put("location", p.location)
                    if (!p.imageUri.isNullOrBlank()) put("image_uri", p.imageUri)
                    p.expirationDate?.let { put("expiration_date", toIso(it)) }
                    if (!p.supplierId.isNullOrBlank() && p.supplierId in validSupplierIds) {
                        put("supplier_id", p.supplierId)
                    }
                    put("reorder_qty", p.reorderQty.coerceAtLeast(0))
                    if (p.ownerId.isNotBlank()) put("owner_id", p.ownerId)
                }
                val res = upsert("$clean/api/v1/products", p.id, payload, resolvedToken)
                if (res == UpsertResult.Success) validProductIds.add(p.id)
                recordResult("product", res)
            }

            // 5. Purchase Orders (depends on suppliers)
            val validOrderIds = mutableSetOf<String>()
            orders.forEach { po ->
                if (po.supplierId !in validSupplierIds) {
                    skippedCount++
                    return@forEach
                }
                val payload = JSONObject().apply {
                    put("id", po.id)
                    put("order_number", po.orderNumber)
                    put("supplier_id", po.supplierId)
                    put("supplier_name", po.supplierName)
                    put("status", po.status.name)
                    put("total_amount", formatDecimal(po.totalAmount))
                    put("total_quantity", po.totalQuantity.coerceAtLeast(0))
                    put("title", po.title)
                    put("movement_type", po.movementType)
                    put("pic_sender", po.picSender)
                    put("carrier_name", po.carrierName)
                    if (!po.middlemanId.isNullOrBlank()) put("middleman_id", po.middlemanId)
                    if (!po.supplierUserId.isNullOrBlank()) put("supplier_user_id", po.supplierUserId)
                    put("tracking_number", po.trackingNumber)
                    put("owner_note", po.ownerNote)
                    put("supplier_note", po.supplierNote)
                    put("est_arrival", po.estArrival)
                    put("total_weight", po.totalWeight)
                    put("payment_method", po.paymentMethod.name)
                    put("payment_status", po.paymentStatus.name)
                    po.paidAt?.let { put("paid_at", toIso(it)) }
                    po.confirmedAt?.let { put("confirmed_at", toIso(it)) }
                    po.deliveredAt?.let { put("delivered_at", toIso(it)) }
                    po.receivedAt?.let { put("received_at", toIso(it)) }
                    po.cancelledAt?.let { put("cancelled_at", toIso(it)) }
                }
                val res = upsert("$clean/api/v1/purchase-orders", po.id, payload, resolvedToken)
                if (res == UpsertResult.Success) validOrderIds.add(po.id)
                recordResult("purchase_order", res)
            }

            // 6. Purchase Order Items (depends on purchase_orders & optional products)
            purchaseOrderItems.forEach { item ->
                if (item.orderId !in validOrderIds) {
                    skippedCount++
                    return@forEach
                }
                val payload = JSONObject().apply {
                    put("id", item.id)
                    put("order_id", item.orderId)
                    if (!item.productId.isNullOrBlank() && item.productId in validProductIds) {
                        put("product_id", item.productId)
                    }
                    put("sku", item.sku)
                    put("product_name", item.productName)
                    put("quantity", item.quantity.coerceAtLeast(0))
                    put("unit_cost", formatDecimal(item.unitCost))
                }
                recordResult(
                    "purchase_order_item",
                    upsert("$clean/api/v1/purchase-order-items", item.id, payload, resolvedToken)
                )
            }

            // 7. Stock Transactions (depends on products & optional purchase_orders)
            stockTransactions.forEach { tx ->
                if (tx.productId !in validProductIds) {
                    skippedCount++
                    return@forEach
                }
                val payload = JSONObject().apply {
                    put("id", tx.id)
                    put("product_id", tx.productId)
                    put("sku", tx.sku)
                    put("product_name", tx.productName)
                    put("transaction_type", tx.transactionType)
                    put("quantity_delta", tx.quantityDelta)
                    put("previous_quantity", tx.previousQuantity.coerceAtLeast(0))
                    put("new_quantity", tx.newQuantity.coerceAtLeast(0))
                    put("timestamp", toIso(tx.timestamp))
                    tx.note?.let { put("note", it) }
                    if (!tx.orderId.isNullOrBlank() && tx.orderId in validOrderIds) {
                        put("order_id", tx.orderId)
                    }
                    tx.unitCost?.let { put("unit_cost", formatDecimal(it)) }
                    if (tx.ownerId.isNotBlank()) put("owner_id", tx.ownerId)
                }
                recordResult(
                    "stock_transaction",
                    upsert("$clean/api/v1/stock-transactions", tx.id, payload, resolvedToken)
                )
            }

            // 8. Supplier Issues (depends on suppliers & optional purchase_orders)
            supplierIssues.forEach { issue ->
                if (issue.supplierId !in validSupplierIds) {
                    skippedCount++
                    return@forEach
                }
                val payload = JSONObject().apply {
                    put("id", issue.id)
                    put("issue_code", issue.issueCode)
                    if (!issue.orderId.isNullOrBlank() && issue.orderId in validOrderIds) {
                        put("order_id", issue.orderId)
                    }
                    put("order_number", issue.orderNumber)
                    put("supplier_id", issue.supplierId)
                    put("supplier_name", issue.supplierName)
                    put("middleman_id", issue.middlemanId)
                    put("middleman_name", issue.middlemanName)
                    put("middleman_code", issue.middlemanCode)
                    put("issue_type", issue.issueType)
                    put("severity", issue.severity.name)
                    put("affected_item_name", issue.affectedItemName)
                    put("affected_quantity", issue.affectedQuantity.coerceAtLeast(0))
                    put("description", issue.description)
                    if (issue.proofImageUri.isNotBlank()) put("proof_image_uri", issue.proofImageUri)
                    put("status", issue.status.name)
                    put("supplier_response", issue.supplierResponse)
                    issue.resolvedAt?.let { put("resolved_at", toIso(it)) }
                }
                recordResult(
                    "supplier_issue",
                    upsert("$clean/api/v1/supplier-issues", issue.id, payload, resolvedToken)
                )
            }

            // 9. Sales Orders
            salesOrders.forEach { so ->
                val payload = JSONObject().apply {
                    put("id", so.id)
                    put("invoice_number", so.invoiceNumber)
                    put("customer_name", so.customerName)
                    put("customer_phone", so.customerPhone)
                    put("total_amount_usd", formatDecimal(so.totalAmountUsd))
                    put("total_amount_khr", so.totalAmountKhr.coerceAtLeast(0L))
                    put("paid_amount_usd", formatDecimal(so.paidAmountUsd))
                    put("remaining_amount_usd", formatDecimal(so.remainingAmountUsd))
                    put("payment_status", so.paymentStatus.name)
                    put("payment_method", so.paymentMethod.name)
                    so.dueDate?.let { put("due_date", toIso(it)) }
                    put("note", so.note)
                    put("items_summary", so.itemsSummary)
                    parseJsonOrNull(so.itemsJson)?.let { put("items_json", it) }
                    put("item_count", so.itemCount.coerceAtLeast(0))
                    put("subtotal_usd", formatDecimal(so.subtotalUsd))
                    put("discount_type", so.discountType)
                    put("discount_value", formatDecimal(so.discountValue))
                    put("discount_amount_usd", formatDecimal(so.discountAmountUsd))
                    put("tax_rate", String.format(Locale.US, "%.4f", so.taxRate.coerceAtLeast(0.0)))
                    put("tax_amount_usd", formatDecimal(so.taxAmountUsd))
                    parseJsonOrNull(so.splitDetails)?.let { put("split_details", it) }
                    put("cancel_reason", so.cancelReason)
                    so.cancelledAt?.let { put("cancelled_at", toIso(it)) }
                    put("refunded_amount_usd", formatDecimal(so.refundedAmountUsd))
                    put("refund_issue_type", so.refundIssueType)
                    put("refund_condition_answer", so.refundConditionAnswer)
                    put("refund_reason", so.refundReason)
                    put("refund_restock_action", so.refundRestockAction)
                    put("refund_method", so.refundMethod)
                    if (so.refundProofImageUri.isNotBlank()) put("refund_proof_image_uri", so.refundProofImageUri)
                    parseJsonOrNull(so.returnedItemsJson)?.let { put("returned_items_json", it) }
                    so.refundedAt?.let { put("refunded_at", toIso(it)) }
                    so.settledAt?.let { put("settled_at", toIso(it)) }
                    if (so.ownerId.isNotBlank()) put("owner_id", so.ownerId)
                }
                recordResult(
                    "sales_order",
                    upsert("$clean/api/v1/sales-orders", so.id, payload, resolvedToken)
                )
            }

            // 10. Parked Carts
            parkedCarts.forEach { cart ->
                val payload = JSONObject().apply {
                    put("id", cart.id)
                    put("label", cart.label)
                    put("note", cart.note)
                    parseJsonOrNull(cart.itemsJson)?.let { put("items_json", it) }
                    put("total_amount_usd", formatDecimal(cart.totalAmountUsd))
                    put("item_count", cart.itemCount.coerceAtLeast(0))
                    if (cart.ownerId.isNotBlank()) put("owner_id", cart.ownerId)
                }
                recordResult(
                    "parked_cart",
                    upsert("$clean/api/v1/parked-carts", cart.id, payload, resolvedToken)
                )
            }

            val skippedSuffix = if (skippedCount > 0) ", skipped $skippedCount" else ""
            if (failedCount == 0) {
                BackendSyncResult(
                    isSuccess = true,
                    message = "Synced $syncedCount record(s)$skippedSuffix to SQLite backend",
                    syncedCount = syncedCount,
                    failedCount = 0,
                    skippedCount = skippedCount
                )
            } else {
                val allErrors = formatErrors()
                val shown = allErrors.take(MAX_INLINE_ERRORS)
                val extra = allErrors.size - shown.size
                val summary = if (extra > 0) {
                    "${shown.joinToString(", ")}, +$extra more"
                } else {
                    shown.joinToString(", ")
                }
                val detail = if (summary.isNotEmpty()) " ($summary)" else ""
                BackendSyncResult(
                    isSuccess = false,
                    message = "Synced $syncedCount, failed $failedCount$skippedSuffix$detail",
                    syncedCount = syncedCount,
                    failedCount = failedCount,
                    skippedCount = skippedCount,
                    errors = allErrors
                )
            }
        } catch (e: Exception) {
            val allErrors = formatErrors() + listOfNotNull(e.message?.takeIf { it.isNotBlank() })
            BackendSyncResult(
                isSuccess = false,
                message = "Sync error after $syncedCount synced: ${e.message ?: "Unknown"}",
                syncedCount = syncedCount,
                failedCount = failedCount + 1,
                skippedCount = skippedCount,
                errors = allErrors
            )
        }
    }

    private sealed class UpsertResult {
        data object Success : UpsertResult()
        data object Skipped : UpsertResult()
        data class Failure(val code: Int, val body: String) : UpsertResult()
    }

    private fun upsert(
        collectionUrl: String,
        id: String,
        payload: JSONObject,
        token: String?
    ): UpsertResult = upsert(collectionUrl, id, payload, payload, token)

    private fun upsert(
        collectionUrl: String,
        id: String,
        patchPayload: JSONObject,
        postPayload: JSONObject?,
        token: String?
    ): UpsertResult {
        val (patchCode, patchBody) = request("PATCH", "$collectionUrl/$id", patchPayload.toString(), token = token)
        if (patchCode in 200..299) return UpsertResult.Success
        // Only fall back to POST when the record does not exist yet (404).
        if (patchCode != HttpURLConnection.HTTP_NOT_FOUND) {
            return UpsertResult.Failure(patchCode, patchBody)
        }
        if (postPayload == null) {
            return UpsertResult.Skipped
        }
        val (postCode, postBody) = request("POST", collectionUrl, postPayload.toString(), token = token)
        return if (postCode in 200..299) {
            UpsertResult.Success
        } else {
            UpsertResult.Failure(postCode, postBody)
        }
    }

    private fun request(
        method: String,
        urlString: String,
        jsonBody: String?,
        token: String?,
        timeoutMs: Int = 6000
    ): Pair<Int, String> {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("Accept", "application/json")
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
            if (jsonBody != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
        }
        return try {
            if (jsonBody != null) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(jsonBody)
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            code to body
        } finally {
            conn.disconnect()
        }
    }

    private fun formatDecimal(value: Double): String =
        String.format(Locale.US, "%.2f", value.coerceAtLeast(0.0))

    private fun parseJsonOrNull(raw: String): Any? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return runCatching {
            when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> JSONObject(trimmed)
                else -> trimmed
            }
        }.getOrNull()
    }

    private fun toIso(epochMs: Long): String =
        ISO_FORMAT.get()?.format(Date(epochMs)) ?: ""
}
