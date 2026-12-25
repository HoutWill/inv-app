package com.example.inventoryapp.data.remote

import android.content.Context
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.SupplierEntity
import com.example.inventoryapp.data.local.entity.UserEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    val message: String
)

/**
 * Lightweight zero-dependency HTTP client for the local FastAPI + SQLite backend (`backend/`).
 * Uses HttpURLConnection + org.json so no extra Gradle dependencies are required.
 */
object LocalBackendClient {

    private const val PREFS_NAME = "nawano_settings"
    private const val KEY_BASE_URL = "backend_base_url"
    private const val KEY_TOKEN = "backend_jwt_token"

    // Android Emulator routes 10.0.2.2 -> host PC localhost:8000.
    // On a physical phone, change this in Settings to http://<PC_LAN_IP>:8000
    const val DEFAULT_BASE_URL = "http://10.0.2.2:8000"

    private val ISO_FORMAT = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
    }

    fun getBaseUrl(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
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

    fun getToken(context: Context): String? =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TOKEN, null)

    fun saveToken(context: Context, token: String?) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .apply {
                if (token.isNullOrBlank()) remove(KEY_TOKEN) else putString(KEY_TOKEN, token)
            }
            .apply()
    }

    suspend fun checkHealth(baseUrl: String): BackendHealthResult = withContext(Dispatchers.IO) {
        try {
            val clean = baseUrl.trim().trimEnd('/')
            val (code, body) = request("GET", "$clean/health", null, timeoutMs = 4000)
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
     * Pushes local Room records (suppliers, users, products, purchase orders) to the local FastAPI SQLite DB.
     * Safe to run repeatedly (upserts by ID).
     */
    suspend fun pushLocalData(
        baseUrl: String,
        currentUser: UserEntity?,
        suppliers: List<SupplierEntity>,
        products: List<ProductEntity>,
        orders: List<PurchaseOrderEntity>
    ): BackendSyncResult = withContext(Dispatchers.IO) {
        val clean = baseUrl.trim().trimEnd('/')
        val health = checkHealth(clean)
        if (!health.isConnected) {
            return@withContext BackendSyncResult(false, "Offline: ${health.message}")
        }

        var syncedCount = 0
        try {
            // 1. Suppliers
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
                if (upsert("$clean/api/v1/suppliers", sup.id, payload)) syncedCount++
            }

            // 2. Current User (optional)
            if (currentUser != null) {
                val payload = JSONObject().apply {
                    put("id", currentUser.id)
                    put("full_name", currentUser.fullName)
                    put("email", currentUser.email)
                    put("password_hash", currentUser.passwordHash.ifBlank { "local-sync" })
                    put("role", currentUser.role.name)
                    put("phone_number", currentUser.phoneNumber)
                    put("unique_code", currentUser.uniqueCode)
                    if (!currentUser.supplierId.isNullOrBlank()) put("supplier_id", currentUser.supplierId)
                }
                if (upsert("$clean/api/v1/users", currentUser.id, payload)) syncedCount++
            }

            // 3. Products
            products.forEach { p ->
                val payload = JSONObject().apply {
                    put("id", p.id)
                    put("sku", p.sku)
                    put("name", p.name)
                    put("category", p.category)
                    put("subcategory", p.subcategory)
                    put("brand", p.brand)
                    put("cost_price", String.format(Locale.US, "%.2f", p.costPrice))
                    put("selling_price", String.format(Locale.US, "%.2f", p.sellingPrice))
                    put("quantity", p.quantity)
                    put("unit", p.unit)
                    put("reorder_level", p.reorderLevel)
                    put("location", p.location)
                    if (!p.supplierId.isNullOrBlank()) put("supplier_id", p.supplierId)
                    put("reorder_qty", p.reorderQty)
                }
                if (upsert("$clean/api/v1/products", p.id, payload)) syncedCount++
            }

            // 4. Purchase Orders (skip ones whose supplier_id isn't in suppliers to satisfy FK)
            val validSupplierIds = suppliers.map { it.id }.toSet()
            orders.filter { it.supplierId in validSupplierIds }.forEach { po ->
                val payload = JSONObject().apply {
                    put("id", po.id)
                    put("order_number", po.orderNumber)
                    put("supplier_id", po.supplierId)
                    put("supplier_name", po.supplierName)
                    put("status", po.status.name)
                    put("total_amount", String.format(Locale.US, "%.2f", po.totalAmount))
                    put("total_quantity", po.totalQuantity)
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
                }
                if (upsert("$clean/api/v1/purchase-orders", po.id, payload)) syncedCount++
            }

            BackendSyncResult(true, "Synced $syncedCount record(s) to SQLite backend")
        } catch (e: Exception) {
            BackendSyncResult(false, "Sync error: ${e.message ?: "Unknown"}")
        }
    }

    private fun upsert(collectionUrl: String, id: String, payload: JSONObject): Boolean {
        val (patchCode, _) = request("PATCH", "$collectionUrl/$id", payload.toString())
        if (patchCode in 200..299) return true
        val (postCode, _) = request("POST", collectionUrl, payload.toString())
        return postCode in 200..299
    }

    private fun request(
        method: String,
        urlString: String,
        jsonBody: String?,
        timeoutMs: Int = 6000
    ): Pair<Int, String> {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("Accept", "application/json")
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

    private fun toIso(epochMs: Long): String =
        ISO_FORMAT.get()?.format(Date(epochMs)) ?: ""
}
