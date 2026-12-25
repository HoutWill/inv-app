package com.example.inventoryapp.core.components
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.R
import com.example.inventoryapp.core.theme.*

/**
 * Shared minimalist Material 3 component kit used by both Supplier and Middleman portals.
 * Designed for:
 * - Zero heavy shadows & zero decorative gradients (smooth 60fps on 4GB RAM devices)
 * - Consistent Purple (#6C63FF) & Violet (#7C3AED) tokens on clean white hairline cards (#E4E7F2)
 * - Tabular numerals ("tnum") on all counts and amounts
 */

data class PortalSummaryItem(
    val label: String,
    val value: String,
    val dotColor: Color? = null,
    val valueColor: Color? = null,
    val onClick: (() -> Unit)? = null
)

@Composable
fun PortalSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    isDarkTheme: Boolean = false,
    onScanClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bg = if (isDarkTheme) AppDarkCard else M3TonalBlueSurfaceAlt
    val border = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textMuted = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search",
                tint = textMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = textMuted,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    cursorBrush = SolidColor(M3PrimaryPurple),
                    textStyle = TextStyle(
                        color = textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear",
                        tint = textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            if (onScanClick != null) {
                IconButton(
                    onClick = onScanClick,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_pos_barcode),
                        contentDescription = "Scan",
                        tint = textMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PortalDropdownPill(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    isActive: Boolean = selectedIndex != 0,
    isDarkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val border = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textMuted = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            shape = CircleShape,
            color = if (isActive) M3PrimaryPurple.copy(alpha = 0.12f) else cardBg,
            border = BorderStroke(1.dp, if (isActive) M3PrimaryPurple else border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isActive) M3PrimaryPurple else textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = if (isActive) M3PrimaryPurple else textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(cardBg)
        ) {
            options.forEachIndexed { idx, opt ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = opt,
                            color = textPrimary,
                            fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    onClick = {
                        onSelected(idx)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun PortalSummaryStrip(
    items: List<PortalSummaryItem>,
    isDarkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val border = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textMuted = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(1.dp, border),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, item ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .let { mod ->
                            if (item.onClick != null) mod.clickable { item.onClick.invoke() } else mod
                        }
                        .padding(vertical = 2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (item.dotColor != null) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(item.dotColor, CircleShape)
                            )
                        }
                        Text(
                            text = item.label,
                            fontSize = 11.sp,
                            color = textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = item.value,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = item.valueColor ?: textPrimary,
                        maxLines = 1
                    )
                }

                if (idx < items.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(26.dp)
                            .background(border)
                    )
                }
            }
        }
    }
}

@Composable
fun PortalStatusPill(
    label: String,
    bgColor: Color,
    fgColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = bgColor,
        modifier = modifier
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = fgColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun PortalEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDarkTheme: Boolean = false,
    ctaLabel: String? = null,
    onCtaClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val border = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textMuted = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(1.dp, border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.2f) else M3TonalBlueSurface,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = M3PrimaryPurple,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                color = textMuted,
                textAlign = TextAlign.Center
            )
            if (!ctaLabel.isNullOrBlank() && onCtaClick != null) {
                val cleanLabel = ctaLabel.removePrefix("+").trim().removePrefix("+").trim()
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onCtaClick,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = M3PrimaryPurple,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(cleanLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

data class PortalOverviewCardItem(
    val label: String,
    val labelColor: Color,
    val value: String,
    val onClick: () -> Unit
)

/**
 * Shared 1-row horizontal swipeable OVERVIEW strip matching Middleman Dashboard exactly:
 * - Header row: "OVERVIEW" (left) and "Swipe ->" (right)
 * - 145dp rounded white cards with hairline border, colored top label, bold tabular value, right chevron
 */
@Composable
fun PortalOverviewSwipeRow(
    items: List<PortalOverviewCardItem>,
    isDarkTheme: Boolean = false,
    title: String = "OVERVIEW",
    hint: String = "Swipe →",
    modifier: Modifier = Modifier
) {
    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = textSecondary,
                letterSpacing = 0.8.sp
            )
            Text(
                text = hint,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = textSecondary
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items.forEach { card ->
                Surface(
                    onClick = card.onClick,
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.width(148.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = card.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = card.labelColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = card.value,
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PortalSectionHeader(
    title: String,
    isDarkTheme: Boolean = false,
    trailing: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary
        )
        trailing?.invoke()
    }
}
