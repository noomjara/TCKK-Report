package com.example.ui.screens

import android.app.DatePickerDialog
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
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
import com.example.data.model.TckkConstants
import com.example.data.model.TechnicianReport
import com.example.ui.components.ModernDateTimeSelector
import com.example.ui.theme.IndustrialSlate100
import com.example.ui.theme.IndustrialSlate200
import com.example.ui.theme.IndustrialSlate50
import com.example.ui.theme.IndustrialSlate600
import com.example.ui.theme.IndustrialSlate700
import com.example.ui.theme.IndustrialSlate800
import com.example.ui.theme.IndustrialSlate900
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
            } else {
                add("Jara")
            }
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

    // Machine & Unit
    var selectedMachine by remember { mutableStateOf(existingReport?.machineName ?: "4FG115") }
    var customMachineText by remember { mutableStateOf("") }
    var machineDropdownExpanded by remember { mutableStateOf(false) }

    var selectedUnit by remember {
        mutableStateOf(existingReport?.unit ?: (TckkConstants.MACHINE_UNITS["4FG115"]?.firstOrNull() ?: "FEED"))
    }
    var customUnitText by remember { mutableStateOf("") }
    var unitDropdownExpanded by remember { mutableStateOf(false) }

    // Status
    var selectedStatus by remember { mutableStateOf(existingReport?.status ?: "ซ่อมเสร็จสมบูรณ์") }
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
    var spareParts by remember { mutableStateOf(existingReport?.spareParts ?: "") }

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

    // Final operators list
    val finalOperators: List<String> = remember(selectedOperators.toList(), isOtherOperatorSelected, customOperatorText) {
        val list = selectedOperators.filter { it != "อื่นๆ" }.toMutableList()
        if (isOtherOperatorSelected && customOperatorText.isNotBlank()) {
            val customs = customOperatorText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            list.addAll(customs)
        }
        list
    }

    fun onSave() {
        if (finalOperators.isEmpty()) {
            viewModel.showSnackbar("กรุณาเลือกผู้ปฏิบัติงานอย่างน้อย 1 คน")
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

        val mac = if (selectedMachine == "อื่นๆ") customMachineText.ifBlank { "อื่นๆ" } else selectedMachine
        val un = if (selectedUnit == "อื่นๆ") customUnitText.ifBlank { "อื่นๆ" } else selectedUnit
        val st = if (selectedStatus == "อื่นๆ") customStatusText.ifBlank { "อื่นๆ" } else selectedStatus

        val beforeJson = JSONArray(beforePhotos).toString()
        val afterJson = JSONArray(afterPhotos).toString()

        val calculatedMins = calculateDurationWithDates(startDate, startTime, endDate, endTime)
        val finalTotalMins = if (totalDurationMins > 0) totalDurationMins else calculatedMins

        val formattedStart = if (startDate != reportDate) "$startDate $startTime" else startTime
        val formattedEnd = if (endDate != reportDate) "$endDate $endTime" else endTime

        val reportToSave = TechnicianReport(
            reportId = reportId,
            reportDate = reportDate,
            reportTime = reportTime,
            jobType = jobType,
            operator = finalOperators.joinToString(", "),
            machineName = mac,
            unit = un,
            status = st,
            problem = problem.trim(),
            rootCause = "-",
            actionTaken = actionTaken.trim(),
            startTime = formattedStart,
            endTime = formattedEnd,
            totalDurationMins = finalTotalMins,
            breakdownMins = breakdownMinsText.toIntOrNull() ?: 0,
            spareParts = spareParts.ifBlank { "-" },
            photosBeforeJson = beforeJson,
            photosAfterJson = afterJson
        )

        viewModel.saveReport(reportToSave)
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

                    // Modern Date & Time Selector for Report Date/Time
                    ModernDateTimeSelector(
                        label = "วันและเวลาแจ้งซ่อม *",
                        dateString = reportDate,
                        onDateSelected = {
                            if (startDate == reportDate) startDate = it
                            if (endDate == reportDate) endDate = it
                            reportDate = it
                        },
                        timeString = reportTime,
                        onTimeSelected = { reportTime = it },
                        accentColor = ScgpBlue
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
                        text = "2. ข้อมูลเครื่องจักร / อุปกรณ์ (Machine / Asset)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScgpBlue
                    )

                    // Machine Dropdown
                    Column {
                        Text(text = "ชื่อเครื่องจักร *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = IndustrialSlate600)
                        Spacer(modifier = Modifier.height(4.dp))
                        Box {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .background(IndustrialSlate50, RoundedCornerShape(8.dp))
                                    .border(1.dp, IndustrialSlate200, RoundedCornerShape(8.dp))
                                    .clickable { machineDropdownExpanded = true }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = selectedMachine,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IndustrialSlate900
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
                                            val availableUnits = TckkConstants.MACHINE_UNITS[m] ?: listOf("อื่นๆ")
                                            selectedUnit = availableUnits.firstOrNull() ?: "อื่นๆ"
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
                        val currentUnits = TckkConstants.MACHINE_UNITS[selectedMachine] ?: listOf("อื่นๆ")
                        Box {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .background(IndustrialSlate50, RoundedCornerShape(8.dp))
                                    .border(1.dp, IndustrialSlate200, RoundedCornerShape(8.dp))
                                    .clickable { unitDropdownExpanded = true }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = selectedUnit,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IndustrialSlate900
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

                    // Status Dropdown
                    Column {
                        Text(text = "สถานะ (Status) *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = IndustrialSlate600)
                        Spacer(modifier = Modifier.height(4.dp))
                        Box {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .background(IndustrialSlate50, RoundedCornerShape(8.dp))
                                    .border(1.dp, IndustrialSlate200, RoundedCornerShape(8.dp))
                                    .clickable { statusDropdownExpanded = true }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = selectedStatus,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IndustrialSlate900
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
                            placeholder = { Text("ระบุอาการเสีย และสาเหตุของปัญหาที่ตรวจพบ...", fontSize = 12.sp) },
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
                            placeholder = { Text("ระบุวิธีการแก้ไขและผลการปฏิบัติงาน...", fontSize = 12.sp) },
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

                    Column {
                        Text(
                            text = "รายการอะไหล่ที่ใช้/หมายเหตุ",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IndustrialSlate600
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = spareParts,
                            onValueChange = { spareParts = it },
                            placeholder = { Text("พิมพ์รายการอะไหล่ที่ใช้ หรือหมายเหตุ...", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth(),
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
                                    modifier = Modifier.clickable { takeBeforeLauncher.launch(null) }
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
                                        model = File(path),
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
                                    modifier = Modifier.clickable { takeAfterLauncher.launch(null) }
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
                                        model = File(path),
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

            // Big Save Button
            Button(
                onClick = { onSave() },
                colors = ButtonDefaults.buttonColors(containerColor = ScgpEmerald),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_report_button")
            ) {
                Text(
                    text = "💾 บันทึกใบรายงาน (พร้อมเซฟไฟล์ .JPG ลงเครื่อง)",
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
