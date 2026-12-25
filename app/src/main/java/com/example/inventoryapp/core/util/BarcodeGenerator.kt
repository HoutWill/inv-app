package com.example.inventoryapp.core.util
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.inventoryapp.core.theme.M3PrimaryPurple
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.random.Random

data class EncodedBarcodeResult(
    val bitmap: Bitmap,
    val formatLabel: String,
    val encodedValue: String
)

/**
 * Shared real barcode & QR code generator powered by ZXing Core.
 * Produces crisp monochrome bitmaps with white quiet zones so scanners read reliably
 * in both light and dark modes.
 */
object BarcodeGenerator {

    private val DIGITS_ONLY = Regex("^\\d+$")
    private val ALNUM_SANITIZE = Regex("[^A-Za-z0-9\\-_.]")
    private val shareExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * Resolves the best 1D format for a product SKU:
     * - Valid 13-digit EAN-13 (with matching check digit) -> EAN_13
     * - Everything else -> CODE_128
     */
    fun resolveBarcodeFormat(value: String): BarcodeFormat {
        val clean = value.trim()
        if (clean.length == 13 && DIGITS_ONLY.matches(clean) && isValidEan13(clean)) {
            return BarcodeFormat.EAN_13
        }
        return BarcodeFormat.CODE_128
    }

    fun formatLabel(format: BarcodeFormat): String = when (format) {
        BarcodeFormat.EAN_13 -> "EAN-13"
        BarcodeFormat.QR_CODE -> "QR CODE"
        else -> "CODE 128"
    }

    fun isValidEan13(code: String): Boolean {
        if (code.length != 13 || !DIGITS_ONLY.matches(code)) return false
        val expected = computeEan13CheckDigit(code.substring(0, 12))
        return (code[12] - '0') == expected
    }

    fun computeEan13CheckDigit(first12: String): Int {
        require(first12.length == 12 && DIGITS_ONLY.matches(first12)) {
            "EAN-13 base must be exactly 12 digits (got length=${first12.length})"
        }
        var sum = 0
        for (i in 0 until 12) {
            val d = first12[i] - '0'
            sum += if (i % 2 == 0) d else d * 3
        }
        val mod = sum % 10
        return if (mod == 0) 0 else 10 - mod
    }

    /**
     * Generates a valid internal-use GS1 EAN-13 barcode (200-prefix) that does not collide with [existingSkus].
     */
    fun generateInternalEan13(existingSkus: Set<String> = emptySet()): String {
        val normalized = existingSkus.map { it.trim().uppercase(Locale.ROOT) }.toSet()
        repeat(50) {
            val body = StringBuilder("200")
            repeat(9) { body.append(Random.nextInt(0, 10)) }
            val first12 = body.toString()
            val candidate = first12 + computeEan13CheckDigit(first12)
            if (candidate !in normalized) return candidate
        }
        var seq = System.currentTimeMillis() % 1_000_000_000L
        repeat(10_000) {
            val fallback12 = "200" + seq.toString().padStart(9, '0')
            val candidate = fallback12 + computeEan13CheckDigit(fallback12)
            if (candidate !in normalized) return candidate
            seq = (seq + 1L) % 1_000_000_000L
        }
        val fallback12 = "200" + seq.toString().padStart(9, '0')
        return fallback12 + computeEan13CheckDigit(fallback12)
    }

