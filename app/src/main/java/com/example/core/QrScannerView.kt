package com.example.core

import android.Manifest
import android.content.pm.PackageManager
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.Pilgrim
import com.google.zxing.BinaryBitmap
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private val JOIN_CODE_PREFIX_REGEX = Regex("(?:QAFILAH_JOIN:|QAFILAH\\|)(\\d{6})")
private val EXACT_SIX_DIGITS_REGEX = Regex("^\\d{6}$")
private val STANDALONE_SIX_DIGITS_REGEX = Regex("\\b(\\d{6})\\b")

fun extractJoinCodeFromQr(raw: String): String? {
    val clean = raw.trim()
    JOIN_CODE_PREFIX_REGEX.find(clean)?.groupValues?.getOrNull(1)?.let { return it }
    if (EXACT_SIX_DIGITS_REGEX.matches(clean)) return clean
    return STANDALONE_SIX_DIGITS_REGEX.find(clean)?.groupValues?.getOrNull(1)
}

fun extractPilgrimMatchFromQr(raw: String, pilgrims: List<Pilgrim>): Pilgrim? {
    val clean = raw.trim()
    if (clean.isBlank()) return null

    // 1. Direct match by 6-digit access code (QAFILAH_JOIN:123456 or raw 6 digits)
    val sixDigits = extractJoinCodeFromQr(clean)
    if (sixDigits != null) {
        pilgrims.firstOrNull { it.accessCode == sixDigits }?.let { return it }
    }

    // 2. Direct match on stored qrPayload (e.g., Nusuk QR or custom badge payload)
    pilgrims.firstOrNull {
        it.qrPayload.isNotBlank() &&
            (it.qrPayload.equals(clean, ignoreCase = true) ||
                clean.contains(it.qrPayload, ignoreCase = true))
    }?.let { return it }

    // 3. Parse structured formats: QAFILAH|<refCode>|... or NUSUK:<refCode>:<passport>
    val parts = clean.split("|", ":", ";", ",").map { it.trim() }.filter { it.isNotBlank() }
    for (part in parts) {
        pilgrims.firstOrNull {
            it.refCode.equals(part, ignoreCase = true) ||
                (it.passportNo.isNotBlank() && it.passportNo.equals(part, ignoreCase = true)) ||
                it.id == part
        }?.let { return it }
    }

    return null
}

