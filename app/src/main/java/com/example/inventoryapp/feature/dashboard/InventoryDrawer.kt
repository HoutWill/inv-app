package com.example.inventoryapp.feature.dashboard
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.R
import com.example.inventoryapp.core.theme.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val DRAWER_WHITESPACE_REGEX = Regex("\\s+")

enum class DrawerDestination {
    DASHBOARD,
    ITEMS,
    STATISTICS,
    POS_ORDERS,
    INVENTORY_SUMMARY,
    MOVEMENT_LIST,
    TRACKING,
    SUPPLIERS,
    AUDIT_LOGS,
    SETTINGS
}

@Composable
fun DrawerEdgeSwipeZone(
    drawerState: DrawerState,
    scope: CoroutineScope,
    modifier: Modifier = Modifier,
    width: Dp = 44.dp
) {
    if (drawerState.isClosed) {
        Box(
            modifier = modifier
                .fillMaxHeight()
                .width(width)
                .systemGestureExclusion()
                .pointerInput(drawerState) {
                    var totalDrag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalDrag = 0f },
                        onDragEnd = { totalDrag = 0f },
                        onDragCancel = { totalDrag = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            if (dragAmount > 0) {
                                totalDrag += dragAmount
                                if (totalDrag > 25f) {
                                    change.consume()
                                    scope.launch {
                                        if (drawerState.isClosed) {
                                            drawerState.open()
                                        }
                                    }
                                }
                            }
                        }
                    )
                }
        )
    }
}

@Composable
fun InventoryNavigationDrawer(
    drawerState: DrawerState,
    currentDestination: DrawerDestination,
    onDestinationSelected: (DrawerDestination) -> Unit,
    onCloseDrawer: () -> Unit,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    totalSkus: Int,
    activeTrackingCount: Int = 0,
    userName: String = "Account",
    userRole: String = "Middleman • Inventory HQ",
    onLogout: (() -> Unit)? = null,
    onSwitchToSupplier: (() -> Unit)? = null,
    onEditProfile: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        modifier = modifier,
        drawerState = drawerState,
        drawerContent = {
            InventoryDrawerSheet(
                currentDestination = currentDestination,
                onDestinationSelected = onDestinationSelected,
                onCloseDrawer = onCloseDrawer,
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                totalSkus = totalSkus,
                activeTrackingCount = activeTrackingCount,
                userName = userName,
                userRole = userRole,
                onLogout = onLogout,
                onSwitchToSupplier = onSwitchToSupplier,
                onEditProfile = onEditProfile
            )
        },
        content = {
            Box(modifier = Modifier.fillMaxSize()) {
                content()

                DrawerEdgeSwipeZone(
                    drawerState = drawerState,
                    scope = scope,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(top = 80.dp, bottom = 90.dp)
                )
            }
        }
    )
}

