package com.example.inventoryapp.feature.supplier
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.IssueSeverity
import com.example.inventoryapp.data.local.entity.PurchaseOrderItemEntity
import com.example.inventoryapp.core.components.ProofPhotoGallery
import com.example.inventoryapp.core.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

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
    val context = LocalContext.current
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val innerBg = if (isDarkTheme) AppDarkCard else Color(0xFFF8FAFC)
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val issueFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = textPrimary,
        unfocusedTextColor = textPrimary,
        focusedLabelColor = M3PrimaryPurple,
        unfocusedLabelColor = textSecondary,
        focusedPlaceholderColor = textSecondary.copy(alpha = 0.6f),
        unfocusedPlaceholderColor = textSecondary.copy(alpha = 0.6f),
        focusedBorderColor = M3PrimaryPurple,
        unfocusedBorderColor = borderCol,
        focusedContainerColor = innerBg,
        unfocusedContainerColor = innerBg,
        cursorColor = M3PrimaryPurple
    )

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
    var isProcessingPhoto by remember { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null && attachedPhotos.size < 3) {
            isProcessingPhoto = true
            scope.launch {
                val savedUri = persistIssueProofPhoto(context, uri)
                isProcessingPhoto = false
                if (savedUri != null) {
                    attachedPhotos = attachedPhotos + savedUri
                } else {
                    Toast.makeText(context, "Could not attach selected photo", Toast.LENGTH_SHORT).show()
                }
            }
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
                    modifier = Modifier.size(40.dp)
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

            // Severity Selector Chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SEVERITY",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = textSecondary,
                    letterSpacing = 0.8.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IssueSeverity.entries.forEach { sev ->
                        val isSelected = selectedSeverity == sev
                        val sevColor = when (sev) {
                            IssueSeverity.LOW -> AppEmerald
                            IssueSeverity.MEDIUM -> M3PrimaryPurple
                            IssueSeverity.HIGH -> AppAmber
                            IssueSeverity.CRITICAL -> AppRose
                        }
                        val label = sev.name.lowercase().replaceFirstChar { it.uppercase() }
                        Surface(
                            onClick = { selectedSeverity = sev },
                            shape = CircleShape,
                            color = if (isSelected) sevColor.copy(alpha = if (isDarkTheme) 0.28f else 0.16f) else innerBg,
                            border = BorderStroke(1.dp, if (isSelected) sevColor else borderCol),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) sevColor else textPrimary,
                                    maxLines = 1
                                )
                            }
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
                    colors = issueFieldColors,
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
                    colors = issueFieldColors,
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
                    onAddPhoto = { if (!isProcessingPhoto) galleryLauncher.launch("image/*") },
                    onRemovePhoto = { index ->
                        val removed = attachedPhotos.getOrNull(index)
                        attachedPhotos = attachedPhotos.filterIndexed { i, _ -> i != index }
                        if (removed != null) {
                            deleteLocalProofPhoto(context, removed)
                        }
                    },
                    isDarkTheme = isDarkTheme
                )
                if (isProcessingPhoto) {
                    Text(
                        text = "Compressing photo...",
                        fontSize = 11.sp,
                        color = textSecondary
                    )
                }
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
                colors = issueFieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            // Submit Button
            val canSubmit = description.isNotBlank() && !isProcessingPhoto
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

private const val MAX_PROOF_DIM_PX = 1024

private suspend fun persistIssueProofPhoto(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, "issue_proofs").apply { mkdirs() }
            val targetFile = File(dir, "proof_${UUID.randomUUID()}.jpg")

            val orientation = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    ExifInterface(input).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOpts)
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = computeProofInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_PROOF_DIM_PX)
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: return@withContext null

            val transformed = transformProofBitmap(decoded, orientation, MAX_PROOF_DIM_PX)
            FileOutputStream(targetFile).use { out ->
                transformed.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            if (transformed !== decoded) decoded.recycle()
            transformed.recycle()
            targetFile.toURI().toString()
        } catch (_: Exception) {
            null
        }
    }

private fun deleteLocalProofPhoto(context: Context, uriString: String) {
    runCatching {
        val proofsDir = File(context.filesDir, "issue_proofs").canonicalFile
        val path = Uri.parse(uriString).path ?: return
        val file = File(path).canonicalFile
        if (file.path.startsWith(proofsDir.path + File.separator) && file.exists()) {
            file.delete()
        }
    }
}

private fun computeProofInSampleSize(width: Int, height: Int, maxDim: Int): Int {
    var sample = 1
    while (width / sample > maxDim * 2 || height / sample > maxDim * 2) {
        sample *= 2
    }
    return sample
}

private fun transformProofBitmap(bitmap: Bitmap, orientation: Int, maxDim: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f)
            matrix.postScale(-1f, 1f)
        }
    }
    val rotated = if (!matrix.isIdentity) {
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    } else bitmap

    val maxSide = maxOf(rotated.width, rotated.height)
    if (maxSide <= maxDim || maxSide == 0) return rotated
    val ratio = maxDim.toFloat() / maxSide.toFloat()
    val scaleMatrix = Matrix().apply { postScale(ratio, ratio) }
    val scaled = Bitmap.createBitmap(rotated, 0, 0, rotated.width, rotated.height, scaleMatrix, true)
    if (rotated !== bitmap) rotated.recycle()
    return scaled
}
