package com.example.data.remote

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.data.model.SparePart
import com.example.data.model.SparePartWithdrawalRecord
import com.example.data.model.TechnicianReport
import com.example.data.model.UsedSparePartEntry
import com.example.ui.utils.QrCodeGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class GasReadResult(
    val reports: List<TechnicianReport>,
    val parts: List<SparePart>,
    val withdrawalsCount: Int = 0,
    val withdrawals: List<SparePartWithdrawalRecord> = emptyList()
)

data class WithdrawPartItemPayload(
    val partId: String,
    val partName: String,
    val model: String,
    val qty: Int,
    val partUnit: String
)

class GasSyncService {
    companion object {
        const val DEFAULT_API_URL =
            "https://script.google.com/macros/s/AKfycbw5rNANRleZdUUFdleuE4zyEh_VCKutztPAkinZFQFj-rI3HUCF5zGE48fZgdKQKMLGnw/exec"

        private const val LEGACY_DEFAULT_API_URL =
            "https://script.google.com/macros/s/AKfycbxd2slh_XiXswO1FzbV-NdRjNaHXr--PdafC7BsbEi7tjeRufgt70R8PHU61CJJ4By_cg/exec"

        const val REPORT_DRIVE_FOLDER_ID = "1wKTZrzmVHUjEXZAmZOG3m9MEmdDlBBSF"
        const val SPARE_PART_DRIVE_FOLDER_ID = "1_0it_s8XGmbuKyiGwAulxRU9Oq-PJWCS"
        const val WORKSHEET_REPORTS = "Maintenance_tckk"
        const val WORKSHEET_SPARE_PARTS = "รายการสต๊อกอะไหล่"

        /**
         * Cleans & normalizes the Google Apps Script Web App URL:
         * - Safely handles null, blank, "null", "undefined"
         * - Trims whitespace, brackets, and quotes
         * - Strips any trailing query string (?action=...) or fragment (#...)
         * - Keeps only up to `/exec`
         */
        fun sanitizeApiUrl(rawUrl: String?): String {
            if (rawUrl.isNullOrBlank()) return DEFAULT_API_URL
            var cleaned = rawUrl.trim()
                .removePrefix("[")
                .removeSuffix("]")
                .removeSurrounding("\"")
                .removeSurrounding("'")
                .trim()
            if (cleaned.isBlank() || cleaned.equals("null", ignoreCase = true) || cleaned.equals("undefined", ignoreCase = true)) {
                return DEFAULT_API_URL
            }

            // Strip query string and fragment
            cleaned = cleaned.substringBefore("?").substringBefore("#").trim()

            // Keep only up to /exec if present
            val execIndex = cleaned.indexOf("/exec")
            if (execIndex != -1) {
                cleaned = cleaned.substring(0, execIndex + 5)
            }

            if (cleaned.isBlank() || cleaned == LEGACY_DEFAULT_API_URL) {
                return DEFAULT_API_URL
            }
            return cleaned
        }

        /**
         * Removes Tab (\t) characters and trims whitespace from every text field before sending.
         */
        fun cleanText(raw: String?): String {
            if (raw == null) return ""
            return raw.replace("\t", " ").trim()
        }

        /**
         * Converts Google Drive sharing/open/uc URLs with `id=...` or `/d/{ID}` into
         * `https://lh3.googleusercontent.com/d/{ID}=w800` so images render directly without CORS/blocking.
         */
        fun formatDriveImageUrl(rawUrl: String?): String {
            if (rawUrl.isNullOrBlank()) return ""
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty() || trimmed == "-" || trimmed.equals("null", ignoreCase = true) || trimmed.equals("undefined", ignoreCase = true)) {
                return ""
            }

            // If it's a local file path or data URL, return as-is
            if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                return trimmed
            }
            if (trimmed.contains("lh3.googleusercontent.com/d/")) {
                return if (trimmed.contains("=w")) trimmed else "$trimmed=w800"
            }

            // Match id=... query parameter
            val idParamMatch = Regex("[?&]id=([a-zA-Z0-9_-]+)").find(trimmed)
            if (idParamMatch != null) {
                val id = idParamMatch.groupValues[1]
                if (id.isNotBlank()) {
                    return "https://lh3.googleusercontent.com/d/$id=w800"
                }
            }

