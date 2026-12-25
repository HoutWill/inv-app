package com.example.inventoryapp.feature.supplier
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.PartnerConnectionWithUser
import com.example.inventoryapp.data.local.entity.PurchaseOrderEntity
import com.example.inventoryapp.data.local.entity.PurchaseOrderStatus
import com.example.inventoryapp.data.local.entity.SupplierIssueEntity
import com.example.inventoryapp.data.local.entity.SupplierIssueStatus
import com.example.inventoryapp.data.local.entity.UserEntity
import com.example.inventoryapp.data.local.entity.UserRole
import com.example.inventoryapp.core.components.PortalDropdownPill
import com.example.inventoryapp.core.components.PortalEmptyState
import com.example.inventoryapp.core.components.PortalSearchBar
import com.example.inventoryapp.core.theme.*
import kotlinx.coroutines.launch
import java.util.Locale

data class MiddlemanDirectoryEntry(
    val id: String,
    val displayName: String,
    val uniqueCode: String,
    val email: String,
    val phone: String,
    val isConnectedPartner: Boolean,
    val connectionId: String? = null,
    val ordersCount: Int,
    val activeOrdersCount: Int,
    val totalVolumeUsd: Double,
    val openIssuesCount: Int,
    val totalIssuesCount: Int
)

/**
 * Combines connected partner Middlemen, registered Middleman user accounts,
 * and Middlemen appearing on Purchase Orders / Issue Reports into one deduplicated directory.
 */
