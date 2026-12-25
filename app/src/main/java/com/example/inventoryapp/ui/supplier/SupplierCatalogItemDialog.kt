package com.example.inventoryapp.ui.supplier

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.ui.components.SharedProductFormSheet
import com.example.inventoryapp.ui.dashboard.AddProductDraft
import com.example.inventoryapp.ui.theme.M3PrimaryPurple
import com.example.inventoryapp.util.BarcodeGenerator
import java.util.UUID

/**
 * Swipe-Up BottomSheet to register a new product into the Supplier's wholesale catalog.
 * Uses shared SharedProductFormSheet component with wholesale supplier logic.
 */
@Composable
fun AddCatalogProductDialog(
    initialSku: String = "",
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onRequestScanSku: () -> Unit = {},
    onSave: (ProductEntity) -> Unit
) {
    val initialDraft = remember(initialSku) {
        AddProductDraft(
            sku = initialSku.ifBlank { BarcodeGenerator.generateInternalEan13() },
            name = "",
            category = "Seafood",
            unit = "Kg",
            costPrice = "0.00",
            sellingPrice = "0.00",
            quantity = "10",
            reorderLevel = "5"
        )
    }

    SharedProductFormSheet(
        title = "Add Wholesale Item",
        subtitle = "Take/import photo or fill wholesale details",
        submitButtonLabel = "Add Wholesale Item",
        initialDraft = initialDraft,
        categories = listOf("Seafood", "Beverages", "Pantry", "Meats", "Dairy", "Produce", "Hardware", "General"),
        units = listOf("Kg", "Pcs", "Box", "Carton", "Bottle", "Pack", "Can", "Jar", "Bag"),
        isDarkTheme = isDarkTheme,
        activeColor = M3PrimaryPurple,
        onDismiss = onDismiss,
        onRequestScanSku = { _ -> onRequestScanSku() },
        onSaveProduct = { draft ->
            val costVal = draft.costPrice.toDoubleOrNull() ?: 0.0
            val qtyVal = draft.quantity.toIntOrNull() ?: 0
            val reorderVal = draft.reorderLevel.toIntOrNull() ?: 5

            val prod = ProductEntity(
                id = UUID.randomUUID().toString(),
                sku = draft.sku.ifBlank { BarcodeGenerator.generateInternalEan13() },
                name = draft.name,
                category = draft.category.ifBlank { "Seafood" },
                subcategory = draft.subcategory,
                brand = draft.brand,
                unit = draft.unit.ifBlank { "Kg" },
                costPrice = costVal,
                sellingPrice = draft.sellingPrice.toDoubleOrNull() ?: (costVal * 1.3),
                quantity = qtyVal,
                reorderLevel = reorderVal,
                location = draft.location.ifBlank { "Wholesale Stock" },
                imageUri = draft.imageUri
            )

            onSave(prod)
        }
    )
}

/**
 * Edit Wholesale Item Dialog using SharedProductFormSheet.
 */
@Composable
fun EditCatalogProductDialog(
    product: ProductEntity,
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (ProductEntity) -> Unit
) {
    val initialDraft = remember(product) {
        AddProductDraft(
            sku = product.sku,
            name = product.name,
            category = product.category,
            subcategory = product.subcategory,
            brand = product.brand,
            unit = product.unit,
            costPrice = product.costPrice.toString(),
            sellingPrice = product.sellingPrice.toString(),
            quantity = product.quantity.toString(),
            reorderLevel = product.reorderLevel.toString(),
            location = product.location,
            imageUri = product.imageUri
        )
    }

    SharedProductFormSheet(
        title = "Edit Wholesale Item",
        subtitle = "Update item details in wholesale catalog",
        submitButtonLabel = "Save Changes",
        initialDraft = initialDraft,
        categories = listOf("Seafood", "Beverages", "Pantry", "Meats", "Dairy", "Produce", "Hardware", "General"),
        units = listOf("Kg", "Pcs", "Box", "Carton", "Bottle", "Pack", "Can", "Jar", "Bag"),
        isDarkTheme = isDarkTheme,
        activeColor = M3PrimaryPurple,
        onDismiss = onDismiss,
        onSaveProduct = { draft ->
            val costVal = draft.costPrice.toDoubleOrNull() ?: product.costPrice
            val qtyVal = draft.quantity.toIntOrNull() ?: product.quantity
            val reorderVal = draft.reorderLevel.toIntOrNull() ?: product.reorderLevel

            val updated = product.copy(
                sku = draft.sku,
                name = draft.name,
                category = draft.category,
                subcategory = draft.subcategory,
                brand = draft.brand,
                unit = draft.unit,
                costPrice = costVal,
                sellingPrice = draft.sellingPrice.toDoubleOrNull() ?: product.sellingPrice,
                quantity = qtyVal,
                reorderLevel = reorderVal,
                location = draft.location,
                imageUri = draft.imageUri,
                updatedAt = System.currentTimeMillis()
            )

            onSave(updated)
        }
    )
}

/**
 * Restock Wholesale Product Quantity Dialog.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestockProductDialog(
    product: ProductEntity,
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onRestockConfirmed: (Int) -> Unit
) {
    var qtyText by remember { mutableStateOf("10") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = if (isDarkTheme) Color(0xFF191D2D) else Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Restock '${product.name}'",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Text(
                text = "Current Stock: ${product.quantity} ${product.unit}",
                fontSize = 13.sp,
                color = Color(0xFF6B6B66)
            )

            OutlinedTextField(
                value = qtyText,
                onValueChange = { qtyText = it },
                label = { Text("Quantity to Restock (+)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val delta = qtyText.toIntOrNull() ?: 10
                    onRestockConfirmed(delta)
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6C63FF)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Confirm Restock", fontWeight = FontWeight.Bold)
            }
        }
    }
}
