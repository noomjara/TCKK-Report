package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.data.local.AppDatabase
import com.example.data.model.TechnicianReport
import com.example.data.remote.GasSyncService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class ReportRepository(private val context: Context) {
    private val database = AppDatabase.getDatabase(context)
    private val dao = database.reportDao()
    private val gasService = GasSyncService()
    private val prefs = context.getSharedPreferences("tckk_report_prefs", Context.MODE_PRIVATE)

    val allReports: Flow<List<TechnicianReport>> = dao.getAllReports()

    suspend fun initDefaultDataIfNeeded() = withContext(Dispatchers.IO) {
        if (dao.getCount() == 0) {
            val sample = TechnicianReport(
                reportId = "TCKK-20261022-001",
                reportDate = "2026-10-22",
                reportTime = "08:30",
                jobType = "EM",
                operator = "Jara, Vattana",
                machineName = "4FG115",
                unit = "FEED",
                status = "ซ่อมเสร็จสมบูรณ์",
                problem = "เซนเซอร์ Feed ไม่ตรวจจับกระดาษ ทำให้เครื่องหยุดอัตโนมัติ",
                rootCause = "ฝุ่นกระดาษเกาะหน้าเลนส์เซนเซอร์และขั้วสายหลวม",
                actionTaken = "ทำความสะอาดหน้าเลนส์เซนเซอร์และขันย้ำขั้วสายไฟใหม่ ทดสอบเดินเครื่องปกติ",
                startTime = "08:35",
                endTime = "09:05",
                totalDurationMins = 30,
                breakdownMins = 30,
                spareParts = "สเปรย์ล้างหน้าสัมผัส 1 กระป๋อง",
                photosBeforeJson = "[]",
                photosAfterJson = "[]"
            )
            dao.insertOrUpdate(sample)
        }
    }

    suspend fun getReportById(id: String): TechnicianReport? = withContext(Dispatchers.IO) {
        dao.getReportById(id)
    }

    fun getReportByIdFlow(id: String): Flow<TechnicianReport?> {
        return dao.getReportByIdFlow(id)
    }

    suspend fun saveReport(report: TechnicianReport, base64Jpg: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        dao.insertOrUpdate(report)
        val gasUrl = getGasUrl()
        if (gasUrl.isNotBlank()) {
            gasService.syncToGas(gasUrl, report, base64Jpg)
        }
        Result.success(Unit)
    }

    suspend fun deleteReport(id: String) = withContext(Dispatchers.IO) {
        dao.deleteById(id)
    }

    fun getGasUrl(): String {
        return prefs.getString("tckk_gas_url", "") ?: ""
    }

    fun saveGasUrl(url: String) {
        prefs.edit().putString("tckk_gas_url", url.trim()).apply()
    }

    suspend fun syncFromGoogleSheets(): Result<Int> = withContext(Dispatchers.IO) {
        val gasUrl = getGasUrl()
        if (gasUrl.isBlank()) {
            return@withContext Result.failure(Exception("ยังไม่ได้ตั้งค่า Google Apps Script Web App URL"))
        }
        val result = gasService.syncFromGas(gasUrl)
        result.mapCatching { list ->
            if (list.isNotEmpty()) {
                dao.insertAll(list)
            }
            list.size
        }
    }

    suspend fun saveImageUriToInternalStorage(uri: Uri): String = withContext(Dispatchers.IO) {
        try {
            val photoDir = File(context.filesDir, "report_photos").apply { mkdirs() }
            val fileName = "photo_${UUID.randomUUID()}.jpg"
            val destFile = File(photoDir, fileName)

            val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            if (bitmap != null) {
                val maxDim = 1200
                val scale = if (bitmap.width > maxDim || bitmap.height > maxDim) {
                    val maxVal = maxOf(bitmap.width, bitmap.height)
                    maxDim.toFloat() / maxVal
                } else 1f
                val scaledBitmap = if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * scale).toInt(),
                        (bitmap.height * scale).toInt(),
                        true
                    )
                } else bitmap

                FileOutputStream(destFile).use { out ->
                    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                destFile.absolutePath
            } else {
                ""
            }
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }

    suspend fun saveBitmapToInternalStorage(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        try {
            val photoDir = File(context.filesDir, "report_photos").apply { mkdirs() }
            val fileName = "photo_${UUID.randomUUID()}.jpg"
            val destFile = File(photoDir, fileName)
            FileOutputStream(destFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            destFile.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }

    suspend fun exportCsv(reports: List<TechnicianReport>): File = withContext(Dispatchers.IO) {
        val headers = listOf(
            "Report_ID", "Report_Date", "Report_Time", "Job_Type",
            "Operator", "Machine_Name", "Unit", "Status",
            "Problem", "Root_Cause", "Action_Taken",
            "Start_Time", "End_Time", "Total_Duration_Mins", "Breakdown_Mins", "Spare_Parts"
        )
        val sb = StringBuilder()
        // UTF-8 BOM so Excel opens Thai characters correctly
        sb.append("\uFEFF")
        sb.append(headers.joinToString(",")).append("\r\n")

        reports.forEach { r ->
            val row = listOf(
                r.reportId,
                r.reportDate,
                r.reportTime,
                r.jobType,
                r.operator,
                r.machineName,
                r.unit,
                r.status,
                r.problem.replace("\"", "\"\""),
                r.rootCause.replace("\"", "\"\""),
                r.actionTaken.replace("\"", "\"\""),
                r.startTime,
                r.endTime,
                r.totalDurationMins.toString(),
                r.breakdownMins.toString(),
                r.spareParts.replace("\"", "\"\"")
            ).map { "\"$it\"" }
            sb.append(row.joinToString(",")).append("\r\n")
        }

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val dateStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val csvFile = File(exportDir, "TCKK_Technician_Report_$dateStr.csv")
        csvFile.writeText(sb.toString(), Charsets.UTF_8)
        csvFile
    }

    fun generateNewReportId(reportsCount: Int): String {
        val datePart = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())
        val countPart = String.format(Locale.US, "%03d", reportsCount + 1)
        return "TCKK-$datePart-$countPart"
    }
}
