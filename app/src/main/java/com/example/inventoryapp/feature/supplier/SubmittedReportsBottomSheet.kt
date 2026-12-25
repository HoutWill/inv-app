package com.example.inventoryapp.feature.supplier
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.inventoryapp.data.local.entity.SupplierIssueEntity
import com.example.inventoryapp.data.local.entity.SupplierIssueStatus
import com.example.inventoryapp.core.components.StatusBadge
import com.example.inventoryapp.core.components.ProofPhotoGallery
import com.example.inventoryapp.core.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Submitted Reports & Issues History Bottom Sheet.
 * Displays all logged item issue/refund reports with status badges,
 * item details, supplier name, issue reason, and attached proof photo thumbnails.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmittedReportsBottomSheet(
    reports: List<SupplierIssueEntity>,
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit
) {
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)

    val cardBg = if (isDarkTheme) AppDarkSurface else Color.White
    val innerBg = if (isDarkTheme) AppDarkCard else Color(0xFFF8FAFC)
    val borderCol = if (isDarkTheme) AppDarkOutline else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight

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
                .fillMaxHeight(0.85f)
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFEF4444).copy(alpha = 0.14f),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.ReportProblem,
                                contentDescription = null,
                                tint = Color(0xFFEF4444),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column {
                        Text(
                            text = "Submitted Reports",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                        Text(
                            text = "${reports.size} total issue logs",
                            fontSize = 12.5.sp,
                            color = textSecondary
                        )
                    }
                }

                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = innerBg,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (reports.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.AssignmentTurnedIn,
                            contentDescription = null,
                            tint = textSecondary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "No Submitted Reports Yet",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "When you report damaged items or missing stock, they will appear here.",
                            fontSize = 12.5.sp,
                            color = textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    items(
                        items = reports,
                        key = { it.id },
                        contentType = { "submitted_report" }
                    ) { report ->
                        ReportCardItem(
                            report = report,
                            isDarkTheme = isDarkTheme,
                            innerBg = innerBg,
                            borderCol = borderCol,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        )
                    }
                }
            }
        }
    }
}

private val SUBMITTED_REPORT_DATE_FORMAT = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMM dd, yyyy · HH:mm", Locale.getDefault())
}

@Composable
private fun ReportCardItem(
    report: SupplierIssueEntity,
    isDarkTheme: Boolean,
    innerBg: Color,
    borderCol: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    val dateStr = remember(report.createdAt) {
        (SUBMITTED_REPORT_DATE_FORMAT.get() ?: SimpleDateFormat("MMM dd, yyyy · HH:mm", Locale.getDefault()))
            .format(Date(report.createdAt))
    }
    val photos = remember(report.proofImageUri) {
        report.proofImageUri.split(",").map { it.trim() }.filter { it.isNotBlank() }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = innerBg,
        border = BorderStroke(1.dp, borderCol),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header Row: #RPT-XXXX + Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = report.issueCode,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkTheme) AppPrimaryLight else AppPrimary
                )

                StatusBadge(
                    status = when (report.status) {
                        SupplierIssueStatus.OPEN -> "Under Review"
                        SupplierIssueStatus.ACKNOWLEDGED -> "Acknowledged"
                        SupplierIssueStatus.REPLACEMENT_SENT -> "Replacement Sent"
                        SupplierIssueStatus.RESOLVED -> "Resolved"
                        SupplierIssueStatus.DISMISSED -> "Dismissed"
                    },
                    isDarkTheme = isDarkTheme
                )
            }

            Spacer(Modifier.height(6.dp))

            // Affected Item & Qty Line
            Text(
                text = "${report.affectedQuantity}x ${report.affectedItemName.ifBlank { "Item" }}",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary
            )

            Spacer(Modifier.height(2.dp))

            Text(
                text = "Supplier: ${report.supplierName} ${if (report.orderNumber.isNotBlank()) "• PO: ${report.orderNumber}" else ""}",
                fontSize = 12.sp,
                color = textSecondary
            )

            Spacer(Modifier.height(8.dp))

            // Reason & Note
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = borderCol.copy(alpha = 0.3f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "Reason: ${report.issueType}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFEF4444)
                    )
                    if (report.description.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "\"${report.description}\"",
                            fontSize = 12.sp,
                            color = textPrimary
                        )
                    }
                }
            }

            // Attached Photo Previews (Using Shared ProofPhotoGallery)
            if (photos.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                ProofPhotoGallery(
                    photoUris = photos,
                    isReadOnly = true,
                    isDarkTheme = isDarkTheme
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Reported $dateStr",
                fontSize = 11.sp,
                color = textSecondary
            )
        }
    }
}
