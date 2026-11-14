package com.example.ui.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.TechnicianReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportImageExporter {

    suspend fun generateReportBitmap(context: Context, report: TechnicianReport): Bitmap = withContext(Dispatchers.IO) {
        val width = 1080
        var estimatedHeight = 1650

        // Parse photos
        val beforePhotos = parsePhotoList(report.photosBeforeJson)
        val afterPhotos = parsePhotoList(report.photosAfterJson)
        val maxPhotos = maxOf(beforePhotos.size, afterPhotos.size)
        if (maxPhotos > 0) {
            val photoRows = (maxPhotos + 1) / 2
            estimatedHeight += photoRows * 260
        }

        val bitmap = Bitmap.createBitmap(width, estimatedHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

        var y = 40f
        val padding = 48f
        val contentWidth = width - (padding * 2)

        // 1. Header with Official SCGP Logo Image & Non-Overlapping Status Badge
        val logoWidth = 156f
        val logoHeight = 68f
        val logoRect = RectF(padding, y, padding + logoWidth, y + logoHeight)

        // Draw subtle rounded frame around SCGP Logo
        paint.color = Color.WHITE
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(logoRect, 12f, 12f, paint)
        paint.color = Color.parseColor("#E2E8F0")
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        canvas.drawRoundRect(logoRect, 12f, 12f, paint)
        paint.style = Paint.Style.FILL

        val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.scgp_logo)
        if (logoBitmap != null) {
            val innerRect = RectF(padding + 10f, y + 8f, padding + logoWidth - 10f, y + logoHeight - 8f)
            canvas.drawBitmap(logoBitmap, null, innerRect, null)
        } else {
            paint.color = Color.parseColor("#E63946")
            canvas.drawRoundRect(logoRect, 12f, 12f, paint)
            textPaint.color = Color.WHITE
            textPaint.textSize = 34f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("SCGP", padding + 24f, y + 46f, textPaint)
        }

        // Calculate Status Badge dimensions first so Title never overlaps with it
        val statusBgColor = when (report.status) {
            "ซ่อมเสร็จสมบูรณ์" -> Color.parseColor("#10B981")
            "รออะไหล่" -> Color.parseColor("#F59E0B")
            "ซ่อมชั่วคราว" -> Color.parseColor("#F97316")
            else -> Color.parseColor("#0077C8")
        }

        textPaint.textSize = 24f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val statusText = report.status
        val statusTextWidth = textPaint.measureText(statusText)
        val statusBadgeWidth = statusTextWidth + 44f
        val statusBadgeLeft = width - padding - statusBadgeWidth
        val statusBadgeRect = RectF(statusBadgeLeft, y + 10f, width - padding, y + 60f)

        // Draw Status Badge on the right
        paint.color = statusBgColor
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(statusBadgeRect, 25f, 25f, paint)

        textPaint.color = Color.WHITE
        canvas.drawText(statusText, statusBadgeLeft + 22f, y + 43f, textPaint)

        // Draw Title and Subtitle strictly to the left of Status Badge (zero overlap guaranteed)
        val titleStartX = padding + logoWidth + 20f
        textPaint.color = Color.parseColor("#0B1F51")
        textPaint.textSize = 34f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("ใบรายงานการซ่อมบำรุง (TCKK Report)", titleStartX, y + 34f, textPaint)

        textPaint.color = Color.parseColor("#64748B")
        textPaint.textSize = 23f
        textPaint.typeface = Typeface.DEFAULT
        canvas.drawText("โรงงาน TCKK | รหัสใบงาน: ${report.reportId}", titleStartX, y + 64f, textPaint)

        y += 92f

        // Header Divider
        paint.color = Color.parseColor("#0B1F51")
        paint.strokeWidth = 4f
        canvas.drawLine(padding, y, width - padding, y, paint)
        y += 24f

        // 2. Info Grid Box
        val infoBoxTop = y
        val infoBoxHeight = 230f
        paint.color = Color.parseColor("#F8FAFC")
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(RectF(padding, infoBoxTop, width - padding, infoBoxTop + infoBoxHeight), 16f, 16f, paint)
        paint.color = Color.parseColor("#E2E8F0")
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        canvas.drawRoundRect(RectF(padding, infoBoxTop, width - padding, infoBoxTop + infoBoxHeight), 16f, 16f, paint)
        paint.style = Paint.Style.FILL

        val col1 = padding + 24f
        val col2 = padding + (contentWidth / 2f) + 12f
        var rowY = infoBoxTop + 45f

        fun drawField(
            colX: Float,
            currentY: Float,
            label: String,
            value: String,
            isHighlight: Boolean = false,
            highlightColor: Int = Color.parseColor("#0077C8")
        ) {
            textPaint.color = Color.parseColor("#64748B")
            textPaint.textSize = 24f
            textPaint.typeface = Typeface.DEFAULT
            canvas.drawText("$label: ", colX, currentY, textPaint)
            val labelW = textPaint.measureText("$label: ")

            textPaint.color = if (isHighlight) highlightColor else Color.parseColor("#0F172A")
            textPaint.textSize = 24f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(value, colX + labelW, currentY, textPaint)
        }

        drawField(col1, rowY, "วันที่แจ้งซ่อม", "${report.reportDate} (${report.reportTime})")
        drawField(col2, rowY, "ประเภทงาน", report.jobType)

        rowY += 46f
        drawField(col1, rowY, "เครื่องจักร", report.machineName, true)
        drawField(col2, rowY, "Unit", report.unit, true)

        rowY += 46f
        drawField(col1, rowY, "ผู้ปฏิบัติงาน", report.operator)
        drawField(col2, rowY, "เวลาเริ่ม-เสร็จ", "${report.startTime} - ${report.endTime}")

        rowY += 46f
        drawField(col1, rowY, "เวลาเครื่องหยุดรวม", "${report.totalDurationMins} นาที", true)
        drawField(col2, rowY, "เวลา Breakdown", "${report.breakdownMins} นาที", true, Color.parseColor("#E63946"))

        y = infoBoxTop + infoBoxHeight + 24f

        // Helper function to draw colored section cards
        fun drawSectionCard(title: String, content: String, bgColor: Int, borderColor: Int, titleColor: Int) {
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = titleColor
                textSize = 26f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = 25f
                typeface = Typeface.DEFAULT
            }

            val cleanContent = content.ifBlank { "-" }
            val staticLayout = StaticLayout.Builder.obtain(
                cleanContent,
                0,
                cleanContent.length,
                bodyPaint,
                (contentWidth - 48f).toInt()
            ).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()

            val cardH = staticLayout.height + 80f
            paint.color = bgColor
            paint.style = Paint.Style.FILL
            canvas.drawRoundRect(RectF(padding, y, width - padding, y + cardH), 16f, 16f, paint)

            paint.color = borderColor
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            canvas.drawRoundRect(RectF(padding, y, width - padding, y + cardH), 16f, 16f, paint)
            paint.style = Paint.Style.FILL

            canvas.drawText(title, padding + 24f, y + 36f, titlePaint)

            canvas.save()
            canvas.translate(padding + 24f, y + 54f)
            staticLayout.draw(canvas)
            canvas.restore()

            y += cardH + 16f
        }

        // Combine problem and rootCause gracefully
        val p = report.problem.trim()
        val r = report.rootCause.trim()
        val combinedProblemAndCause = if (r.isNotBlank() && r != "-" && !p.contains(r)) {
            if (p.isNotBlank()) "$p\nสาเหตุ: $r" else r
        } else {
            p.ifBlank { "-" }
        }

        // 3. Sections
        drawSectionCard(
            "อาการเสีย / สาเหตุของปัญหา:",
            combinedProblemAndCause,
            Color.parseColor("#FEF2F2"),
            Color.parseColor("#FECACA"),
            Color.parseColor("#991B1B")
        )
        drawSectionCard(
            "วิธีการแก้ไขและผลการปฏิบัติงาน (Action Taken):",
            report.actionTaken,
            Color.parseColor("#ECFDF5"),
            Color.parseColor("#A7F3D0"),
            Color.parseColor("#065F46")
        )
        drawSectionCard(
            "รายการอะไหล่ที่ใช้ / หมายเหตุ:",
            report.spareParts,
            Color.parseColor("#F8FAFC"),
            Color.parseColor("#E2E8F0"),
            Color.parseColor("#334155")
        )

        // 4. Photos Section (Before & After)
        if (beforePhotos.isNotEmpty() || afterPhotos.isNotEmpty()) {
            val halfWidth = (contentWidth - 20f) / 2f

            textPaint.color = Color.parseColor("#0B1F51")
            textPaint.textSize = 28f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("📷 ภาพถ่ายประกอบงานซ่อมบำรุง", padding, y + 28f, textPaint)
            y += 44f

            val photoSectionTop = y

            textPaint.color = Color.parseColor("#0077C8")
            textPaint.textSize = 24f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("ภาพก่อนซ่อม (${beforePhotos.size} ภาพ)", padding + 8f, photoSectionTop + 28f, textPaint)

            val afterLeft = padding + halfWidth + 20f
            textPaint.color = Color.parseColor("#059669")
            canvas.drawText("ภาพหลังซ่อม (${afterPhotos.size} ภาพ)", afterLeft + 8f, photoSectionTop + 28f, textPaint)

            y += 44f

            val thumbW = (halfWidth - 10f) / 2f
            val thumbH = 180f

            fun renderPhotoGrid(photos: List<String>, startX: Float, startY: Float) {
                photos.take(6).forEachIndexed { i, path ->
                    val row = i / 2
                    val col = i % 2
                    val left = startX + (col * (thumbW + 10f))
                    val top = startY + (row * (thumbH + 10f))
                    val thumbRect = RectF(left, top, left + thumbW, top + thumbH)

                    try {
                        val imgFile = File(path)
                        if (imgFile.exists()) {
                            val bmp = BitmapFactory.decodeFile(path)
                            if (bmp != null) {
                                canvas.drawBitmap(bmp, null, thumbRect, null)
                            }
                        } else {
                            paint.color = Color.parseColor("#E2E8F0")
                            canvas.drawRoundRect(thumbRect, 8f, 8f, paint)
                        }
                    } catch (e: Exception) {
                        paint.color = Color.parseColor("#E2E8F0")
                        canvas.drawRoundRect(thumbRect, 8f, 8f, paint)
                    }
                }
            }

            renderPhotoGrid(beforePhotos, padding, y)
            renderPhotoGrid(afterPhotos, afterLeft, y)

            val maxItems = maxOf(beforePhotos.size, afterPhotos.size)
            val rows = if (maxItems == 0) 0 else ((minOf(maxItems, 6) - 1) / 2) + 1
            y += (rows * (thumbH + 10f)) + 30f
        }

        // Footer note
        textPaint.color = Color.parseColor("#94A3B8")
        textPaint.textSize = 20f
        textPaint.typeface = Typeface.DEFAULT
        val timeNow = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date())
        canvas.drawText("พิมพ์จากระบบ TCKK Technician Report SCGP • เมื่อ $timeNow", padding, y + 24f, textPaint)
        y += 60f

        val finalHeight = y.toInt().coerceAtMost(estimatedHeight)
        Bitmap.createBitmap(bitmap, 0, 0, width, finalHeight)
    }

    suspend fun saveReportAsJpgFile(context: Context, report: TechnicianReport): File = withContext(Dispatchers.IO) {
        val bitmap = generateReportBitmap(context, report)

        // 1. Save to app-specific external/internal directory for FileProvider sharing
        val picturesDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "Reports").apply { mkdirs() }
        val file = File(picturesDir, "${report.reportId}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }

        // 2. Also save directly to the user's phone Gallery / Photos (MediaStore -> Pictures/TCKK_Report)
        saveBitmapToMediaStoreGallery(context, bitmap, "${report.reportId}_${System.currentTimeMillis()}.jpg")

        file
    }

    private fun saveBitmapToMediaStoreGallery(context: Context, bitmap: Bitmap, fileName: String) {
        try {
            val resolver = context.contentResolver
            val contentValues = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    put(
                        android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                        android.os.Environment.DIRECTORY_PICTURES + "/TCKK_Report"
                    )
                    put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }

            val imageUri = resolver.insert(
                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            )

            if (imageUri != null) {
                resolver.openOutputStream(imageUri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(imageUri, contentValues, null, null)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun shareReportJpg(context: Context, report: TechnicianReport, toLine: Boolean = false): Intent = withContext(Dispatchers.IO) {
        val file = saveReportAsJpgFile(context, report)
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "ใบงานซ่อมบำรุง ${report.reportId}")
            putExtra(
                Intent.EXTRA_TEXT,
                "รายงานซ่อมบำรุงเครื่องจักร ${report.machineName} (${report.unit})\nรหัสใบงาน: ${report.reportId}\nสถานะ: ${report.status}"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (toLine) {
                setPackage("jp.naver.line.android")
            }
        }
        intent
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
}