            // Match /d/{ID} or /file/d/{ID}
            val pathMatch = Regex("/d/([a-zA-Z0-9_-]+)").find(trimmed)
            if (pathMatch != null) {
                val id = pathMatch.groupValues[1]
                if (id.isNotBlank()) {
                    return "https://lh3.googleusercontent.com/d/$id=w800"
                }
            }

            return trimmed
        }

        /**
         * Resizes a Bitmap so its width does not exceed [maxWidth] (default 900px).
         */
        fun resizeBitmapMaxWidth(bitmap: Bitmap, maxWidth: Int = 900): Bitmap {
            val w = bitmap.width
            val h = bitmap.height
            if (w <= 0 || h <= 0 || w <= maxWidth) return bitmap
            val ratio = maxWidth.toFloat() / w.toFloat()
            val targetH = (h * ratio).toInt().coerceAtLeast(1)
            return Bitmap.createScaledBitmap(bitmap, maxWidth, targetH, true)
        }

        /**
         * Compresses a Bitmap to JPEG Data URL (`data:image/jpeg;base64,...`) with max width 900px and quality 78 (0.78).
         */
        fun bitmapToJpegDataUrl(bitmap: Bitmap, maxWidth: Int = 900, quality: Int = 78): String {
            val resized = resizeBitmapMaxWidth(bitmap, maxWidth)
            val baos = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            return "data:image/jpeg;base64,$b64"
        }

        /**
         * Compresses a Bitmap to JPEG Data URL (`data:image/jpeg;base64,...`) for QR Code upload (max width 900px, quality 78).
         */
        fun bitmapToQrDataUrl(bitmap: Bitmap, maxWidth: Int = 900, quality: Int = 78): String {
            return bitmapToJpegDataUrl(bitmap, maxWidth, quality)
        }

        /**
         * Loads a local image file, resizes width to <= 900px, compresses as JPEG quality 78 (0.78),
         * and returns `data:image/jpeg;base64,...`.
         */
        fun fileToCompressedJpegDataUrl(path: String?, maxWidth: Int = 900, quality: Int = 78): String? {
            return try {
                if (path.isNullOrBlank()) return null
                val cleanPath = path.trim()
                if (cleanPath.startsWith("data:image/")) return cleanPath
                if (cleanPath.startsWith("http://") || cleanPath.startsWith("https://")) return null
                val file = File(cleanPath)
                if (!file.exists()) return null
                val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return null
                bitmapToJpegDataUrl(bitmap, maxWidth, quality)
            } catch (e: Exception) {
                Log.e("GasSyncService", "fileToCompressedJpegDataUrl error", e)
                null
            }
        }

        /**
         * Generates a QR code bitmap from [part], resizes width to <= 900px,
         * and encodes as compressed JPEG Data URL (`data:image/jpeg;base64,...`, quality 78).
         */
        fun qrFileOrPartToDataUrl(part: SparePart, maxWidth: Int = 900, quality: Int = 78): String {
            return try {
                val generated = QrCodeGenerator.generateSparePartQrBitmap(part)
                bitmapToQrDataUrl(generated, maxWidth, quality)
            } catch (e: Exception) {
                Log.e("GasSyncService", "qrFileOrPartToDataUrl error", e)
                ""
            }
        }

        private fun diagnoseNonJsonResponse(rawBody: String): String {
            val trimmed = rawBody.trim()
            if (trimmed.isEmpty()) {
                return "ไม่ได้รับข้อมูลตอบกลับจาก Google Apps Script (Empty Response)"
            }
            val lower = trimmed.lowercase()
            return when {
                lower.contains("accounts.google.com") || lower.contains("servicelogin") || lower.contains("sign in") ->
                    "ไม่สามารถเข้าถึง Google Apps Script ได้: กรุณาตั้งค่าการ Deploy (Manage Deployments) ให้สิทธิ์ Who has access เป็น 'Anyone' (ทุกคน)"
                lower.contains("script function not found: doget") ->
                    "ไม่พบฟังก์ชัน doGet(e) ใน Google Apps Script กรุณาคัดลอกโค้ด Apps Script ไปวางและกด Deploy ใหม่"
                lower.contains("script function not found: dopost") ->
                    "ไม่พบฟังก์ชัน doPost(e) ใน Google Apps Script กรุณาคัดลอกโค้ด Apps Script ไปวางและกด Deploy ใหม่"
                lower.contains("page not found") || lower.contains("unable to open the file") ->
                    "ลิงก์ Google Apps Script Web App ไม่ถูกต้อง กรุณาตรวจสอบลิงก์ที่ลงท้ายด้วย /exec"
                trimmed.startsWith("<!doctype") || trimmed.startsWith("<html") || trimmed.startsWith("<") ->
                    "เซิร์ฟเวอร์ส่งหน้าเว็บ HTML กลับมาแทน JSON กรุณาตรวจสอบว่าลิงก์ลงท้ายด้วย /exec และเปิดสิทธิ์ Web App เป็น Anyone"
                else ->
                    "รูปแบบข้อมูลไม่ถูกต้อง (ไม่ได้รับ JSON จาก Google Apps Script)"
            }
        }
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    // Central Content-Type required by Google Apps Script to avoid CORS preflight / blocks
    private val textPlainMediaType = "text/plain;charset=utf-8".toMediaType()

    /**
     * Central POST helper to Google Apps Script Web App:
     * - Uses `method: "POST"`, `redirect: "follow"`
     * - Uses `Content-Type: text/plain;charset=utf-8` (no application/json, no custom headers)
     * - Reads response text first, checks for HTML/permission error, parses JSON, and verifies `json.status === "success"`
     */
    suspend fun postToGAS(
        url: String?,
        payload: JSONObject
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = sanitizeApiUrl(url)
            val requestBody = payload.toString().toRequestBody(textPlainMediaType)
            val request = Request.Builder()
                .url(cleanUrl)
                .header("Content-Type", "text/plain;charset=utf-8")
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                var finalBody: String
                if (response.code in 301..308) {
                    val location = response.header("Location")
                    if (!location.isNullOrBlank()) {
                        val redirectReq = Request.Builder().url(location).get().build()
                        client.newCall(redirectReq).execute().use { redirectedResp ->
                            finalBody = redirectedResp.body?.string() ?: ""
                        }
                    } else {
                        finalBody = response.body?.string() ?: ""
                    }
                } else {
                    finalBody = response.body?.string() ?: ""
                }

                val text = finalBody.trim()
                if (text.isEmpty() || text.startsWith("<")) {
                    return@withContext Result.failure(Exception(diagnoseNonJsonResponse(text)))
                }

                val json = try {
                    JSONObject(text)
                } catch (_: Exception) {
                    return@withContext Result.failure(Exception(diagnoseNonJsonResponse(text)))
                }

                val status = json.optString("status")
                if (status == "success") {
                    Result.success(json)
                } else {
                    val msg = json.optString("message", json.optString("error", "บันทึกไม่สำเร็จ"))
                    Result.failure(Exception(msg.ifBlank { "บันทึกไม่สำเร็จ" }))
                }
            }
        } catch (e: Exception) {
            Log.e("GasSyncService", "postToGAS error", e)
            Result.failure(e)
        }
    }

    private fun photoJsonArrayToCompressedDataUrlArray(photosJson: String?): JSONArray {
        val result = JSONArray()
        if (photosJson.isNullOrBlank()) return result
        try {
            val arr = JSONArray(photosJson)
            for (i in 0 until arr.length()) {
                val path = arr.optString(i)
                val dataUrl = fileToCompressedJpegDataUrl(path, maxWidth = 900, quality = 78)
                if (!dataUrl.isNullOrBlank()) {
                    result.put(dataUrl)
                }
            }
        } catch (_: Exception) {}
        return result
    }

    /**
     * A. Save or Edit Maintenance Report (`action: "saveReport"`)
     * Cleans all Tab (\t) characters and compresses images to maxWidth 900px, JPEG quality 0.78.
     */
    suspend fun saveReportToGas(
        gasUrl: String?,
        report: TechnicianReport,
        usedParts: List<UsedSparePartEntry>,
        deductStock: Boolean,
        reportJpgFile: File? = null,
        reportJpgDataUrl: String? = null
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        val beforeDataUrlArr = photoJsonArrayToCompressedDataUrlArray(report.photosBeforeJson)
        val afterDataUrlArr = photoJsonArrayToCompressedDataUrlArray(report.photosAfterJson)

        val finalReportJpgDataUrl = when {
            reportJpgFile != null && reportJpgFile.exists() ->
                fileToCompressedJpegDataUrl(reportJpgFile.absolutePath, maxWidth = 900, quality = 78) ?: ""
            !reportJpgDataUrl.isNullOrBlank() && reportJpgDataUrl.startsWith("data:image/") -> reportJpgDataUrl
            !reportJpgDataUrl.isNullOrBlank() -> "data:image/jpeg;base64,$reportJpgDataUrl"
            else -> ""
        }

        val usedPartsArray = JSONArray().apply {
            usedParts.forEach { entry ->
                val cleanName = cleanText(entry.name)
                if (cleanName.isNotEmpty() && cleanName != "-") {
                    put(
                        JSONObject().apply {
                            put("name", cleanName)
                            put("model", cleanText(entry.modelNumber))
                            put("unit", cleanText(entry.unit).ifBlank { "ตัว" })
                            put("qty", entry.quantityUsed)
                        }
                    )
                }
            }
        }

        val payload = JSONObject().apply {
            put("action", "saveReport")
            put("deductStock", deductStock)
            put("Report_ID", cleanText(report.reportId))
            put("Report_Date", cleanText(report.reportDate))
            put("Report_Time", cleanText(report.reportTime))
            put("Job_Type", cleanText(report.jobType))
            put("Operator", cleanText(report.operator))
            put("Machine_Name", cleanText(report.machineName))
            put("Unit", cleanText(report.unit))
            put("Status", cleanText(report.status))
            put("Problem", cleanText(report.problem))
            put("Action_Taken", cleanText(report.actionTaken))
            put("Start_Time", cleanText(report.startTime))
            put("End_Time", cleanText(report.endTime))
            put("Total_Duration_Mins", report.totalDurationMins)
            put("Breakdown_Mins", report.breakdownMins)
            put("Spare_Parts", cleanText(report.spareParts))
            put("usedParts", usedPartsArray)
            put("Notes", cleanText(report.remarks))
            put("Photo_Before_Base64", beforeDataUrlArr)
            put("Photo_After_Base64", afterDataUrlArr)
            put("Report_JPG_Base64", finalReportJpgDataUrl)
        }

        postToGAS(gasUrl, payload)
    }

    /**
     * B. Save or Edit Spare Part (`action: "savePart"`)
     * Cleans all Tab (\t) characters and compresses images to maxWidth 900px, JPEG quality 0.78.
     */
    suspend fun savePartToGas(
        gasUrl: String?,
        part: SparePart
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        val photoDataUrl = fileToCompressedJpegDataUrl(part.photoPath, maxWidth = 900, quality = 78) ?: ""
        val qrDataUrl = qrFileOrPartToDataUrl(part, maxWidth = 900, quality = 78)

        val payload = JSONObject().apply {
            put("action", "savePart")
            put("ID", cleanText(part.id))
            put("name", cleanText(part.name))
            put("รายการอะไหล่", cleanText(part.name))
            put("model", cleanText(part.modelNumber))
            put("รุ่น/เบอร์/รหัส", cleanText(part.modelNumber))
            put("unit", cleanText(part.unit).ifBlank { "ตัว" })
            put("Unit", cleanText(part.unit).ifBlank { "ตัว" })
            put("qty", part.quantity)
            put("จำนวนคงเหลือ", part.quantity)
            put("location", cleanText(part.location))
            put("จุดที่เก็บอะไหล่", cleanText(part.location))
            put("photoBase64", photoDataUrl)
            put("qrBase64", qrDataUrl)
        }

        postToGAS(gasUrl, payload)
    }

    /**
     * B2. Withdraw Spare Parts (`action: "withdrawParts"`)
     * - Does NOT call `action: "savePart"` separately; Backend deducts stock in 'รายการสต๊อกอะไหล่'
     *   and inserts rows into 'รายการเบิกอะไหล่' in a single POST request.
     * - Verifies `res.status === "success"` and `Array.isArray(res.items) && res.items.length > 0`.
     */
    suspend fun withdrawPartsToGas(
        gasUrl: String?,
        withdrawDate: String,
        requester: String,
        machineName: String,
        unit: String,
        notes: String,
        items: List<WithdrawPartItemPayload>
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        val cleanUrl = sanitizeApiUrl(gasUrl)
        val itemsArray = JSONArray().apply {
            items.forEach { item ->
                put(
                    JSONObject().apply {
                        put("partId", cleanText(item.partId))
                        put("partName", cleanText(item.partName))
                        put("model", cleanText(item.model))
                        put("qty", item.qty)
                        put("partUnit", cleanText(item.partUnit).ifBlank { "ตัว" })
                    }
                )
            }
        }

        val payload = JSONObject().apply {
            put("action", "withdrawParts")
            put("withdrawDate", cleanText(withdrawDate))
            put("requester", cleanText(requester))
            put("machineName", cleanText(machineName))
            put("unit", cleanText(unit))
            put("notes", cleanText(notes))
            put("items", itemsArray)
        }

        val postResult = postToGAS(cleanUrl, payload)
        postResult.fold(
            onSuccess = { res ->
                val status = res.optString("status")
                val resItems = res.optJSONArray("items")
                if (status == "success" && resItems != null && resItems.length() > 0) {
                    Result.success(res)
                } else {
                    val errMsg = res.optString(
                        "message",
                        res.optString("error", "บันทึกรายการเบิกอะไหล่ไม่สำเร็จ (ไม่พบรายการที่บันทึกในระบบ)")
                    ).ifBlank { "บันทึกรายการเบิกอะไหล่ไม่สำเร็จ" }
                    Log.e("GasSyncService", "withdrawParts validation failed! Payload=$payload, Response=$res")
                    Result.failure(Exception(errMsg))
                }
            },
            onFailure = { err ->
                Log.e("GasSyncService", "withdrawParts request failed! Payload=$payload, Error=${err.message}", err)
                Result.failure(err)
            }
        )
    }

    /**
     * C. Delete Maintenance Report (`action: "deleteReport"`)
     */
    suspend fun deleteReportFromGas(
        gasUrl: String?,
        reportId: String
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("action", "deleteReport")
            put("Report_ID", cleanText(reportId))
        }
        postToGAS(gasUrl, payload)
    }

    /**
     * D. Delete Spare Part (`action: "deletePart"`)
     */
    suspend fun deletePartFromGas(
        gasUrl: String?,
        partId: String
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("action", "deletePart")
            put("ID", cleanText(partId))
        }
        postToGAS(gasUrl, payload)
    }

    /**
     * 2. Fetch Data (GET `${API_URL}?action=read`):
     * - Always calls `${API_URL}?action=read` with `redirect: "follow"`
     * - Inspects raw response text before parsing JSON to give exact diagnostic message
     * - Checks `res.status === "success"`
     * - Parses `res.reports` (or `res.data`) mapping all 20 columns
     * - Parses `res.parts` (or `res.spareParts` / `res.spare_parts`) mapping all 8 Thai columns
     * - Parses `res.withdrawals` (or counts withdrawal entries)
     * - Converts all Google Drive URLs to `https://lh3.googleusercontent.com/d/{ID}=w800`
     */
    suspend fun fetchAllFromGas(gasUrl: String?): Result<GasReadResult> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = sanitizeApiUrl(gasUrl)
            val readUrl = "$cleanUrl?action=read"
            val request = Request.Builder()
                .url(readUrl)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = (response.body?.string() ?: "").trim()
                if (body.isEmpty() || body.startsWith("<")) {
                    return@withContext Result.failure(Exception(diagnoseNonJsonResponse(body)))
                }

                val json = try {
                    JSONObject(body)
                } catch (_: Exception) {
                    return@withContext Result.failure(Exception(diagnoseNonJsonResponse(body)))
                }

                val status = json.optString("status")
                if (status != "success") {
                    val errMsg = json.optString("message", json.optString("error", "รูปแบบข้อมูลไม่ถูกต้อง"))
                    return@withContext Result.failure(Exception(errMsg.ifBlank { "รูปแบบข้อมูลไม่ถูกต้อง" }))
                }

                // 1. Parse Reports from res.reports (or res.data) - 20 columns
                val reportsArray = json.optJSONArray("reports") ?: json.optJSONArray("data") ?: JSONArray()
                val reportsList = mutableListOf<TechnicianReport>()
                for (i in 0 until reportsArray.length()) {
                    val item = reportsArray.optJSONObject(i) ?: continue
                    val reportId = cleanText(item.optString("Report_ID", ""))
                    if (reportId.isEmpty()) continue

                    val createdTimestamp = cleanText(item.optString("Created_Timestamp", ""))
                    val rawDate = cleanText(item.optString("Report_Date", ""))
                    val rawTime = cleanText(item.optString("Report_Time", "08:00"))
                    val reportDate = normalizeDateString(rawDate)
                    val reportTime = normalizeTimeString(rawTime)

                    val jobType = cleanText(item.optString("Job_Type", "CM")).ifBlank { "CM" }
                    val operator = cleanText(item.optString("Operator", ""))
                    val machineName = cleanText(item.optString("Machine_Name", ""))
                    val unit = cleanText(item.optString("Unit", ""))
                    val statusVal = cleanText(item.optString("Status", "ซ่อมเสร็จสมบูรณ์")).ifBlank { "ซ่อมเสร็จสมบูรณ์" }
                    val problem = cleanText(item.optString("Problem", ""))
                    val rootCause = cleanText(item.optString("Root_Cause", "-"))
                    val actionTaken = cleanText(item.optString("Action_Taken", ""))
                    val startTime = normalizeTimeOrDateTimeString(cleanText(item.optString("Start_Time", "08:00")))
                    val endTime = normalizeTimeOrDateTimeString(cleanText(item.optString("End_Time", "08:30")))
                    val totalDurationMins = item.optString("Total_Duration_Mins", "0").toDoubleOrNull()?.toInt()
                        ?: item.optInt("Total_Duration_Mins", 0)
                    val breakdownMins = item.optString("Breakdown_Mins", "0").toDoubleOrNull()?.toInt()
                        ?: item.optInt("Breakdown_Mins", 0)
                    val spareParts = cleanText(item.optString("Spare_Parts", "-")).ifBlank { "-" }

                    val beforeUrlsJson = parseDriveUrlsFieldToJsonArray(
                        item.opt("Photo_Before_URLs") ?: item.opt("Photos_Before_URLs")
                    )
                    val afterUrlsJson = parseDriveUrlsFieldToJsonArray(
                        item.opt("Photo_After_URLs") ?: item.opt("Photos_After_URLs")
                    )
                    val reportJpgUrl = formatDriveImageUrl(item.optString("Report_JPG_URL", ""))
                    val notes = cleanText(item.optString("Notes", item.optString("Remarks", "-"))).ifBlank { "-" }

                    reportsList.add(
                        TechnicianReport(
                            reportId = reportId,
                            reportDate = reportDate,
                            reportTime = reportTime,
                            jobType = jobType,
                            operator = operator,
                            machineName = machineName,
                            unit = unit,
                            status = statusVal,
                            problem = problem,
                            rootCause = rootCause,
                            actionTaken = actionTaken,
                            startTime = startTime,
                            endTime = endTime,
                            totalDurationMins = totalDurationMins,
                            breakdownMins = breakdownMins,
                            spareParts = spareParts,
                            remarks = notes,
                            photosBeforeJson = beforeUrlsJson,
                            photosAfterJson = afterUrlsJson,
                            reportJpgUrl = reportJpgUrl,
                            createdTimestamp = createdTimestamp
                        )
                    )
                }

                // 2. Parse Spare Parts from res.parts (or res.spareParts / res.spare_parts) - 8 Thai columns
                val partsArray = json.optJSONArray("parts")
                    ?: json.optJSONArray("spareParts")
                    ?: json.optJSONArray("spare_parts")
                    ?: JSONArray()
                val partsList = mutableListOf<SparePart>()
                for (i in 0 until partsArray.length()) {
                    val item = partsArray.optJSONObject(i) ?: continue
                    val id = cleanText(item.optString("ID", item.optString("id", "SP-%03d".format(i + 1))))
                    val name = cleanText(item.optString("รายการอะไหล่", item.optString("name", "")))
                    if (name.isEmpty()) continue

                    val modelNumber = cleanText(item.optString("รุ่น/เบอร์/รหัส", item.optString("model", "")))
                    val unitVal = cleanText(item.optString("Unit", item.optString("unit", "ตัว"))).ifBlank { "ตัว" }
                    val qtyVal = item.optString("จำนวนคงเหลือ", item.optString("qty", "0"))
                        .toDoubleOrNull()?.toInt()
                        ?: item.optInt("จำนวนคงเหลือ", item.optInt("qty", 0))
                    val location = cleanText(item.optString("จุดที่เก็บอะไหล่", item.optString("location", "ตู้เก็บอะไหล่ TCKK")))
                        .ifBlank { "ตู้เก็บอะไหล่ TCKK" }
                    val rawPhotoUrl = cleanText(item.optString("รูปอะไหล่", item.optString("photoUrl", "")))
                    val rawQrUrl = cleanText(item.optString("รูป qr code", item.optString("qrUrl", "")))

                    partsList.add(
                        SparePart(
                            id = id.ifBlank { "SP-%03d".format(i + 1) },
                            name = name,
                            modelNumber = modelNumber,
                            unit = unitVal,
                            quantity = qtyVal,
                            location = location,
                            photoPath = formatDriveImageUrl(rawPhotoUrl),
                            qrCodePath = formatDriveImageUrl(rawQrUrl)
                        )
                    )
                }

                // 3. Parse Withdrawals from res.withdrawals / res.withdraws / res.partWithdrawals / res.รายการเบิกอะไหล่
                val explicitWithdrawalsArray = json.optJSONArray("withdrawals")
                    ?: json.optJSONArray("withdraws")
                    ?: json.optJSONArray("partWithdrawals")
                    ?: json.optJSONArray("รายการเบิกอะไหล่")
                val parsedWithdrawals = mutableListOf<SparePartWithdrawalRecord>()
                if (explicitWithdrawalsArray != null) {
                    for (i in 0 until explicitWithdrawalsArray.length()) {
                        val item = explicitWithdrawalsArray.optJSONObject(i) ?: continue
                        val partId = cleanText(
                            firstNonBlank(
                                item,
                                "partId", "Part_ID", "ID อะไหล่", "รหัสอะไหล่", "ID"
                            )
                        )
                        val partName = cleanText(
                            firstNonBlank(
                                item,
                                "partName", "Part_Name", "รายการอะไหล่", "ชื่อรายการอะไหล่", "name"
                            )
                        )
                        if (partName.isEmpty() && partId.isEmpty()) continue
                        val modelNum = cleanText(
                            firstNonBlank(
                                item,
                                "model", "Model", "รุ่น/เบอร์/รหัส"
                            )
                        )
                        val unitVal = cleanText(
                            firstNonBlank(
                                item,
                                "partUnit", "Part_Unit", "หน่วยนับ", "หน่วย", "Unit_Part"
                            )
                        ).ifBlank { "ตัว" }
                        val qtyRawStr = firstNonBlank(
                            item,
                            "qty", "qtyWithdrawn", "จำนวนที่เบิก", "จำนวน", "Quantity"
                        )
                        val qtyWithdrawn = qtyRawStr.toDoubleOrNull()?.toInt()
                            ?: item.optInt("qty", item.optInt("จำนวนที่เบิก", 1))
                        val remainRawStr = firstNonBlank(
                            item,
                            "remainingQty", "Remaining_Qty", "จำนวนคงเหลือ", "คงเหลือ"
                        )
                        val remainQty = remainRawStr.toDoubleOrNull()?.toInt()
                            ?: item.optInt("remainingQty", item.optInt("จำนวนคงเหลือ", -1))
                        val operatorVal = cleanText(
                            firstNonBlank(
                                item,
                                "requester", "Requester", "ผู้เบิก", "ผู้เบิกอะไหล่", "Operator", "operator"
                            )
                        )
                        val machineVal = cleanText(
                            firstNonBlank(
                                item,
                                "machineName", "Machine_Name", "ชื่อเครื่องจักร", "เครื่องจักร", "machine"
                            )
                        )
                        val machineUnitVal = cleanText(
                            firstNonBlank(
                                item,
                                "unit", "Unit", "ยูนิต", "machineUnit"
                            )
                        )
                        val notesVal = cleanText(
                            firstNonBlank(
                                item,
                                "notes", "Notes", "หมายเหตุ", "เหตุผลการเบิก", "remarks"
                            )
                        )
                        val rawDateOrTs = cleanText(
                            firstNonBlank(
                                item,
                                "withdrawDate", "Withdraw_Date", "วันที่เบิก", "Date", "วันที่", "Timestamp", "Created_Timestamp"
                            )
                        )
                        val rawTime = cleanText(
                            firstNonBlank(
                                item,
                                "withdrawTime", "Withdraw_Time", "เวลาเบิก", "Time", "เวลา", "Timestamp", "Created_Timestamp"
                            )
                        )
                        val dateVal = normalizeDateString(rawDateOrTs)
                        val timeVal = if (rawTime.isNotBlank() && (rawTime.contains(":") || rawTime.contains("T"))) {
                            normalizeTimeString(rawTime)
                        } else {
                            ""
                        }
                        val withdrawId = cleanText(
                            firstNonBlank(item, "Withdraw_ID", "รหัสการเบิก", "id")
                        ).ifBlank { "GAS-W-${dateVal}-${timeVal}-${partId.ifBlank { partName }}-$i" }

                        parsedWithdrawals.add(
                            SparePartWithdrawalRecord(
                                id = withdrawId,
                                partId = partId,
                                partName = partName.ifBlank { partId },
                                modelNumber = modelNum,
                                quantityUsed = qtyWithdrawn.coerceAtLeast(1),
                                unit = unitVal,
                                remainingQty = remainQty,
                                operator = operatorVal,
                                machineName = machineVal,
                                unitName = machineUnitVal,
                                remarks = notesVal,
                                date = dateVal,
                                time = timeVal,
                                sourceType = "WITHDRAW",
                                timestampMs = (i + 1).toLong()
                            )
                        )
                    }
                }

                val withdrawalsCount = if (explicitWithdrawalsArray != null) {
                    explicitWithdrawalsArray.length()
                } else {
                    reportsList.count { it.spareParts.isNotBlank() && it.spareParts != "-" && it.spareParts != "ไม่มี" }
                }

                Result.success(
                    GasReadResult(
                        reports = reportsList,
                        parts = partsList,
                        withdrawalsCount = withdrawalsCount,
                        withdrawals = parsedWithdrawals
                    )
                )
            }
        } catch (e: Exception) {
            Log.e("GasSyncService", "fetchAllFromGas error", e)
            Result.failure(e)
        }
    }

    private fun parseDriveUrlsFieldToJsonArray(rawField: Any?): String {
        val result = JSONArray()
        if (rawField == null) return result.toString()
        when (rawField) {
            is JSONArray -> {
                for (i in 0 until rawField.length()) {
                    val formatted = formatDriveImageUrl(rawField.optString(i))
                    if (formatted.isNotBlank()) result.put(formatted)
                }
            }
            is String -> {
                val str = rawField.trim()
                if (str.isEmpty() || str == "-" || str == "[]") return result.toString()
                if (str.startsWith("[")) {
                    try {
                        val arr = JSONArray(str)
                        for (i in 0 until arr.length()) {
                            val formatted = formatDriveImageUrl(arr.optString(i))
                            if (formatted.isNotBlank()) result.put(formatted)
                        }
                        return result.toString()
                    } catch (_: Exception) {}
                }
                str.split(",", "\n")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && it != "-" }
                    .forEach { token ->
                        val formatted = formatDriveImageUrl(token)
                        if (formatted.isNotBlank()) result.put(formatted)
                    }
            }
        }
        return result.toString()
    }

    private fun normalizeDateString(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(trimmed)) return trimmed
        if (trimmed.contains("T")) {
            return try {
                val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = isoFormat.parse(trimmed)
                if (parsed != null) {
                    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(parsed)
                } else {
                    trimmed.substringBefore("T")
                }
            } catch (_: Exception) {
                trimmed.substringBefore("T")
            }
        }
        return trimmed
    }

    private fun normalizeTimeString(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "08:00"
        if (Regex("^\\d{2}:\\d{2}$").matches(trimmed)) return trimmed
        if (Regex("^\\d{2}:\\d{2}:\\d{2}$").matches(trimmed)) return trimmed.substring(0, 5)
        if (trimmed.contains("T")) {
            return try {
                val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = isoFormat.parse(trimmed)
                if (parsed != null) {
                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(parsed)
                } else {
                    trimmed.substringAfter("T").take(5)
                }
            } catch (_: Exception) {
                trimmed.substringAfter("T").take(5)
            }
        }
        return trimmed
    }

    private fun firstNonBlank(obj: JSONObject, vararg keys: String): String {
        for (key in keys) {
            val v = obj.optString(key, "").trim()
            if (v.isNotEmpty() && !v.equals("null", ignoreCase = true) && !v.equals("undefined", ignoreCase = true)) {
                return v
            }
        }
        return ""
    }

    private fun normalizeTimeOrDateTimeString(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.contains("T") && trimmed.endsWith("Z")) {
            return normalizeTimeString(trimmed)
        }
        return trimmed
    }
}
