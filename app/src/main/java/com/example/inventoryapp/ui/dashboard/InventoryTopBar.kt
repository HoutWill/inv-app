package com.example.inventoryapp.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.ui.theme.*
import com.example.inventoryapp.util.AppCurrency

/**
 * Application Logo Badge with dual ribbon gradient.
 */
@Composable
fun AppLogoBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(38.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(7.dp)
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val pathLeft = Path().apply {
                        moveTo(w * 0.42f, 0f)
                        lineTo(w * 0.08f, h * 0.22f)
                        lineTo(w * 0.08f, h * 0.78f)
                        lineTo(w * 0.42f, h)
                        lineTo(w * 0.42f, h * 0.65f)
                        lineTo(w * 0.24f, h * 0.52f)
                        lineTo(w * 0.24f, h * 0.32f)
                        lineTo(w * 0.42f, h * 0.20f)
                        close()
                    }
                    val pathRight = Path().apply {
                        moveTo(w * 0.58f, 0f)
                        lineTo(w * 0.92f, h * 0.22f)
                        lineTo(w * 0.92f, h * 0.78f)
                        lineTo(w * 0.58f, h)
                        lineTo(w * 0.58f, h * 0.65f)
                        lineTo(w * 0.76f, h * 0.52f)
                        lineTo(w * 0.76f, h * 0.32f)
                        lineTo(w * 0.58f, h * 0.20f)
                        close()
                    }
                    val brush = Brush.linearGradient(
                        colors = listOf(AppGradientStart, Color(0xFFB57BF8), AppGradientEnd),
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    )
                    onDrawBehind {
                        drawPath(pathLeft, brush)
                        drawPath(pathRight, brush)
                    }
                }
        )
    }
}

/**
 * Currency Selector Pill for choosing between USD and Cambodian Riel (KHR).
 */
@Composable
fun CurrencySelectorPill(
    currentCurrency: AppCurrency,
    onCurrencySelected: (AppCurrency) -> Unit,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val pillBg = if (isDarkTheme) AppDarkCard else Color.White
    val pillBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val isUsdSelected = currentCurrency == AppCurrency.USD

    Surface(
        onClick = { onCurrencySelected(if (isUsdSelected) AppCurrency.KHR else AppCurrency.USD) },
        shape = CircleShape,
        color = pillBg,
        border = BorderStroke(1.dp, pillBorder),
        shadowElevation = 0.dp,
        modifier = modifier.height(40.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = if (isUsdSelected) "$ USD" else "៛ Riel",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDarkTheme) Color.White else M3TextPrimary
            )
            Icon(
                imageVector = Icons.Default.SwapVert,
                contentDescription = "Switch Currency",
                tint = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Top App Bar for Inventory Dashboard matching Screenshot 1:
 * Circular Menu button ☰, Currency switcher ($ USD ⇅), Dark Mode ☾, Partners 👤+, Notifications 🔔 with Red Badge '3'.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryTopBar(
    totalSkus: Int,
    lowStockCount: Int,
    isDarkTheme: Boolean,
    onOpenDrawer: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenNotifications: () -> Unit,
    onAddProduct: (() -> Unit)? = null,
    showTitleAndLogo: Boolean = false,
    showCurrencyPill: Boolean = true,
    customTitle: String? = null,
    pendingPartnerRequestsCount: Int = 0,
    onOpenPartnerNetwork: (() -> Unit)? = null,
    currentCurrency: AppCurrency = AppCurrency.USD,
    onCurrencySelected: ((AppCurrency) -> Unit)? = null,
    onToggleCurrency: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val buttonBg = if (isDarkTheme) AppDarkCard else Color.White
    val buttonBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) Color.White else M3TextPrimary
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
            if (customTitle != null) {
                Text(
                    text = customTitle,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (showTitleAndLogo) {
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
                        text = "Smart Stock Manager • $totalSkus SKUs",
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
            if (showCurrencyPill) {
                CurrencySelectorPill(
                    currentCurrency = currentCurrency,
                    onCurrencySelected = { currency ->
                        onCurrencySelected?.invoke(currency) ?: onToggleCurrency?.invoke()
                    },
                    isDarkTheme = isDarkTheme
                )
                Spacer(modifier = Modifier.width(4.dp))
            }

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
                        imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = "Theme Toggle",
                        tint = textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Partner Connections Button (👤+)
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

            // Notification Bell with real count badge (removed hardcoded fake '3')
            Surface(
                onClick = onOpenNotifications,
                shape = CircleShape,
                color = buttonBg,
                border = BorderStroke(1.dp, buttonBorder),
                modifier = Modifier.size(40.dp)
            ) {
                val badgeCount = if (pendingPartnerRequestsCount > 0) pendingPartnerRequestsCount else lowStockCount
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
                            modifier = Modifier.size(18.dp)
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
