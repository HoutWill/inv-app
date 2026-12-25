package com.example.inventoryapp.ui.supplier

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.inventoryapp.data.local.entity.IssueSeverity
import com.example.inventoryapp.data.local.entity.PurchaseOrderItemEntity
import com.example.inventoryapp.ui.components.ProofPhotoGallery
import com.example.inventoryapp.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Item-based Issue Report & Refund Request Bottom Sheet.
 * Allows reporting specific items with reasons, affected quantities,
 * optional notes, and up to 3 attached photo evidence thumbnails.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportSupplierIssueBottomSheet(
    supplierName: String,
    orderNumber: String = "",
    orderItems: List<PurchaseOrderItemEntity> = emptyList(),
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onSubmitIssue: (
        issueType: String,
        severity: IssueSeverity,
        affectedItemName: String,
        affectedQuantity: Int,
        description: String,
        proofUris: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val innerBg = if (isDarkTheme) AppDarkCard else Color(0xFFF8FAFC)
    val borderCol = if (isDarkTheme) AppDarkOutline else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight

    val issueCategories = remember {
        listOf(
            "Damaged Goods",
            "Missing / Short Qty",
            "Wrong Item Delivered",
            "Expired / Quality Issue",
            "Late Shipment"
        )
    }

    var selectedIssueType by remember { mutableStateOf(issueCategories.first()) }
    var selectedSeverity by remember { mutableStateOf(IssueSeverity.HIGH) }
    var affectedItemName by remember {
        mutableStateOf(orderItems.firstOrNull()?.productName ?: "")
    }
    var affectedQuantityText by remember {
        mutableStateOf(orderItems.firstOrNull()?.quantity?.toString() ?: "1")
    }
    var description by remember { mutableStateOf("") }
    var attachedPhotos by remember { mutableStateOf<List<String>>(emptyList()) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null && attachedPhotos.size < 3) {
            attachedPhotos = attachedPhotos + uri.toString()
        }
    }

    val quickSuggestions = remember(selectedIssueType) {
        when (selectedIssueType) {
            "Damaged Goods" -> listOf(
                "Outer cartons crushed on arrival",
                "Broken seals / leaking packaging"
            )
            "Missing / Short Qty" -> listOf(
                "Received fewer units than packing manifest",
                "1 case missing from shipment"
            )
            "Wrong Item Delivered" -> listOf(
                "Wrong SKU or pack size shipped",
                "Received unrequested substitute product"
            )
            "Expired / Quality Issue" -> listOf(
                "Near-expiry batch (< 14 days left)",
                "Off-temperature on delivery"
            )
            else -> listOf(
                "Delivery missed scheduled window",
                "Carrier tracking stalled"
            )
        }
    }

    fun animateDismiss() {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = cardBg,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = textSecondary.copy(alpha = 0.4f)
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFEF4444).copy(alpha = 0.14f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.ReportProblem,
                                contentDescription = null,
                                tint = Color(0xFFEF4444),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Report Issue / Refund",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (orderNumber.isNotBlank()) "$supplierName • $orderNumber" else supplierName,
                            fontSize = 12.sp,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = { animateDismiss() },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = textSecondary
                    )
                }
            }

            // Issue Reason Chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "REASON FOR REPORT / REFUND",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = textSecondary,
                    letterSpacing = 0.8.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    issueCategories.forEach { category ->
                        val isSelected = selectedIssueType == category
                        Surface(
                            onClick = { selectedIssueType = category },
                            shape = CircleShape,
                            color = if (isSelected) Color(0xFFEF4444) else innerBg,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) Color(0xFFEF4444) else borderCol
                            )
                        ) {
                            Text(
                                text = category,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // Quick Item Chips when opened from an order
            if (orderItems.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "AFFECTED ITEM RECEIVED",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = textSecondary,
                        letterSpacing = 0.8.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        orderItems.forEach { item ->
                            val isSelected = affectedItemName == item.productName
                            Surface(
                                onClick = {
                                    affectedItemName = item.productName
                                    affectedQuantityText = item.quantity.toString()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) AppPrimary.copy(alpha = 0.14f) else innerBg,
                                border = BorderStroke(1.dp, if (isSelected) AppPrimary else borderCol)
                            ) {
                                Text(
                                    text = "${item.productName} (${item.quantity})",
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) AppPrimary else textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Affected Product Name & Quantity Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = affectedItemName,
                    onValueChange = { affectedItemName = it },
                    label = { Text("Affected Item Name") },
                    placeholder = { Text("e.g. Nutella 400g") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.8f)
                )
                OutlinedTextField(
                    value = affectedQuantityText,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() }) affectedQuantityText = input
                    },
                    label = { Text("Qty") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.75f)
                )
            }

            // Photo Evidence Section (Up to 3 photos)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "PHOTO EVIDENCE (UP TO 3 PHOTOS)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = textSecondary,
                    letterSpacing = 0.8.sp
                )

                ProofPhotoGallery(
                    photoUris = attachedPhotos,
                    maxPhotos = 3,
                    onAddPhoto = { galleryLauncher.launch("image/*") },
                    onRemovePhoto = { index ->
                        attachedPhotos = attachedPhotos.filterIndexed { i, _ -> i != index }
                    },
                    isDarkTheme = isDarkTheme
                )
            }

            // Quick Suggestions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickSuggestions.forEach { suggestion ->
                    Surface(
                        onClick = { description = suggestion },
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFEF4444).copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.2f))
                    ) {
                        Text(
                            text = "+ $suggestion",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFEF4444),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Detailed Description
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Details & Description") },
                placeholder = { Text("Describe damage, missing units, or refund reason...") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Submit Button
            val canSubmit = description.isNotBlank()
            Button(
                onClick = {
                    val qty = affectedQuantityText.toIntOrNull() ?: 1
                    onSubmitIssue(
                        selectedIssueType,
                        selectedSeverity,
                        affectedItemName,
                        qty,
                        description,
                        attachedPhotos.joinToString(",")
                    )
                    animateDismiss()
                },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFEF4444),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ReportProblem,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Submit Report / Refund Request",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
