package com.example.inventoryapp.feature.supplier
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.UserEntity
import com.example.inventoryapp.core.theme.*

/**
 * Supplier Settings & Profile Screen, matching the Middleman configuration view.
 */
@Composable
fun SupplierSettingsScreen(
    user: UserEntity,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight

    var carrierSyncEnabled by remember { mutableStateOf(true) }
    var autoConfirmLowStock by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp)
    ) {
        // 1. Compact Profile Header Card
        item {
            val cleanName = user.fullName.replace(" (Supplier)", "").trim().ifBlank { "Supplier" }
            val userInitials = cleanName
                .split("\\s+".toRegex())
                .mapNotNull { it.firstOrNull { c -> c.isLetter() }?.uppercaseChar() }
                .take(2)
                .joinToString("")
                .ifBlank { "SP" }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                border = BorderStroke(1.dp, if (isDarkTheme) AppDarkOutline else M3CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(M3PrimaryPurple),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(userInitials, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = Color.White)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cleanName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = textPrimary, maxLines = 1)
                        Text(user.email.ifBlank { "No email set" }, fontSize = 12.5.sp, color = textSecondary, maxLines = 1)
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (isDarkTheme) AppEmerald.copy(alpha = 0.22f) else M3StatusDoneBg
                    ) {
                        Text(
                            text = "Verified",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) Color(0xFF34D399) else M3StatusDoneFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // 2. Grouped Business & Warehouse Card (54dp rows, hairline dividers)
        item {
            Text(
                text = "WAREHOUSE",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = textSecondary,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardBg,
                border = BorderStroke(1.dp, if (isDarkTheme) AppDarkOutline else M3CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Badge, contentDescription = null, tint = textSecondary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Partner ID", fontSize = 12.sp, color = textSecondary)
                            Text(user.uniqueCode.ifBlank { "Not assigned" }, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textPrimary)
                        }
                    }
                    HorizontalDivider(color = if (isDarkTheme) AppDarkOutline else M3CardBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Phone, contentDescription = null, tint = textSecondary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dispatch Desk", fontSize = 12.sp, color = textSecondary)
                            Text(user.phoneNumber.ifBlank { "Not set" }, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textPrimary)
                        }
                    }
                }
            }
        }

        // 3. Grouped App Preferences Card (56dp rows, leading icons, #6C63FF switches)
        item {
            Text(
                text = "PREFERENCES",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = textSecondary,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardBg,
                border = BorderStroke(1.dp, if (isDarkTheme) AppDarkOutline else M3CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onToggleTheme() }.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode, contentDescription = null, tint = textSecondary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dark Mode", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textPrimary)
                            Text(if (isDarkTheme) "On" else "Off", fontSize = 12.sp, color = textSecondary)
                        }
                        Switch(
                            checked = isDarkTheme,
                            onCheckedChange = { onToggleTheme() },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = M3PrimaryPurple)
                        )
                    }
                    HorizontalDivider(color = if (isDarkTheme) AppDarkOutline else M3CardBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { carrierSyncEnabled = !carrierSyncEnabled }.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.LocalShipping, contentDescription = null, tint = textSecondary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Carrier Sync", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textPrimary)
                            Text("Auto-send tracking updates", fontSize = 12.sp, color = textSecondary)
                        }
                        Switch(
                            checked = carrierSyncEnabled,
                            onCheckedChange = { carrierSyncEnabled = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = M3PrimaryPurple)
                        )
                    }
                    HorizontalDivider(color = if (isDarkTheme) AppDarkOutline else M3CardBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { autoConfirmLowStock = !autoConfirmLowStock }.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = textSecondary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Accept", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textPrimary)
                            Text("Confirm in-stock requests", fontSize = 12.sp, color = textSecondary)
                        }
                        Switch(
                            checked = autoConfirmLowStock,
                            onCheckedChange = { autoConfirmLowStock = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = M3PrimaryPurple)
                        )
                    }
                }
            }
        }

        // 4. Clean Account Logout Action
        item {
            val logoutFg = if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
            Surface(
                onClick = onLogout,
                shape = CircleShape,
                color = if (isDarkTheme) AppRose.copy(alpha = 0.16f) else M3StatusErrorBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = logoutFg, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Log Out", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = logoutFg)
                }
            }
        }
    }
}
