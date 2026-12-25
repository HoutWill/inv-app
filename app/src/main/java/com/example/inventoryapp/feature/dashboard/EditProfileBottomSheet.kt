package com.example.inventoryapp.feature.dashboard
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.inventoryapp.data.local.entity.UserEntity
import com.example.inventoryapp.data.local.entity.UserRole
import com.example.inventoryapp.core.theme.*

/**
 * Edit Profile Bottom Sheet (Matte Minimalist Style).
 * - Matte Black (#141413) avatar circle
 * - Verified pill (#EFEFEA bg, #141413 text)
 * - Single grouped white card with hairline dividers (Full Name, Phone Number, readonly Partner Code with Copy pill)
 * - Single matte black #141413 Save Changes button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileBottomSheet(
    user: UserEntity,
    isDarkTheme: Boolean = false,
    saveError: String? = null,
    onDismiss: () -> Unit,
    onSave: (fullName: String, phoneNumber: String, uniqueCode: String) -> Unit,
    onSaveAsync: ((fullName: String, phoneNumber: String, uniqueCode: String, onResult: (Boolean, String?) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var fullName by remember(user.fullName) { mutableStateOf(user.fullName) }
    var phoneNumber by remember(user.phoneNumber) { mutableStateOf(user.phoneNumber) }
    var uniqueCode by remember(user.uniqueCode) { mutableStateOf(user.uniqueCode) }

    var nameError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(saveError) {
        if (!saveError.isNullOrBlank()) {
            isSaving = false
            nameError = saveError
        }
    }

    val bgCard = if (isDarkTheme) AppDarkSurface else M3BgLight
    val cardSurface = if (isDarkTheme) AppDarkCard else Color.White
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val pillBg = if (isDarkTheme) AppDarkOutline else M3TonalBlueSurface

    val dynamicInitials = remember(fullName) {
        fullName.trim().split("\\s+".toRegex())
            .mapNotNull { part -> part.firstOrNull { it.isLetter() }?.toString() }
            .take(2)
            .joinToString("")
            .uppercase()
            .ifEmpty { "NW" }
    }

    val roleLabel = when (user.role) {
        UserRole.OWNER -> "Middleman • HQ"
        UserRole.SUPPLIER -> "Supplier • Partner"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = bgCard,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                width = 36.dp,
                height = 4.dp,
                color = if (isDarkTheme) textSecondary.copy(alpha = 0.4f) else M3DragHandle
            )
        },
        modifier = modifier
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            // Header Row: Avatar + Title/Email/Badges + Close Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box {
                        Surface(
                            shape = CircleShape,
                            color = M3PrimaryPurple,
                            modifier = Modifier.size(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = dynamicInitials,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 19.sp,
                                    color = Color.White
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = cardSurface,
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.BottomEnd)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit Avatar",
                                    tint = textPrimary,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Edit Profile",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = user.email.ifBlank { "No email" },
                            fontSize = 13.5.sp,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = pillBg
                            ) {
                                Text(
                                    text = "Verified",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = pillBg
                            ) {
                                Text(
                                    text = roleLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(8.dp))

                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = cardSurface,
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

            // Single Unified Grouped White Form Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cardSurface,
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    // Full Name (borderless inline input)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                    ) {
                        Text(
                            text = "FULL NAME",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textSecondary,
                            letterSpacing = 0.6.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        BasicTextField(
                            value = fullName,
                            onValueChange = {
                                fullName = it
                                nameError = null
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            cursorBrush = SolidColor(textPrimary),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next
                            ),
                            decorationBox = { innerTextField ->
                                if (fullName.isEmpty()) {
                                    Text(
                                        text = "e.g. Anthony",
                                        fontSize = 16.sp,
                                        color = textSecondary.copy(alpha = 0.45f)
                                    )
                                }
                                innerTextField()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        nameError?.let { err ->
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = err,
                                color = if (isDarkTheme) Color(0xFFF87171) else M3StatusErrorFg,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    HorizontalDivider(color = borderCol.copy(alpha = 0.8f))

                    // Phone Number (borderless inline input)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                    ) {
                        Text(
                            text = "PHONE NUMBER",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textSecondary,
                            letterSpacing = 0.6.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        BasicTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            cursorBrush = SolidColor(textPrimary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { focusManager.clearFocus() }
                            ),
                            decorationBox = { innerTextField ->
                                if (phoneNumber.isEmpty()) {
                                    Text(
                                        text = "e.g. +1 (555) 019-2831",
                                        fontSize = 16.sp,
                                        color = textSecondary.copy(alpha = 0.45f)
                                    )
                                }
                                innerTextField()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    HorizontalDivider(color = borderCol.copy(alpha = 0.8f))

                    // Partner Code (Read-Only with Copy Pill)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PARTNER ID",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textSecondary,
                                letterSpacing = 0.6.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = uniqueCode,
                                fontSize = 16.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                        }

                        Surface(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(uniqueCode))
                                Toast.makeText(context, "Copied Partner ID: $uniqueCode", Toast.LENGTH_SHORT).show()
                            },
                            shape = CircleShape,
                            color = pillBg
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy",
                                    tint = textPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Copy",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Helper text
            Text(
                text = "Share your Partner ID so suppliers can connect with your inventory.",
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Spacer(Modifier.height(20.dp))

            // Full Width Purple Save Changes Button (No Black Buttons)
            Button(
                onClick = {
                    val cleanName = fullName.trim()
                    if (cleanName.isBlank()) {
                        nameError = "Full name cannot be empty"
                        return@Button
                    }
                    isSaving = true
                    nameError = null
                    if (onSaveAsync != null) {
                        onSaveAsync(cleanName, phoneNumber.trim(), uniqueCode.trim()) { success, err ->
                            isSaving = false
                            if (!success) {
                                nameError = err ?: "Failed to update profile"
                            }
                        }
                    } else {
                        onSave(cleanName, phoneNumber.trim(), uniqueCode.trim())
                    }
                },
                enabled = !isSaving,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = M3PrimaryPurple,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Save Changes",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
