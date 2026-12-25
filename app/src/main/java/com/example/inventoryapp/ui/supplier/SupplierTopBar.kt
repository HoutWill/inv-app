package com.example.inventoryapp.ui.supplier

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.ui.dashboard.CurrencySelectorPill
import com.example.inventoryapp.ui.theme.*
import com.example.inventoryapp.util.AppCurrency

/**
 * Top App Bar for the Supplier Portal.
 * Uses the exact same component design as Middleman InventoryTopBar:
 * Circular Menu button ☰, Currency switcher ($ USD ⇅), Dark Mode ☾, Partners 👤+, Notifications 🔔 with Red Badge.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplierTopBar(
    userName: String,
    initials: String,
    activeViewTab: Int,
    ordersCount: Int,
    catalogCount: Int,
    shipmentsCount: Int = 0,
    pendingNotificationCount: Int,
    isDarkTheme: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenScanner: () -> Unit = {},
    onQuickAdd: (() -> Unit)? = null,
    showTitleAndLogo: Boolean = false,
    pendingPartnerRequestsCount: Int = 0,
    onOpenPartnerNetwork: (() -> Unit)? = null,
    currentCurrency: AppCurrency = AppCurrency.USD,
    onCurrencySelected: ((AppCurrency) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val buttonBg = if (isDarkTheme) AppDarkCard else Color.White
    val buttonBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    TopAppBar(
        modifier = modifier,
        navigationIcon = {
            Surface(
                onClick = onOpenDrawer,
                shape = CircleShape,
                color = buttonBg,
                border = BorderStroke(1.dp, buttonBorder),
                modifier = Modifier
                    .padding(start = 12.dp)
                    .size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = "Open Navigation Menu",
                        tint = textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        title = {
            if (showTitleAndLogo) {
                Column(
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = "Inventory App",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Supplier Portal • $catalogCount SKUs",
                        fontSize = 11.5.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        actions = {
            // Currency Switcher ($ USD ⇅)
            CurrencySelectorPill(
                currentCurrency = currentCurrency,
                onCurrencySelected = { currency ->
                    onCurrencySelected?.invoke(currency)
                },
                isDarkTheme = isDarkTheme
            )
            Spacer(modifier = Modifier.width(4.dp))

            // Dark / Light Mode Toggle Button
            Surface(
                onClick = onToggleTheme,
                shape = CircleShape,
                color = buttonBg,
                border = BorderStroke(1.dp, buttonBorder),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = "Theme Toggle",
                        tint = textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Partner Connections Button
            if (onOpenPartnerNetwork != null) {
                Surface(
                    onClick = onOpenPartnerNetwork,
                    shape = CircleShape,
                    color = buttonBg,
                    border = BorderStroke(1.dp, buttonBorder),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.PersonAdd,
                            contentDescription = "Partner Connections",
                            tint = textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(4.dp))
            }

            // Notification Bell with Red Badge
            Surface(
                onClick = onOpenNotifications,
                shape = CircleShape,
                color = buttonBg,
                border = BorderStroke(1.dp, buttonBorder),
                modifier = Modifier.size(40.dp)
            ) {
                val badgeCount = if (pendingPartnerRequestsCount > 0) pendingPartnerRequestsCount else pendingNotificationCount
                Box(contentAlignment = Alignment.Center) {
                    BadgedBox(
                        badge = {
                            if (badgeCount > 0) {
                                Badge(
                                    containerColor = M3StatusErrorFg,
                                    contentColor = Color.White
                                ) {
                                    Text(
                                        text = if (badgeCount > 99) "99+" else "$badgeCount",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "Notifications",
                            tint = textPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent
        )
    )
}
