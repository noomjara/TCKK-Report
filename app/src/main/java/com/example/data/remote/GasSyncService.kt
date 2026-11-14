package com.example.data.remote

import android.util.Log
import com.example.data.model.TechnicianReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GasSyncService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun syncToGas(gasUrl: String, report: TechnicianReport, base64Jpg: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (gasUrl.isBlank()) return@withContext Result.failure(Exception("ยังไม่ได้ตั้งค่า Google Apps Script Web App URL"))

            val json = JSONObject().apply {
                put("Report_ID", report.reportId)
                put("Report_Date", report.reportDate)
                put("Report_Time", report.reportTime)
                put("Job_Type", report.jobType)
                put("Operator", report.operator)
                put("Machine_Name", report.machineName)
                put("Unit", report.unit)
                put("Status", report.status)
                put("Problem", report.problem)
                put("Root_Cause", report.rootCause)
                put("Action_Taken", report.actionTaken)
                put("Start_Time", report.startTime)
                put("End_Time", report.endTime)
                put("Total_Duration_Mins", report.totalDurationMins)
                put("Breakdown_Mins", report.breakdownMins)
                put("Spare_Parts", report.spareParts)
                if (!base64Jpg.isNullOrBlank()) {
                    put("Report_JPG_Base64", base64Jpg)
                }
            }

            val requestBody = json.toString().toRequestBody(jsonMediaType)
            val request = Request.Builder()
                .url(gasUrl)
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(Exception("HTTP error: ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Log.e("GasSyncService", "Sync error", e)
            Result.failure(e)
        }
    }

    suspend fun syncFromGas(gasUrl: String): Result<List<TechnicianReport>> = withContext(Dispatchers.IO) {
        try {
            if (gasUrl.isBlank()) return@withContext Result.failure(Exception("ยังไม่ได้ตั้งค่า Google Apps Script Web App URL"))

            val readUrl = if (gasUrl.contains("?")) "$gasUrl&action=read" else "$gasUrl?action=read"
            val request = Request.Builder()
                .url(readUrl)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                val json = JSONObject(body)
                val status = json.optString("status")
                if (status == "success" && json.has("data")) {
                    val dataArray = json.getJSONArray("data")
                    val list = mutableListOf<TechnicianReport>()
                    for (i in 0 until dataArray.length()) {
                        val item = dataArray.getJSONObject(i)
                        list.add(
                            TechnicianReport(
                                reportId = item.optString("Report_ID", "TCKK-${System.currentTimeMillis()}-$i"),
                                reportDate = item.optString("Report_Date", ""),
                                reportTime = item.optString("Report_Time", "08:00"),
                                jobType = item.optString("Job_Type", "CM"),
                                operator = item.optString("Operator", ""),
                                machineName = item.optString("Machine_Name", ""),
                                unit = item.optString("Unit", ""),
                                status = item.optString("Status", "ซ่อมเสร็จสมบูรณ์"),
                                problem = item.optString("Problem", ""),
                                rootCause = item.optString("Root_Cause", ""),
                                actionTaken = item.optString("Action_Taken", ""),
                                startTime = item.optString("Start_Time", "08:00"),
                                endTime = item.optString("End_Time", "08:30"),
                                totalDurationMins = item.optInt("Total_Duration_Mins", 0),
                                breakdownMins = item.optInt("Breakdown_Mins", 0),
                                spareParts = item.optString("Spare_Parts", "-"),
                                photosBeforeJson = "[]",
                                photosAfterJson = "[]"
                            )
                        )
                    }
                    Result.success(list)
                } else {
                    Result.failure(Exception(json.optString("message", "รูปแบบข้อมูลไม่ถูกต้อง")))
                }
            }
        } catch (e: Exception) {
            Log.e("GasSyncService", "Sync from GAS error", e)
            Result.failure(e)
        }
    }
}
