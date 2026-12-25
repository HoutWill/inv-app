package com.example.inventoryapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Standardized Segmented Filter Bar with optional Dropdown Filter.
 * Shared across Middleman Dashboard activity feed and Supplier Orders filter rows.
 */
@Composable
fun SegmentedFilter(
    segments: List<String>,
    selectedSegment: String,
    onSegmentSelected: (String) -> Unit,
    dropdownLabel: String? = null,
    dropdownOptions: List<String> = emptyList(),
    onDropdownOptionSelected: ((String) -> Unit)? = null,
    isDarkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    val cardBg = if (isDarkTheme) Color(0xFF1C1C1E) else Color.White
    val cardBorder = if (isDarkTheme) Color(0xFF38383A) else Color(0xFFE5E5DF)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF141413)
    val textSecondary = if (isDarkTheme) Color(0xFFA1A1AA) else Color(0xFF6B6B66)

    var isDropdownOpen by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Segmented Toggle Pill
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFF1F5F9),
            border = BorderStroke(1.dp, cardBorder)
        ) {
            Row(
                modifier = Modifier.padding(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                segments.forEach { seg ->
                    val isSelected = selectedSegment.equals(seg, ignoreCase = true)
                    Surface(
                        onClick = { onSegmentSelected(seg) },
                        shape = RoundedCornerShape(999.dp),
                        color = if (isSelected) cardBg else Color.Transparent,
                        shadowElevation = if (isSelected) 1.dp else 0.dp
                    ) {
                        Text(
                            text = seg,
                            fontSize = 12.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) textPrimary else textSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Optional Right Dropdown Filter
        if (dropdownLabel != null && dropdownOptions.isNotEmpty()) {
            Box {
                Surface(
                    onClick = { isDropdownOpen = true },
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dropdownLabel,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Dropdown Filter",
                            tint = textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = isDropdownOpen,
                    onDismissRequest = { isDropdownOpen = false },
                    modifier = Modifier.background(cardBg)
                ) {
                    dropdownOptions.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option,
                                    color = if (option == dropdownLabel) Color(0xFF6C63FF) else textPrimary,
                                    fontWeight = if (option == dropdownLabel) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                onDropdownOptionSelected?.invoke(option)
                                isDropdownOpen = false
                            }
                        )
                    }
                }
            }
        }
    }
}
