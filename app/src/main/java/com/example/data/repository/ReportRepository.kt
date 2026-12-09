package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.data.local.AppDatabase
import com.example.data.model.SparePart
import com.example.data.model.SparePartWithdrawalRecord
import com.example.data.model.TechnicianReport
import com.example.data.model.UsedSparePartEntry
import com.example.data.remote.GasSyncService
import com.example.data.remote.WithdrawPartItemPayload
import com.example.ui.utils.QrCodeGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReportRepository(private val context: Context) {
    private val database = AppDatabase.getInstance(context)
    private val dao = database.reportDao()
    private val sparePartDao = database.sparePartDao()
    private val gasService = GasSyncService()
    private val prefs = context.getSharedPreferences("tckk_prefs", Context.MODE_PRIVATE)

    val allReports: Flow<List<TechnicianReport>> = dao.getAllReports()
    val allSpareParts: Flow<List<SparePart>> = sparePartDao.getAllSpareParts()

    private val _withdrawalHistory = MutableStateFlow(loadWithdrawalHistoryFromPrefs())
    val withdrawalHistory: StateFlow<List<SparePartWithdrawalRecord>> = _withdrawalHistory.asStateFlow()

    private fun loadWithdrawalHistoryFromPrefs(): List<SparePartWithdrawalRecord> {
        return try {
            val raw = prefs.getString("withdrawal_history_json", null)
            if (raw.isNullOrBlank() || raw == "null" || raw == "undefined") return emptyList()
            val arr = JSONArray(raw)
            val list = mutableListOf<SparePartWithdrawalRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    SparePartWithdrawalRecord(
                        id = obj.optString("id", "W-$i"),
                        partId = obj.optString("partId", ""),
                        partName = obj.optString("partName", ""),
                        modelNumber = obj.optString("modelNumber", ""),
                        quantityUsed = obj.optInt("quantityUsed", 1),
                        unit = obj.optString("unit", "ตัว"),
                        remainingQty = obj.optInt("remainingQty", -1),
                        operator = obj.optString("operator", ""),
                        machineName = obj.optString("machineName", ""),
                        unitName = obj.optString("unitName", ""),
                        remarks = obj.optString("remarks", ""),
                        date = obj.optString("date", ""),
                        time = obj.optString("time", ""),
                        sourceType = obj.optString("sourceType", "WITHDRAW"),
                        referenceId = obj.optString("referenceId", ""),
                        timestampMs = obj.optLong("timestampMs", System.currentTimeMillis())
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveWithdrawalHistoryToPrefs(records: List<SparePartWithdrawalRecord>) {
        try {
            val arr = JSONArray()
            records.take(150).forEach { rec ->
                arr.put(
                    JSONObject().apply {
                        put("id", rec.id)
                        put("partId", rec.partId)
                        put("partName", rec.partName)
                        put("modelNumber", rec.modelNumber)
                        put("quantityUsed", rec.quantityUsed)
                        put("unit", rec.unit)
                        put("remainingQty", rec.remainingQty)
                        put("operator", rec.operator)
                        put("machineName", rec.machineName)
                        put("unitName", rec.unitName)
                        put("remarks", rec.remarks)
                        put("date", rec.date)
                        put("time", rec.time)
                        put("sourceType", rec.sourceType)
                        put("referenceId", rec.referenceId)
                        put("timestampMs", rec.timestampMs)
                    }
                )
            }
            prefs.edit().putString("withdrawal_history_json", arr.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getGasUrl(): String {
        return try {
            val saved = prefs.getString("gas_api_url_v2", null)
            val sanitized = GasSyncService.sanitizeApiUrl(saved)
            if (saved != sanitized) {
                try {
                    prefs.edit().putString("gas_api_url_v2", sanitized).apply()
                } catch (_: Exception) {}
            }
            sanitized
        } catch (_: Exception) {
            GasSyncService.DEFAULT_API_URL
        }
    }

    fun saveGasUrl(url: String?): String {
        val clean = GasSyncService.sanitizeApiUrl(url)
        try {
            prefs.edit().putString("gas_api_url_v2", clean).apply()
        } catch (_: Exception) {}
        return clean
    }

    suspend fun initDefaultDataIfNeeded() = withContext(Dispatchers.IO) {
        if (dao.getCount() < 57) {
            dao.insertAll(getDefaultHistoricalReports())
        }
        if (sparePartDao.getCount() == 0) {
            val defaultParts = getDefaultSpareParts()
            val withQr = defaultParts.map { part ->
                val qrPath = try {
                    QrCodeGenerator.generateAndSaveQrCode(context, part)
                } catch (_: Exception) {
                    ""
                }
                part.copy(qrCodePath = qrPath)
            }
            sparePartDao.insertAll(withQr)
        } else {
            // Upgrade any existing local .jpg QR code cards to the new scannable SP-XXX .png QR format
            val existingParts = sparePartDao.getAllSparePartsOnce()
            for (part in existingParts) {
                if (part.qrCodePath.isBlank() || part.qrCodePath.endsWith(".jpg")) {
                    val newQrPath = try {
                        QrCodeGenerator.generateAndSaveQrCode(context, part)
                    } catch (_: Exception) {
                        part.qrCodePath
                    }
                    sparePartDao.insertOrUpdate(part.copy(qrCodePath = newQrPath))
                }
            }
        }
    }

    suspend fun saveReport(
        report: TechnicianReport,
        usedSpareParts: List<UsedSparePartEntry> = emptyList(),
        deductStock: Boolean = true,
        reportJpgFile: File? = null,
        base64Jpg: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        dao.insertOrUpdate(report)
        if (deductStock && usedSpareParts.isNotEmpty()) {
            processUsedSparePartsAndDeductStock(usedSpareParts)
        }
        val url = getGasUrl()
        val syncResult = gasService.saveReportToGas(
            gasUrl = url,
            report = report,
            usedParts = usedSpareParts,
            deductStock = deductStock,
            reportJpgFile = reportJpgFile,
            reportJpgDataUrl = base64Jpg
        )
        if (syncResult.isSuccess) {
            syncFromGoogleSheets()
            Result.success(Unit)
        } else {
            Result.failure(syncResult.exceptionOrNull() ?: Exception("ซิงค์ใบงานไปที่ Google Sheets ไม่สำเร็จ"))
        }
    }

    suspend fun processUsedSparePartsAndDeductStock(usedEntries: List<UsedSparePartEntry>) = withContext(Dispatchers.IO) {
        val url = getGasUrl()
        for (entry in usedEntries) {
            val cleanName = entry.name.trim()
            if (cleanName.isEmpty() || cleanName == "-") continue
            val existing = sparePartDao.getSparePartByName(cleanName)
            if (existing != null) {
                val newQty = (existing.quantity - entry.quantityUsed).coerceAtLeast(0)
                val updated = existing.copy(
                    modelNumber = existing.modelNumber.ifBlank { entry.modelNumber },
                    photoPath = existing.photoPath.ifBlank { entry.photoPath },
                    quantity = newQty,
                    updatedAt = System.currentTimeMillis()
                )
                val qrPath = QrCodeGenerator.generateAndSaveQrCode(context, updated)
                val finalPart = updated.copy(qrCodePath = qrPath)
                sparePartDao.insertOrUpdate(finalPart)
            } else {
                // Not in stock list -> automatically add to spare parts stock database and generate QR Code
                val newId = generateNewSparePartId()
                val tempPart = SparePart(
                    id = newId,
                    name = cleanName,
                    modelNumber = entry.modelNumber,
                    unit = entry.unit.ifBlank { "ตัว" },
                    quantity = 0,
                    location = "คลังอะไหล่ TCKK (เพิ่มอัตโนมัติจากใบงาน)",
                    photoPath = entry.photoPath
                )
                val qrPath = QrCodeGenerator.generateAndSaveQrCode(context, tempPart)
                val newPart = tempPart.copy(qrCodePath = qrPath)
                sparePartDao.insertOrUpdate(newPart)
                if (url.isNotBlank()) {
                    gasService.savePartToGas(url, newPart)
                }
            }
        }
    }

    suspend fun saveSparePart(part: SparePart): Pair<SparePart, Boolean> = withContext(Dispatchers.IO) {
        val qrPath = QrCodeGenerator.generateAndSaveQrCode(context, part)
        val updatedPart = part.copy(
            qrCodePath = qrPath,
            updatedAt = System.currentTimeMillis()
        )
        sparePartDao.insertOrUpdate(updatedPart)
        val url = getGasUrl()
        val syncRes = gasService.savePartToGas(url, updatedPart)
        if (syncRes.isSuccess) {
            syncFromGoogleSheets()
        }
        val latest = sparePartDao.getSparePartById(updatedPart.id) ?: updatedPart
        latest to syncRes.isSuccess
    }

    suspend fun withdrawSpareParts(
        entries: List<UsedSparePartEntry>,
        operator: String = "",
        machineName: String = "",
        unitName: String = "",
        remarks: String = ""
    ): Result<Int> = withContext(Dispatchers.IO) {
        val url = getGasUrl()
        val nowDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val nowTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

        val matchedPartsAndEntries = mutableListOf<Pair<SparePart, UsedSparePartEntry>>()
        val payloadItems = mutableListOf<WithdrawPartItemPayload>()

        for (entry in entries) {
            val cleanName = entry.name.trim()
            if (cleanName.isEmpty() || cleanName == "-") continue
            val existing = sparePartDao.getSparePartByName(cleanName)
                ?: sparePartDao.getSparePartById(cleanName)
            if (existing != null) {
                matchedPartsAndEntries.add(existing to entry)
                payloadItems.add(
                    WithdrawPartItemPayload(
                        partId = existing.id,
                        partName = existing.name,
                        model = existing.modelNumber.ifBlank { entry.modelNumber },
                        qty = entry.quantityUsed.coerceAtLeast(1),
                        partUnit = existing.unit.ifBlank { entry.unit.ifBlank { "ตัว" } }
                    )
                )
            }
        }

        if (payloadItems.isEmpty()) {
            return@withContext Result.failure(Exception("ไม่พบรายการอะไหล่ที่เลือกในสต๊อก"))
        }

        // Send a SINGLE POST with action: "withdrawParts" (never call action: "savePart" separately)
        val gasResult = gasService.withdrawPartsToGas(
            gasUrl = url,
            withdrawDate = nowDate,
            requester = operator,
            machineName = machineName,
            unit = unitName,
            notes = remarks,
            items = payloadItems
        )

        if (gasResult.isFailure) {
            return@withContext Result.failure(
                gasResult.exceptionOrNull() ?: Exception("บันทึกรายการเบิกอะไหล่ลง Google Sheets ไม่สำเร็จ")
            )
        }

        // Backend succeeded: update local DB cache and immediately call GET ?action=read to sync parts & withdrawals
        val newRecords = mutableListOf<SparePartWithdrawalRecord>()
        for ((existing, entry) in matchedPartsAndEntries) {
            val newQty = (existing.quantity - entry.quantityUsed).coerceAtLeast(0)
            val tempUpdated = existing.copy(
                quantity = newQty,
                updatedAt = System.currentTimeMillis()
            )
            val qrPath = QrCodeGenerator.generateAndSaveQrCode(context, tempUpdated)
            val finalPart = tempUpdated.copy(qrCodePath = qrPath)
            sparePartDao.insertOrUpdate(finalPart)

            newRecords.add(
                SparePartWithdrawalRecord(
                    id = "W-${System.currentTimeMillis()}-${finalPart.id}-${(100..999).random()}",
                    partId = finalPart.id,
                    partName = finalPart.name,
                    modelNumber = finalPart.modelNumber,
                    quantityUsed = entry.quantityUsed,
                    unit = finalPart.unit.ifBlank { entry.unit.ifBlank { "ตัว" } },
                    remainingQty = finalPart.quantity,
                    operator = operator,
                    machineName = machineName,
                    unitName = unitName,
                    remarks = remarks,
                    date = nowDate,
                    time = nowTime,
                    sourceType = "WITHDRAW",
                    timestampMs = System.currentTimeMillis()
                )
            )
        }

        if (newRecords.isNotEmpty()) {
            val updatedList = (newRecords + _withdrawalHistory.value).take(150)
            _withdrawalHistory.value = updatedList
            saveWithdrawalHistoryToPrefs(updatedList)
        }

        // Immediately call GET ${API_URL}?action=read to refresh both parts and withdrawals from Google Sheets
        syncFromGoogleSheets()
        Result.success(payloadItems.size)
    }

    suspend fun deleteSparePart(id: String): Boolean = withContext(Dispatchers.IO) {
        sparePartDao.deleteById(id)
        val url = getGasUrl()
        val res = gasService.deletePartFromGas(url, id)
        if (res.isSuccess) {
            syncFromGoogleSheets()
        }
        res.isSuccess
    }

    suspend fun generateNewSparePartId(): String = withContext(Dispatchers.IO) {
        val all = sparePartDao.getAllSparePartsOnce()
        val maxNum = all.mapNotNull {
            it.id.removePrefix("SP-").toIntOrNull()
        }.maxOrNull() ?: all.size
        "SP-%03d".format(maxNum + 1)
    }

    suspend fun deleteReport(id: String): Boolean = withContext(Dispatchers.IO) {
        dao.deleteById(id)
        val url = getGasUrl()
        val res = gasService.deleteReportFromGas(url, id)
        if (res.isSuccess) {
            syncFromGoogleSheets()
        }
        res.isSuccess
    }

    suspend fun testGasConnection(rawUrl: String?): Result<com.example.data.remote.GasReadResult> = withContext(Dispatchers.IO) {
        val cleanUrl = GasSyncService.sanitizeApiUrl(rawUrl)
        val result = gasService.fetchAllFromGas(cleanUrl)
        result.onSuccess { readData ->
            mergeRemoteDataIntoLocalDb(readData)
        }
        result
    }

    private suspend fun mergeRemoteDataIntoLocalDb(readData: com.example.data.remote.GasReadResult) {
        if (readData.reports.isNotEmpty()) {
            val mergedReports = readData.reports.map { remote ->
                val local = dao.getReportById(remote.reportId)
                if (local != null) {
                    remote.copy(
                        photosBeforeJson = if (remote.photosBeforeJson != "[]" && remote.photosBeforeJson.isNotBlank()) remote.photosBeforeJson else local.photosBeforeJson,
                        photosAfterJson = if (remote.photosAfterJson != "[]" && remote.photosAfterJson.isNotBlank()) remote.photosAfterJson else local.photosAfterJson,
                        reportJpgUrl = remote.reportJpgUrl.ifBlank { local.reportJpgUrl }
                    )
                } else {
                    remote
                }
            }
            dao.insertAll(mergedReports)
        }

        if (readData.parts.isNotEmpty()) {
            val mergedParts = readData.parts.map { remotePart ->
                val localPart = sparePartDao.getSparePartById(remotePart.id)
                val resolvedPhoto = remotePart.photoPath.ifBlank { localPart?.photoPath ?: "" }
                val resolvedQr = when {
                    remotePart.qrCodePath.isNotBlank() -> remotePart.qrCodePath
                    !localPart?.qrCodePath.isNullOrBlank() -> localPart!!.qrCodePath
                    else -> try {
                        QrCodeGenerator.generateAndSaveQrCode(context, remotePart)
                    } catch (_: Exception) {
                        ""
                    }
                }
                remotePart.copy(
                    photoPath = resolvedPhoto,
                    qrCodePath = resolvedQr
                )
            }
            sparePartDao.insertAll(mergedParts)
        }

        if (readData.withdrawals.isNotEmpty()) {
            val syncedWithdrawals = readData.withdrawals.reversed()
            _withdrawalHistory.value = syncedWithdrawals
            saveWithdrawalHistoryToPrefs(syncedWithdrawals)
        }
    }

    suspend fun syncFromGoogleSheets(): Result<Int> = withContext(Dispatchers.IO) {
        val url = getGasUrl()
        if (url.isBlank()) {
            return@withContext Result.failure(Exception("กรุณาตั้งค่า Google Apps Script URL ก่อนซิงค์"))
        }
        val result = gasService.fetchAllFromGas(url)
        result.fold(
            onSuccess = { readData ->
                mergeRemoteDataIntoLocalDb(readData)
                Result.success(readData.reports.size + readData.parts.size)
            },
            onFailure = { err ->
                Result.failure(err)
            }
        )
    }

    suspend fun saveImageUriToInternalStorage(uri: Uri): String = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return@withContext ""
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()
            if (originalBitmap == null) return@withContext ""
            saveBitmapToInternalStorage(originalBitmap)
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }

    suspend fun saveBitmapToInternalStorage(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        try {
            val maxDim = 1280
            val w = bitmap.width
            val h = bitmap.height
            val scaledBitmap = if (w > maxDim || h > maxDim) {
                val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
                Bitmap.createScaledBitmap(bitmap, (w * ratio).toInt(), (h * ratio).toInt(), true)
            } else {
                bitmap
            }

            val dir = File(context.filesDir, "report_images").apply { mkdirs() }
            val file = File(dir, "IMG_${System.currentTimeMillis()}_${(100..999).random()}.jpg")
            FileOutputStream(file).use { out ->
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }

    fun generateNewReportId(currentCount: Int): String {
        val datePart = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())
        val seq = String.format(Locale.getDefault(), "%03d", currentCount + 1)
        return "TCKK-$datePart-$seq"
    }

    suspend fun exportCsv(reports: List<TechnicianReport>): File = withContext(Dispatchers.IO) {
        val headers = listOf(
            "รหัสใบงาน", "วันที่แจ้ง", "เวลาแจ้ง", "ประเภทงาน", "ผู้ปฏิบัติงาน",
            "ชื่อเครื่องจักร", "Unit", "สถานะ", "อาการเสีย/สาเหตุ",
            "วิธีการแก้ไข", "เวลาเริ่มซ่อม", "เวลาเสร็จสิ้น",
            "เวลาหยุดรวม(นาที)", "เวลาBreakdown(นาที)", "รายการอะไหล่ที่ใช้", "หมายเหตุ"
        )
        val sb = StringBuilder()
        sb.append("\uFEFF")
        sb.append(headers.joinToString(",")).append("\n")

        for (r in reports) {
            val row = listOf(
                r.reportId, r.reportDate, r.reportTime, r.jobType, r.operator,
                r.machineName, r.unit, r.status, r.problem,
                r.actionTaken, r.startTime, r.endTime,
                r.totalDurationMins.toString(), r.breakdownMins.toString(), r.spareParts, r.remarks
            ).map { "\"${it.replace("\"", "\"\"")}\"" }
            sb.append(row.joinToString(",")).append("\n")
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val file = File(dir, "TCKK_Maintenance_Reports_$dateStr.csv")
        file.writeText(sb.toString(), Charsets.UTF_8)
        file
    }

    private fun getDefaultSpareParts(): List<SparePart> = listOf(
        SparePart("SP-001", "การ์ด PLC", "FX3U-32MT/ES", "ใบ", 1, "ตู้ A-01 (โซน PLC & Control)"),
        SparePart("SP-002", "Reed SW", "D-A93 (SMC)", "ตัว", 1, "ตู้ B-02 (โซน Sensor)"),
        SparePart("SP-003", "Magnetic Contactor", "LC1D25M7 (220VAC)", "ตัว", 4, "ตู้ A-03 (โซนไฟฟ้ากำลัง)"),
        SparePart("SP-004", "Sensor Reflector", "E39-R1 (Omron)", "แผ่น", 6, "ตู้ B-01 (โซน Sensor)"),
        SparePart("SP-005", "Relay กระแสสูง 24VDC", "MY4N 24VDC", "ตัว", 5, "ตู้ A-02 (โซน Control)"),
        SparePart("SP-006", "สเปรย์ล้างหน้าสัมผัส (Contact Cleaner)", "Philips 390CCS", "กระป๋อง", 8, "ชั้น C-01 (วัสดุสิ้นเปลือง)"),
        SparePart("SP-007", "ท่อหดหุ้มสายไฟ", "Ø10mm (สีดำ)", "เมตร", 15, "ชั้น C-02 (อุปกรณ์สายไฟ)"),
        SparePart("SP-008", "สายไฟ VSF 1.5 sq.mm.", "VSF 1x1.5 sq.mm.", "เมตร", 50, "ชั้น C-02 (อุปกรณ์สายไฟ)"),
        SparePart("SP-009", "Photo Sensor E3Z-R61", "E3Z-R61 (Omron)", "ตัว", 1, "ตู้ B-01 (โซน Sensor)"),
        SparePart("SP-010", "Inverter Cooling Fan 24V", "24VDC 80x80x25mm", "ตัว", 3, "ตู้ A-04 (โซน Drive & Inverter)")
    )

    private fun getDefaultHistoricalReports(): List<TechnicianReport> = listOf(
        TechnicianReport("TCKK-20261122-057", "2026-11-22", "18:01", "PM", "Chaiya", "2FGR96", "LOADFORMER", "ซ่อมเสร็จสมบูรณ์", "เช็คความพร้อมก่อนเดินงาน", "-", "ไม่มีอะไรผิดปกติ", "17:00", "17:30", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261122-056", "2026-11-22", "17:58", "PM", "Chaiya", "3FGR100", "COUNTER", "ซ่อมเสร็จสมบูรณ์", "เคลียร์สายลมสายไฟที่ไม่ได้ใช้งานออก", "-", "ตัดสายไฟสายลมที่ไม่ได้ใช้ออกเพราะจะทำให้เกิดอันตราย", "13:00", "16:30", 210, 0, "-", "-"),
        TechnicianReport("TCKK-20261122-055", "2026-11-22", "17:54", "CM", "Chaiya", "CORRU", "OUT FEED", "ซ่อมเสร็จสมบูรณ์", "สายพานลูกกลิ้งส่งแผ่นไม่ทำงาน (ระบบเซฟตี้ทำงานการ์ดเซฟตี้ไม่ตรง)", "ระบบเซฟตี้ทำงานการ์ดเซฟตี้ไม่ตรง", "ขยับการ์ดเซฟตี้ให้ตรงและรีเซ็ตระบบ", "09:15", "09:30", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261122-054", "2026-11-22", "12:19", "CM", "Chaiya", "CORRU", "STACKER", "ซ่อมเสร็จสมบูรณ์", "แผ่นทับกันช่วงรอยต่อแผ่นลง стек (ตั้งระยะความห่างของแผ่นน้อยเกินไป)", "ตั้งระยะความห่างของแผ่นน้อยเกินไป", "ปรับตั้งระยะความห่างของแผ่นเพิ่มขึ้น", "10:15", "10:30", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261122-053", "2026-11-22", "10:07", "CM", "Chaiya", "CORRU", "SLITTER SCORER 1", "ซ่อมเสร็จสมบูรณ์", "ทับรอย 1 ไม่เปลี่ยนออเดอร์ (ระบบคำนวณระยะของเครื่องทับรอยผิดพลาดทำให้เครื่องไม่พร้อมเปลี่ยนออเดอร์)", "ระบบคำนวณระยะของเครื่องทับรอยผิดพลาดทำให้เครื่องไม่พร้อมเปลี่ยนออเดอร์", "ทำการปรับระยะของมีดและลูกทับรอยใหม่", "10:00", "10:15", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261121-052", "2026-11-21", "18:06", "PM", "Chaiya", "2FGR96", "LOADFORMER", "ซ่อมเสร็จสมบูรณ์", "เช็คความพร้อมของเครื่อง", "-", "เดินได้ปกติ", "16:30", "17:00", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261121-051", "2026-11-21", "18:04", "CM", "Chaiya", "3FGR100", "INFEED", "ซ่อมเสร็จสมบูรณ์", "ลูกกลิ้งส่งแผ่นเข้าเครื่องไม่หมุน (โอเวอร์โหลดลูกกลิ้งส่งแผ่นทริป)", "โอเวอร์โหลดลูกกลิ้งส่งแผ่นทริป", "รีเซ็ตโอเวอร์โหลด", "15:15", "15:30", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261121-050", "2026-11-21", "15:08", "CM", "Chaiya", "3FGR100", "TYING", "ซ่อมเสร็จสมบูรณ์", "เครื่องมัด error (สายไฟเซนเซอร์เช็คโฮมขาด)", "สายไฟเซนเซอร์เช็คโฮมขาด", "ต่อสายไฟเซนเซอร์ใหม่", "14:45", "15:15", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261121-049", "2026-11-21", "15:05", "CM", "Chaiya", "3FGR100", "SLOT", "ซ่อมเสร็จสมบูรณ์", "คอลโทรลสั่งเปิด-ปิดเครื่องไม่ได้ (ขั้วสายไฟหลวม)", "ขั้วสายไฟหลวม", "ถอดเสียบขั้วสายไฟใหม่", "13:00", "14:00", 60, 0, "-", "-"),
        TechnicianReport("TCKK-20261121-048", "2026-11-21", "12:12", "CM", "Chaiya", "3FGR100", "SLOT", "ซ่อมเสร็จสมบูรณ์", "ล็อกยูนิตไม่ได้ (โซลินอยด์วาล์วล็อกยูนิตค้าง)", "โซลินอยด์วาล์วล็อกยูนิตค้าง", "ถอดโซลินอยด์วาล์วออกมาทำความสะอาด", "11:15", "11:45", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261121-047", "2026-11-21", "12:08", "CM", "Chaiya", "3FGR100", "COUNTER", "ซ่อมเสร็จสมบูรณ์", "สายพานส่งแผ่นไม่ออโต้ (เซนเซอร์นับแผ่นฝุ่นเกาะ)", "เซนเซอร์นับแผ่นฝุ่นเกาะ", "เช็ดทำความสะอาดเซนเซอร์", "10:15", "10:30", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261121-046", "2026-11-21", "09:11", "CM", "Chaiya", "CORRU", "SINGLE FACER C/F", "ซ่อมเสร็จสมบูรณ์", "กดเร่ง-ลดความเร็วของซิงเกิ้ลไม่ได้ (การ์ด PLC เออเร่อ)", "การ์ด PLC เออเร่อ", "ทำการรีเซ็ต PLC ใหม่", "08:45", "09:15", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261121-045", "2026-11-21", "02:34", "PM", "Jara", "3FGR100", "FOLDER GLUER", "ซ่อมเสร็จสมบูรณ์", "พัดลมระบายความร้อนตู้ไฟไม่หมุน", "-", "เปลี่ยนพัดลมใหม่", "21:30", "22:30", 60, 0, "Inverter Cooling Fan 24V (1 ตัว)", "-"),
        TechnicianReport("TCKK-20261120-044", "2026-11-20", "02:33", "CM", "Jara", "2FGR96", "LOADFORMER", "ซ่อมเสร็จสมบูรณ์", "แผ่นดันงานไม่สุด", "-", "แก้ไขเซ็นเซอร์", "23:00", "23:15", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261119-043", "2026-11-19", "02:31", "CM", "Jara", "3FGR100", "TYING", "ซ่อมเสร็จสมบูรณ์", "เครื่องมัด มัดงานไม่แน่น", "-", "ทำความสะอาดชุดมัด ตั้งไฟเบอร์เช็คเชือก", "23:30", "23:45", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261117-042", "2026-11-17", "19:33", "CM", "Chaiya", "2FGR96", "LOADFORMER", "ซ่อมเสร็จสมบูรณ์", "ไม่ออโต้ (ขั้วสายไฟหลวม)", "ขั้วสายไฟหลวม", "ขันขั้วสายไฟให้แน่น", "13:30", "14:00", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261117-041", "2026-11-17", "19:31", "CM", "Chaiya", "CORRU", "SLITTER SCORER 1", "ซ่อมเสร็จสมบูรณ์", "มีดตัดและลูกทับรอยไม่เปลี่ยนออเดอร์ (ระบบคำนวณระยะผิดพลาด)", "ระบบคำนวณระยะผิดพลาด", "ปรับระยะมีดและลูกทับรอยใหม่", "15:15", "15:45", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261117-040", "2026-11-17", "19:29", "CM", "Chaiya", "4FG115", "PREFEEDER", "ซ่อมเสร็จสมบูรณ์", "ชุดยกแผ่นไม่ทำงาน (เซนเซอร์เช็คชุดดันแผ่นค้าง)", "เซนเซอร์เช็คชุดดันแผ่นค้าง", "ปรับตั้งเซนเซอร์ใหม่", "08:15", "08:30", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261116-039", "2026-11-16", "19:27", "PM", "Chaiya", "2FGR96", "LOADFORMER", "ซ่อมเสร็จสมบูรณ์", "ตรวจเช็คความพร้อมของเครื่อง", "-", "เดินงานได้ปกติ", "16:00", "16:30", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261116-038", "2026-11-16", "19:24", "PM", "Chaiya", "4FG115", "INFEED", "ซ่อมเสร็จสมบูรณ์", "เซนเซอร์สายพานลูกกลิ้งหลุด", "-", "ยึดเซนเซอร์ใหม่", "13:30", "14:00", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261116-037", "2026-11-16", "19:18", "CM", "Chaiya", "CORRU", "STACKER", "ซ่อมเสร็จสมบูรณ์", "แผ่นไม่ตัดออก стек (ตั้งระยะความห่างของแผ่นน้อยเกินไปทำให้เซนเซอร์มองไม่เห็นช่วงจังหวะแผ่นห่าง)", "ตั้งระยะความห่างของแผ่นน้อยเกินไปทำให้เซนเซอร์มองไม่เห็นช่วงจังหวะแผ่นห่าง", "ปรับตั้งระยะความห่างของแผ่นเพิ่มขึ้น", "10:15", "10:45", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261114-036", "2026-11-14", "06:50", "CM", "Jara", "TRANSFER CAR", "TRANSFER CAR ลูกฟูก", "ซ่อมชั่วคราว", "รางหมุนเอง sw เสีย", "-", "ถอดสายสัญญาณออกรอบแก้ไขใหม่อีกที", "21:00", "21:30", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261113-035", "2026-11-13", "06:48", "CM", "Jara", "2FGR96", "TYING", "ซ่อมชั่วคราว", "เครื่องมัด dr มัดหลุด", "-", "ปรับตั้งไฟเบอร์ตรวจเช็คเชือก", "01:30", "01:45", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261110-034", "2026-11-10", "06:45", "CM", "Jara", "4FG115", "INFEED", "ซ่อมเสร็จสมบูรณ์", "ไม่ทำงาน auto", "-", "ตั้งเซ็นเซอร์ใหม่", "21:00", "21:15", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261108-033", "2026-11-08", "06:40", "CM", "Jara", "3FGR100", "TYING", "ซ่อมเสร็จสมบูรณ์", "เครื่องมัด 1 ไม่คล้องเชือก", "-", "ทำความสะอาด ตั้งไฟเบอร์ใหม่", "03:00", "03:30", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261108-032", "2026-11-08", "12:12", "CM", "Chaiya", "2FGR96", "LOADFORMER", "ซ่อมเสร็จสมบูรณ์", "ใบพัดตั้งฉากไม่ทำงาน (เซนเซอร์เช็คตำแหน่งใบพัดเสีย)", "เซนเซอร์เช็คตำแหน่งใบพัดเสีย", "ทำการแก้ไขเปลี่ยนเซนเซอร์ใหม่", "11:00", "11:30", 30, 0, "Photo Sensor E3Z-R61 (1 ตัว)", "-"),
        TechnicianReport("TCKK-20261108-031", "2026-11-08", "06:35", "CM", "Jara", "3FGR100", "COUNTER", "ซ่อมเสร็จสมบูรณ์", "ก้านตบหน้า ไม่ทำงาน", "-", "สายสัญญาณหลวม ทำการแก้ไขให้แน่น", "01:00", "01:15", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261107-030", "2026-11-07", "23:14", "CM", "Chaiya", "2FGR96", "LOADFORMER", "ซ่อมเสร็จสมบูรณ์", "ชุดดันงานออกไม่ทำงาน (ปลั๊กเสียบโซลินอยด์วาล์วหลวม)", "ปลั๊กเสียบโซลินอยด์วาล์วหลวม", "ถอดเสียบปลั๊กโซลินอยด์วาล์วใหม่และขันน็อตยึด", "13:00", "13:30", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261107-029", "2026-11-07", "23:12", "PM", "Chaiya", "3FGR100", "ROBOT", "ซ่อมเสร็จสมบูรณ์", "ย้ายสายสัญญาณอินเตอร์ล็อคโรบอท", "-", "เดินสายไฟใหม่", "08:30", "12:00", 210, 0, "สายไฟ VSF 1.5 sq.mm. (5 เมตร)", "-"),
        TechnicianReport("TCKK-20261106-028", "2026-11-06", "23:06", "PM", "Chaiya", "2FGR96", "LOADFORMER", "ซ่อมเสร็จสมบูรณ์", "เช็คความพร้อมของเครื่อง", "-", "เดินงานได้ปกติ", "16:30", "17:00", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261106-027", "2026-11-06", "23:03", "PM", "Chaiya", "3FGR100", "ROBOT", "ซ่อมเสร็จสมบูรณ์", "ย้ายสายไฟสัญญาณอินเตอร์ล็อคของโรบอท", "-", "เดินสายไฟใหม่", "09:00", "16:00", 420, 0, "-", "-"),
        TechnicianReport("TCKK-20261106-026", "2026-11-06", "22:55", "CM", "Chaiya", "2FGR96", "COUNTER", "ซ่อมเสร็จสมบูรณ์", "แขนรับแผ่นขึ้นสุดลงไม่ได้ (ลิมิตสวิตช์เช็คแขนรับแผ่นขึ้นสุดค้าง)", "ลิมิตสวิตช์เช็คแขนรับแผ่นขึ้นสุดค้าง", "ฉีดโซแน็กและปรับตั้งลิมิตสวิตช์ใหม่", "08:30", "08:45", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261106-025", "2026-11-06", "06:40", "CM", "Jara", "CORRU", "STACKER", "ซ่อมเสร็จสมบูรณ์", "Stacker ไม่ออโต้", "-", "เปลี่ยนการ์ด PLC 1 ใบ เนื่องจากเสีย", "22:30", "23:00", 30, 0, "การ์ด PLC (1 ใบ)", "เบิกจากตู้ A-01"),
        TechnicianReport("TCKK-20261105-024", "2026-11-05", "22:52", "PM", "Chaiya", "3FM115", "STACKER", "ซ่อมเสร็จสมบูรณ์", "เช็คความพร้อมของเครื่องก่อนเดินงาน", "-", "เดินงานได้ปกติ", "16:30", "17:00", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261105-023", "2026-11-05", "22:47", "PM", "Chaiya", "2FGR96", "LOADFORMER", "ซ่อมเสร็จสมบูรณ์", "ตรวจเช็คความพร้อมก่อนเดินงาน", "-", "เดินงานได้ปกติ", "16:00", "16:30", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261105-022", "2026-11-05", "22:44", "CM", "Chaiya", "3FGR100", "ROBOT", "ซ่อมเสร็จสมบูรณ์", "โรบอทไม่วางแผ่นไม้ (เซนเซอร์เช็คแผ่นไม้ค้าง)", "เซนเซอร์เช็คแผ่นไม้ค้าง", "ปรับตั้งเซนเซอร์เช็คแผ่นไม้ใหม่", "15:15", "15:45", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261105-021", "2026-11-05", "22:42", "CM", "Chaiya", "3FM115", "FEED", "ซ่อมเสร็จสมบูรณ์", "ตั้งจำนวนแผ่นที่จะผลิตไม่ได้ (หน้าจอทัชสกรีนค้าง)", "หน้าจอทัชสกรีนค้าง", "ทำการปิดและเปิดพาวเวอร์ซัพพลายของหน้าจอใหม่", "14:45", "15:00", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261105-020", "2026-11-05", "22:38", "CM", "Chaiya", "2FGR96", "INFEED", "ซ่อมเสร็จสมบูรณ์", "สายพานส่งแผ่นไม่ทำงาน (เซนเซอร์เช็คแผ่นค้าง)", "เซนเซอร์เช็คแผ่นค้าง", "เป่าฝุ่นทำความสะอาดเซนเซอร์และแผ่นสะท้อน", "14:15", "14:30", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261105-019", "2026-11-05", "22:35", "CM", "Chaiya", "4FG115", "LOADFORMER", "ซ่อมเสร็จสมบูรณ์", "ใบพัดตบแผ่นไม่ทำงาน (เซนเซอร์เช็คตำแหน่งใบพัดหลวมทำให้ขยับไม่ตรงตำแหน่ง)", "เซนเซอร์เช็คตำแหน่งใบพัดหลวมทำให้ขยับไม่ตรงตำแหน่ง", "ปรับตั้งเซนเซอร์ให้ตรงและขันน็อตให้แน่น", "13:15", "13:30", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261105-018", "2026-11-05", "22:31", "CM", "Chaiya", "3FGR100", "SLOT", "ซ่อมเสร็จสมบูรณ์", "ปลดล็อกยูนิตไม่ได้ (โซลินอยด์วาล์วปลดล็อกยูนิตค้าง)", "โซลินอยด์วาล์วปลดล็อกยูนิตค้าง", "ถอดโซลินอยด์วาล์วออกมาทำความสะอาด", "11:15", "11:45", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261105-017", "2026-11-05", "22:28", "CM", "Chaiya", "CORRU", "STACKER", "ซ่อมเสร็จสมบูรณ์", "สายพาน стек ล่างไม่ทำงาน (ขาตั้งเซนเซอร์เช็คแผ่น стек ล่างหักทำให้เซนเซอร์ไม่ตรงแผ่นสะท้อน)", "ขาตั้งเซนเซอร์เช็คแผ่น стек ล่างหักทำให้เซนเซอร์ไม่ตรงแผ่นสะท้อน", "ทำการเชื่อมขาเซนเซอร์ใหม่และปรับตั้งเซนเซอร์ให้ตรงแผ่นสะท้อน", "09:15", "09:45", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261105-016", "2026-11-05", "22:21", "CM", "Chaiya", "4FG115", "COUNTER", "ซ่อมเสร็จสมบูรณ์", "ปรับตั้งความเร็วสายพานส่งแผ่นไม่ได้ (สายไฟโพเทนชิโอมิเตอร์ขาด)", "สายไฟโพเทนชิโอมิเตอร์ขาด", "ทำการบัดกรีสายไฟใหม่", "08:30", "08:45", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261105-015", "2026-11-05", "06:34", "CM", "Jara", "2FGR96", "LOADFORMER", "ซ่อมเสร็จสมบูรณ์", "กดหยุดกระดานยกงานไม่ได้", "-", "ซ่อมแก้ไขปุ่มกด", "04:00", "04:30", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261105-014", "2026-11-05", "06:32", "CM", "Jara", "2FGR96", "LOADFORMER", "ซ่อมเสร็จสมบูรณ์", "ชุดกลับตั้ง ไม่ทำงานออโต้", "-", "ทำการเปลี่ยน Reed SW 1 ตัว", "22:30", "23:15", 45, 0, "Reed SW (1 ตัว)", "เบิกจากตู้ B-02"),
        TechnicianReport("TCKK-20261103-013", "2026-11-03", "22:55", "CM", "Jara", "3FGR100", "COUNTER", "ซ่อมเสร็จสมบูรณ์", "ชุดตบหน้าไม่ทำงาน", "-", "สายไฟหลวม ทำการแก้ไขย้ำสายใหม่", "13:00", "13:15", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261103-012", "2026-11-03", "22:52", "CM", "Jara", "3FGR100", "TYING", "ซ่อมเสร็จสมบูรณ์", "เครื่องมัด1 เชือกไม่แน่น", "-", "ทำความสะอาดชุดมัด ตั้งไฟเบอร์เช็คเชือก", "10:15", "10:30", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261101-011", "2026-11-01", "22:45", "CM", "Jara", "2FGR96", "COUNTER", "ซ่อมเสร็จสมบูรณ์", "ลมเป่าหัวงานไม่ทำงาน", "-", "เปลี่ยนโซลินอยด์วาล์วใหม่", "14:00", "14:30", 30, 0, "-", "-"),
        TechnicianReport("TCKK-20261031-010", "2026-10-31", "22:43", "CM", "Jara", "2FGR96", "COUNTER", "ซ่อมเสร็จสมบูรณ์", "ลิฟท์ไม่ขึ้น", "-", "แก้ไขเซ็นเซอร์ลิฟท์", "14:30", "14:45", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261030-009", "2026-10-30", "22:39", "CM", "Jara", "4FG115", "COUNTER", "ซ่อมเสร็จสมบูรณ์", "แขนรับงานไม่ลง", "-", "ปรับตั้งลิมิตสวิตช์ใหม่", "11:00", "11:15", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261030-008", "2026-10-30", "22:36", "CM", "Jara", "2FGR96", "LOADFORMER", "ซ่อมเสร็จสมบูรณ์", "ชุดดันงานไม่ออโต้", "-", "ปรับตั้งเซ็นเซอร์ใหม่", "09:15", "09:30", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261029-007", "2026-10-29", "22:34", "CM", "Jara", "3FGR100", "TYING", "ซ่อมเสร็จสมบูรณ์", "เครื่องมัด 1 ไม่มัด", "-", "แก้ไขเซ็นเซอร์หน้าเครื่องมัด", "15:00", "15:15", 15, 0, "-", "-"),
        TechnicianReport("TCKK-20261028-006", "2026-10-28", "18:35", "CM", "Jatvrit", "CORRU", "DOUBLE FACER", "ซ่อมเสร็จสมบูรณ์", "มอเตอร์ปรับแรงกดลูกกลิ้ง #2 ทริป (แมกเนติกค้าง)", "แมกเนติกค้าง", "เปลี่ยนแมกเนติกใหม่และรีเซ็ตโอเวอร์โหลด", "15:00", "16:30", 90, 90, "Magnetic Contactor (1 ตัว)", "-"),
        TechnicianReport("TCKK-20261026-005", "2026-10-26", "06:28", "CM", "Jara", "4FG115", "INFEED", "ซ่อมเสร็จสมบูรณ์", "สายพานไม่ทำงานออโต้ (ฝุ่นเกาะเซ็นเซอร์และแผ่นสะท้อน)", "ฝุ่นเกาะเซ็นเซอร์และแผ่นสะท้อน", "ทำความสะอาดเซ็นเซอร์และเปลี่ยนแผ่นสะท้อนใหม่", "21:30", "21:45", 15, 15, "Sensor Reflector (1 แผ่น)", "-"),
        TechnicianReport("TCKK-20261025-004", "2026-10-25", "18:45", "EM", "Vattana", "CORRU", "CUTOFF", "ซ่อมเสร็จสมบูรณ์", "เครื่องตัด Cutoff หยุดกะทันหัน (ฟิวส์ชุดควบคุมขาดจากกระแสเกินช่วงเร่งสปีด)", "ฟิวส์ชุดควบคุมขาดจากกระแสเกินช่วงเร่งสปีด", "เปลี่ยนรีเลย์กระแสสูงและตรวจสอบชุดไดร์ฟ", "13:00", "14:45", 105, 105, "Relay กระแสสูง 24VDC (1 ตัว)", "-"),
        TechnicianReport("TCKK-20261024-003", "2026-10-24", "17:10", "PM", "Preecha", "3FGR100", "FEED", "ซ่อมเสร็จสมบูรณ์", "ตรวจเช็คระบบไฟฟ้าและทำความสะอาดตู้คอนโทรลตามแผน PM (ฝุ่นละอองสะสมในตู้คอนโทรล)", "ฝุ่นละอองสะสมในตู้คอนโทรล", "เป่าฝุ่น ขันน็อตเทอร์มินอล และฉีดสเปรย์ล้างหน้าสัมผัส", "09:00", "11:00", 120, 0, "สเปรย์ล้างหน้าสัมผัส (Contact Cleaner) (1 กระป๋อง)", "-"),
        TechnicianReport("TCKK-20261023-002", "2026-10-23", "18:20", "CM", "Chaiya", "2FGR96", "TYING", "ซ่อมเสร็จสมบูรณ์", "เครื่องมัดไม่ทำงาน (สายสัญญาณเซนเซอร์เช็คตำแหน่งหลวม)", "สายสัญญาณเซนเซอร์เช็คตำแหน่งหลวม", "เข้าหัวสายไฟใหม่และปรับตั้งระยะเซนเซอร์", "14:00", "14:30", 30, 15, "ท่อหดหุ้มสายไฟ (1 เมตร)", "-"),
        TechnicianReport("TCKK-20261022-001", "2026-10-22", "06:15", "CM", "Jara", "4FG115", "COUNTER", "ซ่อมเสร็จสมบูรณ์", "สายพานส่งแผ่นไม่ทำงาน (โอเวอร์โหลดทริปเนื่องจากลูกปืนฝืด)", "โอเวอร์โหลดทริปเนื่องจากลูกปืนฝืด", "ทำการรีเซ็ตโอเวอร์โหลดและหยอดน้ำมันหล่อลื่น", "01:00", "01:30", 30, 30, "-", "-")
    )
}
