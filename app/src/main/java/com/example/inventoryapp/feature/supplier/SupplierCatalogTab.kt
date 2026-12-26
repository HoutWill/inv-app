package com.example.inventoryapp.feature.supplier
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.core.components.CatalogItemsScreenComponent
import com.example.inventoryapp.core.theme.*
import com.example.inventoryapp.core.util.ProductThumbnail
import java.util.Locale

/**
 * Wholesale Catalog View for the Supplier Portal:
 * Leverages shared CatalogItemsScreenComponent design system with wholesale supplier logic.
 */
@Composable
fun SupplierCatalogTab(
    products: List<ProductEntity>,
    isDarkTheme: Boolean = false,
    isSortAscending: Boolean = false,
    onToggleSort: (() -> Unit)? = null,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    onAddProduct: () -> Unit = {},
    onEditProduct: (ProductEntity) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit,
    onRestockProduct: (ProductEntity) -> Unit = {},
    onQuantityChange: ((ProductEntity, Int) -> Unit)? = null,
    onScanClicked: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf("All") }

    val categories = remember(products) {
        val standard = listOf("All", "Seafood", "Meat", "Produce", "Dairy", "Beverages", "Pantry")
        val custom = products.map { it.category }.filter { it.isNotBlank() }.distinct()
        standard + custom.filter { c -> standard.none { it.equals(c, ignoreCase = true) } }
    }

    CatalogItemsScreenComponent(
        products = products,
        searchQuery = searchQuery,
        selectedCategory = selectedCategory,
        categories = categories,
        isDarkTheme = isDarkTheme,
        activeColor = Color(0xFF6C63FF),
        emptyStateTitle = if (selectedCategory == "All") "No Products in All" else "No Products in $selectedCategory",
        emptyStateSubtitle = "Tap 'Add Product' to register wholesale inventory items.",
        addButtonLabel = "Add Product",
        onSearchQueryChange = onSearchQueryChange,
        onCategorySelected = { selectedCategory = it },
        onScanClicked = onScanClicked,
        onAddProductClicked = onAddProduct,
        onProductClick = onEditProduct,
        onEditProduct = onEditProduct,
        onDeleteProduct = onDeleteProduct,
        onRestockProduct = onRestockProduct,
        onQuantityChange = onQuantityChange,
        modifier = modifier
    )
}

/**
 * Product Card for Supplier Catalog, matching reference design:
 * - Product Thumbnail
 * - Title + Category Badge + #SKU
 * - Edit Pencil (grey) and Delete Trash (red)
 * - Price ($X.XX / Unit in bright emerald green) + Stock Status Pill
 * - Bottom Row: [+ Restock] button on left, Tactile Stepper on right.
 */
@Composable
fun SupplierCatalogProductCard(
    product: ProductEntity,
    isDarkTheme: Boolean = false,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRestock: () -> Unit = {},
    onQuantityChange: ((ProductEntity, Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    val isLowStock = product.quantity <= product.reorderLevel
    val stockPillBg = when {
        product.quantity <= 0 -> if (isDarkTheme) AppRose.copy(alpha = 0.22f) else Color(0xFFFEE2E2)
        isLowStock -> if (isDarkTheme) AppAmber.copy(alpha = 0.22f) else Color(0xFFFEF3C7)
        else -> if (isDarkTheme) AppEmerald.copy(alpha = 0.2f) else Color(0xFFD1FAE5)
    }
    val stockPillTextColor = when {
        product.quantity <= 0 -> Color(0xFFEF4444)
        isLowStock -> Color(0xFFF59E0B)
        else -> Color(0xFF10B981)
    }
    val stockPillLabel = when {
        product.quantity <= 0 -> "Out of stock"
        isLowStock -> "Low Stock (${product.quantity} ${product.unit})"
        else -> "${product.quantity} in stock"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // ROW 1: Product Thumbnail + Title + SKU + Category + Edit/Delete Icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProductThumbnail(
                    sku = product.sku,
                    name = product.name,
                    category = product.category,
                    imageUri = product.imageUri,
                    modifier = Modifier.size(54.dp),
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = textPrimary,
                        maxLines = 1
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF6C63FF).copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = product.category,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF6C63FF),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Text(
                            text = "#${product.sku}",
                            fontSize = 11.5.sp,
                            color = textSecondary
                        )
                    }
                }

                // Edit pencil & Delete trash
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Product",
                            tint = textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Product",
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // ROW 2: Wholesale Price ($X.XX / Unit) on Left, Stock Status Pill on Right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$${String.format(Locale.US, "%.2f", product.costPrice)} / ${product.unit.ifBlank { "unit" }}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    color = Color(0xFF10B981)
                )

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = stockPillBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(stockPillTextColor)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stockPillLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = stockPillTextColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ROW 3: [+ Restock] Button on Left, Tactile Stepper [ - ] Qty [ + ] on Right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onRestock,
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDarkTheme) AppDarkCard else Color(0xFFF1F5F9),
                    border = BorderStroke(1.dp, if (isDarkTheme) AppDarkOutline else Color(0xFFE2E8F0)),
                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "+ Restock",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDarkTheme) AppPrimaryLight else M3PrimaryPurple
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (isDarkTheme) AppDarkCard else Color(0xFFF1F5F9),
                    border = BorderStroke(1.dp, if (isDarkTheme) AppDarkOutline else Color(0xFFE2E8F0))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { onQuantityChange?.invoke(product, -1) },
                            shape = CircleShape,
                            color = if (isDarkTheme) AppDarkSurface else Color.White,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = "Decrease",
                                    tint = textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = "${product.quantity}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            onClick = { onQuantityChange?.invoke(product, 1) },
                            shape = CircleShape,
                            color = M3PrimaryPurple,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Increase",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
