package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.ElectricBlueBrush
import com.example.ui.theme.IndustrialSlate100
import com.example.ui.theme.IndustrialSlate200
import com.example.ui.theme.IndustrialSlate50
import com.example.ui.theme.IndustrialSlate600
import com.example.ui.theme.IndustrialSlate700
import com.example.ui.theme.IndustrialSlate800
import com.example.ui.theme.IndustrialSlate900
import com.example.ui.theme.ScgpBlue
import com.example.ui.theme.ScgpHeaderBrush
import java.util.Calendar

/**
 * Modern, professional Date + Time selector row with unified height, crisp typography,
 * native Calendar DatePickerDialog, and a custom ModernTimePickerDialog.
 * No "ตอนนี้" button as requested by the user.
 */
@Composable
fun ModernDateTimeSelector(
    label: String,
    dateString: String, // "yyyy-MM-dd"
    onDateSelected: (String) -> Unit,
    timeString: String, // "HH:mm"
    onTimeSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = ScgpBlue
) {
    val context = LocalContext.current
    var showTimeDialog by remember { mutableStateOf(false) }

    val parts = timeString.split(":")
    val displayHour = parts.getOrNull(0)?.padStart(2, '0') ?: "08"
    val displayMinute = parts.getOrNull(1)?.padStart(2, '0') ?: "00"

    if (showTimeDialog) {
        ModernTimePickerDialog(
            title = label.replace("*", "").trim(),
            initialHour = displayHour.toIntOrNull() ?: 8,
            initialMinute = displayMinute.toIntOrNull() ?: 0,
            onDismiss = { showTimeDialog = false },
            onConfirm = { h, m ->
                onTimeSelected(String.format("%02d:%02d", h, m))
                showTimeDialog = false
            }
        )
    }

    Surface(
        color = Color(0xFFF8FAFC),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, IndustrialSlate200),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Section Title
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(accentColor, CircleShape)
                )
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = IndustrialSlate800,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Date Box + Time Box side-by-side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Date Field (ช่องใส่วันที่)
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, IndustrialSlate200),
                    modifier = Modifier
                        .weight(1.05f)
                        .height(48.dp)
                        .clickable {
                            val cal = Calendar.getInstance()
                            val dateParts = dateString.split("-")
                            val initY = dateParts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
                            val initM = (dateParts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
                            val initD = dateParts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    onDateSelected(String.format("%04d-%02d-%02d", y, m + 1, d))
                                },
                                initY,
                                initM,
                                initD
                            ).show()
                        }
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .background(accentColor.copy(alpha = 0.1f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = "เลือกวันที่",
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "วันที่",
                                    fontSize = 9.sp,
                                    color = IndustrialSlate600,
                                    lineHeight = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = dateString,
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = IndustrialSlate900,
                                    maxLines = 1
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = IndustrialSlate600,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // 2. Time Field (ช่องใส่เวลาแบบทันสมัย)
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, IndustrialSlate200),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(48.dp)
                        .clickable { showTimeDialog = true }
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .background(accentColor.copy(alpha = 0.1f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccessTime,
                                    contentDescription = "เลือกเวลา",
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "เวลา (24 ชม.)",
                                    fontSize = 9.sp,
                                    color = IndustrialSlate600,
                                    lineHeight = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "$displayHour:$displayMinute",
                                        fontSize = 14.sp,
                                        lineHeight = 17.sp,
                                        fontWeight = FontWeight.Black,
                                        color = accentColor
                                    )
                                    Text(
                                        text = "น.",
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = IndustrialSlate700
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = IndustrialSlate600,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ModernTimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    var selectedHour by remember { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var selectedMinute by remember { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }

    val hours = remember { (0..23).toList() }
    val minutes = remember { (0..59).toList() }

    val hourListState = rememberLazyListState(initialFirstVisibleItemIndex = (selectedHour - 2).coerceAtLeast(0))
    val minuteListState = rememberLazyListState(initialFirstVisibleItemIndex = (selectedMinute - 2).coerceAtLeast(0))

    LaunchedEffect(selectedHour) {
        hourListState.animateScrollToItem((selectedHour - 2).coerceAtLeast(0))
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header with Digital Time Display
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ScgpHeaderBrush)
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            color = Color(0xFFBAE6FD),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))
                            ) {
                                Text(
                                    text = String.format("%02d", selectedHour),
                                    color = Color.White,
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                            Text(
                                text = ":",
                                color = Color.White,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black
                            )
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))
                            ) {
                                Text(
                                    text = String.format("%02d", selectedMinute),
                                    color = Color.White,
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                            Text(
                                text = "น.",
                                color = Color(0xFFBAE6FD),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Body: 2 Columns (Hour & Minute) with +/- Steppers & Scrollable Wheel List
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Hour Column
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(IndustrialSlate50, RoundedCornerShape(14.dp))
                                .border(1.dp, IndustrialSlate200, RoundedCornerShape(14.dp))
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { selectedHour = (selectedHour + 23) % 24 },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "ลดชั่วโมง", tint = ScgpBlue)
                                }
                                Text(
                                    text = "ชั่วโมง (ชม.)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IndustrialSlate700
                                )
                                IconButton(
                                    onClick = { selectedHour = (selectedHour + 1) % 24 },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "เพิ่มชั่วโมง", tint = ScgpBlue)
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            LazyColumn(
                                state = hourListState,
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                contentPadding = PaddingValues(vertical = 4.dp)
                            ) {
                                items(hours) { h ->
                                    val isSelected = h == selectedHour
                                    Surface(
                                        color = if (isSelected) ScgpBlue else Color.White,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) ScgpBlue else IndustrialSlate200
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedHour = h }
                                    ) {
                                        Text(
                                            text = String.format("%02d ชม.", h),
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium,
                                            color = if (isSelected) Color.White else IndustrialSlate800,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Minute Column
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(IndustrialSlate50, RoundedCornerShape(14.dp))
                                .border(1.dp, IndustrialSlate200, RoundedCornerShape(14.dp))
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { selectedMinute = (selectedMinute + 59) % 60 },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "ลดนาที", tint = ScgpBlue)
                                }
                                Text(
                                    text = "นาที (น.)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IndustrialSlate700
                                )
                                IconButton(
                                    onClick = { selectedMinute = (selectedMinute + 1) % 60 },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "เพิ่มนาที", tint = ScgpBlue)
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            LazyColumn(
                                state = minuteListState,
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                contentPadding = PaddingValues(vertical = 4.dp)
                            ) {
                                items(minutes) { m ->
                                    val isSelected = m == selectedMinute
                                    Surface(
                                        color = if (isSelected) ScgpBlue else Color.White,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) ScgpBlue else IndustrialSlate200
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedMinute = m }
                                    ) {
                                        Text(
                                            text = String.format("%02d น.", m),
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium,
                                            color = if (isSelected) Color.White else IndustrialSlate800,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Quick 5-minute step chips inside the dialog for fast selection
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0, 10, 15, 30, 45, 50).forEach { quickMin ->
                            val isSel = selectedMinute == quickMin
                            Surface(
                                color = if (isSel) Color(0xFFDBEAFE) else IndustrialSlate100,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (isSel) ScgpBlue else IndustrialSlate200),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedMinute = quickMin }
                            ) {
                                Text(
                                    text = String.format(":%02d", quickMin),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) ScgpBlue else IndustrialSlate700,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Text("ยกเลิก", fontWeight = FontWeight.Bold, color = IndustrialSlate700)
                        }

                        Button(
                            onClick = { onConfirm(selectedHour, selectedMinute) },
                            colors = ButtonDefaults.buttonColors(containerColor = ScgpBlue),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Text("ตกลง", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
