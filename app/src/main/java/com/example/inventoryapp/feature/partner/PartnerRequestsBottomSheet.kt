package com.example.inventoryapp.feature.partner
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.PartnerConnectionWithUser
import com.example.inventoryapp.data.local.entity.UserEntity
import com.example.inventoryapp.core.theme.*

private val PARTNER_REQ_WHITESPACE_REGEX = Regex("\\s+")

private fun formatPartnerReqInitials(name: String): String {
    val words = name.trim().split(PARTNER_REQ_WHITESPACE_REGEX).filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(2).uppercase()
        else -> words.mapNotNull { part -> part.firstOrNull { it.isLetterOrDigit() }?.toString() }
            .take(2)
            .joinToString("")
            .uppercase()
            .ifEmpty { words[0].take(2).uppercase() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartnerRequestsBottomSheet(
    currentUser: UserEntity,
    incomingRequests: List<PartnerConnectionWithUser>,
    sentRequests: List<PartnerConnectionWithUser>,
    activeConnections: List<PartnerConnectionWithUser>,
    onAccept: (connectionId: String) -> Unit,
    onDecline: (connectionId: String) -> Unit,
    onCancelSent: (connectionId: String) -> Unit,
    onDisconnect: (connectionId: String) -> Unit,
    onOpenAddPartner: () -> Unit,
    onDismiss: () -> Unit,
    isDarkTheme: Boolean = false
) {
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Incoming, 1: Sent, 2: Connected
    var isDropdownExpanded by remember { mutableStateOf(false) }
    var pendingDisconnect by remember { mutableStateOf<PartnerConnectionWithUser?>(null) }

    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val myPartnerCode = currentUser.uniqueCode.ifBlank { "MID-1001" }

    val bgCard = if (isDarkTheme) AppDarkSurface else Color.White
    val bgInner = if (isDarkTheme) AppDarkBackground else Color(0xFFF8FAFC)
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else Color(0xFF64748B)
    val borderCol = if (isDarkTheme) AppDarkOutline else Color(0xFFE2E8F0)
    val chipBg = if (isDarkTheme) AppDarkBackground else Color(0xFFF1F5F9)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = bgCard,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                width = 38.dp,
                height = 4.dp,
                color = textSecondary.copy(alpha = 0.35f)
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
        ) {
            // Header Row: Title & Subtitle + (+ Add) Pill Button + (X) Dismiss Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Partner Network",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        letterSpacing = (-0.3).sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Share your ID or add a partner",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // + Add Pill Button
                    Surface(
                        onClick = {
                            onDismiss()
                            onOpenAddPartner()
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = M3PrimaryPurple,
                        contentColor = Color.White,
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Partner",
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Add",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Close (X) Button
                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = chipBg,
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
            }

            // Your Partner ID Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = bgCard,
                border = BorderStroke(1.dp, borderCol),
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Your Partner ID",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = textSecondary
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = myPartnerCode,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            letterSpacing = 0.5.sp
                        )
                    }

                    Surface(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(myPartnerCode))
                            Toast.makeText(context, "Copied Partner ID: $myPartnerCode", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = chipBg,
                        border = BorderStroke(1.dp, borderCol)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy Partner ID",
                                tint = textPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Copy ID",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Dropdown Selector: "Incoming (0) ˅"
            Box(modifier = Modifier.fillMaxWidth()) {
                val tabLabels = listOf(
                    "Incoming (${incomingRequests.size})",
                    "Sent (${sentRequests.size})",
                    "Connected (${activeConnections.size})"
                )

                Surface(
                    onClick = { isDropdownExpanded = true },
                    shape = RoundedCornerShape(14.dp),
                    color = bgCard,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tabLabels[selectedTab],
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )

                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Select View",
                            tint = textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = isDropdownExpanded,
                    onDismissRequest = { isDropdownExpanded = false },
                    containerColor = bgCard,
                    modifier = Modifier.fillMaxWidth(0.9f)
                ) {
                    tabLabels.forEachIndexed { index, label ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    fontSize = 14.sp,
                                    fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedTab == index) AppPrimary else textPrimary
                                )
                            },
                            onClick = {
                                selectedTab = index
                                isDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Main Content Area (Empty States or Request List)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        if (targetState > initialState) {
                            (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut())
                        } else {
                            (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { it / 4 } + fadeOut())
                        }
                    },
                    label = "PartnerNetworkTabTransition"
                ) { tab ->
                    when (tab) {
                        0 -> {
                            if (incomingRequests.isEmpty()) {
                                EmptyStateView(
                                    title = "No incoming requests",
                                    subtitle = "New requests sent to $myPartnerCode will show up here.",
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    borderCol = borderCol,
                                    bgInner = bgInner
                                )
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(incomingRequests, key = { it.connection.id }) { item ->
                                        IncomingRequestCard(
                                            item = item,
                                            onAccept = { onAccept(item.connection.id) },
                                            onDecline = { onDecline(item.connection.id) },
                                            bgInner = bgInner,
                                            bgCard = bgCard,
                                            borderCol = borderCol,
                                            textPrimary = textPrimary,
                                            textSecondary = textSecondary
                                        )
                                    }
                                }
                            }
                        }
                        1 -> {
                            if (sentRequests.isEmpty()) {
                                EmptyStateView(
                                    title = "No pending sent requests",
                                    subtitle = "Invitations you send to partners will appear here.",
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    borderCol = borderCol,
                                    bgInner = bgInner
                                )
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(sentRequests, key = { it.connection.id }) { item ->
                                        SentRequestCard(
                                            item = item,
                                            onCancel = { onCancelSent(item.connection.id) },
                                            bgInner = bgInner,
                                            borderCol = borderCol,
                                            textPrimary = textPrimary,
                                            textSecondary = textSecondary
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            if (activeConnections.isEmpty()) {
                                EmptyStateView(
                                    title = "No connected partners",
                                    subtitle = "Connected partners will allow direct catalog sharing & ordering.",
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    borderCol = borderCol,
                                    bgInner = bgInner
                                )
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(activeConnections, key = { it.connection.id }) { item ->
                                        ConnectedPartnerCard(
                                            item = item,
                                            onDisconnect = { pendingDisconnect = item },
                                            bgInner = bgInner,
                                            borderCol = borderCol,
                                            textPrimary = textPrimary,
                                            textSecondary = textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    pendingDisconnect?.let { target ->
        val confirmSheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { pendingDisconnect = null },
            sheetState = confirmSheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = bgCard,
            dragHandle = {
                BottomSheetDefaults.DragHandle(
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    width = 38.dp,
                    height = 4.dp,
                    color = textSecondary.copy(alpha = 0.35f)
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isDarkTheme) Color(0xFF7F1D1D).copy(alpha = 0.45f) else M3StatusErrorBg,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.LinkOff,
                            contentDescription = null,
                            tint = if (isDarkTheme) Color(0xFFF87171) else M3StatusErrorFg,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Disconnect Partner?",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Disconnect from '${target.partnerUser.fullName}'? Existing order history will be preserved.",
                    fontSize = 13.5.sp,
                    color = textSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { pendingDisconnect = null },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.Bold, color = textPrimary)
                    }
                    Button(
                        onClick = {
                            val id = target.connection.id
                            pendingDisconnect = null
                            onDisconnect(id)
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = M3StatusErrorFg,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Disconnect", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStateView(
    title: String,
    subtitle: String,
    textPrimary: Color,
    textSecondary: Color,
    borderCol: Color,
    bgInner: Color
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 32.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Soft rounded square container for envelope icon
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = bgInner,
            border = BorderStroke(1.dp, borderCol),
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Email,
                    contentDescription = null,
                    tint = textPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            color = textPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = subtitle,
            fontSize = 13.sp,
            color = textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun IncomingRequestCard(
    item: PartnerConnectionWithUser,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    bgInner: Color,
    bgCard: Color,
    borderCol: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgInner,
        border = BorderStroke(1.dp, borderCol),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = AppPrimary,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = remember(item.partnerUser.fullName) { formatPartnerReqInitials(item.partnerUser.fullName) },
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.partnerUser.fullName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.partnerUser.uniqueCode,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppPrimary,
                            maxLines = 1
                        )
                        if (item.partnerUser.phoneNumber.isNotBlank()) {
                            Text(text = " • ", color = textSecondary)
                            Text(
                                text = item.partnerUser.phoneNumber,
                                fontSize = 11.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (item.connection.requestNote.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = bgCard,
                    border = BorderStroke(1.dp, borderCol.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "\"${item.connection.requestNote}\"",
                        fontSize = 12.sp,
                        color = textSecondary,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDecline,
                    modifier = Modifier.weight(1f).height(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, borderCol),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = textSecondary)
                ) {
                    Text(text = "Decline", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = onAccept,
                    modifier = Modifier.weight(1f).height(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = M3PrimaryPurple,
                        contentColor = Color.White
                    )
                ) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(text = "Accept", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SentRequestCard(
    item: PartnerConnectionWithUser,
    onCancel: () -> Unit,
    bgInner: Color,
    borderCol: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgInner,
        border = BorderStroke(1.dp, borderCol),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = AppAmber.copy(alpha = 0.15f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.HourglassTop,
                        contentDescription = "Pending",
                        tint = AppAmber,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.partnerUser.fullName,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.partnerUser.uniqueCode,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppPrimary,
                        maxLines = 1
                    )
                    Text(text = " • Pending", fontSize = 11.sp, color = AppAmber, maxLines = 1)
                }
            }

            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cancel Request",
                    tint = textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ConnectedPartnerCard(
    item: PartnerConnectionWithUser,
    onDisconnect: () -> Unit,
    bgInner: Color,
    borderCol: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgInner,
        border = BorderStroke(1.dp, borderCol),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = AppEmerald.copy(alpha = 0.15f),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = remember(item.partnerUser.fullName) { formatPartnerReqInitials(item.partnerUser.fullName) },
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = AppEmerald
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.partnerUser.fullName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = textPrimary,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = AppEmerald.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = "Connected",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppEmerald,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.partnerUser.uniqueCode,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppPrimary,
                        maxLines = 1
                    )
                    if (item.partnerUser.phoneNumber.isNotBlank()) {
                        Text(text = " • ", color = textSecondary)
                        Text(
                            text = item.partnerUser.phoneNumber,
                            fontSize = 11.sp,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            IconButton(onClick = onDisconnect) {
                Icon(
                    imageVector = Icons.Default.LinkOff,
                    contentDescription = "Disconnect Partner",
                    tint = AppRose,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
