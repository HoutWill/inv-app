package com.example.inventoryapp.feature.inventory

import android.app.Application
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventoryapp.core.util.StockNotificationHelper
import com.example.inventoryapp.data.local.AppDatabase
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.data.local.entity.StockTransactionEntity
import com.example.inventoryapp.data.local.entity.SupplierEntity
import com.example.inventoryapp.data.remote.BarcodeLookupService
import com.example.inventoryapp.data.remote.OnlineProductData
import com.example.inventoryapp.data.repository.InventoryRepository
import com.example.inventoryapp.data.repository.SupplierRepository
import com.example.inventoryapp.feature.dashboard.CategoryHierarchy
import com.example.inventoryapp.feature.dashboard.ProductSortOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Immutable UI state snapshot for inventory catalog browsing, filtering, scanning, and stock health.
 */
data class InventoryCatalogUiState(
    val products: List<ProductEntity> = emptyList(),
    val filteredProducts: List<ProductEntity> = emptyList(),
    val transactions: List<StockTransactionEntity> = emptyList(),
    val suppliers: List<SupplierEntity> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    val selectedSubcategory: String = "All",
    val sortOption: ProductSortOption = ProductSortOption.NAME_ASC,
    val scannedSku: String? = null,
    val matchedProduct: ProductEntity? = null,
    val onlineProduct: OnlineProductData? = null,
    val isFetchingOnline: Boolean = false,
    val totalSkus: Int = 0,
    val totalItemsCount: Int = 0,
    val totalInventoryValue: Double = 0.0,
    val lowStockCount: Int = 0,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

private data class CatalogFilterParams(
    val query: String,
    val category: String,
    val subcategory: String,
    val sort: ProductSortOption,
    val scannedSku: String?
)

private data class CatalogLookupState(
    val onlineProduct: OnlineProductData?,
    val isFetching: Boolean,
    val errorMessage: String?
)

/**
 * Focused MVVM ViewModel managing the inventory catalog, product CRUD, atomic stock adjustments,
 * downward-crossing low-stock alerts, search/category/sort filtering, and online barcode lookup.
 *
 * Uses constructor-injected repositories and optional callbacks so it can be unit-tested on the JVM.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class InventoryCatalogViewModel(
    private val inventoryRepository: InventoryRepository,
    private val supplierRepository: SupplierRepository,
    private val barcodeLookup: suspend (String) -> OnlineProductData? = BarcodeLookupService::lookupBarcode,
    private val fetchProductById: (suspend (String) -> ProductEntity?)? = null,
    private val onLowStockAlert: ((product: ProductEntity, remainingQty: Int) -> Unit)? = null
) : ViewModel() {

    private val _activeOwnerId = MutableStateFlow("")
    val activeOwnerId: StateFlow<String> = _activeOwnerId.asStateFlow()

    fun bindOwner(ownerId: String) {
        if (_activeOwnerId.value != ownerId) {
            _activeOwnerId.value = ownerId
            _scannedSku.value = null
            _onlineProduct.value = null
            _searchQuery.value = ""
            _selectedCategory.value = "All"
            _selectedSubcategory.value = "All"
        }
    }

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _selectedSubcategory = MutableStateFlow("All")
    val selectedSubcategory: StateFlow<String> = _selectedSubcategory.asStateFlow()

    private val _sortOption = MutableStateFlow(ProductSortOption.NAME_ASC)
    val sortOption: StateFlow<ProductSortOption> = _sortOption.asStateFlow()

    private val _scannedSku = MutableStateFlow<String?>(null)
    val scannedSku: StateFlow<String?> = _scannedSku.asStateFlow()

    private val _onlineProduct = MutableStateFlow<OnlineProductData?>(null)
    val onlineProduct: StateFlow<OnlineProductData?> = _onlineProduct.asStateFlow()

    private val _isFetchingOnline = MutableStateFlow(false)
    val isFetchingOnline: StateFlow<Boolean> = _isFetchingOnline.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val scopedProductsFlow: Flow<List<ProductEntity>> = _activeOwnerId
        .flatMapLatest { id ->
            if (id.isBlank()) inventoryRepository.allProducts else inventoryRepository.getProductsForOwner(id)
        }

    private val scopedTransactionsFlow: Flow<List<StockTransactionEntity>> = _activeOwnerId
        .flatMapLatest { id ->
            if (id.isBlank()) inventoryRepository.allTransactions else inventoryRepository.getTransactionsForOwner(id)
        }

    private val scopedLowStockFlow: Flow<List<ProductEntity>> = _activeOwnerId
        .flatMapLatest { id ->
            if (id.isBlank()) inventoryRepository.lowStockProducts else inventoryRepository.getLowStockProductsForOwner(id)
        }

    val allProducts: StateFlow<List<ProductEntity>> = scopedProductsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lowStockProducts: StateFlow<List<ProductEntity>> = scopedLowStockFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val filterParamsFlow: Flow<CatalogFilterParams> = combine(
        _searchQuery,
        _selectedCategory,
        _selectedSubcategory,
        _sortOption,
        _scannedSku
    ) { query, category, subcategory, sort, scanSku ->
        CatalogFilterParams(query, category, subcategory, sort, scanSku)
    }

    private val lookupStateFlow: Flow<CatalogLookupState> = combine(
        _onlineProduct,
        _isFetchingOnline,
        _errorMessage
    ) { online, isFetching, err ->
        CatalogLookupState(online, isFetching, err)
    }

    val uiState: StateFlow<InventoryCatalogUiState> = combine(
        scopedProductsFlow,
        scopedTransactionsFlow,
        supplierRepository.allSuppliers,
        filterParamsFlow,
        lookupStateFlow
    ) { products, transactions, suppliers, filter, lookup ->
        val filtered = products.filter { item ->
            val matchesQuery = filter.query.isBlank() ||
                item.name.contains(filter.query, ignoreCase = true) ||
                item.sku.contains(filter.query, ignoreCase = true) ||
                item.category.contains(filter.query, ignoreCase = true) ||
                item.subcategory.contains(filter.query, ignoreCase = true) ||
                item.brand.contains(filter.query, ignoreCase = true)

            val matchesCategory = when (filter.category) {
                "All" -> true
                "Low Stock" -> item.quantity <= item.reorderLevel
                "Meat", "Meats" -> item.category.equals("Meat", ignoreCase = true) || item.category.equals("Meats", ignoreCase = true)
                "Other" -> item.category.equals("Other", ignoreCase = true) ||
                    item.category.isBlank() ||
                    !CategoryHierarchy.HIERARCHY.keys.any {
                        it != "Other" && (it.equals(item.category, ignoreCase = true) || (it == "Meat" && item.category.equals("Meats", ignoreCase = true)))
                    }
                else -> item.category.equals(filter.category, ignoreCase = true)
            }

            val matchesSubcategory = filter.subcategory == "All" ||
                filter.subcategory.isBlank() ||
                item.subcategory.equals(filter.subcategory, ignoreCase = true)

            matchesQuery && matchesCategory && matchesSubcategory
        }

        val sorted = when (filter.sort) {
            ProductSortOption.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
            ProductSortOption.STOCK_LOW_TO_HIGH -> filtered.sortedBy { it.quantity }
            ProductSortOption.STOCK_HIGH_TO_LOW -> filtered.sortedByDescending { it.quantity }
            ProductSortOption.PRICE_HIGH_TO_LOW -> filtered.sortedByDescending { it.sellingPrice }
        }

        val matched = filter.scannedSku?.let { rawSku ->
            val clean = rawSku.trim()
            val cleanNoZeros = clean.trimStart('0')
            sorted.find { it.sku.trim().equals(clean, ignoreCase = true) }
                ?: products.find { it.sku.trim().equals(clean, ignoreCase = true) }
                ?: if (cleanNoZeros.isNotBlank()) {
                    products.find { it.sku.trim().trimStart('0').equals(cleanNoZeros, ignoreCase = true) }
                } else {
                    null
                }
        }

        val prioritized = if (matched != null && sorted.contains(matched)) {
            listOf(matched) + sorted.filter { it.id != matched.id }
        } else {
            sorted
        }

        InventoryCatalogUiState(
            products = products,
            filteredProducts = prioritized,
            transactions = transactions,
            suppliers = suppliers,
            searchQuery = filter.query,
            selectedCategory = filter.category,
            selectedSubcategory = filter.subcategory,
            sortOption = filter.sort,
            scannedSku = filter.scannedSku,
            matchedProduct = matched,
            onlineProduct = lookup.onlineProduct,
            isFetchingOnline = lookup.isFetching,
            totalSkus = products.size,
            totalItemsCount = products.sumOf { it.quantity },
            totalInventoryValue = products.sumOf { it.quantity * it.sellingPrice },
            lowStockCount = products.count { it.quantity <= it.reorderLevel },
            isLoading = false,
            errorMessage = lookup.errorMessage
        )
    }.flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .catch { e ->
            logError("Error in InventoryCatalogUiState flow", e)
            emit(InventoryCatalogUiState(isLoading = false, errorMessage = e.message))
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = InventoryCatalogUiState(isLoading = true)
        )

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onCategorySelected(category: String) {
        _selectedCategory.value = category
        _selectedSubcategory.value = "All"
    }

    fun onSubcategorySelected(subcategory: String) {
        _selectedSubcategory.value = subcategory
    }

    fun onSortOptionChanged(option: ProductSortOption) {
        _sortOption.value = option
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun onSkuScanned(sku: String) {
        val cleanSku = sku.trim()
        _scannedSku.value = cleanSku
        _selectedCategory.value = "All"
        _onlineProduct.value = null
        _errorMessage.value = null

        val currentProducts = uiState.value.products
        val cleanNoZeros = cleanSku.trimStart('0')
        val localMatch = currentProducts.find { it.sku.trim().equals(cleanSku, ignoreCase = true) }
            ?: if (cleanNoZeros.isNotBlank()) {
                currentProducts.find { it.sku.trim().trimStart('0').equals(cleanNoZeros, ignoreCase = true) }
            } else {
                null
            }

        if (localMatch != null) {
            _isFetchingOnline.value = false
            return
        }

        _isFetchingOnline.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _onlineProduct.value = barcodeLookup(cleanSku)
            } catch (e: Exception) {
                logWarn("Online barcode lookup failed for $cleanSku", e)
            } finally {
                _isFetchingOnline.value = false
            }
        }
    }

    fun clearScannedSku() {
        _scannedSku.value = null
        _onlineProduct.value = null
        _isFetchingOnline.value = false
    }

    suspend fun getProductBySku(sku: String): ProductEntity? =
        inventoryRepository.getProductBySku(sku.trim())

    fun addProduct(product: ProductEntity, onResult: (Boolean, String?) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            val stamped = if (product.ownerId.isBlank() && _activeOwnerId.value.isNotBlank()) {
                product.copy(ownerId = _activeOwnerId.value)
            } else {
                product
            }
            val result = inventoryRepository.addProductResult(stamped)
            result.fold(
                onSuccess = {
                    _scannedSku.value = stamped.sku.trim()
                    _onlineProduct.value = null
                    _searchQuery.value = ""
                    _selectedCategory.value = "All"
                    _errorMessage.value = null
                    withContext(Dispatchers.Main) { onResult(true, null) }
                },
                onFailure = { error ->
                    val message = error.message ?: "Failed to add product"
                    _errorMessage.value = message
                    withContext(Dispatchers.Main) { onResult(false, message) }
                }
            )
        }
    }

    fun importOnlineProduct(
        online: OnlineProductData,
        initialQuantity: Int = 10,
        location: String = "Warehouse A",
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val newProduct = ProductEntity(
            id = UUID.randomUUID().toString(),
            sku = online.sku,
            name = online.name,
            category = online.category,
            subcategory = online.subcategory,
            brand = online.brand,
            costPrice = online.suggestedPrice * 0.6,
            sellingPrice = online.suggestedPrice,
            quantity = initialQuantity.coerceAtLeast(0),
            unit = online.unit,
            reorderLevel = 5,
            location = location,
            imageUri = online.imageUrl,
            ownerId = _activeOwnerId.value
        )
        addProduct(newProduct, onResult)
    }

    fun updateProduct(product: ProductEntity, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val success = inventoryRepository.updateProduct(product)
            if (!success) {
                _errorMessage.value = "Failed to update product (check duplicate SKU or blank fields)."
            }
            withContext(Dispatchers.Main) { onResult(success) }
        }
    }

    fun adjustStock(
        product: ProductEntity,
        delta: Int,
        type: String,
        note: String? = null,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val before = fetchProductById?.invoke(product.id) ?: product
            val updated = inventoryRepository.updateStock(before, delta, type, note)
            if (updated) {
                val newQty = (before.quantity + delta).coerceAtLeast(0)
                // Fire low-stock alert strictly on downward crossing into low-stock threshold
                if (delta < 0 && before.quantity > before.reorderLevel && newQty <= before.reorderLevel) {
                    onLowStockAlert?.invoke(before, newQty)
                }
            }
            withContext(Dispatchers.Main) { onResult(updated) }
        }
    }

    fun deleteProduct(product: ProductEntity, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val deleted = inventoryRepository.deleteProduct(product)
            if (deleted && _scannedSku.value == product.sku) {
                _scannedSku.value = null
            }
            withContext(Dispatchers.Main) { onResult(deleted) }
        }
    }

    private fun logError(message: String, error: Throwable) {
        try {
            Log.e("InventoryCatalogVM", message, error)
        } catch (_: RuntimeException) {
            // Safe on JVM unit tests
        }
    }

    private fun logWarn(message: String, error: Throwable) {
        try {
            Log.w("InventoryCatalogVM", message, error)
        } catch (_: RuntimeException) {
            // Safe on JVM unit tests
        }
    }
}

/**
 * Factory creating [InventoryCatalogViewModel] backed by the singleton [AppDatabase].
 */
class InventoryCatalogViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(InventoryCatalogViewModel::class.java)) {
            val db = AppDatabase.getDatabase(application)
            val inventoryRepo = InventoryRepository(db.productDao(), db.stockTransactionDao(), db)
            val supplierRepo = SupplierRepository(db.supplierDao())
            return InventoryCatalogViewModel(
                inventoryRepository = inventoryRepo,
                supplierRepository = supplierRepo,
                barcodeLookup = BarcodeLookupService::lookupBarcode,
                fetchProductById = { id -> db.productDao().getProductById(id) },
                onLowStockAlert = { product, remainingQty ->
                    StockNotificationHelper.notifyLowStock(
                        context = application,
                        productName = product.name,
                        sku = product.sku,
                        remainingQty = remainingQty,
                        reorderLevel = product.reorderLevel
                    )
                }
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
