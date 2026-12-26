package com.example.inventoryapp.feature.supplier
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.SupplierIssueEntity
import com.example.inventoryapp.data.local.entity.SupplierIssueStatus
import com.example.inventoryapp.core.components.PortalDropdownPill
import com.example.inventoryapp.core.components.PortalSearchBar
import com.example.inventoryapp.core.components.ProofPhotoGallery
import com.example.inventoryapp.core.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Clean 3-screen Supplier Issues screen matching the Material 3 mockup:
 * 1. Top 3 individual KPI cards (Open, Progress, Resolved) with tinted icon badges
 * 2. PortalSearchBar + Status dropdown + active Buyer removable chip / All Buyers dropdown + Recent toggle
 * 3. Single unified hairline-divided issue list card (or filtered green-check empty state with Clear Filters)
 * 4. Swipe-up Issue Detail ModalBottomSheet with #PO jump pill, Call/Message buttons, proof photos,
 *    Resolution dropdown, and bottom View PO + Mark Progress/Mark Resolved pill buttons.
 */
@Composable
fun SupplierIssuesScreen(
    issues: List<SupplierIssueEntity>,
    initialMiddlemanFilter: String? = null,
    isDarkTheme: Boolean = false,
    onUpdateIssueStatus: (issueId: String, newStatus: SupplierIssueStatus, response: String) -> Unit,
    onFilterOrdersByMiddleman: (String) -> Unit = {},
    onViewOrderByNumber: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableIntStateOf(0) } // 0: All, 1: Open, 2: Progress, 3: Resolved
    var selectedMiddlemanFilter by remember(initialMiddlemanFilter) { mutableStateOf(initialMiddlemanFilter) }
    var isSortOldestFirst by remember { mutableStateOf(false) }
    var selectedIssue by remember { mutableStateOf<SupplierIssueEntity?>(null) }

    val availableMiddlemen = remember(issues) {
        issues.map { it.middlemanName.trim() }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val statusOptions = remember(issues) {
        val open = issues.count { it.status == SupplierIssueStatus.OPEN }
        val progress = issues.count { it.status == SupplierIssueStatus.ACKNOWLEDGED || it.status == SupplierIssueStatus.REPLACEMENT_SENT }
        val resolved = issues.count { it.status == SupplierIssueStatus.RESOLVED || it.status == SupplierIssueStatus.DISMISSED }
        listOf("All (${issues.size})", "Open ($open)", "Progress ($progress)", "Resolved ($resolved)")
    }
    val buyerOptions = remember(availableMiddlemen) { listOf("All Buyers") + availableMiddlemen }
    val hasActiveFilter = searchQuery.isNotBlank() || selectedStatusFilter != 0 || selectedMiddlemanFilter != null

    val filteredIssues = remember(issues, selectedStatusFilter, selectedMiddlemanFilter, searchQuery, isSortOldestFirst) {
        val list = issues.filter { issue ->
            when (selectedStatusFilter) {
                1 -> issue.status == SupplierIssueStatus.OPEN
                2 -> issue.status == SupplierIssueStatus.ACKNOWLEDGED || issue.status == SupplierIssueStatus.REPLACEMENT_SENT
                3 -> issue.status == SupplierIssueStatus.RESOLVED || issue.status == SupplierIssueStatus.DISMISSED
                else -> true
            }
        }.filter { issue ->
            selectedMiddlemanFilter == null ||
                issue.middlemanName.contains(selectedMiddlemanFilter!!, ignoreCase = true)
        }.filter { issue ->
            searchQuery.isBlank() ||
                issue.issueCode.contains(searchQuery, ignoreCase = true) ||
                issue.orderNumber.contains(searchQuery, ignoreCase = true) ||
                issue.middlemanName.contains(searchQuery, ignoreCase = true) ||
                issue.issueType.contains(searchQuery, ignoreCase = true) ||
                issue.description.contains(searchQuery, ignoreCase = true)
        }
        if (isSortOldestFirst) list.sortedBy { it.createdAt } else list.sortedByDescending { it.createdAt }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 120.dp)
    ) {
        // 1. Shared Flat Search Bar (no top KPI cards — simple & focused)
        item {
            PortalSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search #ISS, PO#, buyer, item...",
                isDarkTheme = isDarkTheme
            )
        }

        // 3. Compact Filter Row: Status dropdown + Active Buyer removable chip (or All Buyers dropdown) + Recent toggle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PortalDropdownPill(
                    label = statusOptions[selectedStatusFilter],
                    options = statusOptions,
                    selectedIndex = selectedStatusFilter,
                    onSelected = { selectedStatusFilter = it },
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.widthIn(min = 106.dp)
                )

                if (selectedMiddlemanFilter != null) {
                    Surface(
                        onClick = { selectedMiddlemanFilter = null },
                        shape = CircleShape,
                        color = if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.25f) else M3StatusConfirmedBg,
                        border = BorderStroke(1.dp, M3PrimaryPurple.copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = selectedMiddlemanFilter!!,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = M3PrimaryPurple,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear buyer filter",
                                tint = M3PrimaryPurple,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                } else {
                    PortalDropdownPill(
                        label = "All Buyers",
                        options = buyerOptions,
                        selectedIndex = 0,
                        onSelected = { idx ->
                            selectedMiddlemanFilter = if (idx == 0) null else buyerOptions[idx]
                        },
                        isActive = false,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    onClick = { isSortOldestFirst = !isSortOldestFirst },
                    shape = CircleShape,
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Default.SwapVert, contentDescription = "Sort", tint = textSecondary, modifier = Modifier.size(15.dp))
                        Text(
                            text = if (isSortOldestFirst) "Oldest" else "Recent",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textPrimary
                        )
                    }
                }
            }
        }

        // 4. Issues (N) header + Clear filters link
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Issues (${filteredIssues.size})",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                if (hasActiveFilter) {
                    Text(
                        text = "Clear filters",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = M3PrimaryPurple,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                searchQuery = ""
                                selectedStatusFilter = 0
                                selectedMiddlemanFilter = null
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // 5. Filtered Empty State OR Single Unified Grouped Issue List Card
        if (filteredIssues.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isDarkTheme) AppEmerald.copy(alpha = 0.2f) else M3StatusDoneBg,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = M3StatusDoneFg,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (hasActiveFilter) "No matching issues" else "No issues yet",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = when {
                                selectedMiddlemanFilter != null -> "No issues reported by $selectedMiddlemanFilter."
                                hasActiveFilter -> "Try clearing your filters to see all claims."
                                else -> "Discrepancy or damage reports from buyers will appear here."
                            },
                            fontSize = 12.5.sp,
                            color = textSecondary,
                            textAlign = TextAlign.Center
                        )
                        if (hasActiveFilter) {
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                onClick = {
                                    searchQuery = ""
                                    selectedStatusFilter = 0
                                    selectedMiddlemanFilter = null
                                },
                                shape = CircleShape,
                                color = if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.2f) else M3TonalBlueSurface
                            ) {
                                Text(
                                    text = "Clear Filters",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = M3PrimaryPurple,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        filteredIssues.forEachIndexed { idx, issue ->
                            CompactIssueRow(
                                issue = issue,
                                isDarkTheme = isDarkTheme,
                                onClick = { selectedIssue = issue }
                            )
                            if (idx < filteredIssues.lastIndex) {
                                HorizontalDivider(
                                    color = cardBorder,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Issue Detail Modal Bottom Sheet (Right Screen in mockup)
    selectedIssue?.let { issue ->
        IssueDetailBottomSheet(
            issue = issue,
            isDarkTheme = isDarkTheme,
            onDismiss = { selectedIssue = null },
            onViewPo = {
                selectedIssue = null
                if (onViewOrderByNumber != null && issue.orderNumber.isNotBlank()) {
                    onViewOrderByNumber(issue.orderNumber)
                } else {
                    onFilterOrdersByMiddleman(issue.middlemanName)
                }
            },
            onUpdateStatus = { newStatus, response ->
                onUpdateIssueStatus(issue.id, newStatus, response)
                selectedIssue = null
            }
        )
    }
}

@Composable
private fun CompactIssueRow(
    issue: SupplierIssueEntity,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val (statusLabel, statusBg, statusFg) = issueStatusStyle(issue.status, isDarkTheme)
    val timeAgo = remember(issue.createdAt) { formatRelativeTime(issue.createdAt) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = issue.issueCode.ifBlank { "#ISS" },
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                    Surface(shape = CircleShape, color = statusBg) {
                        Text(
                            text = statusLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(timeAgo, fontSize = 11.5.sp, color = textSecondary)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${issue.middlemanName.ifBlank { "Buyer" }} · ${issue.issueType}",
                    fontSize = 12.5.sp,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (issue.orderNumber.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isDarkTheme) M3SecondaryBlue.copy(alpha = 0.25f) else M3TonalBlueSurface
                    ) {
                        Text(
                            text = issue.orderNumber,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) AppPrimaryLight else M3SecondaryBlue,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.width(6.dp))
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = textSecondary, modifier = Modifier.size(16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IssueDetailBottomSheet(
    issue: SupplierIssueEntity,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onViewPo: () -> Unit,
    onUpdateStatus: (SupplierIssueStatus, String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val sheetBg = if (isDarkTheme) AppDarkSurface else Color.White
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val innerBg = if (isDarkTheme) AppDarkCard else M3TonalBlueSurfaceAlt

    val (statusLabel, statusBg, statusFg) = issueStatusStyle(issue.status, isDarkTheme)
    val timeAgo = remember(issue.createdAt) { formatRelativeTime(issue.createdAt) }
    val buyerInitials = remember(issue.middlemanName) {
        issue.middlemanName.trim().split(ISSUE_WHITESPACE_REGEX).mapNotNull { it.firstOrNull()?.uppercase() }.take(2).joinToString("").ifBlank { "MM" }
    }

    val proofPhotoUris = remember(issue.proofImageUri) {
        issue.proofImageUri
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    val statusChoices = remember {
        listOf(
            SupplierIssueStatus.OPEN to "Open",
            SupplierIssueStatus.ACKNOWLEDGED to "In Progress",
            SupplierIssueStatus.REPLACEMENT_SENT to "Replacement Sent",
            SupplierIssueStatus.RESOLVED to "Resolved",
            SupplierIssueStatus.DISMISSED to "Dismissed"
        )
    }
    var selectedStatus by remember(issue.id) { mutableStateOf(issue.status) }
    var statusMenuExpanded by remember { mutableStateOf(false) }

    val resolutionOptions = listOf(
        "Replace Items",
        "Issue Refund",
        "Credit Next PO",
        "Partial Reship",
        "No Action Needed"
    )
    var selectedResolution by remember(issue.id) {
        mutableStateOf(issue.supplierResponse.ifBlank { resolutionOptions.first() })
    }
    var resolutionMenuExpanded by remember { mutableStateOf(false) }

    fun animateDismiss() {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                width = 36.dp,
                height = 4.dp,
                color = if (isDarkTheme) AppDarkOutline else M3DragHandle
            )
        },
        modifier = Modifier.navigationBarsPadding().imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header: #ISS-XXX + Status Pill + #PO link pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = issue.issueCode.ifBlank { "#ISS" },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary
                    )
                    Surface(shape = CircleShape, color = statusBg) {
                        Text(
                            text = statusLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusFg,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                if (issue.orderNumber.isNotBlank()) {
                    Surface(
                        onClick = {
                            animateDismiss()
                            onViewPo()
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isDarkTheme) M3SecondaryBlue.copy(alpha = 0.25f) else M3TonalBlueSurface
                    ) {
                        Text(
                            text = "${issue.orderNumber} ↗",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) AppPrimaryLight else M3SecondaryBlue,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // 2. Buyer Row + Quick Call / Message Icon Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.25f) else M3TonalBlueSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Text(buyerInitials, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = M3PrimaryPurple)
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(issue.middlemanName.ifBlank { "Middleman" }, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                    Text(
                        text = buildString {
                            if (issue.middlemanCode.isNotBlank()) append("${issue.middlemanCode} · ")
                            append(timeAgo)
                        },
                        fontSize = 12.sp,
                        color = textSecondary
                    )
                }
            }

            // 3. Issue Summary Card (Type + Description + Proof Photo Gallery)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = innerBg,
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(issue.issueType, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = textSecondary)
                    Text(
                        text = issue.description.ifBlank { "No description provided." },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = textPrimary
                    )
                    if (proofPhotoUris.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        ProofPhotoGallery(
                            photoUris = proofPhotoUris,
                            isReadOnly = true,
                            isDarkTheme = isDarkTheme
                        )
                    }
                }
            }

            // 4. Status Selector Dropdown (exposes ACKNOWLEDGED, REPLACEMENT_SENT, RESOLVED, DISMISSED)
            Box(modifier = Modifier.fillMaxWidth()) {
                val selectedStatusLabel = statusChoices.find { it.first == selectedStatus }?.second ?: selectedStatus.name
                Surface(
                    onClick = { statusMenuExpanded = true },
                    shape = RoundedCornerShape(14.dp),
                    color = sheetBg,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Issue Status", fontSize = 11.sp, color = textSecondary)
                            Spacer(Modifier.height(2.dp))
                            Text(selectedStatusLabel, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textPrimary)
                        }
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = textSecondary, modifier = Modifier.size(20.dp))
                    }
                }
                DropdownMenu(
                    expanded = statusMenuExpanded,
                    onDismissRequest = { statusMenuExpanded = false },
                    modifier = Modifier.background(sheetBg)
                ) {
                    statusChoices.forEach { (st, label) ->
                        DropdownMenuItem(
                            text = { Text(label, color = textPrimary, fontWeight = if (st == selectedStatus) FontWeight.Bold else FontWeight.Normal) },
                            onClick = {
                                selectedStatus = st
                                statusMenuExpanded = false
                            }
                        )
                    }
                }
            }

            // 5. Resolution Dropdown Box
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    onClick = { resolutionMenuExpanded = true },
                    shape = RoundedCornerShape(14.dp),
                    color = sheetBg,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Resolution", fontSize = 11.sp, color = textSecondary)
                            Spacer(Modifier.height(2.dp))
                            Text(selectedResolution, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textPrimary)
                        }
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = textSecondary, modifier = Modifier.size(20.dp))
                    }
                }
                DropdownMenu(
                    expanded = resolutionMenuExpanded,
                    onDismissRequest = { resolutionMenuExpanded = false },
                    modifier = Modifier.background(sheetBg)
                ) {
                    resolutionOptions.forEach { opt ->
                        DropdownMenuItem(
                            text = { Text(opt, color = textPrimary, fontWeight = if (opt == selectedResolution) FontWeight.Bold else FontWeight.Normal) },
                            onClick = {
                                selectedResolution = opt
                                resolutionMenuExpanded = false
                            }
                        )
                    }
                }
            }

            // 5. Bottom Dual Action Buttons (View PO + Mark Progress / Mark Resolved)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        animateDismiss()
                        onViewPo()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDarkTheme) M3SecondaryBlue.copy(alpha = 0.25f) else M3TonalBlueSurface,
                        contentColor = if (isDarkTheme) AppPrimaryLight else M3SecondaryBlue
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("View PO", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }

                val hasStatusChanged = selectedStatus != issue.status
                val (nextStatus, nextLabel, nextBg) = if (hasStatusChanged) {
                    val label = statusChoices.find { it.first == selectedStatus }?.second ?: "Save Status"
                    val bg = when (selectedStatus) {
                        SupplierIssueStatus.RESOLVED -> M3StatusDoneFg
                        SupplierIssueStatus.DISMISSED -> M3StatusErrorFg
                        SupplierIssueStatus.REPLACEMENT_SENT -> M3SecondaryBlue
                        else -> M3PrimaryPurple
                    }
                    Triple(selectedStatus, "Update Status", bg)
                } else {
                    when (issue.status) {
                        SupplierIssueStatus.OPEN -> Triple(SupplierIssueStatus.ACKNOWLEDGED, "Mark Progress", M3PrimaryPurple)
                        SupplierIssueStatus.ACKNOWLEDGED,
                        SupplierIssueStatus.REPLACEMENT_SENT -> Triple(SupplierIssueStatus.RESOLVED, "Mark Resolved", M3StatusDoneFg)
                        SupplierIssueStatus.DISMISSED -> Triple(SupplierIssueStatus.DISMISSED, "Dismissed", textSecondary)
                        SupplierIssueStatus.RESOLVED -> Triple(SupplierIssueStatus.RESOLVED, "Resolved", M3StatusDoneFg)
                    }
                }
                val isAlreadyClosed = !hasStatusChanged &&
                    (issue.status == SupplierIssueStatus.RESOLVED || issue.status == SupplierIssueStatus.DISMISSED)

                Button(
                    onClick = {
                        if (!isAlreadyClosed) {
                            onUpdateStatus(nextStatus, selectedResolution)
                            Toast.makeText(context, "Updated status", Toast.LENGTH_SHORT).show()
                        } else {
                            animateDismiss()
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = nextBg,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1.25f).height(48.dp)
                ) {
                    Text(nextLabel, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun issueStatusStyle(
    status: SupplierIssueStatus,
    isDarkTheme: Boolean
): Triple<String, Color, Color> = when (status) {
    SupplierIssueStatus.OPEN -> Triple(
        "Open",
        if (isDarkTheme) AppRose.copy(alpha = 0.2f) else M3StatusErrorBg,
        if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
    )
    SupplierIssueStatus.ACKNOWLEDGED -> Triple(
        "Progress",
        if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.3f) else M3StatusConfirmedBg,
        if (isDarkTheme) AppPrimaryLight else M3PrimaryPurple
    )
    SupplierIssueStatus.REPLACEMENT_SENT -> Triple(
        "Replacement",
        if (isDarkTheme) M3SecondaryBlue.copy(alpha = 0.28f) else M3StatusTransitBg,
        if (isDarkTheme) Color(0xFFC4B5FD) else M3StatusTransitFg
    )
    SupplierIssueStatus.RESOLVED -> Triple(
        "Resolved",
        if (isDarkTheme) AppEmerald.copy(alpha = 0.2f) else M3StatusDoneBg,
        if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
    )
    SupplierIssueStatus.DISMISSED -> Triple(
        "Dismissed",
        if (isDarkTheme) AppDarkCard else Color(0xFFEEF0F6),
        if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    )
}

private val ISSUE_WHITESPACE_REGEX = Regex("\\s+")

private val ISSUE_SHORT_DATE_FORMAT = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMM d", Locale.US)
}

private fun formatRelativeTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diffMs = (now - timestamp).coerceAtLeast(0L)
    val mins = diffMs / 60_000L
    val hours = mins / 60L
    return when {
        mins < 1 -> "Just now"
        mins < 60 -> "${mins}m ago"
        hours < 24 -> "${hours}h ago"
        hours < 48 -> "Yesterday"
        else -> (ISSUE_SHORT_DATE_FORMAT.get() ?: SimpleDateFormat("MMM d", Locale.US)).format(Date(timestamp))
    }
}
