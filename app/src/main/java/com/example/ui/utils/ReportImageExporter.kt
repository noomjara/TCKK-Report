package com.example.ui.utils

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.SparePart
import com.example.data.model.TechnicianReport
import com.example.data.remote.GasSyncService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ResolvedUsedPartDetail(
    val name: String,
    val modelNumber: String,
    val quantityInfo: String,
    val displayLine: String,
    val photoPath: String
)

object ReportImageExporter {

    /**
     * Parses rawSpareParts string and enriches each entry with its `รุ่น/เบอร์/รหัส` (modelNumber)
     * and `photoPath` from [stockParts] (or embedded in the string).
     */
    fun resolveUsedSparePartsDetails(
        rawSpareParts: String,
        stockParts: List<SparePart> = emptyList()
    ): List<ResolvedUsedPartDetail> {
        val raw = rawSpareParts.trim()
        if (raw.isEmpty() || raw == "-") return emptyList()

        // Split by newline or comma outside parentheses
        val tokens = splitSparePartTokens(raw)
        val result = mutableListOf<ResolvedUsedPartDetail>()

        for (rawToken in tokens) {
            val token = rawToken.trim().removePrefix("•").trim()
            if (token.isEmpty() || token == "-") continue

            // Extract embedded [รุ่น/เบอร์/รหัส: ...] or [รุ่น/รหัส: ...] if present
            var working = token
            var embeddedModel = ""
            val modelBracketRegex = Regex("\\[(?:รุ่น/เบอร์/รหัส|รุ่น/รหัส|รุ่น):\\s*([^\\]]+)\\]")
            val bracketMatch = modelBracketRegex.find(working)
            if (bracketMatch != null) {
                embeddedModel = bracketMatch.groupValues[1].trim()
                working = working.removeRange(bracketMatch.range).replace("  ", " ").trim()
            }

            // Now match quantity format:
            // Format A: "ชื่ออะไหล่ (ใช้ไป 1 ตัว คงเหลือ 0 ตัว)"
            // Format B: "ชื่ออะไหล่ (1 ตัว)"
            val usedRemainMatch = Regex("^(.*?)\\s*\\((ใช้ไป\\s*\\d+\\s*[^)]*)\\)$").find(working)
            val simpleQtyMatch = Regex("^(.*?)\\s*\\((\\d+)\\s*([^)]*)\\)$").find(working)

            val cleanName: String
            val qtyInfo: String

            when {
                usedRemainMatch != null -> {
                    cleanName = usedRemainMatch.groupValues[1].trim()
                    qtyInfo = usedRemainMatch.groupValues[2].trim()
                }
                simpleQtyMatch != null -> {
                    cleanName = simpleQtyMatch.groupValues[1].trim()
                    val q = simpleQtyMatch.groupValues[2].toIntOrNull() ?: 1
                    val u = simpleQtyMatch.groupValues[3].trim().ifBlank { "ตัว" }
                    val stockMatch = findMatchingStockPart(cleanName, embeddedModel, stockParts)
                    val remainQty = stockMatch?.quantity ?: 0
                    qtyInfo = "ใช้ไป $q $u คงเหลือ $remainQty $u"
                }
                else -> {
                    cleanName = working
                    val stockMatch = findMatchingStockPart(cleanName, embeddedModel, stockParts)
                    val u = stockMatch?.unit ?: "ตัว"
                    val remainQty = stockMatch?.quantity ?: 0
                    qtyInfo = "ใช้ไป 1 $u คงเหลือ $remainQty $u"
                }
            }

            val stockMatch = findMatchingStockPart(cleanName, embeddedModel, stockParts)
            val finalModel = embeddedModel.ifBlank { stockMatch?.modelNumber?.trim().orEmpty() }
            val finalPhoto = stockMatch?.photoPath?.trim().orEmpty()

            val displayLine = if (finalModel.isNotBlank() && finalModel != "-") {
                "$cleanName [รุ่น/เบอร์/รหัส: $finalModel] ($qtyInfo)"
            } else {
                "$cleanName ($qtyInfo)"
            }

            result.add(
                ResolvedUsedPartDetail(
                    name = cleanName,
                    modelNumber = finalModel,
                    quantityInfo = qtyInfo,
                    displayLine = displayLine,
                    photoPath = finalPhoto
                )
            )
        }
        return result
    }

