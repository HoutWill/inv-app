package com.example.inventoryapp.core.components
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.R
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.feature.supplier.SupplierCatalogProductCard
import com.example.inventoryapp.core.theme.*

enum class CatalogViewMode {
    DETAILED,
    COMPACT,
    GRID
}

/**
 * Shared Catalog Items Component used by both Supplier and Middleman portals.
 * Renders top search bar with barcode scanner shortcut, control rows, category chips,
 * empty states, and product list/grid views with portal-specific business logic.
 */
@Composable
fun CatalogItemsScreenComponent(
    products: List<ProductEntity>,
    searchQuery: String,
    selectedCategory: String,
    categories: List<String>,
    isDarkTheme: Boolean = false,
    activeColor: Color = Color(0xFF6C63FF),
    emptyStateTitle: String = "No catalog products found",
    emptyStateSubtitle: String = "Tap below to register your first product.",
    addButtonLabel: String = "Add Product",
    onSearchQueryChange: (String) -> Unit,
    onCategorySelected: (String) -> Unit,
    onScanClicked: (() -> Unit)? = null,
    onAddProductClicked: () -> Unit,
    onProductClick: (ProductEntity) -> Unit,
    onEditProduct: (ProductEntity) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit,
    onRestockProduct: (ProductEntity) -> Unit = {},
    onQuantityChange: ((ProductEntity, Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bgCard = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    var viewMode by remember { mutableStateOf(CatalogViewMode.DETAILED) }
    var stockFilter by remember { mutableStateOf("All") }
    var sortOption by remember { mutableStateOf("Name") }
    var isSortMenuOpen by remember { mutableStateOf(false) }
    var isStatusMenuOpen by remember { mutableStateOf(false) }
    var isCategoryMenuOpen by remember { mutableStateOf(false) }

    val filteredProducts = remember(products, searchQuery, selectedCategory, stockFilter, sortOption) {
        var list = when (selectedCategory) {
            "All" -> products
            else -> products.filter { it.category.equals(selectedCategory, ignoreCase = true) }
        }

        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase()
            list = list.filter {
                it.name.lowercase().contains(q) ||
                it.sku.lowercase().contains(q) ||
                it.category.lowercase().contains(q)
            }
        }

        list = when (stockFilter) {
            "In Stock" -> list.filter { it.quantity > 0 }
            "Low Stock" -> list.filter { it.quantity in 1..it.reorderLevel }
            "Out of Stock" -> list.filter { it.quantity <= 0 }
            else -> list
        }

        when (sortOption) {
            "Stock Low-High" -> list.sortedBy { it.quantity }
            "Stock High-Low" -> list.sortedByDescending { it.quantity }
            "Price High-Low" -> list.sortedByDescending { it.costPrice }
            else -> list.sortedBy { it.name.lowercase() }
        }
    }

    val inStockCount = remember(products) { products.count { it.quantity > 0 } }
    val lowStockCount = remember(products) { products.count { it.quantity in 1..it.reorderLevel } }
    val outOfStockCount = remember(products) { products.count { it.quantity <= 0 } }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 180.dp)
        ) {
            // Top Search Bar (shared PortalSearchBar component — no top summary strip)
            item {
                PortalSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = "Search ${products.size} products, SKU...",
                    isDarkTheme = isDarkTheme,
                    onScanClick = onScanClicked
                )
            }

            // Compact Dropdown Filter Row (Status + Category + Sort — no clipped scrolling chips)
            item {
                val statusLabel = when (stockFilter) {
                    "In Stock" -> "In Stock ($inStockCount)"
                    "Low Stock" -> "Low ($lowStockCount)"
                    "Out of Stock" -> "Out ($outOfStockCount)"
                    else -> "Status: All"
                }
                val statusItems = listOf(
                    "All" to "All (${products.size})",
                    "In Stock" to "In Stock ($inStockCount)",
                    "Low Stock" to "Low Stock ($lowStockCount)",
                    "Out of Stock" to "Out of Stock ($outOfStockCount)"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Status Dropdown Pill
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            onClick = { isStatusMenuOpen = true },
                            shape = RoundedCornerShape(999.dp),
                            color = if (stockFilter != "All") activeColor.copy(alpha = 0.12f) else bgCard,
                            border = BorderStroke(1.dp, if (stockFilter != "All") activeColor else cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = statusLabel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (stockFilter != "All") activeColor else textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = isStatusMenuOpen,
                            onDismissRequest = { isStatusMenuOpen = false },
                            modifier = Modifier.background(bgCard)
                        ) {
                            statusItems.forEach { (key, label) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            label,
                                            color = if (stockFilter == key) (if (isDarkTheme) AppPrimaryLight else activeColor) else textPrimary,
                                            fontWeight = if (stockFilter == key) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        stockFilter = key
                                        isStatusMenuOpen = false
                                    }
                                )
                            }
                        }
                    }

                    // Category Dropdown Pill
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            onClick = { isCategoryMenuOpen = true },
                            shape = RoundedCornerShape(999.dp),
                            color = if (selectedCategory != "All") activeColor.copy(alpha = 0.12f) else bgCard,
                            border = BorderStroke(1.dp, if (selectedCategory != "All") activeColor else cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (selectedCategory == "All") "Category" else selectedCategory,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selectedCategory != "All") activeColor else textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = isCategoryMenuOpen,
                            onDismissRequest = { isCategoryMenuOpen = false },
                            modifier = Modifier.background(bgCard)
                        ) {
                            categories.forEach { cat ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            cat,
                                            color = if (selectedCategory.equals(cat, ignoreCase = true)) (if (isDarkTheme) AppPrimaryLight else activeColor) else textPrimary,
                                            fontWeight = if (selectedCategory.equals(cat, ignoreCase = true)) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        onCategorySelected(cat)
                                        isCategoryMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Subheader: Products (N) + Sort Dropdown
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Products (${filteredProducts.size})",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )

                    Box {
                        Surface(
                            onClick = { isSortMenuOpen = true },
                            shape = RoundedCornerShape(12.dp),
                            color = bgCard,
                            border = BorderStroke(1.dp, cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapVert,
                                    contentDescription = "Sort",
                                    tint = textSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Sort: $sortOption",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary
                                )
                                Spacer(Modifier.width(2.dp))
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = isSortMenuOpen,
                            onDismissRequest = { isSortMenuOpen = false },
                            modifier = Modifier.background(bgCard)
                        ) {
                            val options = listOf("Name", "Stock High-Low", "Stock Low-High", "Price High-Low")
                            options.forEach { opt ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            opt,
                                            color = if (sortOption == opt) (if (isDarkTheme) AppPrimaryLight else activeColor) else textPrimary,
                                            fontWeight = if (sortOption == opt) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        sortOption = opt
                                        isSortMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Product Cards List or Shared PortalEmptyState
            if (filteredProducts.isEmpty()) {
                item {
                    PortalEmptyState(
                        icon = Icons.Outlined.Inventory2,
                        title = emptyStateTitle,
                        subtitle = emptyStateSubtitle,
                        isDarkTheme = isDarkTheme,
                        ctaLabel = addButtonLabel,
                        onCtaClick = onAddProductClicked,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            } else {
                items(
                    items = filteredProducts,
                    key = { it.id },
                    contentType = { "catalog_product" }
                ) { product ->
                    SupplierCatalogProductCard(
                        product = product,
                        isDarkTheme = isDarkTheme,
                        onEdit = { onEditProduct(product) },
                        onDelete = { onDeleteProduct(product) },
                        onRestock = { onRestockProduct(product) },
                        onQuantityChange = onQuantityChange
                    )
                }
            }
        }

        // Floating Action Button (+) cleanly positioned above bottom dock (no duplicate FAB)
        FloatingActionButton(
            onClick = onAddProductClicked,
            shape = CircleShape,
            containerColor = activeColor,
            contentColor = Color.White,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 104.dp)
                .size(54.dp)
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = "Add Product", modifier = Modifier.size(24.dp))
        }
    }
}
