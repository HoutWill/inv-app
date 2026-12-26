package com.example.inventoryapp.feature.supplier
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.SupplierEntity
import com.example.inventoryapp.data.local.entity.SupplierIssueEntity
import com.example.inventoryapp.core.theme.*
import java.util.Locale

/**
 * Suppliers Directory & Connected Ordering Flow Screen.
 * Features:
 * - Top Bar with title ("Suppliers (N)"), Reports pill button with live count badge, and Connect pill button.
 * - Search by supplier name, contact, code, or city.
 * - Side-by-side Dual Dropdown Filters: Category & Order Status.
 * - Compact Supplier Cards: Overflow menu (Edit, Report Issue, Remove), category pill, open order count badge, catalog count, and single "Order" CTA button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuppliersManagementScreen(
    suppliers: List<SupplierEntity>,
    openOrdersMap: Map<String, Int> = emptyMap(),
    submittedReports: List<SupplierIssueEntity> = emptyList(),
    onBack: () -> Unit,
    onSaveSupplier: (SupplierEntity) -> Unit,
    onToggleSupplierActive: (String, Boolean) -> Unit,
    onDeleteSupplier: ((SupplierEntity) -> Unit)? = null,
    onNewPurchaseOrder: (SupplierEntity) -> Unit,
    onReportIssue: ((SupplierEntity) -> Unit)? = null,
    onOpenConnectPartner: (() -> Unit)? = null,
    onClearAllSuppliers: (() -> Unit)? = null,
    isDarkTheme: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    modifier: Modifier = Modifier
) {
    val bgMain = if (isDarkTheme) AppDarkBackground else M3BgLight
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember { mutableStateOf("All Categories") }
    var selectedStatusFilter by remember { mutableStateOf("All Partners") }
    var isCategoryDropdownOpen by remember { mutableStateOf(false) }
    var isStatusDropdownOpen by remember { mutableStateOf(false) }

    var showAddEditDialog by remember { mutableStateOf(false) }
    var showReportsSheet by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var isTopMenuOpen by remember { mutableStateOf(false) }
    var editingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var supplierToDelete by remember { mutableStateOf<SupplierEntity?>(null) }

    val categoryOptions = listOf("All Categories", "Food & Beverage", "Hardware", "Seafood", "Pantry", "Produce")
    val statusOptions = listOf("All Partners", "Open Orders", "No Open Orders")

    val filteredSuppliers = remember(suppliers, searchQuery, selectedCategoryFilter, selectedStatusFilter, openOrdersMap) {
        suppliers.filter { s ->
            val matchesQuery = searchQuery.isBlank() ||
                    s.name.contains(searchQuery, ignoreCase = true) ||
                    s.contactName.contains(searchQuery, ignoreCase = true) ||
                    s.email.contains(searchQuery, ignoreCase = true) ||
                    s.address.contains(searchQuery, ignoreCase = true) ||
                    s.id.contains(searchQuery, ignoreCase = true)

            val matchesCategory = selectedCategoryFilter == "All Categories" ||
                    s.note.contains(selectedCategoryFilter, ignoreCase = true) ||
                    (selectedCategoryFilter == "Seafood" && s.name.contains("Seafood", ignoreCase = true))

            val openCount = openOrdersMap[s.id] ?: 0
            val matchesStatus = when (selectedStatusFilter) {
                "Open Orders" -> openCount > 0
                "No Open Orders" -> openCount == 0
                else -> true
            }

            matchesQuery && matchesCategory && matchesStatus
        }
    }

    if (showReportsSheet) {
        SubmittedReportsBottomSheet(
            reports = submittedReports,
            isDarkTheme = isDarkTheme,
            onDismiss = { showReportsSheet = false }
        )
    }

    Scaffold(
        containerColor = bgMain,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Suppliers (${suppliers.size})",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = textPrimary
                        )
                    }
                },
                actions = {
                    // Reports Pill Button with live badge
                    Surface(
                        onClick = { showReportsSheet = true },
                        shape = RoundedCornerShape(999.dp),
                        color = if (isDarkTheme) AppRose.copy(alpha = 0.2f) else M3StatusErrorBg,
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ReportProblem,
                                contentDescription = "Reports",
                                tint = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFEF4444),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Reports",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFEF4444)
                            )
                            if (submittedReports.isNotEmpty()) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFEF4444)
                                ) {
                                    Text(
                                        text = "${submittedReports.size}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    // Connect Pill Button (Connect by ID/Phone)
                    if (onOpenConnectPartner != null) {
                        Surface(
                            onClick = onOpenConnectPartner,
                            shape = RoundedCornerShape(999.dp),
                            color = AppPrimary,
                            contentColor = Color.White,
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PersonAdd,
                                    contentDescription = "Connect",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Connect",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    if (onClearAllSuppliers != null) {
                        Box {
                            IconButton(onClick = { isTopMenuOpen = true }, modifier = Modifier.size(40.dp)) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Options",
                                    tint = textPrimary
                                )
                            }

                            DropdownMenu(
                                expanded = isTopMenuOpen,
                                onDismissRequest = { isTopMenuOpen = false },
                                modifier = Modifier.background(cardBg)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Clear All Suppliers", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold) },
                                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp)) },
                                    onClick = {
                                        isTopMenuOpen = false
                                        showClearAllConfirm = true
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(4.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = bgMain
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Search Input Field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search supplier name, contact, or city...", color = textSecondary) },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = textSecondary)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear", tint = textSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary,
                    focusedBorderColor = AppPrimary,
                    unfocusedBorderColor = cardBorder,
                    focusedContainerColor = cardBg,
                    unfocusedContainerColor = cardBg
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Dual Dropdown Filters Side-by-Side: [ Category ˅ ] [ Order Status ˅ ]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Category Dropdown
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = { isCategoryDropdownOpen = true },
                        shape = RoundedCornerShape(12.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedCategoryFilter,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = isCategoryDropdownOpen,
                        onDismissRequest = { isCategoryDropdownOpen = false },
                        modifier = Modifier.background(cardBg)
                    ) {
                        categoryOptions.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat, fontSize = 13.sp) },
                                onClick = {
                                    selectedCategoryFilter = cat
                                    isCategoryDropdownOpen = false
                                }
                            )
                        }
                    }
                }

                // Order Status Dropdown
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = { isStatusDropdownOpen = true },
                        shape = RoundedCornerShape(12.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedStatusFilter,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = isStatusDropdownOpen,
                        onDismissRequest = { isStatusDropdownOpen = false },
                        modifier = Modifier.background(cardBg)
                    ) {
                        statusOptions.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st, fontSize = 13.sp) },
                                onClick = {
                                    selectedStatusFilter = st
                                    isStatusDropdownOpen = false
                                }
                            )
                        }
                    }
                }
            }

            // Suppliers List
            if (filteredSuppliers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.LocalShipping,
                            contentDescription = null,
                            tint = textSecondary,
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "No suppliers found",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(filteredSuppliers, key = { it.id }) { supplier ->
                        val openOrdersCount = openOrdersMap[supplier.id] ?: 0
                        CompactSupplierCard(
                            supplier = supplier,
                            openOrdersCount = openOrdersCount,
                            isDarkTheme = isDarkTheme,
                            onEdit = {
                                editingSupplier = supplier
                                showAddEditDialog = true
                            },
                            onDelete = onDeleteSupplier?.let { { supplierToDelete = supplier } },
                            onOrder = { onNewPurchaseOrder(supplier) },
                            onReportIssue = onReportIssue?.let { handler -> { handler(supplier) } }
                        )
                    }
                }
            }
        }
    }

    if (showAddEditDialog) {
        SupplierAddEditDialog(
            supplier = editingSupplier,
            isDarkTheme = isDarkTheme,
            onDismiss = { showAddEditDialog = false },
            onConfirm = { saved ->
                onSaveSupplier(saved)
                showAddEditDialog = false
            }
        )
    }

    // Delete Supplier Confirmation Modal
    if (supplierToDelete != null) {
        val target = supplierToDelete!!
        val deleteSheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { supplierToDelete = null },
            sheetState = deleteSheetState,
            containerColor = if (isDarkTheme) AppDarkSurface else Color.White,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = {
                BottomSheetDefaults.DragHandle(color = textSecondary.copy(alpha = 0.4f))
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
                    text = "Remove '${target.name}'?",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                Text(
                    text = "This removes the supplier from your directory.",
                    fontSize = 13.5.sp,
                    color = textSecondary
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { supplierToDelete = null },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Cancel", color = textSecondary)
                    }
                    Button(
                        onClick = {
                            onDeleteSupplier?.invoke(target)
                            supplierToDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.3f).height(48.dp)
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Remove Supplier", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Clear All Suppliers Confirmation Modal
    if (showClearAllConfirm) {
        val clearSheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showClearAllConfirm = false },
            sheetState = clearSheetState,
            containerColor = if (isDarkTheme) AppDarkSurface else Color.White,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = {
                BottomSheetDefaults.DragHandle(color = textSecondary.copy(alpha = 0.4f))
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
                    text = "Clear All Suppliers?",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                Text(
                    text = "This will remove all ${suppliers.size} suppliers from your directory. You can reconnect suppliers anytime.",
                    fontSize = 13.5.sp,
                    color = textSecondary
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showClearAllConfirm = false },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Cancel", color = textSecondary)
                    }
                    Button(
                        onClick = {
                            onClearAllSuppliers?.invoke()
                            showClearAllConfirm = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.3f).height(48.dp)
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clear All", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Compact Supplier Card according to Section 4:
 * - Avatar, Name, ⋯ Overflow Menu (Edit Supplier Details, Report an Issue, Remove Supplier)
 * - Contact · City · Code
 * - Category pill + Open Order Count Badge (only if openOrders > 0)
 * - Bottom row: Catalog count + single "Order" button.
 */