    private fun findMatchingStockPart(
        cleanName: String,
        modelNumber: String,
        stockParts: List<SparePart>
    ): SparePart? {
        if (stockParts.isEmpty()) return null
        return stockParts.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
            ?: stockParts.firstOrNull {
                modelNumber.isNotBlank() && it.modelNumber.equals(modelNumber, ignoreCase = true)
            }
            ?: stockParts.firstOrNull {
                it.id.equals(cleanName, ignoreCase = true) ||
                    (it.modelNumber.isNotBlank() && cleanName.contains(it.modelNumber, ignoreCase = true))
            }
    }

    private fun splitSparePartTokens(raw: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var parenDepth = 0
        var bracketDepth = 0
        for (ch in raw) {
            when (ch) {
                '(' -> {
                    parenDepth++
                    sb.append(ch)
                }
                ')' -> {
                    parenDepth = (parenDepth - 1).coerceAtLeast(0)
                    sb.append(ch)
                }
                '[' -> {
                    bracketDepth++
                    sb.append(ch)
                }
                ']' -> {
                    bracketDepth = (bracketDepth - 1).coerceAtLeast(0)
                    sb.append(ch)
                }
                ',', '\n' -> {
                    if (parenDepth == 0 && bracketDepth == 0) {
                        val token = sb.toString().trim()
                        if (token.isNotEmpty()) result.add(token)
                        sb.clear()
                    } else {
                        sb.append(ch)
                    }
                }
                else -> sb.append(ch)
            }
        }
        val last = sb.toString().trim()
        if (last.isNotEmpty()) result.add(last)
        return result
    }

    /**
     * Formats spareParts string so every entry states the part name, รุ่น/เบอร์/รหัส (if available),
     * how many were used, AND how many remain in stock.
     */
    fun formatSparePartsUsedAndRemaining(
        rawSpareParts: String,
        stockParts: List<SparePart> = emptyList()
    ): String {
        val details = resolveUsedSparePartsDetails(rawSpareParts, stockParts)
        if (details.isEmpty()) return "-"
        return if (details.size == 1) {
            details[0].displayLine
        } else {
            details.joinToString("\n") { "• ${it.displayLine}" }
        }
    }

