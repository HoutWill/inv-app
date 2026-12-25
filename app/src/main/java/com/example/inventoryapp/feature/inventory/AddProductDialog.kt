package com.example.inventoryapp.feature.inventory
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.data.local.entity.SupplierEntity
import com.example.inventoryapp.core.components.SharedProductFormSheet
import com.example.inventoryapp.core.theme.M3PrimaryPurple
import com.example.inventoryapp.core.util.BarcodeGenerator
import java.util.UUID

data class AddProductDraft(
    val sku: String = "",
    val name: String = "",
    val category: String = "Meats",
    val subcategory: String = "",
    val brand: String = "",
    val unit: String = "Pcs",
    val sellingPrice: String = "0.00",
    val costPrice: String = "0.00",
    val quantity: String = "10",
    val reorderLevel: String = "5",
    val location: String = "Warehouse A",
    val imageUri: String? = null,
    val supplierId: String? = null,
    val reorderQty: String = "10"
)

/**
 * Redesigned Add Product Bottom Sheet.
 * Delegates form rendering to shared SharedProductFormSheet component.
 */
@Composable
fun AddProductDialog(
    initialDraft: AddProductDraft = AddProductDraft(),
    suppliers: List<SupplierEntity> = emptyList(),
    existingSkus: Set<String> = emptySet(),
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onRequestScanSku: (AddProductDraft) -> Unit,
    onProductAdded: (ProductEntity) -> Unit
) {
    SharedProductFormSheet(
        title = "Add Product",
        subtitle = "Take/import photo, scan barcode, or fill essentials",
        submitButtonLabel = "Add Product",
        initialDraft = initialDraft,
        categories = listOf("Meats", "Seafood", "Pantry", "Produce", "Dairy", "Beverages", "Snacks", "Hardware", "General"),
        units = listOf("Pcs", "Kg", "Jar", "Can", "Box", "Carton", "Bottle", "Pack", "Bag"),
        existingSkus = existingSkus,
        isDarkTheme = isDarkTheme,
        activeColor = M3PrimaryPurple,
        onDismiss = onDismiss,
        onRequestScanSku = { draft -> onRequestScanSku(draft) },
        onSaveProduct = { draft ->
            val sellVal = draft.sellingPrice.toDoubleOrNull() ?: 0.0
            val costVal = draft.costPrice.toDoubleOrNull() ?: 0.0
            val qtyVal = draft.quantity.toIntOrNull() ?: 0
            val reorderVal = draft.reorderLevel.toIntOrNull() ?: 5
            val reorderQtyVal = draft.reorderQty.toIntOrNull() ?: 10

            val newProduct = ProductEntity(
                id = UUID.randomUUID().toString(),
                sku = draft.sku.ifBlank { BarcodeGenerator.generateInternalEan13(existingSkus) },
                name = draft.name,
                category = draft.category.ifBlank { "General" },
                subcategory = draft.subcategory,
                brand = draft.brand,
                unit = draft.unit.ifBlank { "Pcs" },
                sellingPrice = sellVal,
                costPrice = costVal,
                quantity = qtyVal,
                reorderLevel = reorderVal,
                reorderQty = reorderQtyVal,
                location = draft.location.ifBlank { "Warehouse A" },
                imageUri = draft.imageUri,
                supplierId = draft.supplierId ?: suppliers.firstOrNull()?.id
            )

            onProductAdded(newProduct)
        }
    )
}
