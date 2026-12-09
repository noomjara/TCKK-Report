package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ReportCardView
import com.example.ui.theme.ElectricBlueBrush
import com.example.ui.theme.IndustrialSlate100
import com.example.ui.theme.IndustrialSlate700
import com.example.ui.theme.IndustrialSlate800
import com.example.ui.theme.LineGreen
import com.example.ui.theme.ScgpBlue
import com.example.ui.theme.ScgpRed
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.ReportViewModel
import kotlinx.coroutines.launch

@Composable
fun DetailReportScreen(
    viewModel: ReportViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val activeReport by viewModel.activeReport.collectAsState()
    val allSpareParts by viewModel.rawSpareParts.collectAsState()

    var showDeleteDialog by remember { mutableStateOf(false) }

    if (activeReport == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("ไม่พบข้อมูลใบงาน", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = { viewModel.navigateTo(AppScreen.BROWSE) }) {
                Text("กลับหน้ารายการ")
            }
        }
        return
    }

    val report = activeReport!!

    fun copyReportId() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Report ID", report.reportId)
        clipboard.setPrimaryClip(clip)
        viewModel.showSnackbar("คัดลอกรหัสใบงาน ${report.reportId} เรียบร้อยแล้ว")
    }

    fun onDownloadJpg() {
        coroutineScope.launch {
            try {
                val file = viewModel.saveReportAsJpg(context, report)
                viewModel.showSnackbar("บันทึกรูปใบงานลงคลังภาพในโทรศัพท์มือถือ (อัลบั้ม TCKK_Report) สำเร็จ!\n(${file.name})")
            } catch (e: Exception) {
                viewModel.showSnackbar("เกิดข้อผิดพลาดในการเซฟภาพ: ${e.message}")
            }
        }
    }

    fun onShareToLine() {
        coroutineScope.launch {
            try {
                val shareIntent = viewModel.shareReportJpg(context, report, toLine = true)
                val packageManager = context.packageManager
                val activities = packageManager.queryIntentActivities(shareIntent, 0)
                if (activities.isNotEmpty()) {
                    context.startActivity(shareIntent)
                } else {
                    val fallbackIntent = viewModel.shareReportJpg(context, report, toLine = false)
                    context.startActivity(Intent.createChooser(fallbackIntent, "แชร์ใบงานซ่อมบำรุง"))
                }
            } catch (e: Exception) {
                viewModel.showSnackbar("เกิดข้อผิดพลาดในการแชร์: ${e.message}")
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("ยืนยันการลบใบงาน", fontWeight = FontWeight.Bold) },
            text = { Text("คุณแน่ใจหรือไม่ว่าต้องการลบใบงานรหัส ${report.reportId} การกระทำนี้ไม่สามารถย้อนกลับได้") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteReport(report.reportId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ScgpRed)
                ) {
                    Text("ลบใบงาน", color = Color.White)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteDialog = false }) {
                    Text("ยกเลิก")
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(IndustrialSlate100)
    ) {
        // Professional Action Bar - Balanced, clean spacing, never overlapping
        Surface(
            color = IndustrialSlate800,
            modifier = Modifier.fillMaxWidth(),
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Back Button
                Surface(
                    color = IndustrialSlate700,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .clickable { viewModel.navigateTo(AppScreen.BROWSE) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "กลับ",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("กลับ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }

                // Flexible Report ID Chip (Truncates gracefully if screen is narrow)
                Surface(
                    color = Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clickable { copyReportId() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = report.reportId,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "คัดลอกรหัส",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Edit Action Button
                Surface(
                    color = IndustrialSlate700,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.openEdit(report.reportId) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "แก้ไข",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                // Save JPG Action Button
                Surface(
                    color = ScgpBlue,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .clickable { onDownloadJpg() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "เซฟ .JPG",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = ".JPG",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }

                // LINE Share Action Button
                Surface(
                    color = LineGreen,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .clickable { onShareToLine() }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "LINE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                    }
                }

                // Delete Action Button
                Surface(
                    color = ScgpRed,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    IconButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "ลบ",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }

        // Content Area (Scrollable Card View)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ReportCardView(
                report = report,
                spareParts = allSpareParts
            )

            // Two Big Modern Action Buttons with Gradients
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Download JPG
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clickable { onDownloadJpg() }
                        .testTag("download_jpg_button")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ElectricBlueBrush),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("ดาวน์โหลด .JPG", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                        }
                    }
                }

                // LINE Share
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clickable { onShareToLine() }
                        .testTag("share_line_button")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.horizontalGradient(listOf(Color(0xFF06C755), Color(0xFF049E43)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("💬 ส่งเข้า LINE", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
