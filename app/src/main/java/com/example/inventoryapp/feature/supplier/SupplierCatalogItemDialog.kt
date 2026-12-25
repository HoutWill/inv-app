package com.example.inventoryapp.feature.supplier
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
import com.example.inventoryapp.core.components.SharedProductFormSheet
import com.example.inventoryapp.feature.inventory.AddProductDraft
import com.example.inventoryapp.core.theme.*
import com.example.inventoryapp.core.util.BarcodeGenerator
import java.util.UUID

/**
 * Swipe-Up BottomSheet to register a new product into the Supplier's wholesale catalog.
 * Uses shared SharedProductFormSheet component with wholesale supplier logic.
 */
@Composable
fun AddCatalogProductDialog(
    initialSku: String = "",
    existingSkus: Set<String> = emptySet(),
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onRequestScanSku: () -> Unit = {},
    onSave: (ProductEntity) -> Unit
) {
    val initialDraft = remember(initialSku) {
        AddProductDraft(
            sku = initialSku.ifBlank { BarcodeGenerator.generateInternalEan13(existingSkus) },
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
        existingSkus = existingSkus,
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
                sku = draft.sku.ifBlank { BarcodeGenerator.generateInternalEan13(existingSkus) },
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
    existingSkus: Set<String> = emptySet(),
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (ProductEntity) -> Unit
) {
    val otherSkus = remember(existingSkus, product.sku) {
        existingSkus.filterNot { it.equals(product.sku, ignoreCase = true) }.toSet()
    }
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
        existingSkus = otherSkus,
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
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val parsedQty = qtyText.trim().toIntOrNull()
    val isValidQty = parsedQty != null && parsedQty > 0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = if (isDarkTheme) AppDarkSurface else Color.White,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = if (isDarkTheme) AppDarkOutline else M3DragHandle
            )
        }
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
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary
            )

            Text(
                text = "Current Stock: ${product.quantity} ${product.unit}",
                fontSize = 13.sp,
                color = textSecondary
            )

            val fieldSurface = if (isDarkTheme) AppDarkCard else Color.White
            val fieldBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
            OutlinedTextField(
                value = qtyText,
                onValueChange = { input ->
                    qtyText = input.filter { it.isDigit() }
                    errorMessage = null
                },
                label = { Text("Quantity to Restock (+)") },
                isError = errorMessage != null,
                supportingText = errorMessage?.let { msg -> { Text(msg, color = if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary,
                    focusedLabelColor = M3PrimaryPurple,
                    unfocusedLabelColor = textSecondary,
                    focusedBorderColor = M3PrimaryPurple,
                    unfocusedBorderColor = fieldBorder,
                    focusedContainerColor = fieldSurface,
                    unfocusedContainerColor = fieldSurface,
                    cursorColor = M3PrimaryPurple
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val delta = qtyText.trim().toIntOrNull()
                    if (delta == null || delta <= 0) {
                        errorMessage = "Enter a valid quantity greater than 0"
                    } else {
                        onRestockConfirmed(delta)
                    }
                },
                enabled = isValidQty,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = M3PrimaryPurple,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Confirm Restock", fontWeight = FontWeight.Bold)
            }
        }
    }
}