@Composable
fun QrCameraScannerCard(
    onCodeDetected: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "ماسح رمز QR بالكاميرا",
    instructionText: String = "وجّه الكاميرا نحو رمز QR الظاهر في تطبيق المشرف أو بطاقة الحاج.",
    onRawQrDetected: ((String) -> Unit)? = null,
    showCloseButton: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var scanNotice by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "qr_scan_line")
    val scanLineProgress by infiniteTransition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_line_y"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(title, style = MaterialTheme.typography.titleMedium)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasCameraPermission && hasFlashUnit) {
                        IconButton(
                            onClick = {
                                val next = !torchEnabled
                                torchEnabled = next
                                runCatching { cameraRef?.cameraControl?.enableTorch(next) }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("qr_torch_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                                contentDescription = if (torchEnabled) "إطفاء الكشاف" else "تشغيل الكشاف",
                                tint = if (torchEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (showCloseButton) {
                        IconButton(
                            onClick = {
                                runCatching { cameraRef?.cameraControl?.enableTorch(false) }
                                onClose()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("qr_close_scanner_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق الكاميرا")
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            if (!hasCameraPermission) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        "نحتاج إذن الكاميرا لمسح رمز QR الخاص بالحاج وربطه فوراً.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("qr_grant_camera_button")
                    ) {
                        Text("السماح بالكاميرا")
                    }
                }
            } else {
                val handled = remember { AtomicBoolean(false) }
                val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
                var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

                DisposableEffect(lifecycleOwner, previewViewRef) {
                    val view = previewViewRef
                    var cameraProvider: ProcessCameraProvider? = null
                    if (view != null) {
                        val future = ProcessCameraProvider.getInstance(context)
                        future.addListener({
                            val provider = runCatching { future.get() }.getOrNull() ?: return@addListener
                            cameraProvider = provider
                            val preview = Preview.Builder().build().apply {
                                surfaceProvider = view.surfaceProvider
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()

                            val reader = QRCodeReader()
                            analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                if (handled.get()) {
                                    imageProxy.close()
                                    return@setAnalyzer
                                }
                                decodeQrFromImageProxy(imageProxy, reader)?.let { raw ->
                                    if (onRawQrDetected != null) {
                                        if (handled.compareAndSet(false, true)) {
                                            ContextCompat.getMainExecutor(context).execute {
                                                onRawQrDetected(raw)
                                            }
                                        }
                                    } else {
                                        val digits = extractJoinCodeFromQr(raw)
                                        if (digits != null) {
                                            if (handled.compareAndSet(false, true)) {
                                                ContextCompat.getMainExecutor(context).execute {
                                                    scanNotice = null
                                                    onCodeDetected(digits)
                                                }
                                            }
                                        } else {
                                            ContextCompat.getMainExecutor(context).execute {
                                                scanNotice = "تم التقاط رمز QR لا يحتوي على رمز تحقق من ٦ أرقام، وجّه الكاميرا نحو رمز قافلة."
                                            }
                                        }
                                    }
                                }
                            }

                            runCatching {
                                provider.unbindAll()
                                val boundCamera = provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis
                                )
                                cameraRef = boundCamera
                                hasFlashUnit = boundCamera.cameraInfo.hasFlashUnit()
                                if (torchEnabled && boundCamera.cameraInfo.hasFlashUnit()) {
                                    boundCamera.cameraControl.enableTorch(true)
                                }
                            }
                        }, ContextCompat.getMainExecutor(context))
                    }

                    onDispose {
                        runCatching { cameraRef?.cameraControl?.enableTorch(false) }
                        runCatching { cameraProvider?.unbindAll() }
                        cameraRef = null
                    }
                }

                DisposableEffect(Unit) {
                    onDispose {
                        runCatching { analysisExecutor.shutdown() }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(265.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                previewViewRef = this
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("qr_camera_preview")
                    )

                    val frameColor = Color(0xFF10B981)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val boxSize = minOf(size.width, size.height) * 0.68f
                        val left = (size.width - boxSize) / 2f
                        val top = (size.height - boxSize) / 2f
                        val right = left + boxSize
                        val bottom = top + boxSize

                        val scrimColor = Color.Black.copy(alpha = 0.42f)
                        drawRect(color = scrimColor, topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(size.width, top))
                        drawRect(color = scrimColor, topLeft = Offset(0f, bottom), size = androidx.compose.ui.geometry.Size(size.width, size.height - bottom))
                        drawRect(color = scrimColor, topLeft = Offset(0f, top), size = androidx.compose.ui.geometry.Size(left, boxSize))
                        drawRect(color = scrimColor, topLeft = Offset(right, top), size = androidx.compose.ui.geometry.Size(size.width - right, boxSize))

                        val cornerLen = boxSize * 0.17f
                        val stroke = 4.dp.toPx()

                        // Top-left
                        drawLine(frameColor, Offset(left, top), Offset(left + cornerLen, top), stroke, StrokeCap.Round)
                        drawLine(frameColor, Offset(left, top), Offset(left, top + cornerLen), stroke, StrokeCap.Round)
                        // Top-right
                        drawLine(frameColor, Offset(right, top), Offset(right - cornerLen, top), stroke, StrokeCap.Round)
                        drawLine(frameColor, Offset(right, top), Offset(right, top + cornerLen), stroke, StrokeCap.Round)
                        // Bottom-left
                        drawLine(frameColor, Offset(left, bottom), Offset(left + cornerLen, bottom), stroke, StrokeCap.Round)
                        drawLine(frameColor, Offset(left, bottom), Offset(left, bottom - cornerLen), stroke, StrokeCap.Round)
                        // Bottom-right
                        drawLine(frameColor, Offset(right, bottom), Offset(right - cornerLen, bottom), stroke, StrokeCap.Round)
                        drawLine(frameColor, Offset(right, bottom), Offset(right, bottom - cornerLen), stroke, StrokeCap.Round)

                        // Animated emerald scan line inside frame
                        val lineY = top + (boxSize * scanLineProgress)
                        drawLine(
                            color = Color(0xFF34D399).copy(alpha = 0.9f),
                            start = Offset(left + 12.dp.toPx(), lineY),
                            end = Offset(right - 12.dp.toPx(), lineY),
                            strokeWidth = 2.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(10.dp),
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.62f)
                    ) {
                        Text(
                            text = "ضع رمز QR داخل الإطار الأخضر",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                if (!scanNotice.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = scanNotice.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = instructionText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun decodeQrFromImageProxy(imageProxy: ImageProxy, reader: QRCodeReader): String? {
    return try {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val width = imageProxy.width
        val height = imageProxy.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride

        val yData = ByteArray(width * height)
        if (pixelStride == 1 && rowStride == width) {
            buffer.get(yData, 0, yData.size)
        } else {
            val rowBytes = ByteArray(rowStride)
            for (r in 0 until height) {
                buffer.position(r * rowStride)
                val len = minOf(rowStride, buffer.remaining())
                buffer.get(rowBytes, 0, len)
                for (c in 0 until width) {
                    yData[r * width + c] = rowBytes[c * pixelStride]
                }
            }
        }

        val source = PlanarYUVLuminanceSource(yData, width, height, 0, 0, width, height, false)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        val result = reader.decode(bitmap)
        result?.text
    } catch (_: Throwable) {
        null
    } finally {
        reader.reset()
        imageProxy.close()
    }
}
