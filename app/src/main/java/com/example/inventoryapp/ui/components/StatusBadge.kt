package com.example.inventoryapp.ui.components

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
        "INCOMING", "PENDING", "UNPAID" -> Pair(
            if (isDarkTheme) Color(0xFF451A03) else Color(0xFFFEF3C7),
            if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFD97706)
        )
        "CONFIRMED", "PROCESSING" -> Pair(
            if (isDarkTheme) Color(0xFF1E1B4B) else Color(0xFFE0E7FF),
            if (isDarkTheme) Color(0xFFC4B5FD) else Color(0xFF7871F8)
        )
        "IN TRANSIT", "DELIVERED", "DISPATCHED", "EN ROUTE" -> Pair(
            if (isDarkTheme) Color(0xFF3B2E7E) else Color(0xFFDBEAFE),
            if (isDarkTheme) Color(0xFFC4B5FD) else Color(0xFF5B21B6)
        )
        "RECEIVED", "COMPLETED", "PAID", "RESOLVED" -> Pair(
            if (isDarkTheme) Color(0xFF064E3B) else Color(0xFFD1FAE5),
            if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF16A34A)
        )
        "REJECTED", "CANCELLED", "FAILED", "DAMAGED" -> Pair(
            if (isDarkTheme) Color(0xFF450A0A) else Color(0xFFFEE2E2),
            if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFEF4444)
        )
        else -> Pair(
            if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFEFEFEA),
            if (isDarkTheme) Color(0xFFA1A1AA) else Color(0xFF141413)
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
