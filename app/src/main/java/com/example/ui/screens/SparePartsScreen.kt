package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Outbox
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.model.SparePart
import com.example.data.model.TckkConstants
import com.example.data.model.UsedSparePartEntry
import com.example.data.remote.GasSyncService
import com.example.ui.components.SparePartQrScannerDialog
import com.example.ui.theme.IndustrialSlate100
import com.example.ui.theme.IndustrialSlate200
import com.example.ui.theme.IndustrialSlate50
import com.example.ui.theme.IndustrialSlate600
import com.example.ui.theme.IndustrialSlate700
import com.example.ui.theme.IndustrialSlate800
import com.example.ui.theme.IndustrialSlate900
import com.example.ui.theme.ScgpAmber
import com.example.ui.theme.ScgpBlue
import com.example.ui.theme.ScgpBlueDark
import com.example.ui.theme.ScgpEmerald
import com.example.ui.theme.ScgpRed
import com.example.ui.utils.QrCodeGenerator
import com.example.ui.viewmodel.ReportViewModel
import kotlinx.coroutines.launch
import java.io.File

private enum class SparePartSubScreen {
    LIST,
    ADD_EDIT,
    WITHDRAW
}

@Composable
fun SparePartsScreen(
    viewModel: ReportViewModel,
    modifier: Modifier = Modifier
) {
    val allSpareParts by viewModel.rawSpareParts.collectAsState()
    val filteredSpareParts by viewModel.filteredSpareParts.collectAsState()
    val searchQuery by viewModel.sparePartSearchQuery.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()

    val lowStockCount = remember(allSpareParts) {
        allSpareParts.count { it.quantity < 2 }
    }

    var subScreen by remember { mutableStateOf(SparePartSubScreen.LIST) }
    var editingPart by remember { mutableStateOf<SparePart?>(null) }
    var initialWithdrawPart by remember { mutableStateOf<SparePart?>(null) }
    var previewQrPart by remember { mutableStateOf<SparePart?>(null) }
    var previewPhotoPath by remember { mutableStateOf<String?>(null) }
    var showQrScannerDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = subScreen != SparePartSubScreen.LIST) {
        subScreen = SparePartSubScreen.LIST
        editingPart = null
        initialWithdrawPart = null
    }

    if (showQrScannerDialog) {
        SparePartQrScannerDialog(
            spareParts = allSpareParts,
            onPartScanned = { matchedPart, scannedQuery ->
                showQrScannerDialog = false
                val targetQuery = matchedPart?.id ?: scannedQuery
                viewModel.setSparePartSearchQuery(targetQuery)
                if (matchedPart != null) {
                    viewModel.showSnackbar("✅ สแกนพบอะไหล่: ${matchedPart.id} • ${matchedPart.name}")
                } else if (targetQuery.isNotBlank()) {
                    viewModel.showSnackbar("🔍 ค้นหาอะไหล่รหัส: $targetQuery")
                }
            },
            onDismiss = { showQrScannerDialog = false }
        )
    }

    // QR Code Preview Modal
    if (previewQrPart != null) {
        val part = previewQrPart!!
        val qrBitmap = remember(part) { QrCodeGenerator.generateSparePartQrBitmap(part) }
        Dialog(onDismissRequest = { previewQrPart = null }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📱 QR Code ประจำอะไหล่ (${part.id})",
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            color = IndustrialSlate900
                        )
                        IconButton(onClick = { previewQrPart = null }) {
                            Icon(Icons.Default.Close, contentDescription = "ปิด")
                        }
                    }

                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "QR Code ${part.name}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, IndustrialSlate200, RoundedCornerShape(12.dp))
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(IndustrialSlate50, RoundedCornerShape(10.dp))
                            .border(1.dp, IndustrialSlate200, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "ชื่อรายการอะไหล่: ${part.name}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = IndustrialSlate900
                        )
                        Text(
                            text = "ยี่ห้อ/รุ่น/เบอร์: ${part.modelNumber.ifBlank { "-" }}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ScgpBlue
                        )
                        Text(
                            text = "จุดจัดเก็บ: ${part.location.ifBlank { "-" }}",
                            fontSize = 12.sp,
                            color = IndustrialSlate700
                        )
                        Text(
                            text = "จำนวนคงเหลือ: ${part.quantity} ${part.unit.ifBlank { "ตัว" }}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (part.quantity < 2) ScgpRed else ScgpEmerald
                        )
                    }

                    Button(
                        onClick = { previewQrPart = null },
                        colors = ButtonDefaults.buttonColors(containerColor = ScgpBlue),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("ปิดหน้าต่าง", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Photo Zoom Modal
    if (previewPhotoPath != null) {
        Dialog(onDismissRequest = { previewPhotoPath = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = IndustrialSlate900,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🔍 รูปถ่ายอะไหล่",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        IconButton(onClick = { previewPhotoPath = null }) {
                            Icon(Icons.Default.Close, contentDescription = "ปิด", tint = Color.White)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    AsyncImage(
                        model = if (previewPhotoPath!!.startsWith("http")) GasSyncService.formatDriveImageUrl(previewPhotoPath!!) else File(previewPhotoPath!!),
                        contentDescription = "รูปอะไหล่",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }
        }
    }

    when (subScreen) {
        SparePartSubScreen.ADD_EDIT -> {
            val existingLocations = remember(allSpareParts) {
                allSpareParts.map { it.location.trim() }.filter { it.isNotBlank() && it != "-" }.distinct()
            }
            SparePartFullFormScreen(
                initialPart = editingPart,
                allSpareParts = allSpareParts,
                suggestedId = remember(allSpareParts.size) { viewModel.generateNextSparePartId() },
                existingLocations = existingLocations,
                isSyncing = isSyncing,
                onSavePhotoUri = { uri -> viewModel.repository.saveImageUriToInternalStorage(uri) },
                onSavePhotoBitmap = { bmp -> viewModel.repository.saveBitmapToInternalStorage(bmp) },
                onSelectExistingPartToEdit = { selectedPart ->
                    editingPart = selectedPart
                    viewModel.showSnackbar("สลับเข้าสู่โหมดแก้ไขรายการ: ${selectedPart.id} • ${selectedPart.name}")
                },
                onBack = {
                    subScreen = SparePartSubScreen.LIST
                    editingPart = null
                },
                onDelete = { partToDelete ->
                    viewModel.deleteSparePart(partToDelete.id)
                    subScreen = SparePartSubScreen.LIST
                    editingPart = null
                },
                onSave = { partToSave ->
                    viewModel.saveSparePart(partToSave) { saved ->
                        subScreen = SparePartSubScreen.LIST
                        editingPart = null
                        previewQrPart = saved
                    }
                },
                onValidationError = { msg -> viewModel.showSnackbar(msg) },
                modifier = modifier
            )
        }

        SparePartSubScreen.WITHDRAW -> {
            SparePartWithdrawScreen(
                allSpareParts = allSpareParts,
                initialSelectedPart = initialWithdrawPart,
                isSyncing = isSyncing,
                onBack = {
                    subScreen = SparePartSubScreen.LIST
                    initialWithdrawPart = null
                },
                onConfirmWithdraw = { entries, operatorSummary, machineName, unitName, remarks, onError ->
                    viewModel.withdrawSpareParts(
                        entries = entries,
                        operatorSummary = operatorSummary,
                        machineName = machineName,
                        unitName = unitName,
                        remarks = remarks,
                        onError = onError
                    ) {
                        subScreen = SparePartSubScreen.LIST
                        initialWithdrawPart = null
                    }
                },
                onValidationError = { msg -> viewModel.showSnackbar(msg) },
                modifier = modifier
            )
        }

        SparePartSubScreen.LIST -> {
            LazyColumn(
                modifier = modifier
                    .fillMaxSize()
                    .background(IndustrialSlate100),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Header Banner + Summary + Action Buttons (เพิ่มอะไหล่ & เบิกอะไหล่)
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, IndustrialSlate200)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(ScgpBlueDark, ScgpBlue)
                                    )
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "📦 รายการสต๊อกอะไหล่ (TCKK Stock)",
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "Worksheet: รายการสต๊อกอะไหล่ • สร้าง QR Code อัตโนมัติ",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.sp
                                )
                            }

                            // Summary Row: Total vs Low Stock
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.Start
                                    ) {
                                        Text(
                                            text = "รายการทั้งหมด",
                                            color = Color.White.copy(alpha = 0.9f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${allSpareParts.size} รายการ",
                                            color = Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 15.sp,
                                            maxLines = 1
                                        )
                                    }
                                }

                                Surface(
                                    color = if (lowStockCount > 0) Color(0xFFFFF1F2) else Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = if (lowStockCount > 0) BorderStroke(1.dp, Color(0xFFFECDD3)) else BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.Start
                                    ) {
                                        Text(
                                            text = "เหลือน้อย",
                                            color = if (lowStockCount > 0) Color(0xFF9F1239) else Color.White.copy(alpha = 0.9f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "$lowStockCount รายการ",
                                            color = if (lowStockCount > 0) Color(0xFFBE123C) else Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 15.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            // Action Row: เพิ่มรายการอะไหล่ & เบิกอะไหล่
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        editingPart = null
                                        subScreen = SparePartSubScreen.ADD_EDIT
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ScgpAmber),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("add_spare_part_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("เพิ่มอะไหล่", fontWeight = FontWeight.Black, fontSize = 13.sp, maxLines = 1)
                                }

                                Button(
                                    onClick = {
                                        initialWithdrawPart = null
                                        subScreen = SparePartSubScreen.WITHDRAW
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ScgpEmerald),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("withdraw_spare_part_button")
                                ) {
                                    Icon(Icons.Default.Outbox, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("เบิกอะไหล่", fontWeight = FontWeight.Black, fontSize = 13.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // 2. Search Bar & Low-Stock Red Notice
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, IndustrialSlate200)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .background(IndustrialSlate50, RoundedCornerShape(10.dp))
                                    .border(1.dp, IndustrialSlate200, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "ค้นหาอะไหล่",
                                        tint = IndustrialSlate600,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = "ค้นหา ID, ชื่ออะไหล่, ยี่ห้อ/รุ่น/เบอร์, จุดที่เก็บ...",
                                                color = IndustrialSlate600.copy(alpha = 0.7f),
                                                fontSize = 13.sp,
                                                lineHeight = 20.sp
                                            )
                                        }
                                        BasicTextField(
                                            value = searchQuery,
                                            onValueChange = { viewModel.setSparePartSearchQuery(it) },
                                            singleLine = true,
                                            textStyle = TextStyle(
                                                color = IndustrialSlate900,
                                                fontSize = 14.sp,
                                                lineHeight = 22.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            cursorBrush = SolidColor(ScgpBlue),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp)
                                                .testTag("search_spare_part_input")
                                        )
                                    }
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = { viewModel.setSparePartSearchQuery("") },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "ล้างคำค้นหา",
                                                tint = IndustrialSlate600,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Surface(
                                        color = Color(0xFFEFF6FF),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                                        modifier = Modifier
                                            .clickable { showQrScannerDialog = true }
                                            .testTag("stock_scan_qr_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.QrCodeScanner,
                                                contentDescription = "สแกน QR ค้นหาอะไหล่",
                                                tint = ScgpBlue,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "สแกน QR",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ScgpBlue
                                            )
                                        }
                                    }
                                }
                            }

                            if (lowStockCount > 0) {
                                Surface(
                                    color = Color(0xFFFFF1F2),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFECDD3)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = Color(0xFFBE123C),
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Text(
                                            text = "แจ้งเตือนมีอะไหล่เหลือน้อยจำนวน $lowStockCount รายการ",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF9F1239)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Spare Parts List (Low-stock < 2 items pinned at top in Soft Rose)
                if (filteredSpareParts.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Inventory2,
                                    contentDescription = null,
                                    tint = IndustrialSlate600,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "ไม่พบรายการอะไหล่ที่ค้นหา",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = IndustrialSlate800
                                )
                            }
                        }
                    }
                } else {
                    items(filteredSpareParts, key = { it.id }) { part ->
                        SparePartItemCard(
                            part = part,
                            onEditClick = {
                                editingPart = part
                                subScreen = SparePartSubScreen.ADD_EDIT
                            },
                            onWithdrawClick = {
                                initialWithdrawPart = part
                                subScreen = SparePartSubScreen.WITHDRAW
                            },
                            onQrClick = { previewQrPart = part },
                            onPhotoClick = { path -> previewPhotoPath = path }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SparePartItemCard(
    part: SparePart,
    onEditClick: () -> Unit,
    onWithdrawClick: () -> Unit,
    onQrClick: () -> Unit,
    onPhotoClick: (String) -> Unit
) {
    val isLowStock = part.quantity < 2
    val cardBgColor = if (isLowStock) Color(0xFFFFFAFA) else Color.White
    val borderColor = if (isLowStock) Color(0xFFFDA4AF) else IndustrialSlate200

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cardBgColor),
        border = BorderStroke(if (isLowStock) 1.5.dp else 1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isLowStock) 2.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("spare_part_card_${part.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (isLowStock) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFFE4E6))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = Color(0xFF9F1239),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (part.quantity <= 0) "อะไหล่หมดสต๊อก" else "อะไหล่เหลือน้อย",
                        color = Color(0xFF9F1239),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top Row: ID Badge + Part Name + Remaining Quantity Box
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = if (isLowStock) Color(0xFFBE123C) else ScgpBlue,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = part.id,
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = part.name,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp,
                                color = if (isLowStock) Color(0xFF881337) else IndustrialSlate900,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "ยี่ห้อ/รุ่น/เบอร์: ${part.modelNumber.ifBlank { "-" }}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isLowStock) Color(0xFF9F1239) else ScgpBlueDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = if (isLowStock) Color(0xFFBE123C) else ScgpBlue,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "จุดที่เก็บ: ${part.location.ifBlank { "-" }}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isLowStock) Color(0xFF9F1239) else IndustrialSlate700
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        color = if (isLowStock) Color(0xFFFFF1F2) else Color(0xFFECFDF5),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isLowStock) Color(0xFFFDA4AF) else Color(0xFF10B981)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "คงเหลือ",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isLowStock) Color(0xFF9F1239) else Color(0xFF065F46)
                            )
                            Text(
                                text = "${part.quantity} ${part.unit}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isLowStock) Color(0xFFBE123C) else Color(0xFF059669)
                            )
                        }
                    }
                }

                // Bottom Row: Part Photo Thumbnail + QR Code Thumbnail + Withdraw Button + Edit Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // รูปอะไหล่
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, IndustrialSlate200),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clickable {
                                if (part.photoPath.isNotBlank()) {
                                    onPhotoClick(part.photoPath)
                                } else {
                                    onEditClick()
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val hasPhoto = part.photoPath.isNotBlank() &&
                                (part.photoPath.startsWith("http") || File(part.photoPath).exists())
                            if (hasPhoto) {
                                AsyncImage(
                                    model = if (part.photoPath.startsWith("http")) GasSyncService.formatDriveImageUrl(part.photoPath) else File(part.photoPath),
                                    contentDescription = "รูปอะไหล่",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(1.dp, IndustrialSlate200, RoundedCornerShape(6.dp))
                                )
                                Column {
                                    Text("รูปอะไหล่", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = IndustrialSlate900, maxLines = 1)
                                    Text("แตะดูรูป", fontSize = 9.sp, color = ScgpBlue, maxLines = 1)
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(IndustrialSlate100, RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddAPhoto,
                                        contentDescription = null,
                                        tint = IndustrialSlate600,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Column {
                                    Text("รูปอะไหล่", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = IndustrialSlate700, maxLines = 1)
                                    Text("แตะเพิ่มรูป", fontSize = 9.sp, color = IndustrialSlate600, maxLines = 1)
                                }
                            }
                        }
                    }

                    // รูป QR Code
                    Surface(
                        color = Color(0xFFEFF6FF),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clickable { onQrClick() }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val qrThumbBitmap = remember(part.id, part.name, part.modelNumber, part.quantity, part.location) {
                                QrCodeGenerator.generateSparePartQrBitmap(part).asImageBitmap()
                            }
                            Image(
                                bitmap = qrThumbBitmap,
                                contentDescription = "QR Code ${part.id}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White)
                                    .border(1.dp, Color(0xFF93C5FD), RoundedCornerShape(6.dp))
                            )
                            Column {
                                Text("QR Code", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ScgpBlueDark, maxLines = 1)
                                Text("แตะขยาย", fontSize = 9.sp, color = ScgpBlue, maxLines = 1)
                            }
                        }
                    }

                    // Quick Withdraw Button on Card
                    Surface(
                        color = ScgpEmerald,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(56.dp)
                            .clickable { onWithdrawClick() }
                            .testTag("withdraw_spare_part_${part.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Outbox,
                                contentDescription = "เบิกอะไหล่",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("เบิก", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Edit Button
                    Surface(
                        color = IndustrialSlate800,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(56.dp)
                            .clickable { onEditClick() }
                            .testTag("edit_spare_part_${part.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "แก้ไข",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("แก้ไข", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen Add / Edit Spare Part Page formatted with the same section Card design as EditReportScreen ("สร้างใบงาน").
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SparePartFullFormScreen(
    initialPart: SparePart?,
    allSpareParts: List<SparePart>,
    suggestedId: String,
    existingLocations: List<String>,
    isSyncing: Boolean,
    onSavePhotoUri: suspend (android.net.Uri) -> String,
    onSavePhotoBitmap: suspend (Bitmap) -> String,
    onSelectExistingPartToEdit: (SparePart) -> Unit,
    onBack: () -> Unit,
    onDelete: (SparePart) -> Unit,
    onSave: (SparePart) -> Unit,
    onValidationError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isEditing = initialPart != null
    var isSubmitting by remember { mutableStateOf(false) }
    val isBusy = isSubmitting || isSyncing

    var idText by remember(initialPart, suggestedId) { mutableStateOf(initialPart?.id ?: suggestedId) }
    var nameText by remember(initialPart) { mutableStateOf(initialPart?.name ?: "") }
    var modelNumberText by remember(initialPart) { mutableStateOf(initialPart?.modelNumber ?: "") }
    var unitText by remember(initialPart) { mutableStateOf(initialPart?.unit ?: "ตัว") }
    var quantityText by remember(initialPart) { mutableStateOf(initialPart?.quantity?.toString() ?: "") }
    var locationText by remember(initialPart) { mutableStateOf(initialPart?.location ?: "") }
    var photoPath by remember(initialPart) { mutableStateOf(initialPart?.photoPath ?: "") }

    val commonUnits = remember { listOf("ตัว", "ชิ้น", "ชุด", "ใบ", "เมตร", "อัน", "ลูก") }
    val allKnownLocations = remember(existingLocations) {
        (existingLocations + listOf("ตู้เก็บอะไหล่ TCKK", "ห้องสโตร์ซ่อมบำรุง", "ตู้คอนโทรล", "Drive ชั้น A", "Drive ชั้น B"))
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "-" }
            .distinct()
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val savedPath = onSavePhotoUri(uri)
                if (savedPath.isNotEmpty()) photoPath = savedPath
            }
        }
    }

    val takePhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            coroutineScope.launch {
                val savedPath = onSavePhotoBitmap(bmp)
                if (savedPath.isNotEmpty()) photoPath = savedPath
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            try {
                takePhotoLauncher.launch(null)
            } catch (e: Exception) {
                onValidationError("ไม่สามารถเปิดกล้องถ่ายรูปได้: ${e.message ?: "ไม่พบแอปกล้อง"}")
            }
        } else {
            onValidationError("กรุณาอนุญาตการใช้กล้องถ่ายรูปเพื่อถ่ายภาพอะไหล่")
        }
    }

    fun launchCameraSafely() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            try {
                takePhotoLauncher.launch(null)
            } catch (e: Exception) {
                onValidationError("ไม่สามารถเปิดกล้องถ่ายรูปได้: ${e.message ?: "ไม่พบแอปกล้อง"}")
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IndustrialSlate100)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Page Header Card (matching industrial SCGP style)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, IndustrialSlate200)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(ScgpBlueDark, ScgpBlue)
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .clickable { onBack() }
                                .testTag("back_from_spare_part_form")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "ย้อนกลับ",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "กลับ",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEditing) "✏️ แก้ไขรายการสต๊อกอะไหล่ (${initialPart?.id})"
                                else "➕ เพิ่มรายการสต๊อกอะไหล่ใหม่",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "กรอกข้อมูลอะไหล่และสร้างป้าย QR Code อัตโนมัติ",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            // Section 1: ข้อมูลพื้นฐานอะไหล่ (Formatted like Section 1 of สร้างใบงาน)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, IndustrialSlate200)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "1. ข้อมูลพื้นฐานอะไหล่",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScgpBlue
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ID อะไหล่ *",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = IndustrialSlate600,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = idText,
                                onValueChange = { idText = it },
                                placeholder = { Text(suggestedId, fontSize = 12.sp, color = IndustrialSlate600) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Unit (หน่วยนับ) *",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = IndustrialSlate600,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = unitText,
                                onValueChange = { unitText = it },
                                placeholder = { Text("ตัว, ชิ้น, ชุด...", fontSize = 12.sp, color = IndustrialSlate600) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Quick-select Unit Chips (like operator chips in สร้างใบงาน)
                    Column {
                        Text(
                            text = "แตะเลือกหน่วยนับด่วน:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IndustrialSlate600
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            commonUnits.forEach { u ->
                                val isSelected = unitText.trim() == u
                                Surface(
                                    color = if (isSelected) ScgpBlue else IndustrialSlate50,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, if (isSelected) ScgpBlue else IndustrialSlate200),
                                    modifier = Modifier.clickable { unitText = u }
                                ) {
                                    Text(
                                        text = if (isSelected) "✓ $u" else u,
                                        color = if (isSelected) Color.White else IndustrialSlate800,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column {
                        Text(
                            text = "ชื่อรายการอะไหล่ *",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IndustrialSlate600
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = nameText,
                            onValueChange = { nameText = it },
                            placeholder = { Text("เช่น การ์ด PLC, Reed SW, Photo Sensor, กระบอกลม...", fontSize = 12.sp, color = IndustrialSlate600) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("spare_part_name_input")
                        )
                    }

                    Column {
                        Text(
                            text = "ยี่ห้อ / รุ่น / เบอร์",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IndustrialSlate600
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = modelNumberText,
                            onValueChange = { modelNumberText = it },
                            placeholder = { Text("เช่น Omron E3Z-R61, Koyo TRD-SH100B, เบอร์ 6204...", fontSize = 12.sp, color = IndustrialSlate600) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("spare_part_model_input")
                        )
                    }

                    // Live Matching Spare Parts when typing ชื่อรายการอะไหล่ or ยี่ห้อ/รุ่น/เบอร์
                    val similarExistingParts = remember(nameText, modelNumberText, allSpareParts, initialPart) {
                        val qName = nameText.trim().lowercase()
                        val qModel = modelNumberText.trim().lowercase()
                        if (qName.isEmpty() && qModel.isEmpty()) {
                            emptyList()
                        } else {
                            allSpareParts.filter { existing ->
                                existing.id != initialPart?.id &&
                                    ((qName.isNotEmpty() && existing.name.lowercase().contains(qName)) ||
                                        (qModel.isNotEmpty() && existing.modelNumber.lowercase().contains(qModel)))
                            }.take(6)
                        }
                    }

                    if (similarExistingParts.isNotEmpty()) {
                        Surface(
                            color = Color(0xFFEFF6FF),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "🔍 พบรายการอะไหล่ที่มีชื่อหรือรุ่นคล้ายกันในสต๊อก (แตะเพื่อเลือกใช้ชื่อ หรือกดเข้าไปแก้ไข):",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ScgpBlueDark
                                )
                                similarExistingParts.forEach { matchedPart ->
                                    Surface(
                                        color = Color.White,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                // Tapping card fills name (or switches to edit if tapped on Edit button)
                                                nameText = matchedPart.name
                                                if (modelNumberText.isBlank()) {
                                                    modelNumberText = matchedPart.modelNumber
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            val hasPhoto = matchedPart.photoPath.isNotBlank() &&
                                                (matchedPart.photoPath.startsWith("http") || File(matchedPart.photoPath).exists())
                                            if (hasPhoto) {
                                                AsyncImage(
                                                    model = if (matchedPart.photoPath.startsWith("http")) GasSyncService.formatDriveImageUrl(matchedPart.photoPath) else File(matchedPart.photoPath),
                                                    contentDescription = matchedPart.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .border(1.dp, IndustrialSlate200, RoundedCornerShape(6.dp))
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                            }

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${matchedPart.id} • ${matchedPart.name}",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = IndustrialSlate900
                                                )
                                                Text(
                                                    text = "ยี่ห้อ/รุ่น/เบอร์: ${matchedPart.modelNumber.ifBlank { "-" }} • คงเหลือ ${matchedPart.quantity} ${matchedPart.unit}",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = IndustrialSlate600
                                                )
                                                if (matchedPart.location.isNotBlank()) {
                                                    Text(
                                                        text = "จุดที่เก็บ: ${matchedPart.location}",
                                                        fontSize = 10.sp,
                                                        color = IndustrialSlate600
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.width(8.dp))

                                            Surface(
                                                color = ScgpBlue,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .clickable {
                                                        onSelectExistingPartToEdit(matchedPart)
                                                    }
                                                    .testTag("edit_similar_part_${matchedPart.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Edit,
                                                        contentDescription = "แก้ไขรายการนี้",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = "แก้ไข",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        maxLines = 1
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
            }

            // Section 2: จำนวนคงเหลือและจุดที่เก็บอะไหล่ (Empty by default for new parts, clean labels above)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, IndustrialSlate200)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "2. จำนวนสต๊อกและสถานที่จัดเก็บ",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScgpBlue
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "จำนวนคงเหลือ *",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = IndustrialSlate600,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = quantityText,
                                onValueChange = { quantityText = it.filter { ch -> ch.isDigit() } },
                                placeholder = { Text("กรอกจำนวน...", fontSize = 12.sp, color = IndustrialSlate600) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("spare_part_qty_input")
                            )
                        }

                        Column(modifier = Modifier.weight(1.25f)) {
                            Text(
                                text = "จุดที่เก็บอะไหล่ *",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = IndustrialSlate600,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = locationText,
                                onValueChange = { locationText = it },
                                placeholder = { Text("กรอกจุดจัดเก็บ...", fontSize = 12.sp, color = IndustrialSlate600) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("spare_part_location_input")
                            )
                        }
                    }

                    // Show matching location options ONLY when the user types in จุดที่เก็บอะไหล่
                    val matchingLocations = remember(locationText, allKnownLocations) {
                        val qLoc = locationText.trim()
                        if (qLoc.isEmpty()) {
                            emptyList()
                        } else {
                            allKnownLocations.filter { loc ->
                                loc.contains(qLoc, ignoreCase = true) && !loc.equals(qLoc, ignoreCase = true)
                            }.take(6)
                        }
                    }

                    if (matchingLocations.isNotEmpty()) {
                        Column {
                            Text(
                                text = "ตัวเลือกจุดที่เก็บอะไหล่ที่ตรงกัน (แตะเพื่อเลือก):",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ScgpBlueDark
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                matchingLocations.forEach { loc ->
                                    Surface(
                                        color = Color(0xFFEFF6FF),
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                                        modifier = Modifier.clickable { locationText = loc }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.LocationOn,
                                                contentDescription = null,
                                                tint = ScgpBlue,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = loc,
                                                color = ScgpBlueDark,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 3: ภาพถ่ายอะไหล่และ QR Code (Formatted like Section 5 of สร้างใบงาน)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, IndustrialSlate200)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "3. รูปถ่ายอะไหล่และป้าย QR Code อัตโนมัติ",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScgpBlue
                    )

                    Text(
                        text = "รูปอะไหล่ (ซิงค์เข้าโฟลเดอร์ Google Drive อัตโนมัติ)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = IndustrialSlate700
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { launchCameraSafely() },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(17.dp), tint = ScgpBlue)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ถ่ายรูปอะไหล่", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ScgpBlue, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { pickPhotoLauncher.launch("image/*") },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(17.dp), tint = ScgpEmerald)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("เลือกรูปจากคลัง", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ScgpEmerald, maxLines = 1)
                        }
                    }

                    if (photoPath.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, IndustrialSlate200, RoundedCornerShape(10.dp))
                        ) {
                            AsyncImage(
                                model = if (photoPath.startsWith("http")) GasSyncService.formatDriveImageUrl(photoPath) else File(photoPath),
                                contentDescription = "รูปอะไหล่",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            IconButton(
                                onClick = { photoPath = "" },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .size(28.dp)
                                    .background(ScgpRed, CircleShape)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "ลบรูป", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Surface(
                        color = Color(0xFFEFF6FF),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCode2,
                                contentDescription = null,
                                tint = ScgpBlue,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = "เมื่อกดบันทึก ระบบจะสร้างป้าย QR Code ประจำตัวอะไหล่ (${idText.ifBlank { suggestedId }}) พร้อมรายละเอียด ชื่ออะไหล่ รุ่น/รหัส จุดจัดเก็บ และจำนวนคงเหลือ ให้อัตโนมัติ",
                                fontSize = 11.sp,
                                color = ScgpBlueDark,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }

            // Bottom Action Buttons (Formatted like สร้างใบงาน bottom buttons)
            Button(
                onClick = {
                    if (isBusy) return@Button
                    val cleanName = GasSyncService.cleanText(nameText)
                    if (cleanName.isEmpty()) {
                        onValidationError("กรุณากรอกชื่อรายการอะไหล่")
                        return@Button
                    }
                    isSubmitting = true
                    val part = SparePart(
                        id = GasSyncService.cleanText(idText).ifBlank { suggestedId },
                        name = cleanName,
                        modelNumber = GasSyncService.cleanText(modelNumberText),
                        unit = GasSyncService.cleanText(unitText).ifBlank { "ตัว" },
                        quantity = quantityText.trim().toIntOrNull() ?: 0,
                        location = GasSyncService.cleanText(locationText).ifBlank { "ตู้เก็บอะไหล่ TCKK" },
                        photoPath = photoPath,
                        qrCodePath = initialPart?.qrCodePath ?: ""
                    )
                    onSave(part)
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ScgpEmerald,
                    disabledContainerColor = ScgpEmerald.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_spare_part_button")
            ) {
                Text(
                    text = if (isBusy) "⏳ กำลังบันทึกอะไหล่และสร้าง QR Code..." else "💾 บันทึกรายการอะไหล่และสร้าง QR Code",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color.White
                )
            }

            if (isEditing && initialPart != null) {
                OutlinedButton(
                    onClick = {
                        if (!isBusy) {
                            isSubmitting = true
                            onDelete(initialPart)
                        }
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ScgpRed),
                    border = BorderStroke(1.5.dp, ScgpRed),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ลบรายการอะไหล่นี้", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = onBack,
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("ยกเลิก / กลับหน้ารายการสต๊อก", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = IndustrialSlate700)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Full-screen Withdraw Spare Part Page ("หน้า เบิกอะไหล่") formatted like EditReportScreen ("สร้างใบงาน").
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SparePartWithdrawScreen(
    allSpareParts: List<SparePart>,
    initialSelectedPart: SparePart?,
    isSyncing: Boolean,
    onBack: () -> Unit,
    onConfirmWithdraw: (List<UsedSparePartEntry>, String, String, String, String, (String) -> Unit) -> Unit,
    onValidationError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isSubmitting by remember { mutableStateOf(false) }
    var submitErrorMsg by remember { mutableStateOf<String?>(null) }
    val isBusy = isSubmitting || isSyncing
    val selectedOperators = remember { mutableStateListOf<String>() }
    var isOtherOperatorSelected by remember { mutableStateOf(false) }
    var customOperatorText by remember { mutableStateOf("") }

    var selectedMachine by remember { mutableStateOf("") }
    var customMachineText by remember { mutableStateOf("") }
    var machineDropdownExpanded by remember { mutableStateOf(false) }

    var selectedUnit by remember { mutableStateOf("") }
    var customUnitText by remember { mutableStateOf("") }
    var unitDropdownExpanded by remember { mutableStateOf(false) }

    var withdrawRemarks by remember { mutableStateOf("") }

    var partSearchInput by remember(initialSelectedPart) {
        mutableStateOf(initialSelectedPart?.name ?: "")
    }
    var partQtyInput by remember { mutableStateOf("1") }
    val perPartQtyInputs = remember { mutableStateMapOf<String, String>() }
    var partUnitInput by remember(initialSelectedPart) {
        mutableStateOf(initialSelectedPart?.unit ?: "ตัว")
    }
    val withdrawItemsList = remember { mutableStateListOf<UsedSparePartEntry>() }
    var showQrScanner by remember { mutableStateOf(false) }

    val finalOperators: List<String> = remember(selectedOperators.toList(), isOtherOperatorSelected, customOperatorText) {
        val list = selectedOperators.filter { it != "อื่นๆ" }.toMutableList()
        if (isOtherOperatorSelected && customOperatorText.isNotBlank()) {
            val customs = customOperatorText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            list.addAll(customs)
        }
        list
    }

    fun addSpecificWithdrawPart(stockPart: SparePart, qtyString: String): Boolean {
        val qty = qtyString.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val finalName = stockPart.name
        val unit = stockPart.unit.ifBlank { partUnitInput.trim().ifBlank { "ตัว" } }
        val modelNum = stockPart.modelNumber
        val photo = stockPart.photoPath

        val existingIdx = withdrawItemsList.indexOfFirst { it.name.equals(finalName, ignoreCase = true) }
        if (existingIdx >= 0) {
            val prev = withdrawItemsList[existingIdx]
            withdrawItemsList[existingIdx] = prev.copy(
                quantityUsed = prev.quantityUsed + qty,
                modelNumber = prev.modelNumber.ifBlank { modelNum },
                photoPath = prev.photoPath.ifBlank { photo }
            )
        } else {
            withdrawItemsList.add(
                UsedSparePartEntry(
                    name = finalName,
                    quantityUsed = qty,
                    unit = unit,
                    modelNumber = modelNum,
                    photoPath = photo
                )
            )
        }
        partSearchInput = ""
        partQtyInput = "1"
        perPartQtyInputs[stockPart.id] = "1"
        return true
    }

    fun addCurrentTypedWithdrawPart(): Boolean {
        val cleanName = partSearchInput.trim()
        if (cleanName.isEmpty() || cleanName == "-") return false
        val matchedStock = allSpareParts.find {
            it.name.equals(cleanName, ignoreCase = true) ||
                it.id.equals(cleanName, ignoreCase = true) ||
                (it.modelNumber.isNotBlank() && it.modelNumber.equals(cleanName, ignoreCase = true))
        } ?: allSpareParts.firstOrNull {
            it.name.contains(cleanName, ignoreCase = true) ||
                it.id.contains(cleanName, ignoreCase = true) ||
                it.modelNumber.contains(cleanName, ignoreCase = true)
        }
        if (matchedStock == null) {
            onValidationError("กรุณาเลือกอะไหล่ที่มีในสต๊อกเพื่อทำการเบิก")
            return false
        }
        val cardQty = perPartQtyInputs[matchedStock.id] ?: partQtyInput
        return addSpecificWithdrawPart(matchedStock, cardQty)
    }

    if (showQrScanner) {
        SparePartQrScannerDialog(
            spareParts = allSpareParts,
            onPartScanned = { matchedPart, scannedQuery ->
                showQrScanner = false
                if (matchedPart != null) {
                    partSearchInput = matchedPart.name
                    partUnitInput = matchedPart.unit
                    onValidationError("✅ สแกนพบอะไหล่: ${matchedPart.id} • ${matchedPart.name}")
                } else {
                    partSearchInput = scannedQuery
                }
            },
            onDismiss = { showQrScanner = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IndustrialSlate100)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Page Header Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, IndustrialSlate200)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(ScgpBlueDark, ScgpBlue)
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .clickable { onBack() }
                                .testTag("back_from_withdraw_screen")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "ย้อนกลับ",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "กลับ",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "📤 เบิกอะไหล่ (Spare Part Withdrawal)",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "เลือกอะไหล่หรือสแกน QR เพื่อตัดสต๊อกและซิงค์ลง Google Sheets",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            // Section 1: ข้อมูลผู้เบิกและเครื่องจักรที่นำไปใช้ (Same structure as Section 1 & 2 of สร้างใบงาน)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, IndustrialSlate200)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "1. ข้อมูลผู้เบิกและงานที่นำไปใช้",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScgpBlue
                    )

                    // Multi-select Operators
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ผู้เบิกอะไหล่ (แตะเลือกได้หลายคน)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = IndustrialSlate600
                            )
                            Surface(
                                color = Color(0xFFD1FAE5),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "เลือกแล้ว ${finalOperators.size} คน",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF065F46),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TckkConstants.OPERATORS.forEach { op ->
                                val isSelected = if (op == "อื่นๆ") isOtherOperatorSelected else selectedOperators.contains(op)
                                Surface(
                                    color = if (isSelected) ScgpBlue else Color.White,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, if (isSelected) ScgpBlue else IndustrialSlate200),
                                    modifier = Modifier.clickable {
                                        if (op == "อื่นๆ") {
                                            isOtherOperatorSelected = !isOtherOperatorSelected
                                        } else {
                                            if (selectedOperators.contains(op)) selectedOperators.remove(op)
                                            else selectedOperators.add(op)
                                        }
                                    }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        if (isSelected) {
                                            Text(text = "✓ ", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text(
                                            text = if (op == "อื่นๆ") "+ อื่นๆ" else op,
                                            color = if (isSelected) Color.White else IndustrialSlate800,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        if (isOtherOperatorSelected) {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = customOperatorText,
                                onValueChange = { customOperatorText = it },
                                placeholder = { Text("ระบุชื่อผู้เบิกอื่นๆ (คั่นด้วย , เช่น สมชาย, สมศักดิ์)", fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                singleLine = true
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = Color(0xFFEFF6FF),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "รายชื่อผู้เบิก: " + if (finalOperators.isNotEmpty()) finalOperators.joinToString(", ") else "ยังไม่ได้เลือก",
                                fontSize = 11.sp,
                                color = ScgpBlue,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Machine & Unit Dropdown Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "ชื่อเครื่องจักร", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = IndustrialSlate600)
                            Spacer(modifier = Modifier.height(4.dp))
                            Box {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .background(IndustrialSlate50, RoundedCornerShape(8.dp))
                                        .border(1.dp, IndustrialSlate200, RoundedCornerShape(8.dp))
                                        .clickable { machineDropdownExpanded = true }
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = selectedMachine.ifBlank { "-- เลือกเครื่องจักร --" },
                                        fontSize = 12.sp,
                                        fontWeight = if (selectedMachine.isBlank()) FontWeight.Medium else FontWeight.Bold,
                                        color = if (selectedMachine.isBlank()) IndustrialSlate600 else IndustrialSlate900,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        tint = IndustrialSlate600
                                    )
                                }

                                DropdownMenu(
                                    expanded = machineDropdownExpanded,
                                    onDismissRequest = { machineDropdownExpanded = false }
                                ) {
                                    TckkConstants.MACHINE_UNITS.keys.forEach { m ->
                                        DropdownMenuItem(
                                            text = { Text(m, fontWeight = if (m == selectedMachine) FontWeight.Bold else FontWeight.Normal) },
                                            onClick = {
                                                selectedMachine = m
                                                selectedUnit = ""
                                                machineDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "ตัวเลือก Unit", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = IndustrialSlate600)
                            Spacer(modifier = Modifier.height(4.dp))
                            val currentUnits = if (selectedMachine.isBlank()) {
                                TckkConstants.MACHINE_UNITS.values.flatten().distinct()
                            } else {
                                TckkConstants.MACHINE_UNITS[selectedMachine] ?: listOf("อื่นๆ")
                            }
                            Box {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .background(IndustrialSlate50, RoundedCornerShape(8.dp))
                                        .border(1.dp, IndustrialSlate200, RoundedCornerShape(8.dp))
                                        .clickable { unitDropdownExpanded = true }
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = selectedUnit.ifBlank { "-- เลือก Unit --" },
                                        fontSize = 12.sp,
                                        fontWeight = if (selectedUnit.isBlank()) FontWeight.Medium else FontWeight.Bold,
                                        color = if (selectedUnit.isBlank()) IndustrialSlate600 else IndustrialSlate900,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        tint = IndustrialSlate600
                                    )
                                }

                                DropdownMenu(
                                    expanded = unitDropdownExpanded,
                                    onDismissRequest = { unitDropdownExpanded = false }
                                ) {
                                    currentUnits.forEach { u ->
                                        DropdownMenuItem(
                                            text = { Text(u, fontWeight = if (u == selectedUnit) FontWeight.Bold else FontWeight.Normal) },
                                            onClick = {
                                                selectedUnit = u
                                                unitDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (selectedMachine == "อื่นๆ") {
                        OutlinedTextField(
                            value = customMachineText,
                            onValueChange = { customMachineText = it },
                            placeholder = { Text("ระบุชื่อเครื่องจักรอื่นๆ...", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            singleLine = true
                        )
                    }

                    if (selectedUnit == "อื่นๆ") {
                        OutlinedTextField(
                            value = customUnitText,
                            onValueChange = { customUnitText = it },
                            placeholder = { Text("ระบุชื่อ Unit อื่นๆ...", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            singleLine = true
                        )
                    }

                    Column {
                        Text(
                            text = "หมายเหตุ / เหตุผลการเบิกอะไหล่",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IndustrialSlate600
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = withdrawRemarks,
                            onValueChange = { withdrawRemarks = it },
                            placeholder = { Text("เช่น เบิกเปลี่ยนงาน PM, เปลี่ยนอะไหล่ชำรุด...", fontSize = 12.sp, color = IndustrialSlate600) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            singleLine = true
                        )
                    }
                }
            }

            // Section 2: รายการอะไหล่ที่ต้องการเบิก (Same structure as Section 4.1 of สร้างใบงาน)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, IndustrialSlate200)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "2. รายการอะไหล่ที่ต้องการเบิก",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScgpBlue
                    )

                    val currentMatchedStockPart = remember(partSearchInput, allSpareParts) {
                        val q = partSearchInput.trim()
                        if (q.isEmpty()) {
                            null
                        } else {
                            allSpareParts.find {
                                it.name.equals(q, ignoreCase = true) ||
                                    it.id.equals(q, ignoreCase = true) ||
                                    (it.modelNumber.isNotBlank() && it.modelNumber.equals(q, ignoreCase = true))
                            }
                        }
                    }

                    // Search Field with label above
                    Column {
                        Text(
                            text = "ค้นหาหรือเลือกชื่ออะไหล่ที่ต้องการเบิก *",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IndustrialSlate600
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = partSearchInput,
                            onValueChange = { input ->
                                partSearchInput = input
                                val match = allSpareParts.find {
                                    it.name.equals(input.trim(), ignoreCase = true) ||
                                        it.id.equals(input.trim(), ignoreCase = true)
                                }
                                if (match != null) {
                                    partUnitInput = match.unit
                                }
                            },
                            placeholder = { Text("พิมพ์ค้นหา ID, ชื่ออะไหล่, ยี่ห้อ/รุ่น/เบอร์ หรือสแกน QR...", fontSize = 12.sp, color = IndustrialSlate600) },
                            trailingIcon = if (partSearchInput.isNotEmpty()) {
                                {
                                    IconButton(
                                        onClick = { partSearchInput = "" },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "ล้างข้อความ",
                                            tint = IndustrialSlate600,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("withdraw_part_search_input")
                        )
                    }

                    // QR Scanner Button placed below the search box (replacing old standalone quantity row)
                    Surface(
                        color = Color(0xFFEFF6FF),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showQrScanner = true }
                            .testTag("withdraw_scan_qr_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = "สแกน QR อะไหล่",
                                tint = ScgpBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "สแกน QR ค้นหาอะไหล่",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = ScgpBlue,
                                maxLines = 1
                            )
                        }
                    }

                    // Matching Spare Parts from Stock — ONLY shown when user types search query OR scans QR Code
                    val matchingStockParts = remember(partSearchInput, allSpareParts) {
                        val q = partSearchInput.trim().lowercase()
                        if (q.isEmpty()) {
                            emptyList()
                        } else {
                            allSpareParts.filter {
                                it.name.lowercase().contains(q) ||
                                    it.modelNumber.lowercase().contains(q) ||
                                    it.id.lowercase().contains(q) ||
                                    it.location.lowercase().contains(q)
                            }.take(8)
                        }
                    }

                    if (partSearchInput.trim().isNotEmpty()) {
                        if (matchingStockParts.isEmpty()) {
                            Surface(
                                color = Color(0xFFFFF1F2),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color(0xFFFDA4AF)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "ไม่พบรายการอะไหล่ที่ตรงกับ '${partSearchInput.trim()}' ในสต๊อก",
                                    fontSize = 11.sp,
                                    color = Color(0xFF9F1239),
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "ผลการค้นหาอะไหล่ในสต๊อก (ระบุจำนวนที่เบิกและกดเพิ่มรายการ):",
                                fontSize = 11.sp,
                                color = IndustrialSlate700,
                                fontWeight = FontWeight.Bold
                            )
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                matchingStockParts.forEachIndexed { idx, stockPart ->
                                    val isLow = stockPart.quantity < 2
                                    val isSelectedMatch = currentMatchedStockPart?.id == stockPart.id
                                    val currentCardQty = perPartQtyInputs[stockPart.id] ?: "1"
                                    Surface(
                                        color = when {
                                            isSelectedMatch -> Color(0xFFEFF6FF)
                                            isLow -> Color(0xFFFFFAFA)
                                            else -> IndustrialSlate50
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            if (isSelectedMatch) 1.5.dp else 1.dp,
                                            when {
                                                isSelectedMatch -> ScgpBlue
                                                isLow -> Color(0xFFFDA4AF)
                                                else -> IndustrialSlate200
                                            }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                val hasStockPhoto = stockPart.photoPath.isNotBlank() &&
                                                    (stockPart.photoPath.startsWith("http") || File(stockPart.photoPath).exists())
                                                if (hasStockPhoto) {
                                                    AsyncImage(
                                                        model = if (stockPart.photoPath.startsWith("http")) GasSyncService.formatDriveImageUrl(stockPart.photoPath) else File(stockPart.photoPath),
                                                        contentDescription = stockPart.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .size(42.dp)
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .border(1.dp, IndustrialSlate200, RoundedCornerShape(6.dp))
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                }

                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${stockPart.id} • ${stockPart.name}",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isLow) Color(0xFF881337) else IndustrialSlate900
                                                    )
                                                    Text(
                                                        text = "ยี่ห้อ/รุ่น/เบอร์: ${stockPart.modelNumber.ifBlank { "-" }} • จุดเก็บ: ${stockPart.location.ifBlank { "-" }}",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = IndustrialSlate600
                                                    )
                                                }

                                                Spacer(modifier = Modifier.width(8.dp))

                                                Surface(
                                                    color = if (isLow) Color(0xFFFFE4E6) else Color(0xFFD1FAE5),
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (isLow) Color(0xFFFDA4AF) else Color(0xFF6EE7B7)
                                                    )
                                                ) {
                                                    Text(
                                                        text = "เหลือ ${stockPart.quantity} ${stockPart.unit}",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = if (isLow) Color(0xFF9F1239) else Color(0xFF065F46),
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                    )
                                                }
                                            }

                                            // จำนวนที่เบิก * and + เพิ่มรายการเบิก directly inside this spare part card
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.Bottom
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "จำนวนที่เบิก *",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = IndustrialSlate600
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    OutlinedTextField(
                                                        value = currentCardQty,
                                                        onValueChange = { newVal ->
                                                            val digits = newVal.filter { ch -> ch.isDigit() }
                                                            perPartQtyInputs[stockPart.id] = digits
                                                            partQtyInput = digits.ifEmpty { "1" }
                                                        },
                                                        placeholder = { Text("1", fontSize = 12.sp) },
                                                        singleLine = true,
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .testTag(if (idx == 0) "withdraw_part_qty_input" else "withdraw_part_qty_input_${stockPart.id}")
                                                    )
                                                }

                                                Button(
                                                    onClick = {
                                                        addSpecificWithdrawPart(stockPart, currentCardQty)
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = ScgpBlue),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .height(54.dp)
                                                        .testTag(if (idx == 0) "add_withdraw_item_button" else "add_withdraw_item_button_${stockPart.id}")
                                                ) {
                                                    Icon(Icons.Default.Add, contentDescription = "เพิ่มรายการเบิก", modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("เพิ่มรายการเบิก", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // List of Selected Spare Parts to Withdraw
                    if (withdrawItemsList.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "รายการอะไหล่ที่เลือกเบิก (${withdrawItemsList.size} รายการ):",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = IndustrialSlate900
                            )
                            withdrawItemsList.forEachIndexed { index, item ->
                                val stockMatch = allSpareParts.find {
                                    it.name.equals(item.name, ignoreCase = true)
                                }
                                val remainQty = if (stockMatch != null) {
                                    (stockMatch.quantity - item.quantityUsed).coerceAtLeast(0)
                                } else {
                                    0
                                }
                                val resolvedModel = item.modelNumber.ifBlank { stockMatch?.modelNumber.orEmpty() }
                                val resolvedPhoto = item.photoPath.ifBlank { stockMatch?.photoPath.orEmpty() }
                                val hasPartPhoto = resolvedPhoto.isNotBlank() &&
                                    (resolvedPhoto.startsWith("http") || File(resolvedPhoto).exists())

                                Surface(
                                    color = Color(0xFFEFF6FF),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (hasPartPhoto) {
                                            AsyncImage(
                                                model = if (resolvedPhoto.startsWith("http")) GasSyncService.formatDriveImageUrl(resolvedPhoto) else File(resolvedPhoto),
                                                contentDescription = item.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .border(1.dp, Color(0xFF93C5FD), RoundedCornerShape(6.dp))
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${index + 1}. ${item.name}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = IndustrialSlate900
                                            )
                                            if (resolvedModel.isNotBlank()) {
                                                Text(
                                                    text = "ยี่ห้อ/รุ่น/เบอร์: $resolvedModel",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = IndustrialSlate700
                                                )
                                            }
                                            Text(
                                                text = "เบิกจำนวน ${item.quantityUsed} ${item.unit}",
                                                fontSize = 11.sp,
                                                color = ScgpBlue,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                color = Color.White,
                                                shape = RoundedCornerShape(6.dp),
                                                border = BorderStroke(1.dp, Color(0xFF93C5FD))
                                            ) {
                                                Text(
                                                    text = "คงเหลือ $remainQty ${item.unit}",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ScgpBlue,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { withdrawItemsList.removeAt(index) },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "ลบรายการ",
                                                    tint = ScgpRed,
                                                    modifier = Modifier.size(16.dp)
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

            if (!submitErrorMsg.isNullOrBlank()) {
                Surface(
                    color = Color(0xFFFFF1F2),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, Color(0xFFFDA4AF)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = Color(0xFFBE123C),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "❌ บันทึกไม่สำเร็จ: $submitErrorMsg",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF9F1239)
                        )
                    }
                }
            }

            // Bottom Action Buttons (Formatted like สร้างใบงาน)
            Button(
                onClick = {
                    if (isBusy) return@Button
                    if (withdrawItemsList.isEmpty() && partSearchInput.trim().isNotEmpty()) {
                        if (!addCurrentTypedWithdrawPart()) return@Button
                    }
                    if (withdrawItemsList.isEmpty()) {
                        onValidationError("กรุณาเลือกอะไหล่และกดเพิ่มรายการเบิกอย่างน้อย 1 รายการ")
                        return@Button
                    }
                    submitErrorMsg = null
                    isSubmitting = true
                    val opSummary = GasSyncService.cleanText(finalOperators.joinToString(", "))
                    val finalMachine = GasSyncService.cleanText(
                        if (selectedMachine == "อื่นๆ") customMachineText.trim().ifBlank { "อื่นๆ" } else selectedMachine
                    )
                    val finalUnit = GasSyncService.cleanText(
                        if (selectedUnit == "อื่นๆ") customUnitText.trim().ifBlank { "อื่นๆ" } else selectedUnit
                    )
                    val cleanRemarks = GasSyncService.cleanText(withdrawRemarks)
                    onConfirmWithdraw(
                        withdrawItemsList.toList(),
                        opSummary,
                        finalMachine,
                        finalUnit,
                        cleanRemarks,
                        { errMsg ->
                            isSubmitting = false
                            submitErrorMsg = errMsg
                        }
                    )
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ScgpEmerald,
                    disabledContainerColor = ScgpEmerald.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_withdraw_button")
            ) {
                Text(
                    text = if (isBusy) "⏳ กำลังบันทึกการเบิกและตัดสต๊อก..." else "💾 ยืนยันการเบิกอะไหล่และตัดสต๊อก",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color.White
                )
            }

            OutlinedButton(
                onClick = onBack,
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("ยกเลิก / กลับหน้ารายการสต๊อก", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = IndustrialSlate700)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
