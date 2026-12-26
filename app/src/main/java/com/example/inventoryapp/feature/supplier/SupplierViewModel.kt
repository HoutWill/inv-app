package com.example.inventoryapp.feature.supplier

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventoryapp.data.local.AppDatabase
import com.example.inventoryapp.data.local.entity.PartnerConnectionWithUser
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderStatus
import com.example.inventoryapp.data.local.entity.SupplierIssueEntity
import com.example.inventoryapp.data.local.entity.SupplierIssueStatus
import com.example.inventoryapp.data.repository.InventoryRepository
import com.example.inventoryapp.data.repository.OrderRepository
import com.example.inventoryapp.data.repository.OrderWithItems
import com.example.inventoryapp.data.repository.PartnerConnectionRepository
import com.example.inventoryapp.data.repository.SupplierIssueRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Immutable UI state snapshot for the Supplier Portal feature.
 */
data class SupplierUiState(
    val activeSupplierId: String = "",
    val orders: List<PurchaseOrderEntity> = emptyList(),
    val issues: List<SupplierIssueEntity> = emptyList(),
    val openIssuesCount: Int = 0,
    val pendingOrdersCount: Int = 0,
    val confirmedOrdersCount: Int = 0,
    val inTransitOrdersCount: Int = 0,
    val completedOrdersCount: Int = 0,
    val totalOrderValue: Double = 0.0,
    val catalogProducts: List<ProductEntity> = emptyList(),
    val incomingPartnerRequests: List<PartnerConnectionWithUser> = emptyList(),
    val activeConnections: List<PartnerConnectionWithUser> = emptyList(),
    val pendingPartnerCount: Int = 0,
    val selectedOrderDetails: OrderWithItems? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

private data class SupplierMetaState(
    val selectedOrderDetails: OrderWithItems? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Focused MVVM ViewModel for the Supplier Portal.
 *
 * Responsibilities:
 * - Scopes purchase orders, issue reports, and open-issue counts to the active supplier user.
 * - Handles PO lifecycle mutations (confirm, reject, dispatch/mark delivered) via [OrderRepository].
 * - Handles supplier issue status updates via [SupplierIssueRepository].
 * - Handles wholesale catalog CRUD and logged stock adjustments via [InventoryRepository].
 * - Exposes partner request management via [PartnerConnectionRepository].
 *
 * Constructor-injected with repositories so it is directly JVM-unit-testable without an Android Context.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SupplierViewModel(
    private val orderRepository: OrderRepository,
    private val supplierIssueRepository: SupplierIssueRepository,
    private val inventoryRepository: InventoryRepository,
    private val partnerConnectionRepository: PartnerConnectionRepository
) : ViewModel() {

    private val _activeSupplierId = MutableStateFlow("")
    private val _meta = MutableStateFlow(SupplierMetaState())

    val activeSupplierId: StateFlow<String> = _activeSupplierId.asStateFlow()

    val orders: StateFlow<List<PurchaseOrderEntity>> = _activeSupplierId
        .flatMapLatest { id ->
            if (id.isBlank()) flowOf(emptyList()) else orderRepository.getOrdersForSupplierUser(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val issues: StateFlow<List<SupplierIssueEntity>> = _activeSupplierId
        .flatMapLatest { id ->
            if (id.isBlank()) flowOf(emptyList()) else supplierIssueRepository.observeIssuesForSupplier(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val openIssuesCount: StateFlow<Int> = issues
        .map { list ->
            list.count {
                it.status == SupplierIssueStatus.OPEN ||
                    it.status == SupplierIssueStatus.ACKNOWLEDGED ||
                    it.status == SupplierIssueStatus.REPLACEMENT_SENT
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val catalogProducts: StateFlow<List<ProductEntity>> = _activeSupplierId
        .flatMapLatest { id ->
            if (id.isBlank()) {
                flowOf(emptyList())
            } else {
                inventoryRepository.allProducts.map { list ->
                    list.filter { it.supplierId == id }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val incomingPartnerRequests: StateFlow<List<PartnerConnectionWithUser>> = _activeSupplierId
        .flatMapLatest { id ->
            if (id.isBlank()) flowOf(emptyList()) else partnerConnectionRepository.observeIncomingRequests(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeConnections: StateFlow<List<PartnerConnectionWithUser>> = _activeSupplierId
        .flatMapLatest { id ->
            if (id.isBlank()) flowOf(emptyList()) else partnerConnectionRepository.observeActiveConnections(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingPartnerCount: StateFlow<Int> = _activeSupplierId
        .flatMapLatest { id ->
            if (id.isBlank()) flowOf(0) else partnerConnectionRepository.observePendingIncomingCount(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val partnerSnapshotFlow: Flow<Triple<List<PartnerConnectionWithUser>, List<PartnerConnectionWithUser>, Int>> =
        combine(incomingPartnerRequests, activeConnections, pendingPartnerCount) { incoming, active, count ->
            Triple(incoming, active, count)
        }

    val uiState: StateFlow<SupplierUiState> = combine(
        _activeSupplierId,
        orders,
        issues,
        catalogProducts,
        combine(partnerSnapshotFlow, _meta) { partners, meta -> partners to meta }
    ) { supplierId, orderList, issueList, products, (partners, meta) ->
        SupplierUiState(
            activeSupplierId = supplierId,
            orders = orderList,
            issues = issueList,
            openIssuesCount = issueList.count {
                it.status == SupplierIssueStatus.OPEN ||
                    it.status == SupplierIssueStatus.ACKNOWLEDGED ||
                    it.status == SupplierIssueStatus.REPLACEMENT_SENT
            },
            pendingOrdersCount = orderList.count { it.status == PurchaseOrderStatus.PENDING },
            confirmedOrdersCount = orderList.count { it.status == PurchaseOrderStatus.CONFIRMED },
            inTransitOrdersCount = orderList.count { it.status == PurchaseOrderStatus.DELIVERED },
            completedOrdersCount = orderList.count { it.status == PurchaseOrderStatus.RECEIVED },
            totalOrderValue = orderList.sumOf { it.totalAmount },
            catalogProducts = products,
            incomingPartnerRequests = partners.first,
            activeConnections = partners.second,
            pendingPartnerCount = partners.third,
            selectedOrderDetails = meta.selectedOrderDetails,
            isLoading = meta.isLoading,
            errorMessage = meta.errorMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SupplierUiState())

    /**
     * Binds all scoped flows to the logged-in supplier user ID.
     */
    fun bindSupplier(supplierId: String) {
        if (_activeSupplierId.value != supplierId) {
            _activeSupplierId.value = supplierId
            _meta.value = _meta.value.copy(selectedOrderDetails = null, errorMessage = null)
        }
    }

    fun observeOrdersForSupplier(supplierId: String): Flow<List<PurchaseOrderEntity>> =
        orderRepository.getOrdersForSupplierUser(supplierId)

    fun observeIssuesForSupplier(supplierId: String): Flow<List<SupplierIssueEntity>> =
        supplierIssueRepository.observeIssuesForSupplier(supplierId)

    suspend fun loadOrderDetails(orderId: String): OrderWithItems? =
        orderRepository.getOrderWithItems(orderId)

    fun selectOrderDetails(orderId: String) {
        viewModelScope.launch {
            _meta.value = _meta.value.copy(isLoading = true, errorMessage = null)
            val details = orderRepository.getOrderWithItems(orderId)
            _meta.value = _meta.value.copy(selectedOrderDetails = details, isLoading = false)
        }
    }

    fun clearSelectedOrderDetails() {
        _meta.value = _meta.value.copy(selectedOrderDetails = null)
    }

    fun clearError() {
        _meta.value = _meta.value.copy(errorMessage = null)
    }

    // ---- Purchase Order Lifecycle ----

    fun confirmOrder(
        orderId: String,
        note: String? = null,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = orderRepository.confirmOrder(orderId, note)
            if (result.isFailure) {
                _meta.value = _meta.value.copy(errorMessage = result.exceptionOrNull()?.message ?: "Failed to confirm order")
            }
            onResult(result)
        }
    }

    fun rejectOrder(
        orderId: String,
        reason: String,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = orderRepository.rejectOrder(orderId, reason)
            if (result.isFailure) {
                _meta.value = _meta.value.copy(errorMessage = result.exceptionOrNull()?.message ?: "Failed to reject order")
            }
            onResult(result)
        }
    }

    fun dispatchOrder(
        orderId: String,
        trackingNumber: String? = null,
        carrier: String? = null,
        estArrival: String? = null,
        totalWeight: String? = null,
        supplierNote: String? = null,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = orderRepository.markDelivered(
                orderId = orderId,
                trackingNumber = trackingNumber,
                carrier = carrier,
                estArrival = estArrival,
                totalWeight = totalWeight,
                supplierNote = supplierNote
            )
            if (result.isFailure) {
                _meta.value = _meta.value.copy(errorMessage = result.exceptionOrNull()?.message ?: "Failed to dispatch order")
            }
            onResult(result)
        }
    }

    // ---- Supplier Issues ----

    fun updateIssueStatus(
        issueId: String,
        newStatus: SupplierIssueStatus,
        supplierResponse: String,
        onResult: (Result<SupplierIssueEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = supplierIssueRepository.updateIssueStatus(issueId, newStatus, supplierResponse)
            if (result.isFailure) {
                _meta.value = _meta.value.copy(errorMessage = result.exceptionOrNull()?.message ?: "Failed to update issue status")
            }
            onResult(result)
        }
    }

    // ---- Wholesale Catalog CRUD & Logged Stock Adjustments ----

    fun addCatalogProduct(
        product: ProductEntity,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val activeId = _activeSupplierId.value
            val stamped = product.copy(
                supplierId = product.supplierId?.takeIf { it.isNotBlank() } ?: activeId.ifBlank { null },
                ownerId = product.ownerId.ifBlank { activeId }
            )
            val result = inventoryRepository.addProductResult(stamped)
            if (result.isSuccess) {
                onResult(true, null)
            } else {
                val msg = result.exceptionOrNull()?.message ?: "Failed to add catalog product"
                _meta.value = _meta.value.copy(errorMessage = msg)
                onResult(false, msg)
            }
        }
    }

    fun updateCatalogProduct(
        product: ProductEntity,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = inventoryRepository.updateProduct(product)
            if (!ok) {
                _meta.value = _meta.value.copy(errorMessage = "Failed to update catalog product")
            }
            onResult(ok)
        }
    }

    fun deleteCatalogProduct(
        product: ProductEntity,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = inventoryRepository.deleteProduct(product)
            if (!ok) {
                _meta.value = _meta.value.copy(errorMessage = "Failed to delete catalog product")
            }
            onResult(ok)
        }
    }

    /**
     * Adjusts catalog stock atomically and writes a `STOCK_IN` / `STOCK_OUT` ledger entry.
     */
    fun adjustCatalogStock(
        product: ProductEntity,
        delta: Int,
        note: String = "Supplier catalog adjustment",
        onResult: (Boolean) -> Unit = {}
    ) {
        if (delta == 0) {
            onResult(true)
            return
        }
        viewModelScope.launch {
            val type = if (delta > 0) "STOCK_IN" else "STOCK_OUT"
            val ok = inventoryRepository.updateStock(product, delta, type, note)
            if (!ok) {
                _meta.value = _meta.value.copy(errorMessage = "Failed to adjust stock for ${product.name}")
            }
            onResult(ok)
        }
    }

    // ---- Partner Requests ----

    fun acceptPartnerRequest(connectionId: String, onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = partnerConnectionRepository.acceptConnection(connectionId)
            if (result.isFailure) {
                _meta.value = _meta.value.copy(errorMessage = result.exceptionOrNull()?.message ?: "Failed to accept partner request")
            }
            onResult(result)
        }
    }

    fun declinePartnerRequest(connectionId: String, onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = partnerConnectionRepository.declineConnection(connectionId)
            if (result.isFailure) {
                _meta.value = _meta.value.copy(errorMessage = result.exceptionOrNull()?.message ?: "Failed to decline partner request")
            }
            onResult(result)
        }
    }

    fun disconnectPartner(connectionId: String, onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = partnerConnectionRepository.disconnectPartner(connectionId)
            if (result.isFailure) {
                _meta.value = _meta.value.copy(errorMessage = result.exceptionOrNull()?.message ?: "Failed to disconnect partner")
            }
            onResult(result)
        }
    }
}

/**
 * Factory creating a [SupplierViewModel] backed by the singleton Room [AppDatabase].
 */
class SupplierViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SupplierViewModel::class.java)) {
            val db = AppDatabase.getDatabase(application)
            val orderRepository = OrderRepository(
                database = db,
                orderDao = db.purchaseOrderDao(),
                productDao = db.productDao(),
                transactionDao = db.stockTransactionDao()
            )
            val supplierIssueRepository = SupplierIssueRepository(db.supplierIssueDao())
            val inventoryRepository = InventoryRepository(
                productDao = db.productDao(),
                transactionDao = db.stockTransactionDao(),
                database = db
            )
            val partnerConnectionRepository = PartnerConnectionRepository(
                partnerConnectionDao = db.partnerConnectionDao(),
                userDao = db.userDao(),
                supplierDao = db.supplierDao()
            )
            return SupplierViewModel(
                orderRepository = orderRepository,
                supplierIssueRepository = supplierIssueRepository,
                inventoryRepository = inventoryRepository,
                partnerConnectionRepository = partnerConnectionRepository
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