@Composable
private fun CompactSupplierCard(
    supplier: SupplierEntity,
    openOrdersCount: Int,
    isDarkTheme: Boolean = false,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onOrder: () -> Unit,
    onReportIssue: (() -> Unit)? = null
) {
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else Color(0xFFE2E8F0)
    var isMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Row 1: Avatar + Name + ⋯ Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = AppPrimary,
                        modifier = Modifier.size(38.dp)
                    ) {
                        val supplierInitials = remember(supplier.name) {
                            val parts = supplier.name.trim().split(SUPPLIER_MGMT_WHITESPACE_REGEX).filter { it.isNotEmpty() }
                            if (parts.size >= 2) {
                                "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
                            } else {
                                supplier.name.trim().take(2).uppercase().ifBlank { "SP" }
                            }
                        }
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = supplierInitials,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Spacer(Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = supplier.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        val cleanContact = supplier.contactName.replace(" (Supplier)", "").trim()
                        val subtitleParts = listOfNotNull(
                            cleanContact.takeIf { it.isNotBlank() && !it.equals(supplier.name.trim(), ignoreCase = true) },
                            supplier.address.trim().ifBlank { null },
                            supplier.phone.trim().ifBlank { supplier.email.trim().ifBlank { null } }
                        )
                        Text(
                            text = subtitleParts.joinToString(" · ").ifBlank {
                                if (supplier.isActive) "Active Partner" else "Inactive Partner"
                            },
                            fontSize = 11.5.sp,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // ⋯ Overflow Menu
                Box {
                    IconButton(
                        onClick = { isMenuExpanded = true },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreHoriz,
                            contentDescription = "Options",
                            tint = textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = isMenuExpanded,
                        onDismissRequest = { isMenuExpanded = false },
                        modifier = Modifier.background(cardBg)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit Supplier Details") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            onClick = {
                                isMenuExpanded = false
                                onEdit()
                            }
                        )
                        if (onReportIssue != null) {
                            DropdownMenuItem(
                                text = { Text("Report an Issue") },
                                leadingIcon = { Icon(Icons.Outlined.ReportProblem, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp)) },
                                onClick = {
                                    isMenuExpanded = false
                                    onReportIssue()
                                }
                            )
                        }
                        if (onDelete != null) {
                            DropdownMenuItem(
                                text = { Text("Remove Supplier", color = Color(0xFFEF4444)) },
                                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp)) },
                                onClick = {
                                    isMenuExpanded = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Row 2: Category Pill (only if real note exists) + Open Order Count Badge
            if (supplier.note.isNotBlank() || openOrdersCount > 0) {
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (supplier.note.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.22f) else AppPrimaryContainer
                        ) {
                            Text(
                                text = supplier.note,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) AppPrimaryLight else AppPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (openOrdersCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = M3PrimaryPurple.copy(alpha = if (isDarkTheme) 0.24f else 0.14f)
                        ) {
                            Text(
                                text = "$openOrdersCount open order${if (openOrdersCount > 1) "s" else ""}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) AppPrimaryLight else M3PrimaryPurple,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = cardBorder)
            Spacer(Modifier.height(10.dp))

            // Row 3: Real Contact Info + Single "Order" Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = supplier.phone.ifBlank { supplier.email.ifBlank { "No contact info" } },
                    fontSize = 12.sp,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )

                // Single "Order" Button
                Button(
                    onClick = onOrder,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = M3PrimaryPurple,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.height(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddShoppingCart,
                        contentDescription = "Order",
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Order",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private val SUPPLIER_MGMT_WHITESPACE_REGEX = Regex("\\s+")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplierAddEditDialog(
    supplier: SupplierEntity?,
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (SupplierEntity) -> Unit
) {
    var name by remember(supplier) { mutableStateOf(supplier?.name ?: "") }
    var contactName by remember(supplier) { mutableStateOf(supplier?.contactName ?: "") }
    var phone by remember(supplier) { mutableStateOf(supplier?.phone ?: "") }
    var email by remember(supplier) { mutableStateOf(supplier?.email ?: "") }
    var address by remember(supplier) { mutableStateOf(supplier?.address ?: "") }
    var note by remember(supplier) { mutableStateOf(supplier?.note ?: "") }

    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBg = if (isDarkTheme) AppDarkSurface else Color.White
    val fieldBg = if (isDarkTheme) AppDarkCard else M3TonalBlueSurfaceAlt
    val fieldBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val supplierFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = textPrimary,
        unfocusedTextColor = textPrimary,
        focusedLabelColor = M3PrimaryPurple,
        unfocusedLabelColor = textSecondary,
        focusedBorderColor = M3PrimaryPurple,
        unfocusedBorderColor = fieldBorder,
        focusedContainerColor = fieldBg,
        unfocusedContainerColor = fieldBg,
        cursorColor = M3PrimaryPurple
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = textSecondary.copy(alpha = 0.4f))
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
                text = if (supplier == null) "Add Supplier" else "Edit Supplier Details",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Supplier Name *") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = supplierFieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = contactName,
                onValueChange = { contactName = it },
                label = { Text("Contact Person") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = supplierFieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = supplierFieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = supplierFieldColors,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("City / Address") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = supplierFieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Category / Note") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = supplierFieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val updated = (supplier ?: SupplierEntity(name = name)).copy(
                            name = name.trim(),
                            contactName = contactName.trim(),
                            phone = phone.trim(),
                            email = email.trim(),
                            address = address.trim(),
                            note = note.trim(),
                            updatedAt = System.currentTimeMillis()
                        )
                        onConfirm(updated)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = M3PrimaryPurple,
                    contentColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(if (supplier == null) "Save Supplier" else "Update Supplier", fontWeight = FontWeight.Bold)
            }
        }
    }
}
