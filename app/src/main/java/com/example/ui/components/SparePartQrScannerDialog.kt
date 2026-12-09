package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.SparePart
import com.example.ui.theme.IndustrialSlate100
import com.example.ui.theme.IndustrialSlate200
import com.example.ui.theme.IndustrialSlate50
import com.example.ui.theme.IndustrialSlate600
import com.example.ui.theme.IndustrialSlate700
import com.example.ui.theme.IndustrialSlate800
import com.example.ui.theme.IndustrialSlate900
import com.example.ui.theme.ScgpBlue
import com.example.ui.theme.ScgpBlueDark
import com.example.ui.theme.ScgpEmerald
import com.example.ui.theme.ScgpRed
import com.example.ui.utils.QrCodeGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

@Composable
fun SparePartQrScannerDialog(
    spareParts: List<SparePart>,
    onPartScanned: (SparePart?, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var statusMessage by remember {
        mutableStateOf("ส่องกล้องไปที่ป้าย QR Code อะไหล่ หรือเลือกรูป QR จากคลังภาพ")
    }
    var isScanningError by remember { mutableStateOf(false) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var latestAnalyzedFrame by remember { mutableStateOf<Bitmap?>(null) }
    var hasDispatchedScan by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun matchSparePart(decodedQuery: String): SparePart? {
        val clean = decodedQuery.trim()
        val spCode = Regex("SP-\\d+", RegexOption.IGNORE_CASE).find(clean)?.value
        return spareParts.firstOrNull { part ->
            part.id.trim().equals(clean, ignoreCase = true) ||
                (spCode != null && part.id.trim().equals(spCode, ignoreCase = true)) ||
                part.name.trim().equals(clean, ignoreCase = true) ||
                (part.modelNumber.isNotBlank() && part.modelNumber.trim().equals(clean, ignoreCase = true))
        }
    }

    fun dispatchDecodedQuery(decodedQuery: String) {
        if (hasDispatchedScan) return
        hasDispatchedScan = true
        val matchedPart = matchSparePart(decodedQuery)
        onPartScanned(matchedPart, matchedPart?.id ?: decodedQuery.trim())
    }

    fun handleDecodedBitmap(bmp: Bitmap, fallbackBmp: Bitmap? = null) {
        coroutineScope.launch {
            val decodedQuery = withContext(Dispatchers.Default) {
                QrCodeGenerator.decodeQrFromBitmap(bmp, spareParts)
                    ?: fallbackBmp?.let { QrCodeGenerator.decodeQrFromBitmap(it, spareParts) }
            }
            if (!decodedQuery.isNullOrBlank()) {
                dispatchDecodedQuery(decodedQuery)
            } else {
                isScanningError = true
                statusMessage = "ไม่พบ QR Code ในภาพ กรุณาจัดป้าย QR ให้อยู่ในกรอบสีฟ้า หรือแตะเลือกป้ายด้านล่าง"
            }
        }
    }

    val galleryQrLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    } catch (_: Exception) {
                        null
                    }
                }
                if (bmp != null) {
                    handleDecodedBitmap(bmp)
                } else {
                    isScanningError = true
                    statusMessage = "ไม่สามารถเปิดไฟล์รูปภาพ QR Code นี้ได้"
                }
            }
        }
    }

    val takeQrPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            handleDecodedBitmap(bmp)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = null,
                            tint = ScgpBlue,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "สแกน QR Code ค้นหาอะไหล่",
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            color = IndustrialSlate900
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "ปิด", tint = IndustrialSlate700)
                    }
                }

                // Live CameraX Preview Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(IndustrialSlate900)
                        .border(2.dp, ScgpBlue, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasCameraPermission) {
                        val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
                        DisposableEffect(Unit) {
                            onDispose {
                                try {
                                    analysisExecutor.shutdown()
                                } catch (_: Exception) {}
                            }
                        }

                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx).apply {
                                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                }
                                previewViewRef = previewView
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    try {
                                        val cameraProvider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.setSurfaceProvider(previewView.surfaceProvider)
                                        }
                                        val imageAnalysis = ImageAnalysis.Builder()
                                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                            .build()

                                        var lastCheckMs = 0L
                                        imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                            val now = System.currentTimeMillis()
                                            if (!hasDispatchedScan && now - lastCheckMs > 380L) {
                                                lastCheckMs = now
                                                try {
                                                    val rawBmp = imageProxy.toBitmap()
                                                    val rotDeg = imageProxy.imageInfo.rotationDegrees.toFloat()
                                                    val uprightBmp = QrCodeGenerator.rotateBitmap(rawBmp, rotDeg) ?: rawBmp
                                                    latestAnalyzedFrame = uprightBmp
                                                    val decoded = QrCodeGenerator.decodeQrFromBitmap(uprightBmp, spareParts)
                                                    if (!decoded.isNullOrBlank()) {
                                                        previewView.post {
                                                            dispatchDecodedQuery(decoded)
                                                        }
                                                    }
                                                } catch (_: Exception) {
                                                }
                                            }
                                            imageProxy.close()
                                        }

                                        cameraProvider.unbindAll()
                                        cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            imageAnalysis
                                        )
                                    } catch (_: Exception) {
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        // QR Target Frame Overlay
                        Box(
                            modifier = Modifier
                                .size(130.dp)
                                .border(2.dp, Color(0xFF38BDF8), RoundedCornerShape(12.dp))
                        )

                        // Capture current camera frame button
                        Button(
                            onClick = {
                                val previewBmp = previewViewRef?.bitmap
                                val analyzedBmp = latestAnalyzedFrame
                                when {
                                    previewBmp != null -> handleDecodedBitmap(previewBmp, analyzedBmp)
                                    analyzedBmp != null -> handleDecodedBitmap(analyzedBmp, null)
                                    else -> takeQrPhotoLauncher.launch(null)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ScgpBlue),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                                .height(34.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("กดอ่าน QR จากกล้อง", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "อนุญาตการใช้กล้องเพื่อสแกน QR Code สด",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                colors = ButtonDefaults.buttonColors(containerColor = ScgpBlue),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("เปิดกล้องสแกน QR", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Status message banner
                Surface(
                    color = if (isScanningError) Color(0xFFFFF1F2) else Color(0xFFEFF6FF),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (isScanningError) Color(0xFFFDA4AF) else Color(0xFFBFDBFE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusMessage,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isScanningError) Color(0xFF9F1239) else ScgpBlueDark,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                // Action Row: Scan from Photo Library or Camera Snapshot
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { galleryQrLauncher.launch("image/*") },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("scan_qr_from_gallery_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp), tint = ScgpBlue)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("เลือกรูป QR ในเครื่อง", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ScgpBlue)
                    }

                    OutlinedButton(
                        onClick = {
                            if (hasCameraPermission) {
                                try {
                                    takeQrPhotoLauncher.launch(null)
                                } catch (e: Exception) {
                                    isScanningError = true
                                    statusMessage = "ไม่สามารถเปิดแอปกล้องถ่ายรูปได้: ${e.message ?: "ไม่พบแอปกล้อง"}"
                                }
                            } else {
                                permissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("take_qr_photo_button")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp), tint = ScgpEmerald)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ถ่ายรูปป้าย QR", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ScgpEmerald)
                    }
                }

                // Quick Select / Simulate Scan from Registered Spare Part QR Tags
                Text(
                    text = "หรือแตะสแกนจากป้าย QR Code อะไหล่ในระบบ (${spareParts.size} รายการ):",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = IndustrialSlate700
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 185.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(spareParts, key = { it.id }) { part ->
                        val isLow = part.quantity < 2
                        Surface(
                            color = if (isLow) Color(0xFFFFFAFA) else IndustrialSlate50,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (isLow) Color(0xFFFDA4AF) else IndustrialSlate200),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPartScanned(part, part.name) }
                                .testTag("qr_quick_scan_item_${part.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .background(Color(0xFFEFF6FF), RoundedCornerShape(6.dp))
                                            .border(1.dp, Color(0xFF93C5FD), RoundedCornerShape(6.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.QrCode2,
                                            contentDescription = null,
                                            tint = ScgpBlue,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${part.id} • ${part.name}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IndustrialSlate900,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "รุ่น/รหัส: ${part.modelNumber.ifBlank { "-" }}",
                                            fontSize = 10.sp,
                                            color = IndustrialSlate600,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(6.dp))

                                // Separate Remaining Stock Badge
                                Surface(
                                    color = if (isLow) Color(0xFFFFE4E6) else Color(0xFFD1FAE5),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isLow) Color(0xFFFDA4AF) else Color(0xFF6EE7B7)
                                    )
                                ) {
                                    Text(
                                        text = "เหลือ ${part.quantity} ${part.unit}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (isLow) Color(0xFF9F1239) else Color(0xFF065F46),
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
