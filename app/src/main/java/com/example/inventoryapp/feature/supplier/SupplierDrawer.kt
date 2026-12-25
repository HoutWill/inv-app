package com.example.inventoryapp.feature.supplier
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.core.theme.*

/**
 * Slide-out navigation drawer sheet for the Supplier Portal, matching the authentic design of InventoryDrawerSheet.
 */
@Composable
fun SupplierDrawerSheet(
    userName: String,
    initials: String,
    activeViewTab: Int,
    onTabSelected: (Int) -> Unit,
    ordersCount: Int,
    catalogCount: Int,
    shipmentsCount: Int,
    middlemenCount: Int = 0,
    openIssuesCount: Int = 0,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onCloseDrawer: () -> Unit,
    onLogout: () -> Unit,
    onSwitchToMiddleman: (() -> Unit)? = null,
    onOpenShipments: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onAddProduct: () -> Unit = {},
    pendingPartnerRequestsCount: Int = 0,
    onOpenPartnerNetwork: (() -> Unit)? = null,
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
            // Compact Horizontal Profile Card (matches InventoryDrawerSheet)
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
                                    text = initials.filter { it.isLetter() }.take(2).ifBlank { "FS" },
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = Color.White
                                )
                            }
                        }
                        if (onEditProfile != null) {
                            Surface(
                                shape = CircleShape,
                                color = if (isDarkTheme) AppDarkSurface else Color.White,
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
                            text = "Supplier • Verified Partner",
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

            // Main Views Section (Minimal: only essential views not duplicated in bottom/top bar)
            Text(
                text = "MENU",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = textSecondary,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )

            // Item 0: Orders
            SupplierDrawerItem(
                label = "Orders",
                icon = Icons.Default.Dashboard,
                badge = if (ordersCount > 0) "$ordersCount" else null,
                isSelected = activeViewTab == 0,
                isDarkTheme = isDarkTheme,
                onClick = { onTabSelected(0) }
            )

            // Item 1: Catalog
            SupplierDrawerItem(
                label = "Catalog",
                icon = Icons.Outlined.Inventory2,
                badge = if (catalogCount > 0) "$catalogCount" else null,
                isSelected = activeViewTab == 1,
                isDarkTheme = isDarkTheme,
                onClick = { onTabSelected(1) }
            )

            // Item 2: Analytics
            SupplierDrawerItem(
                label = "Analytics",
                icon = Icons.Outlined.BarChart,
                badge = null,
                isSelected = activeViewTab == 2,
                isDarkTheme = isDarkTheme,
                onClick = { onTabSelected(2) }
            )

            // Item 6: Shipments Tracking
            SupplierDrawerItem(
                label = "Tracking",
                icon = Icons.Outlined.LocalShipping,
                badge = if (shipmentsCount > 0) "$shipmentsCount" else null,
                badgeColor = if (isDarkTheme) Color(0xFFC4B5FD) else M3SecondaryBlue,
                badgeBgColor = if (isDarkTheme) M3SecondaryBlue.copy(alpha = 0.24f) else M3StatusTransitBg,
                isSelected = activeViewTab == 6,
                isDarkTheme = isDarkTheme,
                onClick = onOpenShipments
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = cardBorder)
            Spacer(modifier = Modifier.height(14.dp))

            // System Section
            Text(
                text = "SYSTEM",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = textSecondary,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )

            // Item 3: Settings
            SupplierDrawerItem(
                label = "Settings",
                icon = Icons.Outlined.Settings,
                isSelected = activeViewTab == 3,
                isDarkTheme = isDarkTheme,
                onClick = { onTabSelected(3) }
            )

            // Theme Switcher
            SupplierDrawerItem(
                label = "Theme",
                icon = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                badge = if (isDarkTheme) "Dark" else "Light",
                isSelected = false,
                isDarkTheme = isDarkTheme,
                onClick = onToggleTheme
            )

            if (onSwitchToMiddleman != null) {
                SupplierDrawerItem(
                    label = "Middleman",
                    icon = Icons.Default.SwapHoriz,
                    badge = "HQ",
                    badgeColor = if (isDarkTheme) AppPrimaryLight else M3SecondaryBlue,
                    badgeBgColor = if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.24f) else M3TonalBlueSurface,
                    isSelected = false,
                    isDarkTheme = isDarkTheme,
                    onClick = onSwitchToMiddleman
                )
            }

            Spacer(modifier = Modifier.weight(1f, fill = false))
            Spacer(modifier = Modifier.height(18.dp))

            // Log Out Button
            val logoutFg = if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
            Surface(
                onClick = onLogout,
                shape = RoundedCornerShape(18.dp),
                color = if (isDarkTheme) AppRose.copy(alpha = 0.16f) else M3StatusErrorBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = null,
                        tint = logoutFg,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Log Out",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = logoutFg
                    )
                }
            }
        }
    }
}

@Composable
fun SupplierDrawerItem(
    label: String,
    icon: ImageVector,
    badge: String? = null,
    badgeColor: Color? = null,
    badgeBgColor: Color? = null,
    isSelected: Boolean = false,
    isDarkTheme: Boolean = false,
    onClick: () -> Unit
) {
    val activeBg = M3PrimaryPurple
    val activeFg = Color.White
    val inactiveFg = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val inactiveIconFg = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val defaultBadgeBg = if (isDarkTheme) AppDarkCard else M3TonalBlueSurface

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
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) activeFg else inactiveIconFg,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) activeFg else inactiveFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            badge?.let {
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) activeFg.copy(alpha = 0.22f) else (badgeBgColor ?: defaultBadgeBg)
                ) {
                    Text(
                        text = it,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) activeFg else (badgeColor ?: inactiveFg),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}
