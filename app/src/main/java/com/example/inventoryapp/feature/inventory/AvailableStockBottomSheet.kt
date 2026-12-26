package com.example.inventoryapp.feature.inventory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.ProductEntity
import com.example.inventoryapp.core.theme.*
import com.example.inventoryapp.core.util.AppCurrency
import com.example.inventoryapp.core.util.CurrencyFormatter
import com.example.inventoryapp.core.util.ProductThumbnail

/**
 * Modern Swipe-Up Bottom-Sheet Modal for "Available Stock".
 * Displays active in-stock inventory items with search bar, category/stock filter pills,
 * clean item cards showing available quantity, asset value, and quick restock actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvailableStockBottomSheet(
    products: List<ProductEntity>,
    isDarkTheme: Boolean = false,
    currency: AppCurrency = AppCurrency.USD,
    exchangeRate: Double = CurrencyFormatter.DEFAULT_EXCHANGE_RATE,
    onDismiss: () -> Unit,
    onProductClick: (ProductEntity) -> Unit,
    onRestockProduct: (ProductEntity, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }

    val availableProducts = remember(products) {
        products.filter { it.quantity > 0 }.sortedByDescending { it.quantity }
    }

    val inStockCount = remember(products) { products.count { it.quantity > 5 } }
    val lowStockCount = remember(products) { products.count { it.quantity in 1..5 } }

    val filteredList = remember(availableProducts, searchQuery, selectedFilter) {
        availableProducts.filter { item ->
            val matchesSearch = searchQuery.isBlank() ||
                    item.name.contains(searchQuery, ignoreCase = true) ||
                    item.sku.contains(searchQuery, ignoreCase = true) ||
                    item.category.contains(searchQuery, ignoreCase = true)

            val matchesFilter = when (selectedFilter) {
                "Well Stocked" -> item.quantity > 10
                "Low Warning" -> item.quantity in 1..5
                else -> true
            }

            matchesSearch && matchesFilter
        }
    }

    val bgCard = if (isDarkTheme) AppDarkSurface else Color.White
    val bgInner = if (isDarkTheme) AppDarkCard else Color(0xFFF8FAFC)
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = bgCard,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                width = 44.dp,
                height = 5.dp,
                color = textSecondary.copy(alpha = 0.4f)
            )
        },
        modifier = modifier
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            // Header Row: Teal Green Icon + "Available Stock" Title + Close Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val tealAccent = if (isDarkTheme) Color(0xFF2DD4BF) else Color(0xFF0F766E)
                    Surface(
                        color = tealAccent.copy(alpha = if (isDarkTheme) 0.16f else 0.12f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Inventory2,
                                contentDescription = null,
                                tint = tealAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = "Available Stock",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                        Text(
                            text = "${availableProducts.size} SKUs in warehouse",
                            fontSize = 12.sp,
                            color = textSecondary
                        )
                    }
                }

                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = bgInner,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Search Input Field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search available items or SKU...", fontSize = 13.5.sp, color = textSecondary) },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = textSecondary, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear", tint = textSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary,
                    focusedBorderColor = textPrimary,
                    unfocusedBorderColor = borderCol,
                    focusedContainerColor = bgInner,
                    unfocusedContainerColor = bgInner
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Filter Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filters = listOf(
                    "All (${availableProducts.size})",
                    "Well Stocked ($inStockCount)",
                    "Low Warning ($lowStockCount)"
                )

                filters.forEach { item ->
                    val label = item.split(" ").first()
                    val isSelected = selectedFilter == label
                    Surface(
                        onClick = { selectedFilter = label },
                        shape = RoundedCornerShape(999.dp),
                        color = if (isSelected) M3PrimaryPurple else bgInner,
                        border = BorderStroke(1.dp, if (isSelected) Color.Transparent else borderCol)
                    ) {
                        Text(
                            text = item,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Available Items List
            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = textSecondary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No matching available stock",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(filteredList, key = { it.id }) { product ->
                        AvailableStockItemCard(
                            product = product,
                            isDarkTheme = isDarkTheme,
                            currency = currency,
                            exchangeRate = exchangeRate,
                            onClick = { onProductClick(product) },
                            onRestock = { onRestockProduct(product, 10) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean Available Stock Product Card Component:
 * Displays product thumbnail, title, category/SKU, in-stock quantity pill, price, and + Restock CTA button.
 */
@Composable
private fun AvailableStockItemCard(
    product: ProductEntity,
    isDarkTheme: Boolean,
    currency: AppCurrency,
    exchangeRate: Double,
    onClick: () -> Unit,
    onRestock: () -> Unit
) {
    val bgCard = if (isDarkTheme) AppDarkCard else Color.White
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val inStockBg = if (isDarkTheme) Color(0xFF064E3B).copy(alpha = 0.45f) else M3StatusDoneBg
    val inStockFg = if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = bgCard,
        border = BorderStroke(1.dp, borderCol),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Product Thumbnail
            ProductThumbnail(
                sku = product.sku,
                name = product.name,
                category = product.category,
                imageUri = product.imageUri,
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            // Details Column
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "${product.category} · ${product.sku}",
                    fontSize = 12.sp,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Green In-Stock Pill Badge
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = inStockBg
                    ) {
                        Text(
                            text = "${product.quantity} in stock",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = inStockFg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    Text(
                        text = CurrencyFormatter.format(product.sellingPrice, currency, exchangeRate),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Restock Action Button
            Button(
                onClick = onRestock,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = M3PrimaryPurple,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Restock",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
