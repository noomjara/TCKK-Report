package com.example.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.SparePart
import com.example.data.model.TckkConstants
import com.example.data.model.TechnicianReport
import com.example.data.model.UsedSparePartEntry
import com.example.data.remote.GasSyncService
import com.example.ui.components.ModernDateTimeSelector
import com.example.ui.components.SparePartQrScannerDialog
import com.example.ui.theme.IndustrialSlate100
import com.example.ui.theme.IndustrialSlate200
import com.example.ui.theme.IndustrialSlate50
import com.example.ui.theme.IndustrialSlate600
import com.example.ui.theme.IndustrialSlate700
import com.example.ui.theme.IndustrialSlate800
import com.example.ui.theme.IndustrialSlate900
import com.example.ui.theme.LineGreen
import com.example.ui.theme.ScgpAmber
import com.example.ui.theme.ScgpBlue
import com.example.ui.theme.ScgpEmerald
import com.example.ui.theme.ScgpRed
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.ReportViewModel
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditReportScreen(
    viewModel: ReportViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val activeReportId by viewModel.activeReportId.collectAsState()
    val rawReports by viewModel.rawReports.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    var isSubmitting by remember { mutableStateOf(false) }
    val existingReport = remember(activeReportId, rawReports) {
        rawReports.find { it.reportId == activeReportId }
    }

    val isEditing = existingReport != null

    // Form States
    var reportId by remember { mutableStateOf(existingReport?.reportId ?: viewModel.generateNewReportId()) }
    var reportDate by remember {
        mutableStateOf(existingReport?.reportDate ?: SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()))
    }
    var reportTime by remember {
        mutableStateOf(existingReport?.reportTime ?: SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
    }
    var jobType by remember { mutableStateOf(existingReport?.jobType ?: "CM") }

    val selectedOperators = remember {
        mutableStateListOf<String>().apply {
            if (existingReport != null) {
                val ops = existingReport.operator.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val known = TckkConstants.OPERATORS.filter { it != "อื่นๆ" }
                ops.forEach { op ->
                    if (known.contains(op)) add(op)
                }
            }
            // Do not pre-select any operator when creating a new report (user selects manually)
        }
    }
    var customOperatorText by remember {
        val ops = existingReport?.operator?.split(",")?.map { it.trim() } ?: emptyList()
        val customOps = ops.filter { !TckkConstants.OPERATORS.contains(it) && it != "อื่นๆ" }
        mutableStateOf(customOps.joinToString(", "))
    }
    var isOtherOperatorSelected by remember {
        val ops = existingReport?.operator?.split(",")?.map { it.trim() } ?: emptyList()
        val hasCustom = ops.any { !TckkConstants.OPERATORS.contains(it) && it != "อื่นๆ" }
        mutableStateOf(hasCustom)
    }

    // Machine & Unit (Do not pre-select for new reports; user must tap to select manually)
    var selectedMachine by remember { mutableStateOf(existingReport?.machineName ?: "") }
    var customMachineText by remember { mutableStateOf("") }
    var machineDropdownExpanded by remember { mutableStateOf(false) }

    var selectedUnit by remember {
        mutableStateOf(existingReport?.unit ?: "")
    }
    var customUnitText by remember { mutableStateOf("") }
    var unitDropdownExpanded by remember { mutableStateOf(false) }

    // Status (Do not pre-select for new reports; user must tap to select from dropdown)
    var selectedStatus by remember { mutableStateOf(existingReport?.status ?: "") }
    var customStatusText by remember { mutableStateOf("") }
    var statusDropdownExpanded by remember { mutableStateOf(false) }

    // Problems (Combined Problem + Root Cause for seamless editing of existing & new reports)
    var problem by remember {
        val initProb = existingReport?.problem ?: ""
        val initRoot = existingReport?.rootCause ?: ""
        val merged = if (initRoot.isNotBlank() && initRoot != "-" && !initProb.contains(initRoot)) {
            if (initProb.isNotBlank()) "$initProb\nสาเหตุ: $initRoot" else initRoot
        } else {
            initProb
        }
        mutableStateOf(merged)
    }
    var actionTaken by remember { mutableStateOf(existingReport?.actionTaken ?: "") }

    // Helper to extract date ("yyyy-MM-dd") and time ("HH:mm") if stored together or separately
    val defaultToday = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
    val defaultNowTime = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }

    var startDate by remember {
        val raw = existingReport?.startTime?.trim() ?: ""
        val d = if (raw.contains(" ")) raw.substringBefore(" ") else (existingReport?.reportDate ?: defaultToday)
        mutableStateOf(d)
    }
    var startTime by remember {
        val raw = existingReport?.startTime?.trim() ?: ""
        val t = if (raw.contains(" ")) raw.substringAfter(" ") else raw.ifBlank { defaultNowTime }
        mutableStateOf(t)
    }
    var endDate by remember {
        val raw = existingReport?.endTime?.trim() ?: ""
        val d = if (raw.contains(" ")) raw.substringBefore(" ") else (existingReport?.reportDate ?: defaultToday)
        mutableStateOf(d)
    }
    var endTime by remember {
        val raw = existingReport?.endTime?.trim() ?: ""
        val t = if (raw.contains(" ")) raw.substringAfter(" ") else raw.ifBlank { defaultNowTime }
        mutableStateOf(t)
    }

    // Helper to calculate total duration in minutes from startDate+startTime and endDate+endTime
    fun calculateDurationWithDates(sDate: String, sTime: String, eDate: String, eTime: String): Int {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            val start = sdf.parse("$sDate $sTime")
            val end = sdf.parse("$eDate $eTime")
            if (start != null && end != null) {
                val diffMins = ((end.time - start.time) / (1000L * 60L)).toInt()
                if (diffMins >= 0) diffMins else (diffMins + 1440).coerceAtLeast(0)
            } else {
                0
            }
        } catch (_: Exception) {
            try {
                val (sh, sm) = sTime.split(":").map { it.toInt() }
                val (eh, em) = eTime.split(":").map { it.toInt() }
                var diff = (eh * 60 + em) - (sh * 60 + sm)
                if (diff < 0) diff += 1440
                diff
            } catch (_: Exception) {
                0
            }
        }
    }

    var totalDurationMins by remember {
        mutableIntStateOf(
            existingReport?.totalDurationMins?.takeIf { it > 0 }
                ?: calculateDurationWithDates(startDate, startTime, endDate, endTime)
        )
    }
    var breakdownMinsText by remember { mutableStateOf(existingReport?.breakdownMins?.toString() ?: "0") }

    // Spare Parts Stock & Used Spare Parts State (Separated from Remarks)
    val allSpareParts by viewModel.rawSpareParts.collectAsState()
    val usedSparePartsList = remember {
        mutableStateListOf<UsedSparePartEntry>().apply {
            val raw = existingReport?.spareParts?.trim() ?: ""
            if (raw.isNotEmpty() && raw != "-") {
                raw.split(",", "\n").map { it.trim().removePrefix("•").trim() }.filter { it.isNotEmpty() }.forEach { rawToken ->
                    var token = rawToken
                    var embeddedModel = ""
                    val bracketMatch = Regex("\\[(?:รุ่น/เบอร์/รหัส|รุ่น/รหัส|รุ่น):\\s*([^\\]]+)\\]").find(token)
                    if (bracketMatch != null) {
                        embeddedModel = bracketMatch.groupValues[1].trim()
                        token = token.removeRange(bracketMatch.range).replace("  ", " ").trim()
                    }
                    val newFormatMatch = Regex("^(.*?)\\s*\\(ใช้ไป\\s*(\\d+)\\s*([^\\s•,)]+)(?:.*)?\\)$").find(token)
                    val oldFormatMatch = Regex("^(.*?)\\s*\\((\\d+)\\s*(.*?)\\)$").find(token)
                    when {
                        newFormatMatch != null -> {
                            val pName = newFormatMatch.groupValues[1].trim()
                            val pQty = newFormatMatch.groupValues[2].toIntOrNull() ?: 1
                            val pUnit = newFormatMatch.groupValues[3].trim().ifBlank { "ตัว" }
                            add(UsedSparePartEntry(pName, pQty, pUnit, modelNumber = embeddedModel))
                        }
                        oldFormatMatch != null -> {
                            val pName = oldFormatMatch.groupValues[1].trim()
                            val pQty = oldFormatMatch.groupValues[2].toIntOrNull() ?: 1
                            val pUnit = oldFormatMatch.groupValues[3].trim().ifBlank { "ตัว" }
                            add(UsedSparePartEntry(pName, pQty, pUnit, modelNumber = embeddedModel))
                        }
                        else -> {
                            add(UsedSparePartEntry(token, 1, "ตัว", modelNumber = embeddedModel))
                        }
                    }
                }
            }
        }
    }
    var partSearchInput by remember { mutableStateOf("") }
    var partQtyInput by remember { mutableStateOf("1") }
    val perPartQtyInputs = remember { mutableStateMapOf<String, String>() }
    var partUnitInput by remember { mutableStateOf("ตัว") }
    var showSparePartQrScanner by remember { mutableStateOf(false) }
    var remarks by remember {
        val initRemarks = existingReport?.remarks?.trim() ?: ""
        mutableStateOf(if (initRemarks == "-") "" else initRemarks)
    }

    // Automatically recalculate totalDurationMins whenever startDate, startTime, endDate, or endTime changes
    LaunchedEffect(startDate, startTime, endDate, endTime) {
        totalDurationMins = calculateDurationWithDates(startDate, startTime, endDate, endTime)
    }

    // Photos
    val beforePhotos = remember {
        mutableStateListOf<String>().apply {
            existingReport?.photosBeforeJson?.let { addAll(parsePhotoList(it)) }
        }
    }
    val afterPhotos = remember {
        mutableStateListOf<String>().apply {
            existingReport?.photosAfterJson?.let { addAll(parsePhotoList(it)) }
        }
    }

    // Photo pickers
    val pickBeforeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        coroutineScope.launch {
            for (uri in uris.take(10 - beforePhotos.size)) {
                val path = viewModel.repository.saveImageUriToInternalStorage(uri)
                if (path.isNotEmpty()) beforePhotos.add(path)
            }
        }
    }

    val pickAfterLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        coroutineScope.launch {
            for (uri in uris.take(10 - afterPhotos.size)) {
                val path = viewModel.repository.saveImageUriToInternalStorage(uri)
                if (path.isNotEmpty()) afterPhotos.add(path)
            }
        }
    }

    val takeBeforeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null && beforePhotos.size < 10) {
            coroutineScope.launch {
                val path = viewModel.repository.saveBitmapToInternalStorage(bitmap)
                if (path.isNotEmpty()) beforePhotos.add(path)
            }
        }
    }

    val takeAfterLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null && afterPhotos.size < 10) {
            coroutineScope.launch {
                val path = viewModel.repository.saveBitmapToInternalStorage(bitmap)
                if (path.isNotEmpty()) afterPhotos.add(path)
            }
        }
    }

    var pendingCameraTarget by remember { mutableStateOf("BEFORE") }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            try {
                if (pendingCameraTarget == "AFTER") {
                    takeAfterLauncher.launch(null)
                } else {
                    takeBeforeLauncher.launch(null)
                }
            } catch (e: Exception) {
                viewModel.showSnackbar("ไม่สามารถเปิดกล้องถ่ายรูปได้: ${e.message ?: "ไม่พบแอปกล้อง"}")
            }
        } else {
            viewModel.showSnackbar("กรุณาอนุญาตการใช้กล้องถ่ายรูปเพื่อถ่ายภาพประกอบใบงาน")
        }
    }

    fun launchCameraForTarget(target: String) {
        pendingCameraTarget = target
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            try {
                if (target == "AFTER") {
                    takeAfterLauncher.launch(null)
                } else {
                    takeBeforeLauncher.launch(null)
                }
            } catch (e: Exception) {
                viewModel.showSnackbar("ไม่สามารถเปิดกล้องถ่ายรูปได้: ${e.message ?: "ไม่พบแอปกล้อง"}")
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Final operators list
    val finalOperators: List<String> = remember(selectedOperators.toList(), isOtherOperatorSelected, customOperatorText) {
        val list = selectedOperators.filter { it != "อื่นๆ" }.toMutableList()
        if (isOtherOperatorSelected && customOperatorText.isNotBlank()) {
            val customs = customOperatorText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            list.addAll(customs)
        }
        list
    }

    fun addSpecificStockSparePart(stockPart: SparePart, qtyString: String) {
        val qty = qtyString.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val finalName = stockPart.name
        val unit = stockPart.unit.ifBlank { partUnitInput.trim().ifBlank { "ตัว" } }
        val modelNum = stockPart.modelNumber
        val photo = stockPart.photoPath

        val existingIdx = usedSparePartsList.indexOfFirst { it.name.equals(finalName, ignoreCase = true) }
        if (existingIdx >= 0) {
            val prev = usedSparePartsList[existingIdx]
            usedSparePartsList[existingIdx] = prev.copy(
                quantityUsed = prev.quantityUsed + qty,
                modelNumber = prev.modelNumber.ifBlank { modelNum },
                photoPath = prev.photoPath.ifBlank { photo }
            )
        } else {
            usedSparePartsList.add(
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
    }

    fun addCurrentTypedSparePart() {
        val cleanName = partSearchInput.trim()
        if (cleanName.isEmpty() || cleanName == "-") return
        val matchedStock = allSpareParts.find {
            it.name.equals(cleanName, ignoreCase = true) ||
                it.id.equals(cleanName, ignoreCase = true) ||
                (it.modelNumber.isNotBlank() && it.modelNumber.equals(cleanName, ignoreCase = true))
        }
        if (matchedStock != null) {
            val cardQty = perPartQtyInputs[matchedStock.id] ?: partQtyInput
            addSpecificStockSparePart(matchedStock, cardQty)
            return
        }
        val qty = partQtyInput.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val finalName = cleanName
        val unit = partUnitInput.trim().ifBlank { "ตัว" }

        val existingIdx = usedSparePartsList.indexOfFirst { it.name.equals(finalName, ignoreCase = true) }
        if (existingIdx >= 0) {
            val prev = usedSparePartsList[existingIdx]
            usedSparePartsList[existingIdx] = prev.copy(
                quantityUsed = prev.quantityUsed + qty
            )
        } else {
            usedSparePartsList.add(
                UsedSparePartEntry(
                    name = finalName,
                    quantityUsed = qty,
                    unit = unit
                )
            )
        }
        partSearchInput = ""
        partQtyInput = "1"
    }

    if (showSparePartQrScanner) {
        SparePartQrScannerDialog(
            spareParts = allSpareParts,
            onPartScanned = { matchedPart, scannedQuery ->
                showSparePartQrScanner = false
                if (matchedPart != null) {
                    partSearchInput = matchedPart.name
                    partUnitInput = matchedPart.unit
                    viewModel.showSnackbar("✅ สแกนพบอะไหล่: ${matchedPart.id} • ${matchedPart.name}")
                } else {
                    partSearchInput = scannedQuery
                    if (scannedQuery.isNotBlank()) {
                        viewModel.showSnackbar("🔍 สแกนรหัส QR: $scannedQuery")
                    }
                }
            },
            onDismiss = { showSparePartQrScanner = false }
        )
    }

    fun onSave(shareToLine: Boolean = false) {
        if (isSubmitting || isSyncing) return
        if (finalOperators.isEmpty()) {
            viewModel.showSnackbar("กรุณากดเลือกผู้ปฏิบัติงานอย่างน้อย 1 คน")
            return
        }
        if (selectedMachine.isBlank()) {
            viewModel.showSnackbar("กรุณากดเลือกชื่อเครื่องจักร")
            return
        }
        if (selectedUnit.isBlank()) {
            viewModel.showSnackbar("กรุณากดเลือกตัวเลือก Unit")
            return
        }
        if (selectedStatus.isBlank()) {
            viewModel.showSnackbar("กรุณากดเลือกสถานะ")
            return
        }
        if (problem.isBlank()) {
            viewModel.showSnackbar("กรุณาระบุอาการเสีย/สาเหตุของปัญหา")
            return
        }
        if (actionTaken.isBlank()) {
            viewModel.showSnackbar("กรุณาระบุวิธีการแก้ไขและผลการปฏิบัติงาน")
            return
        }

        // If user typed a spare part name in the search field but didn't press '+ เพิ่มรายการ', automatically include it
        if (partSearchInput.trim().isNotEmpty() && partSearchInput.trim() != "-") {
            addCurrentTypedSparePart()
        }

        val mac = if (selectedMachine == "อื่นๆ") customMachineText.ifBlank { "อื่นๆ" } else selectedMachine
        val un = if (selectedUnit == "อื่นๆ") customUnitText.ifBlank { "อื่นๆ" } else selectedUnit
        val st = if (selectedStatus == "อื่นๆ") customStatusText.ifBlank { "อื่นๆ" } else selectedStatus

        val beforeJson = JSONArray(beforePhotos).toString()
        val afterJson = JSONArray(afterPhotos).toString()

        val calculatedMins = calculateDurationWithDates(startDate, startTime, endDate, endTime)
        val finalTotalMins = if (totalDurationMins > 0) totalDurationMins else calculatedMins

        val effectiveReportDate = if (isEditing) reportDate else startDate
        val effectiveReportTime = if (isEditing) reportTime else startTime

        val formattedStart = if (startDate != effectiveReportDate) "$startDate $startTime" else startTime
        val formattedEnd = if (endDate != effectiveReportDate) "$endDate $endTime" else endTime

        val formattedSpareParts = if (usedSparePartsList.isEmpty()) {
            "-"
        } else {
            usedSparePartsList.joinToString(", ") { entry ->
                val stockMatch = allSpareParts.find { it.name.equals(entry.name, ignoreCase = true) }
                val remainQty = if (stockMatch != null) {
                    if (isEditing) stockMatch.quantity.coerceAtLeast(0)
                    else (stockMatch.quantity - entry.quantityUsed).coerceAtLeast(0)
                } else {
                    0
                }
                val model = entry.modelNumber.ifBlank { stockMatch?.modelNumber?.trim().orEmpty() }
                if (model.isNotBlank() && model != "-") {
                    "${entry.name} [รุ่น/เบอร์/รหัส: $model] (ใช้ไป ${entry.quantityUsed} ${entry.unit} คงเหลือ $remainQty ${entry.unit})"
                } else {
                    "${entry.name} (ใช้ไป ${entry.quantityUsed} ${entry.unit} คงเหลือ $remainQty ${entry.unit})"
                }
            }
        }

        val reportToSave = TechnicianReport(
            reportId = GasSyncService.cleanText(reportId),
            reportDate = GasSyncService.cleanText(effectiveReportDate),
            reportTime = GasSyncService.cleanText(effectiveReportTime),
            jobType = GasSyncService.cleanText(jobType),
            operator = GasSyncService.cleanText(finalOperators.joinToString(", ")),
            machineName = GasSyncService.cleanText(mac),
            unit = GasSyncService.cleanText(un),
            status = GasSyncService.cleanText(st),
            problem = GasSyncService.cleanText(problem),
            rootCause = "-",
            actionTaken = GasSyncService.cleanText(actionTaken),
            startTime = GasSyncService.cleanText(formattedStart),
            endTime = GasSyncService.cleanText(formattedEnd),
            totalDurationMins = finalTotalMins,
            breakdownMins = breakdownMinsText.toIntOrNull() ?: 0,
            spareParts = GasSyncService.cleanText(formattedSpareParts),
            remarks = GasSyncService.cleanText(remarks).ifBlank { "-" },
            photosBeforeJson = beforeJson,
            photosAfterJson = afterJson,
            reportJpgUrl = existingReport?.reportJpgUrl ?: "",
            createdTimestamp = existingReport?.createdTimestamp ?: ""
        )

        isSubmitting = true
        viewModel.saveReport(
            report = reportToSave,
            usedSpareParts = usedSparePartsList.toList(),
            isNewReport = !isEditing,
            shareToLineContext = if (shareToLine) context else null,
            onComplete = { isSubmitting = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IndustrialSlate100)
    ) {
        // Form Fields (Scrollable - Top sticky bar removed as requested)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // Section 1: ข้อมูลทั่วไป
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
                        text = "1. ข้อมูลทั่วไป",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScgpBlue
                    )

                    // Job Type with modern badge styling
                    Column {
                        Text(text = "ประเภทงานซ่อม *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = IndustrialSlate600)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TckkConstants.JOB_TYPES.forEach { type ->
                                val isSelected = jobType == type
                                val typeColor = when (type) {
                                    "EM" -> ScgpRed
                                    "CM" -> ScgpBlue
                                    "PM" -> Color(0xFF7C3AED)
                                    else -> ScgpAmber
                                }
                                Surface(
                                    color = if (isSelected) typeColor else typeColor.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (isSelected) typeColor else typeColor.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { jobType = type }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = type,
                                            color = if (isSelected) Color.White else typeColor,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = when (type) {
                                                "EM" -> "ฉุกเฉิน"
                                                "CM" -> "ตามอาการ"
                                                "PM" -> "ตามแผน"
                                                else -> "ปรับปรุง"
                                            },
                                            color = if (isSelected) Color.White.copy(alpha = 0.9f) else IndustrialSlate600,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Multi-select Operators
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ผู้ปฏิบัติงาน * (แตะเลือกได้หลายคน)",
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
                                placeholder = { Text("ระบุชื่อผู้ปฏิบัติงานอื่นๆ (คั่นด้วย , เช่น สมชาย, สมศักดิ์)", fontSize = 11.sp) },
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
                                text = "รายชื่อที่เลือก: " + if (finalOperators.isNotEmpty()) finalOperators.joinToString(", ") else "ยังไม่ได้เลือก",
                                fontSize = 11.sp,
                                color = ScgpBlue,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Section 2: Machine & Unit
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
                        text = "2. ข้อมูลเครื่องจักร / อุปกรณ์",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScgpBlue
                    )

                    // Machine Dropdown
                    Column {
                        Text(text = "ชื่อเครื่องจักร *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = IndustrialSlate600)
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
                                    text = selectedMachine.ifBlank { "-- กดเลือกเครื่องจักร --" },
                                    fontSize = 13.sp,
                                    fontWeight = if (selectedMachine.isBlank()) FontWeight.Medium else FontWeight.Bold,
                                    color = if (selectedMachine.isBlank()) IndustrialSlate600 else IndustrialSlate900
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
                                            // Reset Unit so user selects the Unit manually
                                            selectedUnit = ""
                                            machineDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        if (selectedMachine == "อื่นๆ") {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = customMachineText,
                                onValueChange = { customMachineText = it },
                                placeholder = { Text("ระบุชื่อเครื่องจักรอื่นๆ...", fontSize = 12.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                singleLine = true
                            )
                        }
                    }

                    // Unit Dropdown
                    Column {
                        Text(text = "ตัวเลือก Unit *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = IndustrialSlate600)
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
                                    text = selectedUnit.ifBlank { "-- กดเลือก Unit --" },
                                    fontSize = 13.sp,
                                    fontWeight = if (selectedUnit.isBlank()) FontWeight.Medium else FontWeight.Bold,
                                    color = if (selectedUnit.isBlank()) IndustrialSlate600 else IndustrialSlate900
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

                        if (selectedUnit == "อื่นๆ") {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = customUnitText,
                                onValueChange = { customUnitText = it },
                                placeholder = { Text("ระบุชื่อ Unit อื่นๆ...", fontSize = 12.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                singleLine = true
                            )
                        }
                    }

                    // Status Dropdown (Selectable dropdown with "-- กดเลือกสถานะ --" placeholder and dropdown arrow)
                    Column {
                        Text(text = "สถานะ *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = IndustrialSlate600)
                        Spacer(modifier = Modifier.height(4.dp))
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .background(IndustrialSlate50, RoundedCornerShape(8.dp))
                                    .border(1.dp, IndustrialSlate200, RoundedCornerShape(8.dp))
                                    .clickable { statusDropdownExpanded = true }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = selectedStatus.ifBlank { "-- กดเลือกสถานะ --" },
                                    fontSize = 13.sp,
                                    fontWeight = if (selectedStatus.isBlank()) FontWeight.Medium else FontWeight.Bold,
                                    color = if (selectedStatus.isBlank()) IndustrialSlate600 else IndustrialSlate900
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = IndustrialSlate600
                                )
                            }

                            DropdownMenu(
                                expanded = statusDropdownExpanded,
                                onDismissRequest = { statusDropdownExpanded = false }
                            ) {
                                TckkConstants.STATUS_LIST.forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text(s, fontWeight = if (s == selectedStatus) FontWeight.Bold else FontWeight.Normal) },
                                        onClick = {
                                            selectedStatus = s
                                            statusDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        if (selectedStatus == "อื่นๆ") {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = customStatusText,
                                onValueChange = { customStatusText = it },
                                placeholder = { Text("ระบุสถานะอื่นๆ...", fontSize = 12.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                singleLine = true
                            )
                        }
                    }
                }
            }

            // Section 3: Problem/Root Cause Combined & Action Taken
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
                        text = "3. รายละเอียดปัญหาและการแก้ไข",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScgpBlue
                    )

                    Column {
                        Text(
                            text = "อาการเสีย/สาเหตุของปัญหา *",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IndustrialSlate600
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = problem,
                            onValueChange = { problem = it },
                            placeholder = { Text("ระบุอาการเสีย และสาเหตุของปัญหาที่ตรวจพบ...", fontSize = 12.sp, color = IndustrialSlate600) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("problem_input"),
                            shape = RoundedCornerShape(10.dp),
                            minLines = 3,
                            maxLines = 5
                        )
                    }

                    Column {
                        Text(
                            text = "วิธีการแก้ไขและผลการปฏิบัติงาน *",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IndustrialSlate600
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = actionTaken,
                            onValueChange = { actionTaken = it },
                            placeholder = { Text("ระบุวิธีการแก้ไขและผลการปฏิบัติงาน...", fontSize = 12.sp, color = IndustrialSlate600) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("action_taken_input"),
                            shape = RoundedCornerShape(10.dp),
                            minLines = 3,
                            maxLines = 5
                        )
                    }
                }
            }

            // Section 4: Time & Spare Parts (Aligned columns & labels)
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
                        text = "4. เวลาซ่อม และอะไหล่ที่ใช้",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScgpBlue
                    )

                    // Modern Date & Time Selectors for Start Repair and End Repair
                    ModernDateTimeSelector(
                        label = "วันและเวลาเริ่มซ่อม *",
                        dateString = startDate,
                        onDateSelected = {
                            startDate = it
                            totalDurationMins = calculateDurationWithDates(it, startTime, endDate, endTime)
                        },
                        timeString = startTime,
                        onTimeSelected = {
                            startTime = it
                            totalDurationMins = calculateDurationWithDates(startDate, it, endDate, endTime)
                        },
                        accentColor = ScgpBlue
                    )

                    ModernDateTimeSelector(
                        label = "วันและเวลาเสร็จสิ้น *",
                        dateString = endDate,
                        onDateSelected = {
                            endDate = it
                            totalDurationMins = calculateDurationWithDates(startDate, startTime, it, endTime)
                        },
                        timeString = endTime,
                        onTimeSelected = {
                            endTime = it
                            totalDurationMins = calculateDurationWithDates(startDate, startTime, endDate, it)
                        },
                        accentColor = ScgpEmerald
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "เวลาเครื่องหยุดรวม (นาที)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = IndustrialSlate600,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = totalDurationMins.toString(),
                                onValueChange = { totalDurationMins = it.toIntOrNull() ?: 0 },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "เวลา Breakdown (นาที)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = IndustrialSlate600,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = breakdownMinsText,
                                onValueChange = { breakdownMinsText = it },
                                placeholder = { Text("ค่าเริ่มต้น 0", fontSize = 12.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }

                    // 4.1 Separated Spare Parts Used (with Stock Search, QR Code Scan, Separate Remaining Stock Box, Quantity Input, Auto-Deduct & Auto-Add)
                    Surface(
                        color = IndustrialSlate50,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, IndustrialSlate200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "รายการอะไหล่ที่ใช้",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ScgpBlue
                                )

                                // QR Code Scan Button for searching spare parts by QR Code
                                Surface(
                                    color = Color(0xFFEFF6FF),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                                    modifier = Modifier
                                        .clickable { showSparePartQrScanner = true }
                                        .testTag("scan_spare_part_qr_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.QrCodeScanner,
                                            contentDescription = "สแกน QR อะไหล่",
                                            tint = ScgpBlue,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "สแกน QR ค้นหาอะไหล่",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = ScgpBlue
                                        )
                                    }
                                }
                            }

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

                            // Row 1: Search bar for Spare Part Name (Removed "หรือสแกน QR Code" and inline QR icon)
                            OutlinedTextField(
                                value = partSearchInput,
                                onValueChange = { input ->
                                    partSearchInput = input
                                    val match = allSpareParts.find { it.name.equals(input.trim(), ignoreCase = true) }
                                    if (match != null) {
                                        partUnitInput = match.unit
                                    }
                                },
                                label = { Text("พิมพ์ค้นหา/ระบุชื่ออะไหล่", fontSize = 12.sp, color = IndustrialSlate700) },
                                placeholder = { Text("เช่น การ์ด PLC, Reed SW, รุ่น/เบอร์...", fontSize = 12.sp, color = IndustrialSlate600) },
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
                                    .testTag("report_spare_part_search_input")
                            )

                            // Matching Spare Parts from Stock — ONLY shown when user types search query OR scans QR Code!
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
                                if (currentMatchedStockPart == null && matchingStockParts.isEmpty()) {
                                    Surface(
                                        color = Color(0xFFFEF3C7),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "✨ '${partSearchInput.trim()}' ยังไม่มีในสต๊อก: เมื่อกดเพิ่ม/บันทึก ระบบจะเพิ่มเข้ารายการสต๊อกอะไหล่และสร้าง QR Code ให้อัตโนมัติ",
                                                fontSize = 11.sp,
                                                color = Color(0xFF92400E),
                                                fontWeight = FontWeight.SemiBold
                                            )

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedTextField(
                                                    value = partQtyInput,
                                                    onValueChange = { partQtyInput = it.filter { ch -> ch.isDigit() } },
                                                    label = { Text("จำนวนที่ใช้", fontSize = 12.sp, color = IndustrialSlate700) },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("report_spare_part_qty_input")
                                                )

                                                Button(
                                                    onClick = { addCurrentTypedSparePart() },
                                                    colors = ButtonDefaults.buttonColors(containerColor = ScgpBlue),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .height(54.dp)
                                                        .padding(top = 6.dp)
                                                        .testTag("add_used_spare_part_button")
                                                ) {
                                                    Icon(Icons.Default.Add, contentDescription = "เพิ่มอะไหล่", modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("เพิ่มรายการ", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }

                                if (matchingStockParts.isNotEmpty()) {
                                    Text(
                                        text = "ผลการค้นหาอะไหล่ในสต๊อก (ระบุจำนวนที่ใช้และกดเพิ่มรายการ):",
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
                                                    else -> Color.White
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(
                                                    if (isSelectedMatch) 1.5.dp else 1.dp,
                                                    when {
                                                        isSelectedMatch -> ScgpBlue
                                                        isLow -> Color(0xFFFDA4AF)
                                                        else -> Color(0xFFBFDBFE)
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
                                                                    .size(40.dp)
                                                                    .clip(RoundedCornerShape(6.dp))
                                                                    .border(1.dp, IndustrialSlate200, RoundedCornerShape(6.dp))
                                                            )
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                        }

                                                        // Left Box: Part Name + Model Number
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = "${stockPart.id} • ${stockPart.name}",
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (isLow) Color(0xFF881337) else IndustrialSlate900
                                                            )
                                                            Text(
                                                                text = "ยี่ห้อ/รุ่น/เบอร์: ${stockPart.modelNumber.ifBlank { "-" }}",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = IndustrialSlate600
                                                            )
                                                        }

                                                        Spacer(modifier = Modifier.width(8.dp))

                                                        // Right Separate Box ("(เหลือ ... ตัว) ให้เป็นช่องแยกต่างหาก")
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

                                                    // จำนวนที่ใช้ and + เพิ่มรายการ directly inside this spare part card
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        OutlinedTextField(
                                                            value = currentCardQty,
                                                            onValueChange = { newVal ->
                                                                val digits = newVal.filter { ch -> ch.isDigit() }
                                                                perPartQtyInputs[stockPart.id] = digits
                                                                partQtyInput = digits.ifEmpty { "1" }
                                                            },
                                                            label = { Text("จำนวนที่ใช้", fontSize = 12.sp, color = IndustrialSlate700) },
                                                            singleLine = true,
                                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                            shape = RoundedCornerShape(10.dp),
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .testTag(if (idx == 0) "report_spare_part_qty_input" else "report_spare_part_qty_input_${stockPart.id}")
                                                        )

                                                        Button(
                                                            onClick = {
                                                                addSpecificStockSparePart(stockPart, currentCardQty)
                                                            },
                                                            colors = ButtonDefaults.buttonColors(containerColor = ScgpBlue),
                                                            shape = RoundedCornerShape(10.dp),
                                                            modifier = Modifier
                                                                .height(54.dp)
                                                                .padding(top = 6.dp)
                                                                .testTag(if (idx == 0) "add_used_spare_part_button" else "add_used_spare_part_button_${stockPart.id}")
                                                        ) {
                                                            Icon(Icons.Default.Add, contentDescription = "เพิ่มอะไหล่", modifier = Modifier.size(18.dp))
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text("เพิ่มรายการ", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // List of Added Used Spare Parts for this Report
                            if (usedSparePartsList.isNotEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "รายการอะไหล่ที่เลือกใช้ในใบงานนี้ (${usedSparePartsList.size} รายการ):",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = IndustrialSlate800
                                    )
                                    usedSparePartsList.forEachIndexed { index, item ->
                                        val stockMatch = allSpareParts.find {
                                            it.name.equals(item.name, ignoreCase = true)
                                        }
                                        val remainQty = if (stockMatch != null) {
                                            if (isEditing) stockMatch.quantity.coerceAtLeast(0)
                                            else (stockMatch.quantity - item.quantityUsed).coerceAtLeast(0)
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
                                                    .padding(horizontal = 10.dp, vertical = 7.dp),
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
                                                        text = "ใช้ไป ${item.quantityUsed} ${item.unit}",
                                                        fontSize = 11.sp,
                                                        color = ScgpBlue,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }

                                                // Separate Remaining Badge + Delete Button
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
                                                        onClick = { usedSparePartsList.removeAt(index) },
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

                    // 4.2 Separated Remarks Field
                    Column {
                        Text(
                            text = "หมายเหตุ",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IndustrialSlate600
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = remarks,
                            onValueChange = { remarks = it },
                            placeholder = { Text("พิมพ์หมายเหตุเพิ่มเติม...", fontSize = 12.sp, color = IndustrialSlate600) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("remarks_input"),
                            shape = RoundedCornerShape(10.dp),
                            minLines = 2,
                            maxLines = 4
                        )
                    }
                }
            }

            // Section 5: Photos (Before & After, up to 10 photos each)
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
                        text = "5. ภาพถ่ายประกอบงาน (สูงสุด 10 ภาพ/หมวด)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScgpBlue
                    )

                    // Before Photos
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ภาพก่อนซ่อม (${beforePhotos.size}/10)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = IndustrialSlate800
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    color = Color(0xFFEFF6FF),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                                    modifier = Modifier.clickable { launchCameraForTarget("BEFORE") }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.AddAPhoto, contentDescription = null, tint = ScgpBlue, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("ถ่ายภาพ", fontSize = 11.sp, color = ScgpBlue, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Surface(
                                    color = Color(0xFFEFF6FF),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                                    modifier = Modifier.clickable { pickBeforeLauncher.launch("image/*") }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = ScgpBlue, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("คลังรูป", fontSize = 11.sp, color = ScgpBlue, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            maxItemsInEachRow = 5
                        ) {
                            beforePhotos.forEachIndexed { idx, path ->
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(1.dp, IndustrialSlate200, RoundedCornerShape(6.dp))
                                ) {
                                    AsyncImage(
                                        model = if (path.startsWith("http")) GasSyncService.formatDriveImageUrl(path) else File(path),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    IconButton(
                                        onClick = { beforePhotos.removeAt(idx) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(18.dp)
                                            .background(ScgpRed, CircleShape)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "ลบรูป", tint = Color.White, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                        }
                    }

                    // After Photos
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ภาพหลังซ่อม (${afterPhotos.size}/10)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = IndustrialSlate800
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    color = Color(0xFFECFDF5),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                                    modifier = Modifier.clickable { launchCameraForTarget("AFTER") }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.AddAPhoto, contentDescription = null, tint = ScgpEmerald, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("ถ่ายภาพ", fontSize = 11.sp, color = ScgpEmerald, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Surface(
                                    color = Color(0xFFECFDF5),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                                    modifier = Modifier.clickable { pickAfterLauncher.launch("image/*") }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = ScgpEmerald, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("คลังรูป", fontSize = 11.sp, color = ScgpEmerald, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            maxItemsInEachRow = 5
                        ) {
                            afterPhotos.forEachIndexed { idx, path ->
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(1.dp, IndustrialSlate200, RoundedCornerShape(6.dp))
                                ) {
                                    AsyncImage(
                                        model = if (path.startsWith("http")) GasSyncService.formatDriveImageUrl(path) else File(path),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    IconButton(
                                        onClick = { afterPhotos.removeAt(idx) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(18.dp)
                                            .background(ScgpRed, CircleShape)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "ลบรูป", tint = Color.White, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val isBusy = isSubmitting || isSyncing

            // Big Save Button (Distinct SCGP Royal Blue color, disabled while saving to prevent duplicate rows)
            Button(
                onClick = { onSave(shareToLine = false) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ScgpBlue,
                    disabledContainerColor = ScgpBlue.copy(alpha = 0.55f)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_report_button")
            ) {
                Text(
                    text = if (isBusy) "⏳ กำลังบันทึกและซิงค์ข้อมูล..." else "💾 บันทึกใบรายงาน",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color.White
                )
            }

            // Save & Share to LINE Button (Distinct LINE Green color, disabled while saving)
            Button(
                onClick = { onSave(shareToLine = true) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LineGreen,
                    disabledContainerColor = LineGreen.copy(alpha = 0.55f)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_and_share_line_button")
            ) {
                Text(
                    text = if (isBusy) "⏳ กำลังบันทึกและซิงค์ข้อมูล..." else "💬 บันทึกและส่งเข้า LINE",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

private fun parsePhotoList(json: String): List<String> {
    val list = mutableListOf<String>()
    try {
        if (json.isNotBlank()) {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                list.add(array.getString(i))
            }
        }
    } catch (_: Exception) {}
    return list
}
