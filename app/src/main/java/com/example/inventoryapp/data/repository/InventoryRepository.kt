package com.example.inventoryapp.data.repository

import android.net.Uri
import android.util.Log
import androidx.room.withTransaction
import com.example.inventoryapp.data.local.AppDatabase
import com.example.inventoryapp.data.local.dao.ProductDao
import com.example.inventoryapp.data.local.dao.StockTransactionDao
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.data.local.entity.StockTransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

class InventoryRepository(
    private val productDao: ProductDao,
    private val transactionDao: StockTransactionDao,
    private val database: AppDatabase? = null
) {
    val allProducts: Flow<List<ProductEntity>> = productDao.getAllProducts()
    val allTransactions: Flow<List<StockTransactionEntity>> = transactionDao.getAllTransactions()
    val lowStockProducts: Flow<List<ProductEntity>> = productDao.getLowStockProducts()

    private suspend fun <R> inTransaction(block: suspend () -> R): R {
        return if (database != null) {
            database.withTransaction { block() }
        } else {
            block()
        }
    }

    fun getProductsForOwner(ownerId: String): Flow<List<ProductEntity>> =
        productDao.getProductsForOwner(ownerId)

    fun getTransactionsForOwner(ownerId: String): Flow<List<StockTransactionEntity>> =
        transactionDao.getTransactionsForOwner(ownerId)

    fun getLowStockProductsForOwner(ownerId: String): Flow<List<ProductEntity>> =
        productDao.getLowStockProductsForOwner(ownerId)

    suspend fun clearAllData(): Boolean = withContext(Dispatchers.IO) {
        try {
            inTransaction {
                productDao.clearAllProducts()
                transactionDao.clearAllTransactions()
            }
            true
        } catch (e: Exception) {
            Log.e("InventoryRepository", "Error clearing all data", e)
            false
        }
    }

    suspend fun clearAllDataForOwner(ownerId: String): Boolean = withContext(Dispatchers.IO) {
        try {
            inTransaction {
                productDao.clearProductsForOwner(ownerId)
                transactionDao.clearTransactionsForOwner(ownerId)
            }
            true
        } catch (e: Exception) {
            Log.e("InventoryRepository", "Error clearing data for owner $ownerId", e)
            false
        }
    }

    fun searchProducts(query: String): Flow<List<ProductEntity>> {
        return if (query.isBlank()) {
            productDao.getAllProducts()
        } else {
            productDao.searchProducts(query)
        }
    }

    suspend fun getProductBySku(sku: String): ProductEntity? = withContext(Dispatchers.IO) {
        try {
            productDao.getProductBySku(sku)
        } catch (e: Exception) {
            Log.e("InventoryRepository", "Error fetching product by SKU: $sku", e)
            null
        }
    }

    suspend fun addProduct(product: ProductEntity): Boolean = addProductResult(product).isSuccess

    suspend fun addProductResult(product: ProductEntity): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanSku = product.sku.trim()
            val cleanName = product.name.trim()
            if (cleanSku.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Product SKU cannot be blank."))
            }
            if (cleanName.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Product name cannot be blank."))
            }
            if (product.quantity < 0) {
                return@withContext Result.failure(IllegalArgumentException("Product quantity cannot be negative."))
            }

            inTransaction {
                val existing = if (product.ownerId.isNotBlank()) {
                    productDao.getProductBySkuForOwner(cleanSku, product.ownerId)
                } else {
                    productDao.getProductBySku(cleanSku)
                }
                if (existing != null) {
                    throw IllegalStateException("SKU '$cleanSku' already exists (${existing.name}).")
                }
                val normalized = product.copy(sku = cleanSku, name = cleanName)
                productDao.insertProduct(normalized)
                transactionDao.insertTransaction(
                    StockTransactionEntity(
                        productId = normalized.id,
                        sku = normalized.sku,
                        productName = normalized.name,
                        transactionType = "NEW_ITEM",
                        quantityDelta = normalized.quantity,
                        previousQuantity = 0,
                        newQuantity = normalized.quantity,
                        note = "New product registered into system",
                        ownerId = normalized.ownerId
                    )
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("InventoryRepository", "Error adding product to database", e)
            Result.failure(e)
        }
    }

    suspend fun updateStock(
        product: ProductEntity,
        quantityDelta: Int,
        transactionType: String,
        note: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            inTransaction {
                val current = productDao.getProductById(product.id)
                    ?: productDao.getProductBySku(product.sku)
                    ?: return@inTransaction false

                val newQuantity = (current.quantity + quantityDelta).coerceAtLeast(0)
                val actualDelta = newQuantity - current.quantity
                val updatedProduct = current.copy(
                    quantity = newQuantity,
                    updatedAt = System.currentTimeMillis()
                )
                productDao.updateProduct(updatedProduct)

                transactionDao.insertTransaction(
                    StockTransactionEntity(
                        productId = current.id,
                        sku = current.sku,
                        productName = current.name,
                        transactionType = transactionType,
                        quantityDelta = actualDelta,
                        previousQuantity = current.quantity,
                        newQuantity = newQuantity,
                        note = note ?: "Stock adjusted",
                        ownerId = current.ownerId
                    )
                )
                true
            }
        } catch (e: Exception) {
            Log.e("InventoryRepository", "Error updating stock", e)
            false
        }
    }

    suspend fun updateProduct(product: ProductEntity): Boolean = withContext(Dispatchers.IO) {
        try {
            val cleanSku = product.sku.trim()
            val cleanName = product.name.trim()
            if (cleanSku.isBlank() || cleanName.isBlank()) {
                Log.w("InventoryRepository", "Refusing to update product with blank SKU or name")
                return@withContext false
            }

            var replacedImageUri: String? = null
            val updated = inTransaction {
                val existing = productDao.getProductById(product.id) ?: return@inTransaction false
                val effectiveOwner = product.ownerId.ifBlank { existing.ownerId }
                val dup = if (effectiveOwner.isNotBlank()) {
                    productDao.getProductBySkuForOwner(cleanSku, effectiveOwner)
                } else {
                    productDao.getProductBySku(cleanSku)
                }
                if (dup != null && dup.id != product.id) {
                    Log.w("InventoryRepository", "Duplicate SKU '$cleanSku' already used by ${dup.id}")
                    return@inTransaction false
                }
                val normalized = product.copy(
                    sku = cleanSku,
                    name = cleanName,
                    ownerId = effectiveOwner,
                    updatedAt = System.currentTimeMillis()
                )
                productDao.updateProduct(normalized)
                if (!existing.imageUri.isNullOrBlank() && existing.imageUri != normalized.imageUri) {
                    replacedImageUri = existing.imageUri
                }
                true
            }

            if (updated && replacedImageUri != null) {
                deleteLocalProductImageIfUnused(replacedImageUri)
            }
            updated
        } catch (e: Exception) {
            Log.e("InventoryRepository", "Error updating product", e)
            false
        }
    }

    suspend fun deleteProduct(product: ProductEntity): Boolean = withContext(Dispatchers.IO) {
        try {
            var deletedImageUri: String? = null
            val deleted = inTransaction {
                val current = productDao.getProductById(product.id) ?: product
                productDao.deleteProduct(current)
                transactionDao.insertTransaction(
                    StockTransactionEntity(
                        productId = current.id,
                        sku = current.sku,
                        productName = current.name,
                        transactionType = "PRODUCT_DELETED",
                        quantityDelta = -current.quantity,
                        previousQuantity = current.quantity,
                        newQuantity = 0,
                        note = "Product '${current.name}' (#${current.sku}) removed from inventory",
                        ownerId = current.ownerId
                    )
                )
                deletedImageUri = current.imageUri
                true
            }

            if (deleted && !deletedImageUri.isNullOrBlank()) {
                deleteLocalProductImageIfUnused(deletedImageUri)
            }
            deleted
        } catch (e: Exception) {
            Log.e("InventoryRepository", "Error deleting product", e)
            false
        }
    }

    private suspend fun deleteLocalProductImageIfUnused(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        try {
            val filePath = when {
                uriString.startsWith("file://") -> Uri.parse(uriString).path
                uriString.startsWith("/") -> uriString
                else -> null
            } ?: return

            val file = File(filePath)
            if (file.parentFile?.name != "product_images") return
            if (!file.exists() || !file.isFile) return

            val stillReferenced = productDao.getAllProducts().first().any { p ->
                p.imageUri == uriString || (p.imageUri != null && p.imageUri.endsWith(file.name))
            }
            if (!stillReferenced) {
                if (!file.delete()) {
                    Log.w("InventoryRepository", "Failed to delete unused local product image: ${file.absolutePath}")
                }
            }
        } catch (e: Exception) {
            Log.w("InventoryRepository", "Error cleaning up local product image", e)
        }
    }
}