    /**
     * Encodes a 1D barcode (EAN-13 or Code 128) into a sharp ARGB_8888 bitmap with white quiet zone.
     */
    fun encodeBarcode(
        content: String,
        widthPx: Int = 720,
        heightPx: Int = 220,
        forceFormat: BarcodeFormat? = null
    ): EncodedBarcodeResult? {
        val clean = content.trim()
        if (clean.isEmpty()) return null
        val format = forceFormat ?: resolveBarcodeFormat(clean)
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 8
            )
            val matrix = MultiFormatWriter().encode(clean, format, widthPx, heightPx, hints)
            val bmp = bitMatrixToBitmap(matrix.width, matrix.height) { x, y -> matrix.get(x, y) }
            EncodedBarcodeResult(
                bitmap = bmp,
                formatLabel = formatLabel(format),
                encodedValue = clean
            )
        } catch (_: Exception) {
            if (format != BarcodeFormat.CODE_128) {
                encodeBarcode(clean, widthPx, heightPx, BarcodeFormat.CODE_128)
            } else {
                null
            }
        }
    }

    /**
     * Encodes any string (PO #, tracking #, SKU, KHQR payload) into a crisp QR Code bitmap.
     */
    fun encodeQrCode(
        content: String,
        sizePx: Int = 512,
        marginModules: Int = 2,
        errorCorrection: ErrorCorrectionLevel = ErrorCorrectionLevel.M
    ): EncodedBarcodeResult? {
        val clean = content.trim()
        if (clean.isEmpty()) return null
        return try {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to errorCorrection,
                EncodeHintType.MARGIN to marginModules,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = MultiFormatWriter().encode(clean, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bmp = bitMatrixToBitmap(matrix.width, matrix.height) { x, y -> matrix.get(x, y) }
            EncodedBarcodeResult(
                bitmap = bmp,
                formatLabel = "QR CODE",
                encodedValue = clean
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Builds a printable/shareable white label bitmap containing title, code graphic, and SKU caption.
     */
    fun createLabelBitmap(
        content: String,
        title: String,
        isQr: Boolean
    ): Bitmap? {
        val codeResult = if (isQr) {
            encodeQrCode(content, sizePx = 560, marginModules = 2)
        } else {
            encodeBarcode(content, widthPx = 760, heightPx = 260)
        } ?: return null

        val padding = 48
        val labelWidth = maxOf(codeResult.bitmap.width + padding * 2, 640)
        val headerHeight = 84
        val footerHeight = 86
        val labelHeight = headerHeight + codeResult.bitmap.height + footerHeight

        val output = Bitmap.createBitmap(labelWidth, labelHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(AndroidColor.WHITE)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#1E2235")
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#1E2235")
            textSize = 30f
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#7A829D")
            textSize = 20f
            textAlign = Paint.Align.CENTER
        }

        val safeTitle = if (title.length > 34) title.take(33) + "…" else title
        canvas.drawText(safeTitle, labelWidth / 2f, 54f, titlePaint)

        val left = (labelWidth - codeResult.bitmap.width) / 2f
        canvas.drawBitmap(codeResult.bitmap, left, headerHeight.toFloat(), null)

        val footerY = (headerHeight + codeResult.bitmap.height + 36).toFloat()
        canvas.drawText(content.trim(), labelWidth / 2f, footerY, codePaint)
        canvas.drawText(codeResult.formatLabel, labelWidth / 2f, footerY + 30f, metaPaint)

        codeResult.bitmap.recycle()
        return output
    }

    /**
     * Saves a label PNG to cache and opens the Android Sharesheet via FileProvider.
     */
    fun shareLabelPng(
        context: Context,
        content: String,
        title: String,
        isQr: Boolean
    ) {
        val appContext = context.applicationContext
        shareExecutor.execute {
            try {
                val labelBitmap = createLabelBitmap(content, title, isQr) ?: run {
                    mainHandler.post {
                        Toast.makeText(appContext, "Unable to generate label", Toast.LENGTH_SHORT).show()
                    }
                    return@execute
                }
                val dir = File(appContext.cacheDir, "camera_captures").apply { mkdirs() }
                val safeName = content.trim().replace(ALNUM_SANITIZE, "_").take(32).ifBlank { "label" }
                val suffix = if (isQr) "qr" else "barcode"
                val file = File(dir, "${safeName}_${suffix}.png")
                FileOutputStream(file).use { out ->
                    labelBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                labelBitmap.recycle()

                val uri = FileProvider.getUriForFile(
                    appContext,
                    "${appContext.packageName}.fileprovider",
                    file
                )
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, "$title ($content)")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(sendIntent, "Share ${if (isQr) "QR Code" else "Barcode"}").apply {
                    if (context !is android.app.Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                mainHandler.post {
                    try {
                        context.startActivity(chooser)
                    } catch (e: Exception) {
                        Toast.makeText(appContext, "Share failed: ${e.message ?: "Error"}", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                mainHandler.post {
                    Toast.makeText(appContext, "Share failed: ${e.message ?: "Error"}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private inline fun bitMatrixToBitmap(
        width: Int,
        height: Int,
        isBlack: (x: Int, y: Int) -> Boolean
    ): Bitmap {
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (isBlack(x, y)) AndroidColor.BLACK else AndroidColor.WHITE
            }
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }
}

/**
 * Reusable Compose image renderer for real scannable QR codes and 1D barcodes.
 * Always renders on a pure white surface for reliable camera scanning (even in dark mode).
 */
private sealed interface BarcodeLoadState {
    data object Loading : BarcodeLoadState
    data class Success(val result: EncodedBarcodeResult) : BarcodeLoadState
    data object Error : BarcodeLoadState
}

@Composable
fun GeneratedCodeImage(
    content: String,
    isQr: Boolean,
    modifier: Modifier = Modifier,
    quietPadding: Dp = 4.dp,
    widthPx: Int = if (isQr) 512 else 720,
    heightPx: Int = if (isQr) 512 else 220,
    errorCorrection: ErrorCorrectionLevel = ErrorCorrectionLevel.M,
    onFormatResolved: (String) -> Unit = {}
) {
    val state by produceState<BarcodeLoadState>(
        initialValue = BarcodeLoadState.Loading,
        key1 = content,
        key2 = isQr,
        key3 = Triple(widthPx, heightPx, errorCorrection)
    ) {
        value = BarcodeLoadState.Loading
        val encoded = withContext(Dispatchers.Default) {
            if (isQr) {
                BarcodeGenerator.encodeQrCode(content, sizePx = widthPx, errorCorrection = errorCorrection)
            } else {
                BarcodeGenerator.encodeBarcode(content, widthPx = widthPx, heightPx = heightPx)
            }
        }
        if (encoded != null) {
            onFormatResolved(encoded.formatLabel)
            value = BarcodeLoadState.Success(encoded)
        } else {
            value = BarcodeLoadState.Error
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(Color.White)
            .padding(quietPadding)
    ) {
        when (val current = state) {
            is BarcodeLoadState.Success -> {
                Image(
                    bitmap = current.result.bitmap.asImageBitmap(),
                    contentDescription = "${current.result.formatLabel}: ${current.result.encodedValue}",
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.fillMaxSize()
                )
            }
            is BarcodeLoadState.Error -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.BrokenImage,
                        contentDescription = "Unable to encode code",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isQr) "Invalid QR data" else "Invalid barcode",
                        color = Color(0xFF64748B),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            is BarcodeLoadState.Loading -> {
                CircularProgressIndicator(
                    color = M3PrimaryPurple,
                    strokeWidth = 2.dp
                )
            }
        }
    }
}
