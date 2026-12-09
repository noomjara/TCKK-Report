package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.remote.GasReadResult
import com.example.data.remote.GasSyncService
import com.example.ui.theme.IndustrialSlate200
import com.example.ui.theme.IndustrialSlate50
import com.example.ui.theme.IndustrialSlate600
import com.example.ui.theme.IndustrialSlate800
import com.example.ui.theme.IndustrialSlate900
import com.example.ui.theme.ScgpBlue
import com.example.ui.theme.ScgpBlueDark
import com.example.ui.theme.ScgpEmerald
import com.example.ui.theme.ScgpRed

private sealed class ConnectionTestState {
    data object Idle : ConnectionTestState()
    data object Testing : ConnectionTestState()
    data class Success(
        val reportsCount: Int,
        val partsCount: Int,
        val withdrawalsCount: Int
    ) : ConnectionTestState()
    data class Error(val message: String) : ConnectionTestState()
}

@Composable
fun SettingsModal(
    currentUrl: String,
    onSaveUrl: (String) -> Unit,
    onTestConnection: (String, (Result<GasReadResult>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var urlText by remember(currentUrl) {
        mutableStateOf(GasSyncService.sanitizeApiUrl(currentUrl))
    }
    var showGasScript by remember { mutableStateOf(false) }
    var testState by remember { mutableStateOf<ConnectionTestState>(ConnectionTestState.Idle) }

    val gasScriptTemplate = remember {
        """
// Google Apps Script สำหรับ TCKK_Technician_Report_DB
// แยกรูปลง Google Drive 4 โฟลเดอร์:
// 1) Report_Photos_TCKK (รูปก่อนซ่อม / หลังซ่อม)
// 2) Report_Sheets_TCKK (รูปใบสรุปรายงาน .JPG)
// 3) Spare_Parts_Photos_TCKK (รูปถ่ายอะไหล่)
// 4) SpareParts_Photos_QR_TCKK (รูป QR Code อะไหล่)

const REPORT_PARENT_FOLDER_ID = "1wKTZrzmVHUjEXZAmZOG3m9MEmdDlBBSF";
const SPARE_PART_PARENT_FOLDER_ID = "1_0it_s8XGmbuKyiGwAulxRU9Oq-PJWCS";

function doGet(e) {
  try {
    const ss = SpreadsheetApp.getActiveSpreadsheet();
    const reportSheet = ss.getSheetByName("Maintenance_tckk") || ss.getSheets()[0];
    const partSheet = ss.getSheetByName("รายการสต๊อกอะไหล่");
    const withdrawSheet = ss.getSheetByName("รายการเบิกอะไหล่");

    const reports = [];
    if (reportSheet && reportSheet.getLastRow() > 1) {
      const vals = reportSheet.getDataRange().getValues();
      const headers = vals[0];
      for (let i = 1; i < vals.length; i++) {
        const obj = {};
        for (let j = 0; j < headers.length; j++) obj[headers[j]] = vals[i][j];
        reports.push(obj);
      }
    }

    const parts = [];
    if (partSheet && partSheet.getLastRow() > 1) {
      const vals = partSheet.getDataRange().getValues();
      const headers = vals[0];
      for (let i = 1; i < vals.length; i++) {
        const obj = {};
        for (let j = 0; j < headers.length; j++) obj[headers[j]] = vals[i][j];
        parts.push(obj);
      }
    }

    const withdrawals = [];
    if (withdrawSheet && withdrawSheet.getLastRow() > 1) {
      const vals = withdrawSheet.getDataRange().getValues();
      const headers = vals[0];
      for (let i = 1; i < vals.length; i++) {
        const obj = {};
        for (let j = 0; j < headers.length; j++) obj[headers[j]] = vals[i][j];
        withdrawals.push(obj);
      }
    }

    return ContentService.createTextOutput(JSON.stringify({
      status: "success",
      reports: reports,
      parts: parts,
      withdrawals: withdrawals
    })).setMimeType(ContentService.MimeType.JSON);
  } catch (err) {
    return ContentService.createTextOutput(JSON.stringify({
      status: "error",
      message: err.toString()
    })).setMimeType(ContentService.MimeType.JSON);
  }
}
        """.trimIndent()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "⚙️ ตั้งค่า Google Sheets & Google Drive",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = IndustrialSlate900
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "เชื่อมโยงฐานข้อมูล TCKK_Technician_Report_DB (ระบบจะตัดช่องว่างและ Query String ท้ายลิงก์ให้อัตโนมัติ เหลือเฉพาะส่วนที่ลงท้ายด้วย /exec)",
                    fontSize = 12.sp,
                    color = IndustrialSlate600,
                    lineHeight = 16.sp
                )

                Surface(
                    color = IndustrialSlate50,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, IndustrialSlate200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "📁 โฟลเดอร์ Google Drive 4 โฟลเดอร์:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = IndustrialSlate800
                        )
                        Text(
                            text = "1. Report_Photos_TCKK (รูปก่อนซ่อม/หลังซ่อม)",
                            fontSize = 10.sp,
                            color = ScgpBlue
                        )
                        Text(
                            text = "2. Report_Sheets_TCKK (รูปใบสรุปรายงาน .JPG)",
                            fontSize = 10.sp,
                            color = ScgpBlue
                        )
                        Text(
                            text = "3. Spare_Parts_Photos_TCKK (รูปอะไหล่)",
                            fontSize = 10.sp,
                            color = ScgpEmerald
                        )
                        Text(
                            text = "4. SpareParts_Photos_QR_TCKK (รูป QR Code อะไหล่)",
                            fontSize = 10.sp,
                            color = ScgpEmerald
                        )
                    }
                }

                OutlinedTextField(
                    value = urlText,
                    onValueChange = {
                        urlText = it
                        if (testState !is ConnectionTestState.Idle) {
                            testState = ConnectionTestState.Idle
                        }
                    },
                    placeholder = { Text("https://script.google.com/macros/s/.../exec", fontSize = 11.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gas_url_input"),
                    shape = RoundedCornerShape(8.dp),
                    singleLine = false,
                    maxLines = 3
                )

                // Test Connection Button
                Button(
                    onClick = {
                        if (testState is ConnectionTestState.Testing) return@Button
                        val cleanUrl = GasSyncService.sanitizeApiUrl(urlText)
                        urlText = cleanUrl
                        testState = ConnectionTestState.Testing
                        onTestConnection(cleanUrl) { result ->
                            testState = result.fold(
                                onSuccess = { data ->
                                    ConnectionTestState.Success(
                                        reportsCount = data.reports.size,
                                        partsCount = data.parts.size,
                                        withdrawalsCount = data.withdrawalsCount
                                    )
                                },
                                onFailure = { err ->
                                    ConnectionTestState.Error(
                                        err.message ?: "ไม่สามารถเชื่อมต่อกับ Google Apps Script ได้"
                                    )
                                }
                            )
                        }
                    },
                    enabled = testState !is ConnectionTestState.Testing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ScgpBlueDark,
                        disabledContainerColor = ScgpBlueDark.copy(alpha = 0.6f)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("test_gas_connection_button")
                ) {
                    if (testState is ConnectionTestState.Testing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("กำลังทดสอบการเชื่อมต่อ (?action=read)...", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    } else {
                        Text("🔌 ทดสอบการเชื่อมต่อ (Test Connection)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }

                // Connection Test Result Banner
                when (val state = testState) {
                    is ConnectionTestState.Success -> {
                        Surface(
                            color = Color(0xFFECFDF5),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF10B981)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_connection_success_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "✅ เชื่อมต่อ Google Apps Script สำเร็จ!",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF065F46)
                                )
                                Text(
                                    text = "• จำนวนใบงานซ่อมบำรุง: ${state.reportsCount} รายการ",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IndustrialSlate900
                                )
                                Text(
                                    text = "• จำนวนสต๊อกอะไหล่: ${state.partsCount} รายการ",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IndustrialSlate900
                                )
                                Text(
                                    text = "• จำนวนรายการเบิกอะไหล่: ${state.withdrawalsCount} รายการ",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IndustrialSlate900
                                )
                            }
                        }
                    }

                    is ConnectionTestState.Error -> {
                        Surface(
                            color = Color(0xFFFFF1F2),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFFFDA4AF)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_connection_error_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "❌ เชื่อมต่อไม่สำเร็จ",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = ScgpRed
                                )
                                Text(
                                    text = state.message,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF9F1239),
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }

                    else -> {}
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { showGasScript = !showGasScript },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (showGasScript) "ซ่อนโค้ด Apps Script" else "ดูโค้ด Apps Script",
                            fontSize = 11.sp
                        )
                    }
                    Button(
                        onClick = {
                            try {
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText("GAS Code", gasScriptTemplate))
                                Toast.makeText(context, "คัดลอกโค้ด Google Apps Script แล้ว!", Toast.LENGTH_SHORT).show()
                            } catch (_: Exception) {}
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ScgpEmerald),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("คัดลอกโค้ด GAS", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (showGasScript) {
                    Surface(
                        color = Color(0xFF0F172A),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = gasScriptTemplate,
                            color = Color(0xFFE2E8F0),
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sanitized = GasSyncService.sanitizeApiUrl(urlText)
                    urlText = sanitized
                    onSaveUrl(sanitized)
                    onDismiss()
                },
                enabled = testState !is ConnectionTestState.Testing,
                colors = ButtonDefaults.buttonColors(containerColor = ScgpBlue),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("save_gas_url_button")
            ) {
                Text("บันทึก", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("ปิด")
            }
        },
        shape = RoundedCornerShape(16.dp),
        containerColor = Color.White
    )
}