fun buildMiddlemanDirectory(
    middlemanUsers: List<UserEntity>,
    activeConnections: List<PartnerConnectionWithUser>,
    orders: List<PurchaseOrderEntity>,
    issues: List<SupplierIssueEntity>
): List<MiddlemanDirectoryEntry> {
    val connectionByPartnerId = activeConnections
        .filter { it.partnerUser.role == UserRole.OWNER }
        .associateBy { it.partnerUser.id }

    val entriesById = linkedMapOf<String, MiddlemanDirectoryEntry>()

    // Deduplicate by id and normalized uniqueCode (fallback email/id) so buyers never appear twice
    val allUsers = (activeConnections.map { it.partnerUser } + middlemanUsers)
        .filter { it.role == UserRole.OWNER }
        .distinctBy { it.id }
        .distinctBy { u ->
            u.uniqueCode.trim().uppercase(Locale.ROOT)
                .ifBlank { u.email.trim().lowercase(Locale.ROOT).ifBlank { u.id } }
        }

    allUsers.forEach { u ->
        val cleanName = u.fullName.replace(" (Middle Man)", "").trim().ifBlank { u.fullName }
        val matchingOrders = orders.filter { order ->
            if (!order.middlemanId.isNullOrBlank()) {
                order.middlemanId == u.id
            } else {
                val pic = order.picSender.trim()
                pic.isNotBlank() && (
                    pic.contains(cleanName, ignoreCase = true) ||
                        cleanName.contains(pic, ignoreCase = true)
                    )
            }
        }
        val matchingIssues = issues.filter { iss ->
            iss.middlemanId == u.id ||
                (u.uniqueCode.isNotBlank() && iss.middlemanCode.equals(u.uniqueCode, ignoreCase = true)) ||
                iss.middlemanName.contains(cleanName, ignoreCase = true)
        }
        val conn = connectionByPartnerId[u.id]

        // Hide unrelated middleman accounts that are not connected and have no orders or issues
        if (conn == null && matchingOrders.isEmpty() && matchingIssues.isEmpty()) {
            return@forEach
        }

        entriesById[u.id] = MiddlemanDirectoryEntry(
            id = u.id,
            displayName = cleanName,
            uniqueCode = u.uniqueCode,
            email = u.email,
            phone = u.phoneNumber,
            isConnectedPartner = conn != null,
            connectionId = conn?.connection?.id,
            ordersCount = matchingOrders.size,
            activeOrdersCount = matchingOrders.count {
                it.status == PurchaseOrderStatus.PENDING ||
                    it.status == PurchaseOrderStatus.CONFIRMED ||
                    it.status == PurchaseOrderStatus.DELIVERED
            },
            totalVolumeUsd = matchingOrders.sumOf { it.totalAmount },
            openIssuesCount = matchingIssues.count {
                it.status == SupplierIssueStatus.OPEN ||
                    it.status == SupplierIssueStatus.ACKNOWLEDGED ||
                    it.status == SupplierIssueStatus.REPLACEMENT_SENT
            },
            totalIssuesCount = matchingIssues.size
        )
    }

    // Include any additional Middlemen appearing only on legacy orders without a middlemanId
    orders.filter { it.middlemanId.isNullOrBlank() }
        .map { it.picSender.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .forEach { pic ->
            val alreadyListed = entriesById.values.any {
                it.displayName.contains(pic, ignoreCase = true) || pic.contains(it.displayName, ignoreCase = true)
            }
            if (!alreadyListed) {
                val matchingOrders = orders.filter { it.middlemanId.isNullOrBlank() && it.picSender.equals(pic, ignoreCase = true) }
            val matchingIssues = issues.filter { it.middlemanName.contains(pic, ignoreCase = true) }
            val syntheticId = "mm_${pic.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
            entriesById[syntheticId] = MiddlemanDirectoryEntry(
                id = syntheticId,
                displayName = pic,
                uniqueCode = "",
                email = "",
                phone = "",
                isConnectedPartner = false,
                connectionId = null,
                ordersCount = matchingOrders.size,
                activeOrdersCount = matchingOrders.count {
                    it.status == PurchaseOrderStatus.PENDING ||
                        it.status == PurchaseOrderStatus.CONFIRMED ||
                        it.status == PurchaseOrderStatus.DELIVERED
                },
                totalVolumeUsd = matchingOrders.sumOf { it.totalAmount },
                openIssuesCount = matchingIssues.count { it.status == SupplierIssueStatus.OPEN },
                totalIssuesCount = matchingIssues.size
            )
        }
        }

    return entriesById.values.sortedWith(
        compareByDescending<MiddlemanDirectoryEntry> { it.openIssuesCount }
            .thenByDescending { it.isConnectedPartner }
            .thenByDescending { it.ordersCount }
    )
}

/**
 * Clean 2-Screen Middlemen Directory & Partner Detail Sheet:
 * - Directory View: Header + Connect pill, PortalSearchBar, Pending Request Accept/Decline cards,
 *   Buyers (N) + Status dropdown pill, single grouped hairline-divided list card (Linked/Unlinked pill + $volume >).
 * - Partner Detail Sheet: Avatar + Name + Linked pill, 2-column Orders/Volume card,
 *   Copy ID button, hairline action rows (View Orders, View Issues),
 *   and red Disconnect Partner action.
 */
@Composable
fun SupplierMiddlemenScreen(
    middlemen: List<MiddlemanDirectoryEntry>,
    orders: List<PurchaseOrderEntity>,
    issues: List<SupplierIssueEntity>,
    pendingPartnerRequestsCount: Int = 0,
    incomingRequests: List<PartnerConnectionWithUser> = emptyList(),
    isDarkTheme: Boolean = false,
    onOpenConnectPartner: () -> Unit = {},
    onAcceptRequest: (String) -> Unit = {},
    onDeclineRequest: (String) -> Unit = {},
    onDisconnectPartner: (String) -> Unit = {},
    onViewOrdersForMiddleman: (String) -> Unit = {},
    onViewIssuesForMiddleman: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableIntStateOf(0) } // 0: All, 1: Linked, 2: With Issues
    var selectedMiddleman by remember { mutableStateOf<MiddlemanDirectoryEntry?>(null) }
    var pendingDisconnect by remember { mutableStateOf<MiddlemanDirectoryEntry?>(null) }

    val linkedCount = remember(middlemen) { middlemen.count { it.isConnectedPartner } }
    val filterOptions = listOf("Status: All", "Linked", "With Issues")

    val filteredMiddlemen = remember(middlemen, searchQuery, selectedFilter) {
        middlemen.filter { mm ->
            when (selectedFilter) {
                1 -> mm.isConnectedPartner
                2 -> mm.openIssuesCount > 0 || mm.totalIssuesCount > 0
                else -> true
            }
        }.filter { mm ->
            searchQuery.isBlank() ||
                mm.displayName.contains(searchQuery, ignoreCase = true) ||
                mm.uniqueCode.contains(searchQuery, ignoreCase = true) ||
                mm.email.contains(searchQuery, ignoreCase = true) ||
                mm.phone.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 120.dp)
    ) {
        // 1. Header Row: Middlemen + subtitle + Connect purple pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Middlemen",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary
                    )
                    Text(
                        text = "${middlemen.size} ${if (middlemen.size == 1) "buyer" else "buyers"} · $linkedCount linked",
                        fontSize = 12.5.sp,
                        color = textSecondary
                    )
                }

                Button(
                    onClick = onOpenConnectPartner,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = M3PrimaryPurple,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.height(38.dp)
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Connect", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 2. Shared Flat Search Bar
        item {
            PortalSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search name, MID, phone...",
                isDarkTheme = isDarkTheme
            )
        }

        // 3. Pending Requests Section (only when incoming partner requests exist)
        if (incomingRequests.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PENDING REQUEST (${incomingRequests.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = textSecondary,
                        letterSpacing = 0.7.sp
                    )
                    incomingRequests.forEach { req ->
                        val partner = req.partnerUser
                        val reqName = partner.fullName.replace(" (Middle Man)", "").trim().ifBlank { partner.fullName }
                        val initials = reqName.trim().split(MIDDLEMAN_WHITESPACE_REGEX).mapNotNull { it.firstOrNull()?.uppercase() }.take(2).joinToString("").ifBlank { "MM" }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.25f) else M3TonalBlueSurface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(initials, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = M3PrimaryPurple)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(reqName, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = buildString {
                                            append(partner.uniqueCode.ifBlank { "MID" })
                                            if (partner.phoneNumber.isNotBlank()) append(" · ${partner.phoneNumber}")
                                        },
                                        fontSize = 11.sp,
                                        color = textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                OutlinedButton(
                                    onClick = { onDeclineRequest(req.connection.id) },
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, M3StatusErrorFg.copy(alpha = 0.45f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = M3StatusErrorFg),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Text("Decline", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(Modifier.width(6.dp))
                                Button(
                                    onClick = { onAcceptRequest(req.connection.id) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = M3PrimaryPurple, contentColor = Color.White),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Text("Accept", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Buyers (N) Header + Status Dropdown Pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Buyers (${filteredMiddlemen.size})",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )

                PortalDropdownPill(
                    label = filterOptions[selectedFilter],
                    options = filterOptions,
                    selectedIndex = selectedFilter,
                    onSelected = { selectedFilter = it },
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.widthIn(min = 120.dp)
                )
            }
        }

        // 5. Single Unified Grouped Buyer List Card (clean hairline-divided rows)
        if (filteredMiddlemen.isEmpty()) {
            item {
                PortalEmptyState(
                    icon = Icons.Outlined.Groups,
                    title = if (searchQuery.isNotBlank() || selectedFilter != 0) "No matching buyers" else "No buyers yet",
                    subtitle = if (searchQuery.isNotBlank() || selectedFilter != 0) {
                        "Try clearing your search or changing the status filter."
                    } else {
                        "Tap Connect to link with a middleman by MID code or phone."
                    },
                    isDarkTheme = isDarkTheme,
                    ctaLabel = if (searchQuery.isNotBlank() || selectedFilter != 0) null else "Connect",
                    onCtaClick = if (searchQuery.isNotBlank() || selectedFilter != 0) null else onOpenConnectPartner
                )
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
                        filteredMiddlemen.forEachIndexed { idx, entry ->
                            MiddlemanCompactRow(
                                entry = entry,
                                isDarkTheme = isDarkTheme,
                                onClick = { selectedMiddleman = entry }
                            )
                            if (idx < filteredMiddlemen.lastIndex) {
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

    // Partner Detail Modal Bottom Sheet (Right Screen in mockup)
    selectedMiddleman?.let { entry ->
        PartnerDetailBottomSheet(
            entry = entry,
            isDarkTheme = isDarkTheme,
            onDismiss = { selectedMiddleman = null },
            onViewOrders = {
                selectedMiddleman = null
                onViewOrdersForMiddleman(entry.displayName)
            },
            onViewIssues = {
                selectedMiddleman = null
                onViewIssuesForMiddleman(entry.displayName)
            },
            onDisconnect = entry.connectionId?.let {
                {
                    selectedMiddleman = null
                    pendingDisconnect = entry
                }
            }
        )
    }

    // Confirm Disconnect Partner Modal Bottom Sheet
    pendingDisconnect?.let { entry ->
        val connId = entry.connectionId
        if (connId != null) {
            ConfirmDisconnectPartnerSheet(
                partnerName = entry.displayName,
                isDarkTheme = isDarkTheme,
                onDismiss = { pendingDisconnect = null },
                onConfirm = {
                    pendingDisconnect = null
                    onDisconnectPartner(connId)
                }
            )
        } else {
            pendingDisconnect = null
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfirmDisconnectPartnerSheet(
    partnerName: String,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBg = if (isDarkTheme) AppDarkSurface else Color.White
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder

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
                text = "Disconnect '$partnerName'?",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary
            )
            Text(
                text = "You can reconnect with this buyer anytime using their partner code.",
                fontSize = 13.5.sp,
                color = textSecondary
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Cancel", color = textPrimary, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onConfirm,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppRose,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1.2f).height(48.dp)
                ) {
                    Text("Disconnect", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private val MIDDLEMAN_WHITESPACE_REGEX = Regex("\\s+")

@Composable
private fun MiddlemanCompactRow(
    entry: MiddlemanDirectoryEntry,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val initials = remember(entry.displayName) {
        entry.displayName.trim().split(MIDDLEMAN_WHITESPACE_REGEX).mapNotNull { it.firstOrNull()?.uppercase() }.take(2).joinToString("").ifBlank { "MM" }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.22f) else M3TonalBlueSurface),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (entry.isConnectedPartner) M3PrimaryPurple else textSecondary
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = entry.displayName,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = CircleShape,
                    color = if (entry.isConnectedPartner) {
                        if (isDarkTheme) AppEmerald.copy(alpha = 0.22f) else M3StatusDoneBg
                    } else {
                        if (isDarkTheme) AppDarkCard else Color(0xFFEEF0F6)
                    }
                ) {
                    Text(
                        text = if (entry.isConnectedPartner) "Linked" else "Unlinked",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (entry.isConnectedPartner) {
                            if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
                        } else {
                            textSecondary
                        },
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = listOfNotNull(
                    entry.uniqueCode.ifBlank { null },
                    "${entry.ordersCount} order${if (entry.ordersCount == 1) "" else "s"}"
                ).joinToString(" · "),
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                fontSize = 12.sp,
                color = textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.width(8.dp))

        Text(
            text = "$${String.format(Locale.US, "%,.0f", entry.totalVolumeUsd)}",
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = textSecondary,
            modifier = Modifier.size(16.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PartnerDetailBottomSheet(
    entry: MiddlemanDirectoryEntry,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onViewOrders: () -> Unit,
    onViewIssues: () -> Unit,
    onDisconnect: (() -> Unit)?
) {
    val context = LocalContext.current
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val sheetBg = if (isDarkTheme) AppDarkSurface else Color.White
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val tileBg = if (isDarkTheme) M3SecondaryBlue.copy(alpha = 0.2f) else M3TonalBlueSurface

    val initials = remember(entry.displayName) {
        entry.displayName.trim().split(MIDDLEMAN_WHITESPACE_REGEX).mapNotNull { it.firstOrNull()?.uppercase() }.take(2).joinToString("").ifBlank { "MM" }
    }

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header: Avatar + Name + Linked pill + MID · Phone
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.25f) else M3TonalBlueSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Text(initials, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = M3PrimaryPurple)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(entry.displayName, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Surface(
                            shape = CircleShape,
                            color = if (entry.isConnectedPartner) {
                                if (isDarkTheme) AppEmerald.copy(alpha = 0.22f) else M3StatusDoneBg
                            } else {
                                if (isDarkTheme) AppDarkCard else Color(0xFFEEF0F6)
                            }
                        ) {
                            Text(
                                text = if (entry.isConnectedPartner) "Linked" else "Unlinked",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (entry.isConnectedPartner) {
                                    if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg
                                } else {
                                    textSecondary
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = listOfNotNull(
                            entry.uniqueCode.ifBlank { null },
                            entry.phone.ifBlank { null }
                        ).joinToString(" · ").ifBlank { entry.email.ifBlank { "Buyer" } },
                        fontSize = 12.5.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 2. Single Grouped 2-Column Stats Card (Orders | Volume)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = sheetBg,
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Orders", fontSize = 11.5.sp, color = textSecondary)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${entry.ordersCount}",
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                    }
                    Box(modifier = Modifier.width(1.dp).height(30.dp).background(borderCol))
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Volume", fontSize = 11.5.sp, color = textSecondary)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "$${String.format(Locale.US, "%,.0f", entry.totalVolumeUsd)}",
                            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = M3StatusDoneFg
                        )
                    }
                }
            }

            // 3. Copy ID Quick Action Button
            if (entry.uniqueCode.isNotBlank()) {
                Surface(
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("Partner ID", entry.uniqueCode))
                        Toast.makeText(context, "Copied ${entry.uniqueCode}", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = tileBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Copy ID",
                            tint = if (isDarkTheme) AppPrimaryLight else M3SecondaryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Copy ID (${entry.uniqueCode})",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDarkTheme) AppPrimaryLight else M3SecondaryBlue
                        )
                    }
                }
            }

            // 4. Clean Hairline-Divided Action Rows (View Orders | View Issues)
            Column(modifier = Modifier.fillMaxWidth()) {
                PartnerActionRow(
                    icon = Icons.Outlined.ShoppingBag,
                    label = "View Orders",
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    onClick = {
                        animateDismiss()
                        onViewOrders()
                    }
                )
                HorizontalDivider(color = borderCol)
                PartnerActionRow(
                    icon = Icons.Outlined.ErrorOutline,
                    label = "View Issues",
                    trailingText = "${entry.totalIssuesCount}",
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    onClick = {
                        animateDismiss()
                        onViewIssues()
                    }
                )
            }

            // 5. Disconnect Partner Action (only if linked)
            if (onDisconnect != null) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TextButton(
                        onClick = {
                            animateDismiss()
                            onDisconnect()
                        }
                    ) {
                        Text(
                            text = "Disconnect Partner",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = M3StatusErrorFg
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PartnerActionRow(
    icon: ImageVector,
    label: String,
    trailingText: String? = null,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = textPrimary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = textPrimary,
            modifier = Modifier.weight(1f)
        )
        if (trailingText != null) {
            Text(
                text = trailingText,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = textSecondary
            )
            Spacer(Modifier.width(4.dp))
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = textSecondary, modifier = Modifier.size(18.dp))
    }
}
