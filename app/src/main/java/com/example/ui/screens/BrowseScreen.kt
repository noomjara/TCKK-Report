package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TckkConstants
import com.example.data.model.TechnicianReport
import com.example.ui.theme.ElectricBlueBrush
import com.example.ui.theme.IndustrialSlate100
import com.example.ui.theme.IndustrialSlate200
import com.example.ui.theme.IndustrialSlate50
import com.example.ui.theme.IndustrialSlate600
import com.example.ui.theme.IndustrialSlate700
import com.example.ui.theme.IndustrialSlate800
import com.example.ui.theme.IndustrialSlate900
import com.example.ui.theme.OrangeFlame
import com.example.ui.theme.ScgpAmber
import com.example.ui.theme.ScgpBlue
import com.example.ui.theme.ScgpBlueDark
import com.example.ui.theme.ScgpEmerald
import com.example.ui.theme.ScgpRed
import com.example.ui.viewmodel.ReportViewModel
import java.util.Calendar

@Composable
fun BrowseScreen(
    viewModel: ReportViewModel,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reports by viewModel.filteredReports.collectAsState()
    val allReports by viewModel.rawReports.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val dateFilter by viewModel.dateFilter.collectAsState()
    val operatorFilter by viewModel.operatorFilter.collectAsState()
    val machineFilter by viewModel.machineFilter.collectAsState()
    val statusFilter by viewModel.statusFilter.collectAsState()
    val sortDesc by viewModel.sortDesc.collectAsState()

    var operatorDropdownExpanded by remember { mutableStateOf(false) }
    var machineDropdownExpanded by remember { mutableStateOf(false) }

    val hasActiveFilters = searchQuery.isNotBlank() || dateFilter.isNotBlank() || operatorFilter.isNotBlank() || machineFilter.isNotBlank() || statusFilter != "ทั้งหมด"

    Box(modifier = modifier.fillMaxSize().background(IndustrialSlate100)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 88.dp)
        ) {
            // Search & Filter Bar (Scrolls up smoothly when swiping up)
            item(key = "search_and_filter_bar") {
                Surface(
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Top Row: Search box + Sort Toggle Button (ใหม่ไปเก่า / เก่าไปใหม่) at the top right
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { viewModel.setSearchQuery(it) },
                                placeholder = {
                                    Text(
                                        text = "ค้นหารหัสใบงาน, อาการเสีย, ช่าง, อะไหล่",
                                        fontSize = 13.sp,
                                        lineHeight = 20.sp,
                                        color = IndustrialSlate600,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "ค้นหา",
                                        tint = ScgpBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    fontSize = 14.sp,
                                    lineHeight = 22.sp,
                                    color = IndustrialSlate900,
                                    fontWeight = FontWeight.Medium
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("search_input"),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ScgpBlue,
                                    unfocusedBorderColor = IndustrialSlate200,
                                    focusedContainerColor = Color(0xFFF8FAFC),
                                    unfocusedContainerColor = Color(0xFFF8FAFC)
                                ),
                                singleLine = true,
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                            Icon(
                                                imageVector = Icons.Default.Clear,
                                                contentDescription = "ล้างข้อความ",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            )

                            Surface(
                                color = Color(0xFFF8FAFC),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, IndustrialSlate200),
                                modifier = Modifier
                                    .height(54.dp)
                                    .clickable { viewModel.toggleSort() }
                                    .testTag("sort_toggle_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SwapVert,
                                        contentDescription = "เรียงลำดับ",
                                        tint = ScgpBlue,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = if (sortDesc) "ใหม่ไปเก่า" else "เก่าไปใหม่",
                                        color = IndustrialSlate800,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Quick Dropdown Filters (Date, Operator, Machine)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Date Filter Pill
                            FilterDropdownChip(
                                label = if (dateFilter.isNotBlank()) dateFilter else "วันที่",
                                icon = Icons.Default.CalendarMonth,
                                isSelected = dateFilter.isNotBlank(),
                                onClick = {
                                    val cal = Calendar.getInstance()
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d ->
                                            viewModel.setDateFilter(String.format("%04d-%02d-%02d", y, m + 1, d))
                                        },
                                        cal.get(Calendar.YEAR),
                                        cal.get(Calendar.MONTH),
                                        cal.get(Calendar.DAY_OF_MONTH)
                                    ).show()
                                },
                                onClear = if (dateFilter.isNotBlank()) { { viewModel.setDateFilter("") } } else null,
                                modifier = Modifier.weight(1f)
                            )

                            // Operator Filter Pill
                            Box(modifier = Modifier.weight(1f)) {
                                FilterDropdownChip(
                                    label = if (operatorFilter.isNotBlank()) operatorFilter else "ช่างซ่อม",
                                    icon = Icons.Default.Engineering,
                                    isSelected = operatorFilter.isNotBlank(),
                                    onClick = { operatorDropdownExpanded = true },
                                    onClear = if (operatorFilter.isNotBlank()) { { viewModel.setOperatorFilter("") } } else null
                                )
                                DropdownMenu(
                                    expanded = operatorDropdownExpanded,
                                    onDismissRequest = { operatorDropdownExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("ช่างทั้งหมด", fontWeight = FontWeight.Bold) },
                                        onClick = {
                                            viewModel.setOperatorFilter("")
                                            operatorDropdownExpanded = false
                                        }
                                    )
                                    TckkConstants.OPERATORS.filter { it != "อื่นๆ" }.forEach { op ->
                                        DropdownMenuItem(
                                            text = { Text(op) },
                                            onClick = {
                                                viewModel.setOperatorFilter(op)
                                                operatorDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Machine Filter Pill
                            Box(modifier = Modifier.weight(1f)) {
                                FilterDropdownChip(
                                    label = if (machineFilter.isNotBlank()) machineFilter else "เครื่องจักร",
                                    icon = Icons.Default.PrecisionManufacturing,
                                    isSelected = machineFilter.isNotBlank(),
                                    onClick = { machineDropdownExpanded = true },
                                    onClear = if (machineFilter.isNotBlank()) { { viewModel.setMachineFilter("") } } else null
                                )
                                DropdownMenu(
                                    expanded = machineDropdownExpanded,
                                    onDismissRequest = { machineDropdownExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("เครื่องจักรทั้งหมด", fontWeight = FontWeight.Bold) },
                                        onClick = {
                                            viewModel.setMachineFilter("")
                                            machineDropdownExpanded = false
                                        }
                                    )
                                    TckkConstants.MACHINE_UNITS.keys.filter { it != "อื่นๆ" }.forEach { mac ->
                                        DropdownMenuItem(
                                            text = { Text(mac) },
                                            onClick = {
                                                viewModel.setMachineFilter(mac)
                                                machineDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Modern Horizontal Animated Status Filter Bar
                        val statusList = listOf("ทั้งหมด") + TckkConstants.STATUS_LIST.filter { it != "อื่นๆ" }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            statusList.forEach { st ->
                                val isSelected = statusFilter == st
                                val chipBg by animateColorAsState(
                                    targetValue = if (isSelected) ScgpBlue else Color(0xFFF1F5F9),
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "chip_bg"
                                )
                                val chipTextColor by animateColorAsState(
                                    targetValue = if (isSelected) Color.White else IndustrialSlate700,
                                    label = "chip_text"
                                )

                                Surface(
                                    color = chipBg,
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) ScgpBlue else IndustrialSlate200
                                    ),
                                    modifier = Modifier
                                        .clickable { viewModel.setStatusFilter(st) }
                                        .testTag("status_filter_$st")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Text(
                                            text = st,
                                            color = chipTextColor,
                                            fontSize = 12.sp,
                                            lineHeight = 18.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Results count label (+ Clear Filters button when active)
            item(key = "results_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "รายการใบงานซ่อมบำรุง (${reports.size} รายการ)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = IndustrialSlate700
                        )
                        if (hasActiveFilters) {
                            Text(
                                text = "กรองจากทั้งหมด ${allReports.size} รายการ",
                                fontSize = 11.sp,
                                color = ScgpBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (hasActiveFilters) {
                        Surface(
                            color = Color(0xFFFEE2E2),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFFFECACA)),
                            modifier = Modifier.clickable { viewModel.clearAllFilters() }
                        ) {
                            Text(
                                text = "ล้างตัวกรอง",
                                color = ScgpRed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Work Orders List
            if (reports.isEmpty()) {
                item(key = "empty_state") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "📋 ไม่พบข้อมูลใบงาน",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = IndustrialSlate800
                            )
                            Text(
                                text = "ไม่มีใบงานที่ตรงกับเงื่อนไขการค้นหา/ตัวกรอง",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                        }
                    }
                }
            } else {
                items(reports, key = { it.reportId }) { report ->
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)) {
                        ModernReportListItem(
                            report = report,
                            onClick = { viewModel.openDetail(report.reportId) }
                        )
                    }
                }
            }
        }

        // Modern Floating Action Button with gradient and shadow
        FloatingActionButton(
            onClick = { viewModel.openCreate() },
            containerColor = Color.Transparent,
            elevation = androidx.compose.material3.FloatingActionButtonDefaults.elevation(8.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 20.dp)
                .testTag("fab_create_report")
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(
                        Brush.linearGradient(listOf(Color(0xFFE63946), Color(0xFFF77F00))),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "สร้างใบงานใหม่",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun FilterDropdownChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    onClear: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isSelected) Color(0xFFEFF6FF) else Color(0xFFF8FAFC),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (isSelected) ScgpBlue else IndustrialSlate200),
        modifier = modifier
            .height(40.dp)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) ScgpBlue else IndustrialSlate600,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = label,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isSelected) ScgpBlue else IndustrialSlate800,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isSelected && onClear != null) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = "ล้าง",
                    tint = ScgpBlue,
                    modifier = Modifier
                        .size(14.dp)
                        .clickable { onClear() }
                )
            }
        }
    }
}

@Composable
fun ModernReportListItem(
    report: TechnicianReport,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Edge indicator color based on status and job type
    val edgeColor = when (report.jobType) {
        "EM" -> ScgpRed
        "CM" -> ScgpBlue
        "PM" -> Color(0xFF8B5CF6)
        else -> ScgpAmber
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("report_item_${report.reportId}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, IndustrialSlate200)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // Colored Vertical Accent Bar
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(edgeColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Header Row: Job Type Tag + Machine/Unit + Status Chip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = when (report.jobType) {
                                "EM" -> Color(0xFFFEE2E2)
                                "CM" -> Color(0xFFDBEAFE)
                                "PM" -> Color(0xFFEDE9FE)
                                else -> Color(0xFFFEF3C7)
                            },
                            shape = RoundedCornerShape(5.dp)
                        ) {
                            Text(
                                text = report.jobType,
                                color = edgeColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        Text(
                            text = "${report.machineName} • ${report.unit}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = IndustrialSlate900,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Status Badge
                    val (statusBg, statusTextColor) = when (report.status) {
                        "ซ่อมเสร็จสมบูรณ์" -> Color(0xFFD1FAE5) to Color(0xFF047857)
                        "รออะไหล่" -> Color(0xFFFEF3C7) to Color(0xFFB45309)
                        "ซ่อมชั่วคราว" -> Color(0xFFFFEDD5) to Color(0xFFC2410C)
                        else -> Color(0xFFDBEAFE) to Color(0xFF1D4ED8)
                    }

                    Surface(
                        color = statusBg,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = report.status,
                            color = statusTextColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Problem Snippet with subtle background
                Surface(
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = report.problem,
                        fontSize = 12.sp,
                        color = IndustrialSlate800,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        lineHeight = 16.sp
                    )
                }

                // Bottom Meta: Date, Operator, Downtime
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "📅 ${report.reportDate}",
                            fontSize = 11.sp,
                            color = IndustrialSlate600
                        )
                        Text(
                            text = "👤 ${report.operator}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = IndustrialSlate700,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Downtime highlight
                    Surface(
                        color = if (report.breakdownMins > 0) Color(0xFFFEF2F2) else Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = null,
                                tint = if (report.breakdownMins > 0) ScgpRed else IndustrialSlate600,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "${report.breakdownMins} น.",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (report.breakdownMins > 0) ScgpRed else IndustrialSlate600
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(end = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = IndustrialSlate600,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
