package com.example.ui.components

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.SparePart
import com.example.data.model.TechnicianReport
import com.example.data.remote.GasSyncService
import com.example.ui.theme.IndustrialSlate200
import com.example.ui.theme.IndustrialSlate50
import com.example.ui.theme.IndustrialSlate600
import com.example.ui.theme.IndustrialSlate700
import com.example.ui.theme.IndustrialSlate800
import com.example.ui.theme.IndustrialSlate900
import com.example.ui.theme.ScgpBlue
import com.example.ui.theme.ScgpRed
import com.example.ui.utils.ReportImageExporter
import org.json.JSONArray
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportCardView(
    report: TechnicianReport,
    spareParts: List<SparePart> = emptyList(),
    modifier: Modifier = Modifier
) {
    var previewPhotoPath by remember { mutableStateOf<String?>(null) }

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
                            text = "🔍 ภาพขยายรายละเอียด",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        IconButton(
                            onClick = { previewPhotoPath = null },
                            modifier = Modifier
                                .size(32.dp)
                                .background(Color.White.copy(alpha = 0.2f), CircleShape)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "ปิด", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                    ) {
                        val resolvedModel: Any = if (previewPhotoPath!!.startsWith("http")) {
                            GasSyncService.formatDriveImageUrl(previewPhotoPath!!)
                        } else {
                            File(previewPhotoPath!!)
                        }
                        AsyncImage(
                            model = resolvedModel,
                            contentDescription = "ภาพขยาย",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }

    // Merge problem and rootCause gracefully for display
    val combinedProblemAndCause = remember(report.problem, report.rootCause) {
        val p = report.problem.trim()
        val r = report.rootCause.trim()
        if (r.isNotBlank() && r != "-" && !p.contains(r)) {
            if (p.isNotBlank()) "$p\nสาเหตุ: $r" else r
        } else {
            p.ifBlank { "-" }
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(1.dp, IndustrialSlate200)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: Official SCGP Logo Image + Title + Non-overlapping Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, IndustrialSlate200)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.scgp_logo),
                            contentDescription = "SCGP Logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .height(36.dp)
                                .width(76.dp)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ใบรายงานการซ่อมบำรุง",
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            color = IndustrialSlate900,
                            lineHeight = 18.sp
                        )
                        Text(
                            text = "โรงงาน TCKK • ${report.reportId}",
                            fontSize = 11.sp,
                            color = IndustrialSlate600,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 14.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                val (badgeBg, badgeText) = when (report.status) {
                    "ซ่อมเสร็จสมบูรณ์" -> Color(0xFF10B981) to Color.White
                    "รออะไหล่" -> Color(0xFFF59E0B) to Color.White
                    "ซ่อมชั่วคราว" -> Color(0xFFF97316) to Color.White
                    else -> ScgpBlue to Color.White
                }

                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = report.status,
                        color = badgeText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            HorizontalDivider(thickness = 2.dp, color = IndustrialSlate800)

            // Info Table / Grid (Operator names wrap cleanly onto new lines on their own full-width row)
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
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InfoItem(label = "วันที่แจ้งซ่อม", value = "${report.reportDate} (${report.reportTime})", modifier = Modifier.weight(1.2f))
                        InfoItem(label = "ประเภทงาน", value = report.jobType, modifier = Modifier.weight(0.8f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InfoItem(label = "เครื่องจักร", value = report.machineName, valueColor = ScgpBlue, modifier = Modifier.weight(1f))
                        InfoItem(label = "Unit", value = report.unit, valueColor = ScgpBlue, modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        InfoItem(label = "ผู้ปฏิบัติงาน", value = report.operator, modifier = Modifier.fillMaxWidth())
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        InfoItem(label = "เวลาเริ่ม-เสร็จ", value = "${report.startTime} - ${report.endTime}", modifier = Modifier.fillMaxWidth())
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InfoItem(label = "เวลาเครื่องหยุดรวม", value = "${report.totalDurationMins} นาที", valueColor = ScgpBlue, modifier = Modifier.weight(1f))
                        InfoItem(label = "เวลา Breakdown", value = "${report.breakdownMins} นาที", valueColor = ScgpRed, modifier = Modifier.weight(1f))
                    }
                }
            }

            // Combined Problem / Root Cause Card
            ColoredSection(
                title = "อาการเสีย / สาเหตุของปัญหา:",
                content = combinedProblemAndCause,
                bgColor = Color(0xFFFEF2F2),
                borderColor = Color(0xFFFECACA),
                titleColor = Color(0xFF991B1B)
            )

            // Action Taken Card
            ColoredSection(
                title = "วิธีการแก้ไขและผลการปฏิบัติงาน:",
                content = report.actionTaken.ifBlank { "-" },
                bgColor = Color(0xFFECFDF5),
                borderColor = Color(0xFFA7F3D0),
                titleColor = Color(0xFF065F46)
            )

            // Separated Spare Parts Used Card (Shows name, รุ่น/เบอร์/รหัส, used quantity, remaining stock, and accompanying photos if available)
            val resolvedUsedParts = remember(report.spareParts, spareParts) {
                ReportImageExporter.resolveUsedSparePartsDetails(report.spareParts, spareParts)
            }
            val formattedSpareParts = remember(report.spareParts, spareParts) {
                ReportImageExporter.formatSparePartsUsedAndRemaining(report.spareParts, spareParts)
            }
            val usedPartsWithPhotos = remember(resolvedUsedParts) {
                resolvedUsedParts.filter { part ->
                    part.photoPath.isNotBlank() &&
                        (part.photoPath.startsWith("http") || File(part.photoPath).exists())
                }
            }

            Surface(
                color = Color(0xFFEFF6FF),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "รายการอะไหล่ที่ใช้:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color(0xFF1E40AF)
                    )
                    Text(
                        text = formattedSpareParts,
                        fontSize = 12.sp,
                        color = IndustrialSlate800,
                        lineHeight = 17.sp
                    )

                    if (usedPartsWithPhotos.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "📷 รูปภาพอะไหล่ที่ใช้ (${usedPartsWithPhotos.size} รายการ):",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color(0xFF1E40AF)
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            maxItemsInEachRow = 2
                        ) {
                            usedPartsWithPhotos.forEach { partDetail ->
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { previewPhotoPath = partDetail.photoPath }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(82.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(IndustrialSlate50)
                                        ) {
                                            val modelObj: Any = if (partDetail.photoPath.startsWith("http")) {
                                                GasSyncService.formatDriveImageUrl(partDetail.photoPath)
                                            } else {
                                                File(partDetail.photoPath)
                                            }
                                            AsyncImage(
                                                model = modelObj,
                                                contentDescription = "รูปอะไหล่ ${partDetail.name}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(4.dp)
                                                    .size(20.dp)
                                                    .background(Color.Black.copy(alpha = 0.5f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Default.ZoomIn,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = partDetail.name,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IndustrialSlate900,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (partDetail.modelNumber.isNotBlank()) {
                                            Text(
                                                text = "รุ่น/รหัส: ${partDetail.modelNumber}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ScgpBlue,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Separated Remarks Card
            ColoredSection(
                title = "หมายเหตุ:",
                content = report.remarks.ifBlank { "-" },
                bgColor = IndustrialSlate50,
                borderColor = IndustrialSlate200,
                titleColor = IndustrialSlate700
            )

            // Photos Grid with Interactive Zoom click
            val beforePhotos = parsePhotoList(report.photosBeforeJson)
            val afterPhotos = parsePhotoList(report.photosAfterJson)

            if (beforePhotos.isNotEmpty() || afterPhotos.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PhotoCategoryColumn(
                        title = "📷 ก่อนซ่อม (${beforePhotos.size})",
                        photos = beforePhotos,
                        onPhotoClick = { previewPhotoPath = it },
                        modifier = Modifier.weight(1f)
                    )
                    PhotoCategoryColumn(
                        title = "📷 หลังซ่อม (${afterPhotos.size})",
                        photos = afterPhotos,
                        onPhotoClick = { previewPhotoPath = it },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = IndustrialSlate900
) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = IndustrialSlate600, fontWeight = FontWeight.Normal)) {
                append("$label: ")
            }
            withStyle(SpanStyle(color = valueColor, fontWeight = FontWeight.Bold)) {
                append(value.ifBlank { "-" })
            }
        },
        fontSize = 11.sp,
        lineHeight = 16.sp,
        modifier = modifier
    )
}

@Composable
private fun ColoredSection(
    title: String,
    content: String,
    bgColor: Color,
    borderColor: Color,
    titleColor: Color
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = titleColor
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = content,
                fontSize = 12.sp,
                color = IndustrialSlate800,
                lineHeight = 16.sp
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhotoCategoryColumn(
    title: String,
    photos: List<String>,
    onPhotoClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, IndustrialSlate200),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = IndustrialSlate800
            )
            Spacer(modifier = Modifier.height(6.dp))

            if (photos.isEmpty()) {
                Text(
                    text = "ไม่มีรูปภาพ",
                    fontSize = 11.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    maxItemsInEachRow = 2
                ) {
                    photos.forEach { path ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(85.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, IndustrialSlate200, RoundedCornerShape(8.dp))
                                .clickable { onPhotoClick(path) }
                        ) {
                            val resolvedPhotoModel: Any = if (path.startsWith("http")) {
                                GasSyncService.formatDriveImageUrl(path)
                            } else {
                                File(path)
                            }
                            AsyncImage(
                                model = resolvedPhotoModel,
                                contentDescription = "ภาพประกอบงานซ่อม",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .size(20.dp)
                                    .background(Color.Black.copy(alpha = 0.5f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.ZoomIn, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }
            }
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
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return list
}