@Composable
fun InventoryDrawerSheet(
    currentDestination: DrawerDestination,
    onDestinationSelected: (DrawerDestination) -> Unit,
    onCloseDrawer: () -> Unit,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    totalSkus: Int,
    activeTrackingCount: Int = 0,
    userName: String = "Account",
    userRole: String = "Middleman • Inventory HQ",
    onLogout: (() -> Unit)? = null,
    onSwitchToSupplier: (() -> Unit)? = null,
    onEditProfile: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val sheetBg = if (isDarkTheme) AppDarkSurface else M3BgLight
    val cardSurface = if (isDarkTheme) AppDarkCard else M3TonalBlueSurfaceAlt
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    ModalDrawerSheet(
        modifier = modifier
            .widthIn(max = 308.dp)
            .fillMaxWidth(0.86f)
            .fillMaxHeight(),
        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
        drawerContainerColor = sheetBg,
        drawerTonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(vertical = 16.dp, horizontal = 16.dp)
        ) {
            // Compact Horizontal Profile Card
            val initials = remember(userName) {
                userName.trim().split(DRAWER_WHITESPACE_REGEX)
                    .mapNotNull { part -> part.firstOrNull { it.isLetter() }?.toString() }
                    .take(2)
                    .joinToString("")
                    .uppercase()
                    .ifEmpty { "AM" }
            }

            Surface(
                onClick = { onEditProfile?.invoke() },
                enabled = onEditProfile != null,
                modifier = Modifier.fillMaxWidth(),
                color = cardSurface,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box {
                        Surface(
                            shape = CircleShape,
                            color = M3PrimaryPurple,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = initials,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = Color.White
                                )
                            }
                        }
                        if (onEditProfile != null) {
                            Surface(
                                shape = CircleShape,
                                color = if (isDarkTheme) AppDarkBackground else Color.White,
                                border = BorderStroke(1.dp, cardBorder),
                                modifier = Modifier
                                    .size(18.dp)
                                    .align(Alignment.BottomEnd)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Edit Profile",
                                        tint = textPrimary,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = userRole,
                            fontSize = 12.sp,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onCloseDrawer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Menu",
                            tint = textSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // OVERVIEW Section
            Text(
                text = "OVERVIEW",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = textSecondary,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )

            DrawerNavRow(
                icon = Icons.Default.Dashboard,
                label = "Dashboard",
                isSelected = currentDestination == DrawerDestination.DASHBOARD,
                badge = null,
                isDarkTheme = isDarkTheme,
                onClick = { onDestinationSelected(DrawerDestination.DASHBOARD) }
            )

            DrawerNavRow(
                painter = painterResource(R.drawable.ic_inventory_box),
                label = "Items",
                isSelected = currentDestination == DrawerDestination.ITEMS,
                badge = "$totalSkus",
                isDarkTheme = isDarkTheme,
                onClick = { onDestinationSelected(DrawerDestination.ITEMS) }
            )

            DrawerNavRow(
                icon = Icons.Default.BarChart,
                label = "Statistics",
                isSelected = currentDestination == DrawerDestination.STATISTICS,
                badge = null,
                isDarkTheme = isDarkTheme,
                onClick = { onDestinationSelected(DrawerDestination.STATISTICS) }
            )

            DrawerNavRow(
                icon = Icons.Outlined.ReceiptLong,
                label = "POS Orders & Tabs",
                isSelected = currentDestination == DrawerDestination.POS_ORDERS,
                badge = null,
                isDarkTheme = isDarkTheme,
                onClick = { onDestinationSelected(DrawerDestination.POS_ORDERS) }
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = cardBorder)
            Spacer(modifier = Modifier.height(14.dp))

            // LOGISTICS Section
            Text(
                text = "LOGISTICS",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = textSecondary,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )

            DrawerNavRow(
                icon = Icons.Outlined.Schedule,
                label = "Transfers",
                isSelected = currentDestination == DrawerDestination.MOVEMENT_LIST || currentDestination == DrawerDestination.AUDIT_LOGS,
                badge = null,
                isDarkTheme = isDarkTheme,
                onClick = { onDestinationSelected(DrawerDestination.MOVEMENT_LIST) }
            )

            DrawerNavRow(
                icon = Icons.Outlined.ErrorOutline,
                label = "Tracking",
                isSelected = currentDestination == DrawerDestination.TRACKING,
                badge = if (activeTrackingCount > 0) "$activeTrackingCount" else null,
                isDarkTheme = isDarkTheme,
                onClick = { onDestinationSelected(DrawerDestination.TRACKING) }
            )

            DrawerNavRow(
                icon = Icons.Outlined.LocalShipping,
                label = "Suppliers",
                isSelected = currentDestination == DrawerDestination.SUPPLIERS,
                badge = null,
                isDarkTheme = isDarkTheme,
                onClick = { onDestinationSelected(DrawerDestination.SUPPLIERS) }
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = cardBorder)
            Spacer(modifier = Modifier.height(14.dp))

            // SYSTEM Section
            Text(
                text = "SYSTEM",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = textSecondary,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )

            DrawerNavRow(
                icon = Icons.Outlined.Settings,
                label = "Settings",
                isSelected = currentDestination == DrawerDestination.SETTINGS,
                badge = null,
                isDarkTheme = isDarkTheme,
                onClick = { onDestinationSelected(DrawerDestination.SETTINGS) }
            )

            DrawerNavRow(
                icon = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                label = "Theme",
                isSelected = false,
                badge = if (isDarkTheme) "Dark" else "Light",
                isDarkTheme = isDarkTheme,
                onClick = onToggleTheme
            )

            if (onSwitchToSupplier != null) {
                DrawerNavRow(
                    icon = Icons.Default.SwapHoriz,
                    label = "Supplier Portal",
                    isSelected = false,
                    badge = "Portal",
                    isDarkTheme = isDarkTheme,
                    onClick = onSwitchToSupplier
                )
            }

            if (onLogout != null) {
                DrawerNavRow(
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    label = "Log Out",
                    isSelected = false,
                    badge = null,
                    textColor = if (isDarkTheme) Color(0xFFF87171) else M3StatusErrorFg,
                    iconColor = if (isDarkTheme) Color(0xFFF87171) else M3StatusErrorFg,
                    isDarkTheme = isDarkTheme,
                    onClick = onLogout
                )
            }

            Spacer(modifier = Modifier.weight(1f, fill = false))
            Spacer(modifier = Modifier.height(28.dp))

            // Footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = "Inventory App v1.1.0",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                Text(
                    text = "Clean Architecture • Offline-First Native",
                    fontSize = 10.5.sp,
                    color = textSecondary
                )
            }
        }
    }
}

@Composable
fun DrawerNavRow(
    label: String,
    isSelected: Boolean,
    badge: String?,
    isDarkTheme: Boolean = false,
    textColor: Color? = null,
    iconColor: Color? = null,
    icon: ImageVector? = null,
    painter: Painter? = null,
    onClick: () -> Unit
) {
    val activeBg = M3PrimaryPurple
    val activeFg = Color.White
    val inactiveFg = textColor ?: if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val inactiveIconFg = iconColor ?: if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val badgeBg = if (isDarkTheme) AppDarkCard else M3TonalBlueSurface

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) activeBg else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (painter != null) {
                    Icon(
                        painter = painter,
                        contentDescription = null,
                        tint = if (isSelected) activeFg else inactiveIconFg,
                        modifier = Modifier.size(20.dp)
                    )
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSelected) activeFg else inactiveIconFg,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) activeFg else inactiveFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (badge != null) {
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) activeFg.copy(alpha = 0.2f) else badgeBg
                ) {
                    Text(
                        text = badge,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) activeFg else inactiveFg,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}
