package com.example.inventoryapp.feature.auth
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.core.theme.AppDarkOutline
import com.example.inventoryapp.core.theme.AppDarkSurface
import com.example.inventoryapp.core.theme.AppLightOutline
import com.example.inventoryapp.core.theme.AppLightSurface
import com.example.inventoryapp.core.theme.AppPrimary
import com.example.inventoryapp.core.theme.AppPrimaryContainer
import com.example.inventoryapp.core.theme.AppPrimaryLight
import com.example.inventoryapp.core.theme.AppTextPrimaryDark
import com.example.inventoryapp.core.theme.AppTextPrimaryLight
import com.example.inventoryapp.core.theme.AppTextSecondaryDark
import com.example.inventoryapp.core.theme.AppTextSecondaryLight
import com.example.inventoryapp.core.theme.M3DragHandle
import com.example.inventoryapp.core.theme.rememberSafeModalBottomSheetState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TermsAndConditionsSheet(
    onDismiss: () -> Unit,
    onAccept: () -> Unit,
    isDarkTheme: Boolean = isSystemInDarkTheme()
) {
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBg = if (isDarkTheme) AppDarkSurface else AppLightSurface
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else AppTextPrimaryLight
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else AppTextSecondaryLight
    val dividerCol = if (isDarkTheme) AppDarkOutline else AppLightOutline
    val iconContainerBg = if (isDarkTheme) AppPrimary.copy(alpha = 0.2f) else AppPrimaryContainer
    val iconTint = if (isDarkTheme) AppPrimaryLight else AppPrimary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = if (isDarkTheme) textSecondary.copy(alpha = 0.4f) else M3DragHandle
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = iconContainerBg,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Gavel,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                    Text(
                        text = "Terms & Operating Rules",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = textSecondary
                    )
                }
            }

            HorizontalDivider(
                color = dividerCol,
                modifier = Modifier.padding(vertical = 12.dp)
            )

            // Scrollable Content
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .height(420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp)
            ) {
                TermsSection(
                    number = "1",
                    title = "Role-Based Access & Scopes",
                    body = "• Business Owners maintain full access to product management, pricing models, stock counts, and supplier catalogs.\n• Supplier Partners are restricted exclusively to their own assigned purchase orders. Retail profit margins and third-party supplier listings are strictly confidential.",
                    titleColor = textPrimary,
                    bodyColor = textSecondary
                )

                TermsSection(
                    number = "2",
                    title = "Purchase Order & Inbound Rules",
                    body = "• Orders are issued in PENDING status. The Owner can cancel an order anytime before confirmation.\n• Suppliers may CONFIRM or REJECT with a valid reason.\n• Critical Stock Rule: Marking an order as DELIVERED does not increase warehouse inventory. Stock on hand is only updated when the Owner inspects and marks the order as RECEIVED.",
                    titleColor = textPrimary,
                    bodyColor = textSecondary
                )

                TermsSection(
                    number = "3",
                    title = "Inventory Accuracy & Audit Trails",
                    body = "• Every stock movement (Inbound, Outbound, Restock, Shrinkage/Loss) writes an unalterable audit log with timestamp, operator ID, and previous/new quantities.",
                    titleColor = textPrimary,
                    bodyColor = textSecondary
                )

                TermsSection(
                    number = "4",
                    title = "Pricing & Data Confidentiality",
                    body = "• Unit purchase costs, volume tier discounts, and supplier contacts are confidential commercial data.\n• All local passwords are encrypted with PBKDF2 salted hashes. Plaintext credentials are never stored.",
                    titleColor = textPrimary,
                    bodyColor = textSecondary
                )
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = onAccept,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppPrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = "I Understand & Agree",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun TermsSection(
    number: String,
    title: String,
    body: String,
    titleColor: Color,
    bodyColor: Color
) {
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        Text(
            text = "$number. $title",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = titleColor
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = bodyColor
        )
    }
}
