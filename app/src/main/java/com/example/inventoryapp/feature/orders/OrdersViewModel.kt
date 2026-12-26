package com.example.inventoryapp.feature.orders

import android.app.Application
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventoryapp.data.local.AppDatabase
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderItemEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderStatus
import com.example.inventoryapp.data.local.entity.SupplierEntity
import com.example.inventoryapp.data.local.entity.SupplierPaymentMethod
import com.example.inventoryapp.data.repository.OrderRepository
import com.example.inventoryapp.data.repository.OrderWithItems
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Immutable UI state snapshot for purchase order tracking, lifecycle actions, and detail inspection.
 */
data class OrdersUiState(
    val orders: List<PurchaseOrderEntity> = emptyList(),
    val selectedOrder: OrderWithItems? = null,
    val pendingCount: Int = 0,
    val confirmedCount: Int = 0,
    val transitCount: Int = 0,
    val receivedCount: Int = 0,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null
)

private data class OrderActionState(
    val selectedOrder: OrderWithItems?,
    val isSubmitting: Boolean,
    val errorMessage: String?,
    val actionMessage: String?
)

/**
 * Focused MVVM ViewModel encapsulating purchase order creation, state transitions
 * (`PENDING -> CONFIRMED -> DELIVERED -> RECEIVED`, `CANCELLED`, `REJECTED`),
 * payment settlement, detail loading, and middleman/supplier scoped queries.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OrdersViewModel(
    private val orderRepository: OrderRepository
) : ViewModel() {

    private val _activeMiddlemanId = MutableStateFlow("")
    private val _selectedOrder = MutableStateFlow<OrderWithItems?>(null)
    private val _isSubmitting = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _actionMessage = MutableStateFlow<String?>(null)

    fun bindMiddleman(middlemanId: String) {
        if (_activeMiddlemanId.value != middlemanId) {
            _activeMiddlemanId.value = middlemanId
            _selectedOrder.value = null
        }
    }

    private val scopedOrdersFlow: Flow<List<PurchaseOrderEntity>> = _activeMiddlemanId
        .flatMapLatest { id ->
            if (id.isBlank()) orderRepository.allOrders else orderRepository.getOrdersForMiddleman(id)
        }

    private val actionStateFlow: Flow<OrderActionState> = combine(
        _selectedOrder,
        _isSubmitting,
        _errorMessage,
        _actionMessage
    ) { selected, submitting, err, msg ->
        OrderActionState(selected, submitting, err, msg)
    }

    val allOrders: StateFlow<List<PurchaseOrderEntity>> = orderRepository.allOrders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val uiState: StateFlow<OrdersUiState> = combine(
        scopedOrdersFlow,
        actionStateFlow
    ) { orders, action ->
        OrdersUiState(
            orders = orders,
            selectedOrder = action.selectedOrder,
            pendingCount = orders.count { it.status == PurchaseOrderStatus.PENDING },
            confirmedCount = orders.count { it.status == PurchaseOrderStatus.CONFIRMED },
            transitCount = orders.count { it.status == PurchaseOrderStatus.DELIVERED },
            receivedCount = orders.count { it.status == PurchaseOrderStatus.RECEIVED },
            isSubmitting = action.isSubmitting,
            errorMessage = action.errorMessage,
            actionMessage = action.actionMessage
        )
    }.distinctUntilChanged()
        .catch { e ->
            logError("Error in OrdersUiState flow", e)
            emit(OrdersUiState(errorMessage = e.message))
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = OrdersUiState()
        )

    fun observeOrdersForSupplierUser(userId: String): Flow<List<PurchaseOrderEntity>> =
        orderRepository.getOrdersForSupplierUser(userId)

    fun observeOrdersForMiddleman(middlemanId: String): Flow<List<PurchaseOrderEntity>> =
        orderRepository.getOrdersForMiddleman(middlemanId)

    fun observeOrder(orderId: String): Flow<PurchaseOrderEntity?> =
        orderRepository.observeOrder(orderId)

    fun observeOrderItems(orderId: String): Flow<List<PurchaseOrderItemEntity>> =
        orderRepository.observeOrderItems(orderId)

    fun clearMessages() {
        _errorMessage.value = null
        _actionMessage.value = null
    }

    fun clearSelectedOrder() {
        _selectedOrder.value = null
    }

    suspend fun getOrderWithItems(orderId: String): OrderWithItems? =
        orderRepository.getOrderWithItems(orderId)

    fun loadOrderDetails(orderId: String, onLoaded: (OrderWithItems?) -> Unit = {}) {
        viewModelScope.launch {
            val details = orderRepository.getOrderWithItems(orderId)
            _selectedOrder.value = details
            withContext(Dispatchers.Main) { onLoaded(details) }
        }
    }

    fun createOrder(
        supplier: SupplierEntity,
        title: String,
        picSender: String,
        items: List<PurchaseOrderItemEntity>,
        ownerNote: String = "",
        estArrival: String = "",
        paymentMethod: SupplierPaymentMethod = SupplierPaymentMethod.COD,
        isPaidUpfront: Boolean = false,
        middlemanId: String? = null,
        supplierUserId: String? = supplier.id.takeIf { it.isNotBlank() && it != "supplier_unassigned" },
        carrierName: String = "",
        onComplete: (Result<PurchaseOrderEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _errorMessage.value = null
            val result = orderRepository.createOrder(
                supplierId = supplier.id,
                supplierName = supplier.name,
                title = title,
                picSender = picSender,
                items = items,
                ownerNote = ownerNote,
                estArrival = estArrival,
                paymentMethod = paymentMethod,
                isPaidUpfront = isPaidUpfront,
                middlemanId = middlemanId,
                supplierUserId = supplierUserId,
                carrierName = carrierName
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = { order -> _actionMessage.value = "Created ${order.orderNumber}" },
                onFailure = { err -> _errorMessage.value = err.message ?: "Failed to create order" }
            )
            withContext(Dispatchers.Main) { onComplete(result) }
        }
    }

    fun confirmOrder(orderId: String, note: String? = null, onResult: (Result<Unit>) -> Unit = {}) {
        runOrderTransition("Order confirmed", "Failed to confirm order", onResult) {
            orderRepository.confirmOrder(orderId, note)
        }
    }

    fun rejectOrder(orderId: String, reason: String, onResult: (Result<Unit>) -> Unit = {}) {
        runOrderTransition("Order rejected", "Failed to reject order", onResult) {
            orderRepository.rejectOrder(orderId, reason)
        }
    }

    fun markDelivered(
        orderId: String,
        trackingNumber: String? = null,
        carrier: String? = null,
        estArrival: String? = null,
        totalWeight: String? = null,
        supplierNote: String? = null,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        runOrderTransition("Order dispatched", "Failed to mark order delivered", onResult) {
            orderRepository.markDelivered(orderId, trackingNumber, carrier, estArrival, totalWeight, supplierNote)
        }
    }

    fun receiveOrder(
        orderId: String,
        markPaymentPaidOnReceive: Boolean = false,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        runOrderTransition("Order received into stock", "Failed to receive order", onResult) {
            orderRepository.receiveOrder(orderId, markPaymentPaidOnReceive)
        }
    }

    fun paySupplierOrder(
        orderId: String,
        paymentMethod: SupplierPaymentMethod = SupplierPaymentMethod.COD,
        onResult: (Result<PurchaseOrderEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _errorMessage.value = null
            val result = orderRepository.paySupplierOrder(orderId, paymentMethod)
            _isSubmitting.value = false
            result.fold(
                onSuccess = { _actionMessage.value = "Payment recorded" },
                onFailure = { err -> _errorMessage.value = err.message ?: "Failed to record payment" }
            )
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    fun cancelOrder(orderId: String, onResult: (Result<Unit>) -> Unit = {}) {
        runOrderTransition("Order cancelled", "Failed to cancel order", onResult) {
            orderRepository.cancelOrder(orderId)
        }
    }

    fun updateOrderDetails(
        orderId: String,
        title: String,
        totalQuantity: Int,
        totalAmount: Double,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        runOrderTransition("Order updated", "Failed to update order", onResult) {
            orderRepository.updateOrderDetails(orderId, title, totalQuantity, totalAmount)
        }
    }

    fun deleteOrder(orderId: String, onResult: (Result<Unit>) -> Unit = {}) {
        runOrderTransition("Order deleted", "Failed to delete order", onResult) {
            orderRepository.deleteOrder(orderId).also { res ->
                if (res.isSuccess && _selectedOrder.value?.order?.id == orderId) {
                    _selectedOrder.value = null
                }
            }
        }
    }

    private fun runOrderTransition(
        successMsg: String,
        fallbackError: String,
        onResult: (Result<Unit>) -> Unit,
        block: suspend () -> Result<Unit>
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _errorMessage.value = null
            val result = block()
            _isSubmitting.value = false
            result.fold(
                onSuccess = { _actionMessage.value = successMsg },
                onFailure = { err -> _errorMessage.value = err.message ?: fallbackError }
            )
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    private fun logError(message: String, error: Throwable) {
        try {
            Log.e("OrdersViewModel", message, error)
        } catch (_: RuntimeException) {
            // Safe on JVM unit tests
        }
    }
}

/**
 * Factory creating [OrdersViewModel] backed by the singleton [AppDatabase].
 */
class OrdersViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(OrdersViewModel::class.java)) {
            val db = AppDatabase.getDatabase(application)
            val orderRepo = OrderRepository(
                database = db,
                orderDao = db.purchaseOrderDao(),
                productDao = db.productDao(),
                transactionDao = db.stockTransactionDao()
            )
            return OrdersViewModel(orderRepo) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
