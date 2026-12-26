package com.example.inventoryapp.core.components
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.core.theme.*

/**
 * Standardized Order & Inventory Status Badge Pill.
 * Shared across Middleman and Supplier dashboards, tracking cards, and bottom sheets.
 */
@Composable
fun StatusBadge(
    status: String,
    isDarkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    val (badgeBg, badgeFg) = when (status.uppercase().trim()) {
        "INCOMING", "PENDING", "UNPAID", "UNDER REVIEW", "ACKNOWLEDGED" -> Pair(
            if (isDarkTheme) AppAmber.copy(alpha = 0.2f) else M3StatusPendingBg,
            if (isDarkTheme) Color(0xFFFCD34D) else M3StatusPendingFg
        )
        "CONFIRMED", "PROCESSING" -> Pair(
            if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.24f) else M3StatusConfirmedBg,
            if (isDarkTheme) AppPrimaryLight else M3StatusConfirmedFg
        )
        "IN TRANSIT", "DELIVERED", "DISPATCHED", "EN ROUTE", "REPLACEMENT SENT" -> Pair(
            if (isDarkTheme) M3SecondaryBlue.copy(alpha = 0.24f) else M3StatusTransitBg,
            if (isDarkTheme) Color(0xFFC4B5FD) else M3StatusTransitFg
        )
        "RECEIVED", "COMPLETED", "PAID", "RESOLVED" -> Pair(
            if (isDarkTheme) AppEmerald.copy(alpha = 0.2f) else M3StatusDoneBg,
            if (isDarkTheme) Color(0xFF6EE7B7) else M3StatusDoneFg
        )
        "REJECTED", "CANCELLED", "FAILED", "DAMAGED", "DISMISSED" -> Pair(
            if (isDarkTheme) AppRose.copy(alpha = 0.2f) else M3StatusErrorBg,
            if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
        )
        else -> Pair(
            if (isDarkTheme) AppDarkCard else M3TonalBlueSurfaceAlt,
            if (isDarkTheme) AppTextSecondaryDark else M3TextPrimary
        )
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = badgeBg,
        modifier = modifier
    ) {
        Text(
            text = status,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = badgeFg,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}
