package com.example.inventoryapp.feature.partner
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.UserEntity
import com.example.inventoryapp.data.local.entity.UserRole
import com.example.inventoryapp.feature.dashboard.PartnerConnectionUiState
import com.example.inventoryapp.core.theme.*

private val PARTNER_WHITESPACE_REGEX = Regex("\\s+")

private fun formatPartnerInitials(name: String): String {
    val words = name.trim().split(PARTNER_WHITESPACE_REGEX).filter { it.isNotBlank() }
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
fun ConnectPartnerBottomSheet(
    currentUser: UserEntity,
    partnerUiState: PartnerConnectionUiState,
    onSearch: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSendRequest: (target: UserEntity, note: String) -> Unit,
    onOpenRequests: () -> Unit,
    onDismiss: () -> Unit,
    onScanQr: () -> Unit = {},
    isDarkTheme: Boolean = false,
    pendingRequestsCount: Int = 0
) {
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var searchQuery by remember { mutableStateOf("") }
    var inviteNote by remember { mutableStateOf("") }

    val bgCard = if (isDarkTheme) AppDarkSurface else Color.White
    val bgInner = if (isDarkTheme) AppDarkBackground else Color(0xFFF8FAFC)
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else Color(0xFF64748B)
    val borderCol = if (isDarkTheme) AppDarkOutline else Color(0xFFE2E8F0)
    val chipBg = if (isDarkTheme) AppDarkBackground else Color(0xFFF1F5F9)

    val targetRoleName = if (currentUser.role == UserRole.OWNER) "Supplier" else "Middleman"

    LaunchedEffect(Unit) {
        onClearSearch()
    }

    LaunchedEffect(partnerUiState.actionMessage) {
        if (!partnerUiState.actionMessage.isNullOrBlank()) {
            inviteNote = ""
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            onClearSearch()
            onDismiss()
        },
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
        modifier = Modifier.navigationBarsPadding().imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            // Header Row: Title & Subtitle + (X) Close Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Add $targetRoleName",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        letterSpacing = (-0.3).sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Search by ID or phone",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary
                    )
                }

                // Close (X) Button
                Surface(
                    onClick = {
                        onClearSearch()
                        onDismiss()
                    },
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

            // Section Label & Scan QR Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$targetRoleName ID or phone",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )

                TextButton(
                    onClick = onScanQr,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.QrCodeScanner,
                        contentDescription = "Scan QR",
                        tint = AppPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Scan QR",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppPrimary
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Search Text Field + Black Find Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        if (partnerUiState.searchResult != null || partnerUiState.searchError != null) {
                            onClearSearch()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    placeholder = {
                        Text(
                            text = if (currentUser.role == UserRole.OWNER) "SUP-XXXX or phone" else "MID-XXXX or phone",
                            fontSize = 13.5.sp,
                            color = textSecondary.copy(alpha = 0.7f)
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AppPrimary,
                        unfocusedBorderColor = borderCol,
                        focusedContainerColor = bgCard,
                        unfocusedContainerColor = bgCard,
                        focusedTextColor = textPrimary,
                        unfocusedTextColor = textPrimary
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        focusManager.clearFocus()
                        if (searchQuery.isNotBlank()) onSearch(searchQuery)
                    })
                )

                // Primary Purple Find Button
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        if (searchQuery.isNotBlank()) onSearch(searchQuery)
                    },
                    enabled = searchQuery.isNotBlank() && !partnerUiState.isSearching,
                    modifier = Modifier.height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = M3PrimaryPurple,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 22.dp)
                ) {
                    if (partnerUiState.isSearching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text(
                            text = "Find",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            // Error Feedback
            partnerUiState.searchError?.let { err ->
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AppRose.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, AppRose.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = AppRose, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(text = err, color = AppRose, fontSize = 12.sp)
                    }
                }
            }

            // Action Success Feedback
            partnerUiState.actionMessage?.let { msg ->
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AppEmerald.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, AppEmerald.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = AppEmerald, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(text = msg, color = AppEmerald, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // Matched Partner Preview Card
            partnerUiState.searchResult?.let { partner ->
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Matched Partner Found",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppEmerald
                )
                Spacer(Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = bgInner,
                    border = BorderStroke(1.5.dp, AppPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = AppPrimary,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = remember(partner.fullName) { formatPartnerInitials(partner.fullName) },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = Color.White
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = partner.fullName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = partner.uniqueCode,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = AppPrimary,
                                        maxLines = 1
                                    )
                                    if (partner.phoneNumber.isNotBlank()) {
                                        Text(text = " • ", color = textSecondary)
                                        Text(
                                            text = partner.phoneNumber,
                                            fontSize = 11.sp,
                                            color = textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        OutlinedTextField(
                            value = inviteNote,
                            onValueChange = { inviteNote = it },
                            placeholder = {
                                Text(
                                    text = "Optional note (e.g. Hi, let's partner up!)",
                                    fontSize = 13.sp,
                                    color = textSecondary
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AppPrimary,
                                unfocusedBorderColor = borderCol,
                                focusedContainerColor = bgCard,
                                unfocusedContainerColor = bgCard,
                                focusedTextColor = textPrimary,
                                unfocusedTextColor = textPrimary
                            )
                        )

                        Spacer(Modifier.height(14.dp))

                        Button(
                            onClick = {
                                val noteToSend = inviteNote.trim()
                                onSendRequest(partner, noteToSend)
                                inviteNote = ""
                            },
                            enabled = !partnerUiState.isSubmitting,
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppPrimary,
                                contentColor = Color.White
                            )
                        ) {
                            if (partnerUiState.isSubmitting) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(text = "Send Connection Request", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // Bottom Center Link: "Manage connections & requests >"
            TextButton(
                onClick = {
                    onClearSearch()
                    onDismiss()
                    onOpenRequests()
                },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = "Manage connections & requests",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = textPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
