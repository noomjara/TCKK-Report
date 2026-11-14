package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TckkConstants
import com.example.ui.theme.ElectricBlueBrush
import com.example.ui.theme.EmeraldGlowBrush
import com.example.ui.theme.IndustrialSlate100
import com.example.ui.theme.IndustrialSlate200
import com.example.ui.theme.IndustrialSlate600
import com.example.ui.theme.IndustrialSlate700
import com.example.ui.theme.IndustrialSlate800
import com.example.ui.theme.IndustrialSlate900
import com.example.ui.theme.OrangeFlame
import com.example.ui.theme.ScgpAmber
import com.example.ui.theme.ScgpBlue
import com.example.ui.theme.ScgpEmerald
import com.example.ui.theme.ScgpRed
import com.example.ui.viewmodel.ReportViewModel

@Composable
fun AnalyticsScreen(
    viewModel: ReportViewModel,
    modifier: Modifier = Modifier
) {
    val reports by viewModel.rawReports.collectAsState()

    val totalCount = reports.size
    val completedCount = reports.count { it.status == "ซ่อมเสร็จสมบูรณ์" }
    val successRate = if (totalCount > 0) (completedCount * 100) / totalCount else 0
    val totalBreakdownMins = reports.sumOf { it.breakdownMins }

    // Animated numbers
    var startAnimation by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        startAnimation = true
    }

    val animatedTotal by animateIntAsState(
        targetValue = if (startAnimation) totalCount else 0,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "anim_total"
    )

    val animatedRate by animateIntAsState(
        targetValue = if (startAnimation) successRate else 0,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "anim_rate"
    )

    // Downtime by machine
    val downtimeByMachine = reports
        .groupBy { it.machineName }
        .mapValues { entry -> entry.value.sumOf { it.breakdownMins } }
        .toList()
        .sortedByDescending { it.second }
        .take(5)

    // Reports by each individual technician/operator
    data class OperatorStat(
        val name: String,
        val totalJobs: Int,
        val completedJobs: Int,
        val pendingJobs: Int,
        val totalDurationMins: Int
    )

    val operatorStats = remember(reports) {
        val allNames = linkedSetOf<String>()
        TckkConstants.OPERATORS.filter { it != "อื่นๆ" }.forEach { allNames.add(it) }
        reports.forEach { r ->
            r.operator.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != "อื่นๆ" }
                .forEach { allNames.add(it) }
        }

        allNames.map { opName ->
            val matchingReports = reports.filter { r ->
                r.operator.split(",").map { it.trim() }.contains(opName)
            }
            val done = matchingReports.count { it.status == "ซ่อมเสร็จสมบูรณ์" }
            val total = matchingReports.size
            OperatorStat(
                name = opName,
                totalJobs = total,
                completedJobs = done,
                pendingJobs = total - done,
                totalDurationMins = matchingReports.sumOf { it.totalDurationMins }
            )
        }.sortedWith(compareByDescending<OperatorStat> { it.totalJobs }.thenBy { it.name })
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IndustrialSlate100)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Title Banner
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, IndustrialSlate200),
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(ElectricBlueBrush, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Assessment,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column {
                    Text(
                        text = "สรุปสถิติงานซ่อมบำรุง (Analytics KPI)",
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        color = IndustrialSlate900
                    )
                    Text(
                        text = "ข้อมูลประสิทธิภาพ รายบุคคล และเวลาเครื่องหยุดบำรุงรักษา",
                        fontSize = 11.sp,
                        color = IndustrialSlate600
                    )
                }
            }
        }

        // Top 3 KPI Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Total Reports Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, IndustrialSlate200),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Assessment, contentDescription = null, tint = ScgpBlue, modifier = Modifier.size(15.dp))
                        Text(
                            text = "ใบงานทั้งหมด",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = IndustrialSlate600,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "$animatedTotal",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        color = ScgpBlue
                    )
                    Text(
                        text = "ฉบับ",
                        fontSize = 11.sp,
                        color = IndustrialSlate600
                    )
                }
            }

            // Success Rate Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, IndustrialSlate200),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ScgpEmerald, modifier = Modifier.size(15.dp))
                        Text(
                            text = "อัตราสำเร็จ",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = IndustrialSlate600,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "$animatedRate%",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        color = ScgpEmerald
                    )
                    Text(
                        text = "$completedCount จาก $totalCount งาน",
                        fontSize = 10.sp,
                        color = IndustrialSlate600,
                        maxLines = 1
                    )
                }
            }

            // Total Downtime Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, IndustrialSlate200),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Timer, contentDescription = null, tint = ScgpRed, modifier = Modifier.size(15.dp))
                        Text(
                            text = "Downtime รวม",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = IndustrialSlate600,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "$totalBreakdownMins",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        color = ScgpRed
                    )
                    Text(
                        text = "นาที",
                        fontSize = 11.sp,
                        color = IndustrialSlate600
                    )
                }
            }
        }

        // Individual Technician / Operator Workload Summary Card (สรุปใบงานแยกตามรายบุคคล)
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, IndustrialSlate200),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "👷 สรุปใบงานแยกตามรายบุคคล (ช่างซ่อม)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = IndustrialSlate900
                        )
                        Text(
                            text = "จำนวนใบงานที่ปฏิบัติงานทั้งหมดและสถานะงานของแต่ละคน",
                            fontSize = 11.sp,
                            color = IndustrialSlate600
                        )
                    }

                    Surface(
                        color = Color(0xFFE0F2FE),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "${operatorStats.size} คน",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ScgpBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                val maxOperatorJobs = (operatorStats.maxOfOrNull { it.totalJobs } ?: 1).coerceAtLeast(1)

                operatorStats.forEachIndexed { index, stat ->
                    val ratio = stat.totalJobs.toFloat() / maxOperatorJobs.toFloat()
                    val animRatio by animateFloatAsState(
                        targetValue = if (startAnimation) ratio else 0f,
                        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                        label = "op_ratio_${stat.name}"
                    )

                    Surface(
                        color = if (stat.totalJobs > 0) Color(0xFFF8FAFC) else Color(0xFFFAFAFA),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, IndustrialSlate200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Rank / Avatar Badge
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .background(
                                                if (index == 0 && stat.totalJobs > 0) ElectricBlueBrush
                                                else Brush.linearGradient(listOf(IndustrialSlate200, IndustrialSlate200)),
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (index == 0 && stat.totalJobs > 0) Color.White else IndustrialSlate800
                                        )
                                    }

                                    Column {
                                        Text(
                                            text = stat.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = IndustrialSlate900
                                        )
                                        Text(
                                            text = "ซ่อมเสร็จ ${stat.completedJobs} งาน • ค้างดำเนินการ ${stat.pendingJobs} งาน",
                                            fontSize = 10.sp,
                                            color = IndustrialSlate600,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }

                                // Total Jobs Pill
                                Surface(
                                    color = if (stat.totalJobs > 0) ScgpBlue else IndustrialSlate200,
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text(
                                        text = "${stat.totalJobs} งาน",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (stat.totalJobs > 0) Color.White else IndustrialSlate700,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            // Progress Bar
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFFE2E8F0))
                            ) {
                                if (stat.totalJobs > 0 && animRatio > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(animRatio.coerceIn(0.06f, 1f))
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(ElectricBlueBrush)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Job Type Distribution Card with Gradient Bars
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, IndustrialSlate200),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "สัดส่วนประเภทงานซ่อม (CM / PM / EM / IM)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = IndustrialSlate900
                    )
                    Text(
                        text = "รวม 100%",
                        fontSize = 11.sp,
                        color = IndustrialSlate600
                    )
                }

                TckkConstants.JOB_TYPES.forEach { type ->
                    val count = reports.count { it.jobType == type }
                    val percent = if (totalCount > 0) (count * 100) / totalCount else 0
                    val label = TckkConstants.JOB_TYPE_LABELS[type] ?: type

                    val barBrush = when (type) {
                        "EM" -> Brush.horizontalGradient(listOf(Color(0xFFEF4444), Color(0xFFDC2626)))
                        "CM" -> Brush.horizontalGradient(listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8)))
                        "PM" -> Brush.horizontalGradient(listOf(Color(0xFFA855F7), Color(0xFF7C3AED)))
                        else -> Brush.horizontalGradient(listOf(Color(0xFFF59E0B), Color(0xFFD97706)))
                    }

                    val progressAnim by animateFloatAsState(
                        targetValue = if (startAnimation) percent / 100f else 0f,
                        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                        label = "progress_$type"
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = IndustrialSlate800)
                            Text(text = "$count งาน ($percent%)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = IndustrialSlate900)
                        }

                        // Gradient Progress Track
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(9.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color(0xFFF1F5F9))
                        ) {
                            if (progressAnim > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progressAnim)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(barBrush)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top 5 Downtime Machines Card with Medal Badges
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, IndustrialSlate200),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "5 อันดับเครื่องจักรที่มี Downtime สูงสุด",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = IndustrialSlate900
                    )
                    Text(
                        text = "หน่วย: นาที",
                        fontSize = 11.sp,
                        color = IndustrialSlate600
                    )
                }

                if (downtimeByMachine.isEmpty()) {
                    Text(text = "ยังไม่มีข้อมูล Downtime", fontSize = 12.sp, color = Color.Gray)
                } else {
                    val maxDowntime = downtimeByMachine.firstOrNull()?.second ?: 1
                    downtimeByMachine.forEachIndexed { idx, (machine, mins) ->
                        val medal = when (idx) {
                            0 -> "🥇"
                            1 -> "🥈"
                            2 -> "🥉"
                            else -> "${idx + 1}"
                        }
                        val ratio = if (maxDowntime > 0) mins.toFloat() / maxDowntime else 0f

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(text = medal, fontSize = 14.sp)
                                    Text(
                                        text = machine,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = IndustrialSlate800
                                    )
                                }
                                Text(
                                    text = "$mins นาที",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (idx == 0) ScgpRed else IndustrialSlate800
                                )
                            }

                            // Visual comparison bar
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(0xFFF1F5F9))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio.coerceIn(0.05f, 1f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (idx == 0) ScgpRed else ScgpBlue)
                                )
                            }
                        }

                        if (idx < downtimeByMachine.size - 1) {
                            HorizontalDivider(color = IndustrialSlate100, modifier = Modifier.padding(vertical = 4.dp))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
