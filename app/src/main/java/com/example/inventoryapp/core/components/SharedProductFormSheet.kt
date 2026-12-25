package com.example.inventoryapp.core.components
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.inventoryapp.R
import com.example.inventoryapp.feature.inventory.AddProductDraft
import com.example.inventoryapp.core.theme.*
import com.example.inventoryapp.core.util.BarcodeGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Shared Add/Edit Product Bottom Sheet Component used by both Middleman and Supplier portals.
 * Features:
 * - Full-resolution Camera capture (via FileProvider) & Gallery import saved locally as downsampled JPEG.
 * - Photo preview with quick remove action.
 * - Single-card grouped form with hairline dividers & Purple M3 tokens.
 * - Inline barcode scanner button preserving current draft (including photo).
 * - Pick-or-type category & unit dropdowns.
 * - Progressive disclosure (+ More details: Selling Price, Reorder Threshold, Brand, Subcategory, Location).
 * - Full-pill CTA button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedProductFormSheet(
    title: String = "Add Product",
    subtitle: String = "Scan barcode or fill essentials",
    submitButtonLabel: String = "Add Product",
    initialDraft: AddProductDraft = AddProductDraft(),
    categories: List<String> = listOf("Meats", "Seafood", "Pantry", "Produce", "Dairy", "Beverages", "Snacks", "Hardware", "General"),
    units: List<String> = listOf("Pcs", "Kg", "Jar", "Can", "Box", "Carton", "Bottle", "Pack", "Bag"),
    existingSkus: Set<String> = emptySet(),
    isDarkTheme: Boolean = false,
    activeColor: Color = M3PrimaryPurple,
    onDismiss: () -> Unit,
    onRequestScanSku: (AddProductDraft) -> Unit = {},
    onSaveProduct: (AddProductDraft) -> Unit,
    modifier: Modifier = Modifier
) {
    var sku by remember(initialDraft.sku) { mutableStateOf(initialDraft.sku) }
    var name by remember(initialDraft.name) { mutableStateOf(initialDraft.name) }
    var category by remember(initialDraft.category) { mutableStateOf(initialDraft.category.ifBlank { categories.first() }) }
    var subcategory by remember(initialDraft.subcategory) { mutableStateOf(initialDraft.subcategory) }
    var brand by remember(initialDraft.brand) { mutableStateOf(initialDraft.brand) }
    var unit by remember(initialDraft.unit) { mutableStateOf(initialDraft.unit.ifBlank { units.first() }) }
    var sellingPriceText by remember(initialDraft.sellingPrice) { mutableStateOf(initialDraft.sellingPrice) }
    var costPriceText by remember(initialDraft.costPrice) { mutableStateOf(initialDraft.costPrice) }
    var quantityText by remember(initialDraft.quantity) { mutableStateOf(initialDraft.quantity) }
    var reorderLevelText by remember(initialDraft.reorderLevel) { mutableStateOf(initialDraft.reorderLevel) }
    var location by remember(initialDraft.location) { mutableStateOf(initialDraft.location) }
    var imageUri by remember(initialDraft.imageUri) { mutableStateOf(initialDraft.imageUri) }
    var sessionSavedImages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingCameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    var isProcessingImage by remember { mutableStateOf(false) }

    var isMoreDetailsExpanded by remember { mutableStateOf(false) }
    var categoryDropdownOpen by remember { mutableStateOf(false) }
    var unitDropdownOpen by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberSafeModalBottomSheetState(skipPartiallyExpanded = true)

    val bgCard = if (isDarkTheme) AppDarkBackground else M3BgLight
    val cardSurface = if (isDarkTheme) AppDarkSurface else Color.White
    val borderCol = if (isDarkTheme) AppDarkOutline else M3CardBorder
    val textPrimary = if (isDarkTheme) AppTextPrimaryDark else M3TextPrimary
    val textSecondary = if (isDarkTheme) AppTextSecondaryDark else M3TextMuted
    val tonalBg = if (isDarkTheme) AppDarkCard else M3TonalBlueSurface

    val errorBg = if (isDarkTheme) AppRose.copy(alpha = 0.2f) else M3StatusErrorBg
    val errorFg = if (isDarkTheme) Color(0xFFFCA5A5) else M3StatusErrorFg
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = activeColor,
        unfocusedBorderColor = borderCol,
        focusedContainerColor = cardSurface,
        unfocusedContainerColor = cardSurface,
        focusedTextColor = textPrimary,
        unfocusedTextColor = textPrimary,
        focusedLabelColor = activeColor,
        unfocusedLabelColor = textSecondary,
        focusedPlaceholderColor = textSecondary.copy(alpha = 0.55f),
        unfocusedPlaceholderColor = textSecondary.copy(alpha = 0.55f),
        cursorColor = activeColor
    )

    fun currentDraft() = AddProductDraft(
        sku = sku,
        name = name,
        category = category,
        subcategory = subcategory,
        brand = brand,
        unit = unit,
        sellingPrice = sellingPriceText,
        costPrice = costPriceText,
        quantity = quantityText,
        reorderLevel = reorderLevelText,
        location = location,
        imageUri = imageUri,
        supplierId = initialDraft.supplierId,
        reorderQty = initialDraft.reorderQty
    )

    fun handleDismiss() {
        sessionSavedImages.forEach { uri -> deleteProductImageIfLocal(context, uri) }
        sessionSavedImages = emptySet()
        onDismiss()
    }

    // Full-resolution camera capture launcher (via FileProvider)
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val path = pendingCameraPath
        pendingCameraPath = null
        if (success && !path.isNullOrBlank()) {
            isProcessingImage = true
            scope.launch {
                val saved = persistCompressedImageFromFile(context, File(path))
                isProcessingImage = false
                if (saved != null) {
                    val prev = imageUri
                    if (prev != null && prev in sessionSavedImages) {
                        deleteProductImageIfLocal(context, prev)
                        sessionSavedImages = sessionSavedImages - prev
                    }
                    sessionSavedImages = sessionSavedImages + saved
                    imageUri = saved
                    errorMessage = null
                } else {
                    errorMessage = "Could not save captured photo"
                }
            }
        } else if (!path.isNullOrBlank()) {
            runCatching { File(path).delete() }
        }
    }

    fun launchCamera() {
        try {
            val captureDir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val tempFile = File(captureDir, "cam_${UUID.randomUUID()}.jpg")
            pendingCameraPath = tempFile.absolutePath
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile
            )
            takePictureLauncher.launch(contentUri)
        } catch (e: Exception) {
            pendingCameraPath = null
            Toast.makeText(context, "Unable to open camera: ${e.message ?: "Error"}", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCamera()
        } else {
            Toast.makeText(context, "Camera permission is required to take a photo", Toast.LENGTH_SHORT).show()
        }
    }

    fun requestCameraCapture() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            launchCamera()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Gallery import launcher
    val pickGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            isProcessingImage = true
            scope.launch {
                val saved = persistCompressedImageFromUri(context, uri)
                isProcessingImage = false
                if (saved != null) {
                    val prev = imageUri
                    if (prev != null && prev in sessionSavedImages) {
                        deleteProductImageIfLocal(context, prev)
                        sessionSavedImages = sessionSavedImages - prev
                    }
                    sessionSavedImages = sessionSavedImages + saved
                    imageUri = saved
                    errorMessage = null
                } else {
                    errorMessage = "Could not import selected photo"
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { handleDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = bgCard,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                width = 38.dp,
                height = 4.dp,
                color = if (isDarkTheme) AppDarkOutline else M3DragHandle
            )
        },
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Header Row: Title + Subtitle + Close (X)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary
                    )
                }

                Surface(
                    onClick = { handleDismiss() },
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
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Product Photo Card: Preview + Camera & Import Actions
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardSurface,
                border = BorderStroke(1.dp, borderCol),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.size(72.dp)) {
                        Surface(
                            onClick = { pickGalleryLauncher.launch("image/*") },
                            shape = RoundedCornerShape(14.dp),
                            color = tonalBg,
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            when {
                                isProcessingImage -> Box(contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(
                                        color = activeColor,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                !imageUri.isNullOrBlank() -> AsyncImage(
                                    model = imageUri,
                                    contentDescription = "Product Photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                else -> Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.PhotoCamera,
                                        contentDescription = "Add Photo",
                                        tint = activeColor,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }

                        if (!imageUri.isNullOrBlank() && !isProcessingImage) {
                            Surface(
                                onClick = {
                                    val prev = imageUri
                                    if (prev != null && prev in sessionSavedImages) {
                                        deleteProductImageIfLocal(context, prev)
                                        sessionSavedImages = sessionSavedImages - prev
                                    }
                                    imageUri = null
                                },
                                shape = CircleShape,
                                color = errorBg,
                                border = BorderStroke(1.dp, cardSurface),
                                modifier = Modifier
                                    .size(24.dp)
                                    .align(Alignment.TopEnd)
                                    .offset(x = 4.dp, y = (-4).dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove photo",
                                        tint = errorFg,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column {
                            Text(
                                text = "Product Photo",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = if (imageUri.isNullOrBlank()) "Take a photo or import from gallery" else "Photo attached · tap to replace",
                                fontSize = 11.5.sp,
                                color = textSecondary
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = { if (!isProcessingImage) requestCameraCapture() },
                                shape = RoundedCornerShape(999.dp),
                                color = activeColor,
                                modifier = Modifier.weight(1f).height(36.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PhotoCamera,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Camera",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            Surface(
                                onClick = { if (!isProcessingImage) pickGalleryLauncher.launch("image/*") },
                                shape = RoundedCornerShape(999.dp),
                                color = tonalBg,
                                border = BorderStroke(1.dp, activeColor.copy(alpha = 0.25f)),
                                modifier = Modifier.weight(1f).height(36.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PhotoLibrary,
                                        contentDescription = null,
                                        tint = activeColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Import",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = activeColor
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Error Banner
            errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = errorBg,
                    border = BorderStroke(1.dp, errorFg.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = errorFg, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(text = err, fontSize = 12.sp, color = errorFg, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Grouped Form Card with Hairline Dividers
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardSurface,
                border = BorderStroke(1.dp, borderCol),
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    // SKU / BARCODE Field + Inline Scan & Generate Actions
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "BARCODE / SKU *",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textSecondary,
                                letterSpacing = 0.5.sp
                            )

                            Surface(
                                onClick = {
                                    sku = BarcodeGenerator.generateInternalEan13(existingSkus)
                                    errorMessage = null
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = tonalBg
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "Generate Barcode",
                                        tint = activeColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Generate",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = activeColor
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = sku,
                                onValueChange = {
                                    sku = it
                                    errorMessage = null
                                },
                                placeholder = { Text("e.g. 885012345678", fontSize = 14.sp, color = textSecondary.copy(alpha = 0.5f)) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )

                            Spacer(Modifier.width(10.dp))

                            // Inline Scan Button (preserves current draft + photo!)
                            Surface(
                                onClick = { onRequestScanSku(currentDraft()) },
                                shape = RoundedCornerShape(12.dp),
                                color = tonalBg,
                                border = BorderStroke(1.dp, activeColor.copy(alpha = 0.3f)),
                                modifier = Modifier.height(50.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_pos_barcode),
                                        contentDescription = "Scan Barcode",
                                        tint = activeColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Scan",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = activeColor
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = borderCol)

                    // PRODUCT NAME Field
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Text(
                            text = "PRODUCT NAME *",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textSecondary,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        OutlinedTextField(
                            value = name,
                            onValueChange = {
                                name = it
                                errorMessage = null
                            },
                            placeholder = { Text("e.g. Coca-Cola Original Can", fontSize = 14.sp, color = textSecondary.copy(alpha = 0.5f)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    HorizontalDivider(color = borderCol)

                    // CATEGORY (Pick or Type) & UNIT (Side by Side)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(modifier = Modifier.weight(1.3f)) {
                            Column {
                                Text(
                                    text = "CATEGORY *",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textSecondary,
                                    letterSpacing = 0.5.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = category,
                                    onValueChange = { category = it },
                                    trailingIcon = {
                                        IconButton(onClick = { categoryDropdownOpen = !categoryDropdownOpen }) {
                                            Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null, tint = textSecondary)
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            DropdownMenu(
                                expanded = categoryDropdownOpen,
                                onDismissRequest = { categoryDropdownOpen = false },
                                modifier = Modifier.background(cardSurface)
                            ) {
                                categories.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat, fontSize = 13.sp, color = textPrimary) },
                                        onClick = {
                                            category = cat
                                            categoryDropdownOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            Column {
                                Text(
                                    text = "UNIT *",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textSecondary,
                                    letterSpacing = 0.5.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = unit,
                                    onValueChange = { unit = it },
                                    trailingIcon = {
                                        IconButton(onClick = { unitDropdownOpen = !unitDropdownOpen }) {
                                            Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null, tint = textSecondary)
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            DropdownMenu(
                                expanded = unitDropdownOpen,
                                onDismissRequest = { unitDropdownOpen = false },
                                modifier = Modifier.background(cardSurface)
                            ) {
                                units.forEach { u ->
                                    DropdownMenuItem(
                                        text = { Text(u, fontSize = 13.sp, color = textPrimary) },
                                        onClick = {
                                            unit = u
                                            unitDropdownOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = borderCol)

                    // PRICING & INITIAL QUANTITY (Side by Side)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "UNIT COST ($) *",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textSecondary,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            OutlinedTextField(
                                value = costPriceText,
                                onValueChange = { costPriceText = it },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "INITIAL STOCK *",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textSecondary,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            OutlinedTextField(
                                value = quantityText,
                                onValueChange = { quantityText = it },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Progressive Disclosure (+ More Details)
                    AnimatedVisibility(visible = isMoreDetailsExpanded) {
                        Column {
                            HorizontalDivider(color = borderCol)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("SELLING PRICE ($)", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = textSecondary)
                                    Spacer(Modifier.height(4.dp))
                                    OutlinedTextField(
                                        value = sellingPriceText,
                                        onValueChange = { sellingPriceText = it },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text("REORDER LEVEL", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = textSecondary)
                                    Spacer(Modifier.height(4.dp))
                                    OutlinedTextField(
                                        value = reorderLevelText,
                                        onValueChange = { reorderLevelText = it },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            HorizontalDivider(color = borderCol)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("BRAND", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = textSecondary)
                                    Spacer(Modifier.height(4.dp))
                                    OutlinedTextField(
                                        value = brand,
                                        onValueChange = { brand = it },
                                        placeholder = { Text("e.g. Nestle", fontSize = 13.sp, color = textSecondary.copy(alpha = 0.5f)) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text("SUBCATEGORY", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = textSecondary)
                                    Spacer(Modifier.height(4.dp))
                                    OutlinedTextField(
                                        value = subcategory,
                                        onValueChange = { subcategory = it },
                                        placeholder = { Text("e.g. Canned", fontSize = 13.sp, color = textSecondary.copy(alpha = 0.5f)) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            HorizontalDivider(color = borderCol)

                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                Text("WAREHOUSE LOCATION", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = textSecondary)
                                Spacer(Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = location,
                                    onValueChange = { location = it },
                                    placeholder = { Text("e.g. Shelf B-4", fontSize = 14.sp, color = textSecondary.copy(alpha = 0.5f)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = borderCol)

                    // Toggle Button for More Details
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isMoreDetailsExpanded = !isMoreDetailsExpanded }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isMoreDetailsExpanded) "− Hide Extra Fields" else "+ More Details (Price, Brand, Location)",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = activeColor
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Full-Width Pill CTA Submit Button
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val cleanSku = sku.trim()

                    if (cleanName.isBlank()) {
                        errorMessage = "Product name cannot be empty"
                        return@Button
                    }
                    if (cleanSku.isBlank()) {
                        errorMessage = "Barcode / SKU cannot be empty"
                        return@Button
                    }
                    if (existingSkus.any { it.equals(cleanSku, ignoreCase = true) }) {
                        errorMessage = "A product with SKU '$cleanSku' already exists"
                        return@Button
                    }

                    val trimmedCost = costPriceText.trim()
                    val parsedCost = if (trimmedCost.isEmpty()) 0.0 else trimmedCost.toDoubleOrNull()
                    if (parsedCost == null || !parsedCost.isFinite() || parsedCost < 0.0) {
                        errorMessage = "Unit cost must be a valid non-negative number"
                        return@Button
                    }

                    val trimmedQty = quantityText.trim()
                    val parsedQty = if (trimmedQty.isEmpty()) 0 else trimmedQty.toIntOrNull()
                    if (parsedQty == null || parsedQty < 0) {
                        errorMessage = "Initial stock must be a valid non-negative integer"
                        return@Button
                    }

                    val trimmedSelling = sellingPriceText.trim()
                    val parsedSelling = if (trimmedSelling.isEmpty()) 0.0 else trimmedSelling.toDoubleOrNull()
                    if (parsedSelling == null || !parsedSelling.isFinite() || parsedSelling < 0.0) {
                        isMoreDetailsExpanded = true
                        errorMessage = "Selling price must be a valid non-negative number"
                        return@Button
                    }

                    val trimmedReorder = reorderLevelText.trim()
                    val parsedReorder = if (trimmedReorder.isEmpty()) 0 else trimmedReorder.toIntOrNull()
                    if (parsedReorder == null || parsedReorder < 0) {
                        isMoreDetailsExpanded = true
                        errorMessage = "Reorder level must be a valid non-negative integer"
                        return@Button
                    }

                    // Clean up superseded/removed local product image on save
                    val previousSavedUri = initialDraft.imageUri
                    if (!previousSavedUri.isNullOrBlank() && previousSavedUri != imageUri) {
                        deleteProductImageIfLocal(context, previousSavedUri)
                    }
                    sessionSavedImages = emptySet()

                    val draft = currentDraft().copy(
                        sku = cleanSku,
                        name = cleanName,
                        category = category.trim().ifBlank { "General" },
                        subcategory = subcategory.trim(),
                        brand = brand.trim(),
                        unit = unit.trim().ifBlank { "Pcs" },
                        location = location.trim()
                    )

                    onSaveProduct(draft)
                },
                enabled = !isProcessingImage,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = activeColor,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = submitButtonLabel,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private const val MAX_IMAGE_DIM_PX = 1024

private suspend fun persistCompressedImageFromFile(context: Context, sourceFile: File): String? =
    withContext(Dispatchers.IO) {
        try {
            if (!sourceFile.exists() || sourceFile.length() == 0L) return@withContext null
            val targetFile = newProductImageFile(context)
            val orientation = runCatching {
                ExifInterface(sourceFile.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceFile.absolutePath, boundsOpts)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_IMAGE_DIM_PX)
            }
            val bitmap = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts) ?: return@withContext null
            val transformed = rotateAndScaleIfNeeded(bitmap, orientation, MAX_IMAGE_DIM_PX)
            FileOutputStream(targetFile).use { out ->
                transformed.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            if (transformed !== bitmap) bitmap.recycle()
            transformed.recycle()
            runCatching { sourceFile.delete() }
            targetFile.toURI().toString()
        } catch (_: Exception) {
            null
        }
    }

private suspend fun persistCompressedImageFromUri(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        try {
            val targetFile = newProductImageFile(context)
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
                inSampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_IMAGE_DIM_PX)
            }
            val bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: return@withContext null
            val transformed = rotateAndScaleIfNeeded(bitmap, orientation, MAX_IMAGE_DIM_PX)
            FileOutputStream(targetFile).use { out ->
                transformed.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            if (transformed !== bitmap) bitmap.recycle()
            transformed.recycle()
            targetFile.toURI().toString()
        } catch (_: Exception) {
            null
        }
    }

private fun deleteProductImageIfLocal(context: Context, uriString: String) {
    runCatching {
        val imagesDir = File(context.filesDir, "product_images").canonicalFile
        val path = Uri.parse(uriString).path ?: return
        val file = File(path).canonicalFile
        if (file.path.startsWith(imagesDir.path + File.separator) && file.exists()) {
            file.delete()
        }
    }
}

private fun newProductImageFile(context: Context): File {
    val dir = File(context.filesDir, "product_images").apply { mkdirs() }
    return File(dir, "prod_${UUID.randomUUID()}.jpg")
}

private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
    var sample = 1
    while (width / sample > maxDim * 2 || height / sample > maxDim * 2) {
        sample *= 2
    }
    return sample
}

private fun rotateAndScaleIfNeeded(bitmap: Bitmap, orientation: Int, maxDim: Int): Bitmap {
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
