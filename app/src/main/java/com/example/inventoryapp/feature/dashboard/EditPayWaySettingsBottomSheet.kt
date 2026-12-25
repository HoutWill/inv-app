package com.example.inventoryapp.feature.dashboard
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Size
import com.example.inventoryapp.core.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Simple Payment QR Settings Bottom Sheet.
 * Upload your own bank / KHQR image once — POS checkout displays it directly with no API or verification needed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditPayWaySettingsBottomSheet(
    currentQrUri: String = "",
    currentQrLabel: String = "POS STORE",
    isDarkTheme: Boolean = false,
    onSaveQr: (qrUri: String, label: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var qrUri by remember(currentQrUri) { mutableStateOf(currentQrUri) }
    var labelInput by remember(currentQrLabel) { mutableStateOf(currentQrLabel.ifBlank { "POS STORE" }) }
    var isSavingImage by remember { mutableStateOf(false) }
    val sessionCreatedUris = remember { mutableStateListOf<String>() }

    val bgSurface = if (isDarkTheme) AppDarkSurface else Color.White
    val innerBg = if (isDarkTheme) AppDarkCard else M3BgLightAlt
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted

    val qrImageRequest = remember(context, qrUri) {
        if (qrUri.isBlank()) null
        else ImageRequest.Builder(context)
            .data(qrUri)
            .size(Size(512, 512))
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build()
    }

    val pickQrLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            isSavingImage = true
            scope.launch {
                val saved = persistPaymentQrImage(context, uri)
                isSavingImage = false
                if (saved != null) {
                    val previous = qrUri
                    if (previous != currentQrUri && previous in sessionCreatedUris) {
                        deletePaymentQrFileIfManaged(context, previous)
                        sessionCreatedUris.remove(previous)
                    }
                    sessionCreatedUris.add(saved)
                    qrUri = saved
                } else {
                    Toast.makeText(context, "Could not import QR image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun dismissWithoutSaving() {
        val toClean = sessionCreatedUris.filter { it != currentQrUri }
        sessionCreatedUris.clear()
        if (toClean.isNotEmpty()) {
            scope.launch {
                toClean.forEach { deletePaymentQrFileIfManaged(context, it) }
            }
        }
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = ::dismissWithoutSaving,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = bgSurface,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                width = 38.dp,
                height = 4.dp,
                color = if (isDarkTheme) AppDarkOutline else M3DragHandle
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Payment QR",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary
                    )
                    Text(
                        text = "Upload your QR code — shown directly at POS checkout",
                        fontSize = 12.5.sp,
                        color = textSecondary
                    )
                }

                Surface(
                    onClick = ::dismissWithoutSaving,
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
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // QR Image Upload / Preview Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = innerBg,
                border = BorderStroke(1.dp, borderCol),
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Always pure white box so QR stays readable in dark mode
                    Surface(
                        onClick = { if (!isSavingImage) pickQrLauncher.launch("image/*") },
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, M3CardBorder),
                        modifier = Modifier.size(210.dp)
                    ) {
                        when {
                            isSavingImage -> Box(contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = M3PrimaryPurple, strokeWidth = 2.5.dp)
                            }
                            qrImageRequest != null -> AsyncImage(
                                model = qrImageRequest,
                                contentDescription = "Shop Payment QR",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp)
                            )
                            else -> Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .background(M3TonalBlueSurface, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.QrCode2,
                                        contentDescription = null,
                                        tint = M3PrimaryPurple,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "No QR uploaded",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = M3TextPrimary
                                )
                                Text(
                                    text = "Tap to import your bank / KHQR image",
                                    fontSize = 11.5.sp,
                                    color = M3TextMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { if (!isSavingImage) pickQrLauncher.launch("image/*") },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDarkTheme) M3PrimaryPurple.copy(alpha = 0.22f) else M3TonalBlueSurface,
                                contentColor = if (isDarkTheme) AppPrimaryLight else M3PrimaryPurple
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (qrUri.isBlank()) "Import QR" else "Change QR",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (qrUri.isNotBlank()) {
                            val errFg = if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
                            OutlinedButton(
                                onClick = {
                                    val previous = qrUri
                                    if (previous != currentQrUri && previous in sessionCreatedUris) {
                                        scope.launch { deletePaymentQrFileIfManaged(context, previous) }
                                        sessionCreatedUris.remove(previous)
                                    }
                                    qrUri = ""
                                },
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, errFg.copy(alpha = 0.4f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = errFg),
                                modifier = Modifier.height(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove QR",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Remove", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Optional Shop / Display Name
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "DISPLAY NAME (OPTIONAL)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = textSecondary,
                    letterSpacing = 0.6.sp
                )
                OutlinedTextField(
                    value = labelInput,
                    onValueChange = { labelInput = it },
                    placeholder = { Text("e.g. POS STORE", color = textSecondary.copy(alpha = 0.5f)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = M3PrimaryPurple,
                        unfocusedBorderColor = borderCol,
                        focusedContainerColor = innerBg,
                        unfocusedContainerColor = innerBg,
                        focusedTextColor = textPrimary,
                        unfocusedTextColor = textPrimary,
                        focusedLabelColor = if (isDarkTheme) AppPrimaryLight else M3PrimaryPurple,
                        unfocusedLabelColor = textSecondary,
                        cursorColor = M3PrimaryPurple
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Save Button
            Button(
                onClick = {
                    val finalUri = qrUri
                    val staleToDelete = buildList {
                        if (currentQrUri.isNotBlank() && currentQrUri != finalUri) {
                            add(currentQrUri)
                        }
                        sessionCreatedUris.forEach { uriStr ->
                            if (uriStr != finalUri) add(uriStr)
                        }
                    }.distinct()
                    sessionCreatedUris.clear()
                    if (staleToDelete.isNotEmpty()) {
                        scope.launch {
                            staleToDelete.forEach { deletePaymentQrFileIfManaged(context, it) }
                        }
                    }
                    onSaveQr(finalUri, labelInput.trim().ifBlank { "POS STORE" })
                    Toast.makeText(
                        context,
                        if (finalUri.isNotBlank()) "Payment QR saved" else "Payment QR cleared",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                enabled = !isSavingImage,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = M3PrimaryPurple,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save QR", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private const val MAX_QR_DIM_PX = 1280

private suspend fun deletePaymentQrFileIfManaged(context: Context, uriString: String) =
    withContext(Dispatchers.IO) {
        if (uriString.isBlank()) return@withContext
        runCatching {
            val qrDir = File(context.filesDir, "payment_qr").canonicalFile
            val parsed = Uri.parse(uriString)
            if (parsed.scheme == "file" && !parsed.path.isNullOrBlank()) {
                val target = File(parsed.path!!).canonicalFile
                if (target.parentFile == qrDir && target.exists()) {
                    target.delete()
                }
            }
        }
    }

private suspend fun persistPaymentQrImage(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "payment_qr").apply { mkdirs() }
        val target = File(dir, "shop_qr_${UUID.randomUUID()}.png")
        try {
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
            var sample = 1
            while (boundsOpts.outWidth / sample > MAX_QR_DIM_PX * 2 ||
                boundsOpts.outHeight / sample > MAX_QR_DIM_PX * 2
            ) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: return@withContext null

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
            val rotatedIsSwapped = orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
                orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
                orientation == ExifInterface.ORIENTATION_TRANSVERSE
            val effectiveW = if (rotatedIsSwapped) bitmap.height else bitmap.width
            val effectiveH = if (rotatedIsSwapped) bitmap.width else bitmap.height
            val maxSide = maxOf(effectiveW, effectiveH)
            if (maxSide > MAX_QR_DIM_PX && maxSide > 0) {
                val ratio = MAX_QR_DIM_PX.toFloat() / maxSide.toFloat()
                matrix.postScale(ratio, ratio)
            }
            val transformed = if (!matrix.isIdentity) {
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            } else {
                bitmap
            }
            // PNG keeps QR edges razor-sharp without JPEG compression artifacts
            FileOutputStream(target).use { out ->
                transformed.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (transformed !== bitmap) transformed.recycle()
            bitmap.recycle()
            target.toURI().toString()
        } catch (_: Exception) {
            runCatching { target.delete() }
            null
        }
    }