    /**
     * Loads a Bitmap from either a local file path or a remote HTTP/Google Drive URL.
     */
    private fun loadBitmapFromPathOrUrl(pathOrUrl: String): Bitmap? {
        val trimmed = pathOrUrl.trim()
        if (trimmed.isEmpty() || trimmed == "-") return null
        return try {
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                val formattedUrl = GasSyncService.formatDriveImageUrl(trimmed)
                val conn = (URL(formattedUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 10000
                    instanceFollowRedirects = true
                    doInput = true
                }
                conn.connect()
                conn.inputStream.use { input ->
                    BitmapFactory.decodeStream(input)
                }
            } else {
                val imgFile = File(trimmed)
                if (imgFile.exists()) {
                    BitmapFactory.decodeFile(imgFile.absolutePath)
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun generateReportBitmap(
        context: Context,
        report: TechnicianReport,
        stockParts: List<SparePart> = emptyList()
    ): Bitmap = withContext(Dispatchers.IO) {
        val width = 1080
        val padding = 48f
        val contentWidth = width - (padding * 2)

        // Resolve used spare parts details & load any available spare part photos
        val usedPartDetails = resolveUsedSparePartsDetails(report.spareParts, stockParts)
        val usedPartPhotos = usedPartDetails.mapNotNull { detail ->
            if (detail.photoPath.isNotBlank()) {
                loadBitmapFromPathOrUrl(detail.photoPath)?.let { bmp -> detail to bmp }
            } else {
                null
            }
        }

        // Parse before/after photos
        val beforePhotos = parsePhotoList(report.photosBeforeJson)
        val afterPhotos = parsePhotoList(report.photosAfterJson)
        val maxPhotos = maxOf(beforePhotos.size, afterPhotos.size)

        var estimatedHeight = 2400
        if (usedPartPhotos.isNotEmpty()) {
            val partPhotoRows = ((usedPartPhotos.size - 1) / 3) + 1
            estimatedHeight += partPhotoRows * 240 + 80
        }
        if (maxPhotos > 0) {
            val photoRows = (minOf(maxPhotos, 6) + 1) / 2
            estimatedHeight += photoRows * 260 + 120
        }

        val bitmap = Bitmap.createBitmap(width, estimatedHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

        var y = 40f

        // 1. Header with Official SCGP Logo Image & Non-Overlapping Status Badge
        val logoWidth = 156f
        val logoHeight = 68f
        val logoRect = RectF(padding, y, padding + logoWidth, y + logoHeight)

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

        paint.color = statusBgColor
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(statusBadgeRect, 25f, 25f, paint)

        textPaint.color = Color.WHITE
        canvas.drawText(statusText, statusBadgeLeft + 22f, y + 43f, textPaint)

        // Draw Title and Subtitle strictly to the left of Status Badge (auto-fitted so it never touches badge)
        val titleStartX = padding + logoWidth + 20f
        val availableTitleWidth = statusBadgeLeft - titleStartX - 16f
        val titleText = "ใบรายงานการซ่อมบำรุง (TCKK Report)"
        textPaint.color = Color.parseColor("#0B1F51")
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        var titleFontSize = 32f
        textPaint.textSize = titleFontSize
        while (textPaint.measureText(titleText) > availableTitleWidth && titleFontSize > 22f) {
            titleFontSize -= 1f
            textPaint.textSize = titleFontSize
        }
        canvas.drawText(titleText, titleStartX, y + 34f, textPaint)

        textPaint.color = Color.parseColor("#64748B")
        textPaint.textSize = 22f
        textPaint.typeface = Typeface.DEFAULT
        canvas.drawText("โรงงาน TCKK | รหัสใบงาน: ${report.reportId}", titleStartX, y + 64f, textPaint)

        y += 92f

        // Header Divider
        paint.color = Color.parseColor("#0B1F51")
        paint.strokeWidth = 4f
        canvas.drawLine(padding, y, width - padding, y, paint)
        y += 24f

        // 2. Dynamic Info Grid Box (Wraps long operator names onto new lines cleanly without overlap!)
        val infoBoxTop = y
        val col1X = padding + 24f
        val col2X = padding + (contentWidth / 2f) + 12f
        val singleColMaxWidth = (contentWidth - 48f).toInt()
        val halfColMaxWidth = ((contentWidth / 2f) - 36f).toInt()

        fun buildFieldLayout(
            label: String,
            value: String,
            maxWidthPx: Int,
            valueColor: Int = Color.parseColor("#0F172A")
        ): StaticLayout {
            val fieldTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 24f
                color = Color.parseColor("#64748B")
                typeface = Typeface.DEFAULT
            }
            val labelPrefix = "$label: "
            val cleanVal = value.ifBlank { "-" }
            val ssb = SpannableStringBuilder(labelPrefix + cleanVal)
            ssb.setSpan(
                ForegroundColorSpan(Color.parseColor("#64748B")),
                0,
                labelPrefix.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            ssb.setSpan(
                ForegroundColorSpan(valueColor),
                labelPrefix.length,
                ssb.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            ssb.setSpan(
                StyleSpan(Typeface.BOLD),
                labelPrefix.length,
                ssb.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            return StaticLayout.Builder.obtain(ssb, 0, ssb.length, fieldTextPaint, maxWidthPx)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.0f)
                .build()
        }

        // Pre-build all Info Box rows so we know the exact dynamic height of the Info Box
        val row1Col1 = buildFieldLayout("วันที่แจ้งซ่อม", "${report.reportDate} (${report.reportTime})", halfColMaxWidth)
        val row1Col2 = buildFieldLayout("ประเภทงาน", report.jobType, halfColMaxWidth)
        val row1H = maxOf(row1Col1.height, row1Col2.height)

        val row2Col1 = buildFieldLayout("เครื่องจักร", report.machineName, halfColMaxWidth, Color.parseColor("#0077C8"))
        val row2Col2 = buildFieldLayout("Unit", report.unit, halfColMaxWidth, Color.parseColor("#0077C8"))
        val row2H = maxOf(row2Col1.height, row2Col2.height)

        // Full-width row for ผู้ปฏิบัติงาน so multiple names wrap to the next line without ever colliding!
        val row3FullOperator = buildFieldLayout("ผู้ปฏิบัติงาน", report.operator, singleColMaxWidth)
        val row3H = row3FullOperator.height

        // Full-width row for เวลาเริ่ม-เสร็จ
        val row4FullTime = buildFieldLayout("เวลาเริ่ม-เสร็จ", "${report.startTime} - ${report.endTime}", singleColMaxWidth)
        val row4H = row4FullTime.height

        val row5Col1 = buildFieldLayout("เวลาเครื่องหยุดรวม", "${report.totalDurationMins} นาที", halfColMaxWidth, Color.parseColor("#0077C8"))
        val row5Col2 = buildFieldLayout("เวลา Breakdown", "${report.breakdownMins} นาที", halfColMaxWidth, Color.parseColor("#E63946"))
        val row5H = maxOf(row5Col1.height, row5Col2.height)

        val rowGap = 16f
        val infoBoxPaddingV = 22f
        val infoBoxHeight = (infoBoxPaddingV * 2) + row1H + row2H + row3H + row4H + row5H + (rowGap * 4)

        paint.color = Color.parseColor("#F8FAFC")
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(RectF(padding, infoBoxTop, width - padding, infoBoxTop + infoBoxHeight), 16f, 16f, paint)
        paint.color = Color.parseColor("#E2E8F0")
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        canvas.drawRoundRect(RectF(padding, infoBoxTop, width - padding, infoBoxTop + infoBoxHeight), 16f, 16f, paint)
        paint.style = Paint.Style.FILL

        fun drawStaticLayout(layout: StaticLayout, x: Float, topY: Float) {
            canvas.save()
            canvas.translate(x, topY)
            layout.draw(canvas)
            canvas.restore()
        }

        var rowTopY = infoBoxTop + infoBoxPaddingV
        drawStaticLayout(row1Col1, col1X, rowTopY)
        drawStaticLayout(row1Col2, col2X, rowTopY)
        rowTopY += row1H + rowGap

        drawStaticLayout(row2Col1, col1X, rowTopY)
        drawStaticLayout(row2Col2, col2X, rowTopY)
        rowTopY += row2H + rowGap

        drawStaticLayout(row3FullOperator, col1X, rowTopY)
        rowTopY += row3H + rowGap

        drawStaticLayout(row4FullTime, col1X, rowTopY)
        rowTopY += row4H + rowGap

        drawStaticLayout(row5Col1, col1X, rowTopY)
        drawStaticLayout(row5Col2, col2X, rowTopY)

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
            ).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(4f, 1.0f).build()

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

        // 3.1 Problem & Root Cause Card
        drawSectionCard(
            "อาการเสีย / สาเหตุของปัญหา:",
            combinedProblemAndCause,
            Color.parseColor("#FEF2F2"),
            Color.parseColor("#FECACA"),
            Color.parseColor("#991B1B")
        )

        // 3.2 Action Taken Card
        drawSectionCard(
            "วิธีการแก้ไขและผลการปฏิบัติงาน:",
            report.actionTaken,
            Color.parseColor("#ECFDF5"),
            Color.parseColor("#A7F3D0"),
            Color.parseColor("#065F46")
        )

        // 3.3 Used Spare Parts Card (Includes รุ่น/เบอร์/รหัส AND accompanying Spare Part Photos if available!)
        run {
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E40AF")
                textSize = 26f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = 25f
                typeface = Typeface.DEFAULT
            }

            val formattedPartsText = formatSparePartsUsedAndRemaining(report.spareParts, stockParts).ifBlank { "-" }
            val staticLayout = StaticLayout.Builder.obtain(
                formattedPartsText,
                0,
                formattedPartsText.length,
                bodyPaint,
                (contentWidth - 48f).toInt()
            ).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(4f, 1.0f).build()

            val partThumbW = 280f
            val partThumbH = 165f
            val partCaptionH = 44f
            val partItemH = partThumbH + partCaptionH + 12f
            val partPhotoRows = if (usedPartPhotos.isEmpty()) 0 else ((usedPartPhotos.size - 1) / 3) + 1
            val extraPhotosHeight = if (partPhotoRows > 0) (partPhotoRows * partItemH) + 38f else 0f

            val cardH = staticLayout.height + 80f + extraPhotosHeight

            paint.color = Color.parseColor("#EFF6FF")
            paint.style = Paint.Style.FILL
            canvas.drawRoundRect(RectF(padding, y, width - padding, y + cardH), 16f, 16f, paint)

            paint.color = Color.parseColor("#BFDBFE")
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            canvas.drawRoundRect(RectF(padding, y, width - padding, y + cardH), 16f, 16f, paint)
            paint.style = Paint.Style.FILL

            canvas.drawText("รายการอะไหล่ที่ใช้:", padding + 24f, y + 36f, titlePaint)

            canvas.save()
            canvas.translate(padding + 24f, y + 54f)
            staticLayout.draw(canvas)
            canvas.restore()

            if (usedPartPhotos.isNotEmpty()) {
                var photosStartY = y + 54f + staticLayout.height + 16f
                val subHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1E40AF")
                    textSize = 21f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText("📷 รูปภาพอะไหล่ที่ใช้ (${usedPartPhotos.size} รายการ):", padding + 24f, photosStartY + 18f, subHeaderPaint)
                photosStartY += 28f

                val gapX = 20f
                val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#0F172A")
                    textSize = 18f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val modelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1E40AF")
                    textSize = 17f
                    typeface = Typeface.DEFAULT
                }

                usedPartPhotos.forEachIndexed { idx, (detail, partBmp) ->
                    val rIdx = idx / 3
                    val cIdx = idx % 3
                    val left = padding + 24f + cIdx * (partThumbW + gapX)
                    val top = photosStartY + rIdx * partItemH
                    val imgRect = RectF(left, top, left + partThumbW, top + partThumbH)

                    // White card background for spare part photo
                    paint.color = Color.WHITE
                    paint.style = Paint.Style.FILL
                    canvas.drawRoundRect(
                        RectF(left, top, left + partThumbW, top + partThumbH + partCaptionH),
                        10f,
                        10f,
                        paint
                    )

                    // Draw clipped rounded image
                    canvas.save()
                    val clipPath = Path().apply {
                        addRoundRect(imgRect, 10f, 10f, Path.Direction.CW)
                    }
                    canvas.clipPath(clipPath)
                    canvas.drawBitmap(partBmp, null, imgRect, null)
                    canvas.restore()

                    paint.color = Color.parseColor("#93C5FD")
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 2f
                    canvas.drawRoundRect(
                        RectF(left, top, left + partThumbW, top + partThumbH + partCaptionH),
                        10f,
                        10f,
                        paint
                    )
                    paint.style = Paint.Style.FILL

                    val shortName = if (detail.name.length > 22) detail.name.take(20) + "…" else detail.name
                    canvas.drawText(shortName, left + 8f, top + partThumbH + 19f, captionPaint)
                    val modelLabel = if (detail.modelNumber.isNotBlank()) "รุ่น/รหัส: ${detail.modelNumber}" else detail.quantityInfo
                    val shortModel = if (modelLabel.length > 26) modelLabel.take(24) + "…" else modelLabel
                    canvas.drawText(shortModel, left + 8f, top + partThumbH + 38f, modelPaint)
                }
            }

            y += cardH + 16f
        }

        // 3.4 Remarks Card
        drawSectionCard(
            "หมายเหตุ:",
            report.remarks,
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
                        val bmp = loadBitmapFromPathOrUrl(path)
                        if (bmp != null) {
                            canvas.drawBitmap(bmp, null, thumbRect, null)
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

    suspend fun saveReportAsJpgFile(
        context: Context,
        report: TechnicianReport,
        saveToGallery: Boolean = true,
        stockParts: List<SparePart> = emptyList()
    ): File = withContext(Dispatchers.IO) {
        val bitmap = generateReportBitmap(context, report, stockParts)

        // 1. Save to app-specific external/internal directory for FileProvider sharing
        val picturesDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "Reports").apply { mkdirs() }
        val file = File(picturesDir, "${report.reportId}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }

        // 2. Save directly to the user's phone Gallery / Photos (MediaStore -> Pictures/TCKK_Report) only once
        if (saveToGallery) {
            saveBitmapToMediaStoreGallery(context, bitmap, "${report.reportId}_${System.currentTimeMillis()}.jpg")
        }

        file
    }

    suspend fun saveReportAsJpgWithBase64(
        context: Context,
        report: TechnicianReport,
        saveToGallery: Boolean = true,
        stockParts: List<SparePart> = emptyList()
    ): Pair<File, String> = withContext(Dispatchers.IO) {
        val file = saveReportAsJpgFile(context, report, saveToGallery = saveToGallery, stockParts = stockParts)
        val b64DataUrl = GasSyncService.fileToCompressedJpegDataUrl(
            file.absolutePath,
            maxWidth = 900,
            quality = 80
        ) ?: ""
        file to b64DataUrl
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

    /**
     * Shares BOTH the rendered Report .JPG card AND all original Before & After photos (plus used Spare Part photos)
     * without saving a duplicate .JPG into the phone's gallery.
     */
    suspend fun shareReportJpg(
        context: Context,
        report: TechnicianReport,
        toLine: Boolean = false,
        stockParts: List<SparePart> = emptyList()
    ): Intent = withContext(Dispatchers.IO) {
        val authority = "${context.packageName}.fileprovider"
        val reportFile = saveReportAsJpgFile(context, report, saveToGallery = false, stockParts = stockParts)
        val uris = ArrayList<Uri>()

        val reportUri = FileProvider.getUriForFile(context, authority, reportFile)
        uris.add(reportUri)

        // Include all original Before & After photos that exist on device
        val beforePaths = parsePhotoList(report.photosBeforeJson)
        val afterPaths = parsePhotoList(report.photosAfterJson)
        (beforePaths + afterPaths).forEach { path ->
            try {
                val origFile = File(path)
                if (origFile.exists()) {
                    val u = FileProvider.getUriForFile(context, authority, origFile)
                    uris.add(u)
                }
            } catch (_: Exception) {}
        }

        val formattedSpareParts = formatSparePartsUsedAndRemaining(report.spareParts, stockParts)
        val shareText = buildString {
            append("📋 ใบรายงานการซ่อมบำรุง TCKK\n")
            append("รหัสใบงาน: ${report.reportId}\n")
            append("เครื่องจักร: ${report.machineName} (${report.unit})\n")
            append("ผู้ปฏิบัติงาน: ${report.operator}\n")
            append("อาการเสีย/สาเหตุ: ${report.problem}\n")
            append("การแก้ไข: ${report.actionTaken}\n")
            append("อะไหล่ที่ใช้: $formattedSpareParts\n")
            if (report.remarks.isNotBlank() && report.remarks != "-") {
                append("หมายเหตุ: ${report.remarks}\n")
            }
            append("สถานะ: ${report.status}")
        }

        val intent = if (uris.size > 1) {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "image/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                putExtra(Intent.EXTRA_SUBJECT, "ใบงานซ่อมบำรุง ${report.reportId}")
                putExtra(Intent.EXTRA_TEXT, shareText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, reportUri)
                putExtra(Intent.EXTRA_SUBJECT, "ใบงานซ่อมบำรุง ${report.reportId}")
                putExtra(Intent.EXTRA_TEXT, shareText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        if (uris.isNotEmpty()) {
            val clipData = ClipData.newUri(context.contentResolver, "Report Images", uris[0])
            for (i in 1 until uris.size) {
                clipData.addItem(ClipData.Item(uris[i]))
            }
            intent.clipData = clipData
        }

        if (toLine) {
            intent.setPackage("jp.naver.line.android")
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
