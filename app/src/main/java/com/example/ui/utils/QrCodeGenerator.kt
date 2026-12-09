package com.example.ui.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import com.example.data.model.SparePart
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.detector.Detector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.EnumMap

/**
 * Generates and decodes 100% ISO/IEC 18004 compliant QR Codes
 * encoding ONLY the Spare Part ID (e.g. "SP-015") so it is compact, high-contrast,
 * and scannable by any real QR scanner, camera app, or the in-app live/photo scanner.
 */
object QrCodeGenerator {

    suspend fun generateAndSaveQrCode(context: Context, part: SparePart): String = withContext(Dispatchers.IO) {
        val bitmap = generateSparePartQrBitmap(part)
        val qrDir = File(context.filesDir, "qr_codes").apply { mkdirs() }
        val safeId = part.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(qrDir, "QR_${safeId}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        file.absolutePath
    }

    /**
     * The QR code payload encodes ONLY the Spare Part ID (e.g., "SP-015")
     * as requested ("qr code บอกแค่รหัส SP-015 และสามารถใช้งานได้จริง").
     */
    fun buildQrPayload(part: SparePart): String {
        return part.id.trim().ifBlank { "SP-001" }
    }

    fun generateSparePartQrBitmap(part: SparePart): Bitmap {
        val modelLabel = part.modelNumber.trim().ifBlank { "-" }
        val qrPayload = buildQrPayload(part)
        val matrix = encodeIsoQrMatrix(qrPayload)
        val matrixSize = matrix.size

        val cardWidth = 600
        val footerBoxLeft = 28f
        val footerBoxRight = cardWidth - 28f
        val textLeft = 46f
        val maxFooterTextWidth = (footerBoxRight - textLeft - 18f).toInt() // 508px strict inner bound

        fun buildWrappedLine(
            label: String,
            value: String,
            textSizePx: Float,
            labelColor: Int,
            valueColor: Int,
            boldValue: Boolean = true,
            maxLinesCount: Int = 3
        ): StaticLayout {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = textSizePx
                color = valueColor
                typeface = if (boldValue) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
            }
            val cleanVal = value.trim().ifBlank { "-" }
            val fullText = "$label: $cleanVal"
            val ssb = SpannableStringBuilder(fullText)
            ssb.setSpan(
                ForegroundColorSpan(labelColor),
                0,
                label.length + 2,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            ssb.setSpan(
                StyleSpan(Typeface.BOLD),
                0,
                label.length + 2,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            ssb.setSpan(
                ForegroundColorSpan(valueColor),
                label.length + 2,
                ssb.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            if (boldValue) {
                ssb.setSpan(
                    StyleSpan(Typeface.BOLD),
                    label.length + 2,
                    ssb.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            return StaticLayout.Builder.obtain(ssb, 0, ssb.length, tp, maxFooterTextWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.0f)
                .setMaxLines(maxLinesCount)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
        }

        val nameLayout = buildWrappedLine(
            label = "ชื่อรายการอะไหล่",
            value = part.name,
            textSizePx = 22f,
            labelColor = Color.parseColor("#0B1F51"),
            valueColor = Color.parseColor("#0B1F51"),
            boldValue = true,
            maxLinesCount = 3
        )
        val modelLayout = buildWrappedLine(
            label = "รุ่น/เบอร์/รหัส",
            value = modelLabel,
            textSizePx = 20f,
            labelColor = Color.parseColor("#0077C8"),
            valueColor = Color.parseColor("#0077C8"),
            boldValue = true,
            maxLinesCount = 2
        )
        val locationLayout = buildWrappedLine(
            label = "จุดจัดเก็บ",
            value = part.location.ifBlank { "-" },
            textSizePx = 19f,
            labelColor = Color.parseColor("#334155"),
            valueColor = Color.parseColor("#334155"),
            boldValue = false,
            maxLinesCount = 2
        )
        val qtyColor = if (part.quantity < 2) Color.parseColor("#BE123C") else Color.parseColor("#059669")
        val qtyLayout = buildWrappedLine(
            label = "จำนวนคงเหลือ",
            value = "${part.quantity} ${part.unit.ifBlank { "ตัว" }}",
            textSizePx = 21f,
            labelColor = qtyColor,
            valueColor = qtyColor,
            boldValue = true,
            maxLinesCount = 1
        )

        val lineGap = 10f
        val footerPaddingV = 18f
        val footerTop = 536f
        val totalFooterContentHeight =
            nameLayout.height + modelLayout.height + locationLayout.height + qtyLayout.height + (lineGap * 3)
        val footerBottom = footerTop + (footerPaddingV * 2) + totalFooterContentHeight
        val cardHeight = maxOf(760, (footerBottom + 24f).toInt())

        val bitmap = Bitmap.createBitmap(cardWidth, cardHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

        // Outer border
        paint.color = Color.parseColor("#0B1F51")
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 6f
        canvas.drawRoundRect(RectF(12f, 12f, cardWidth - 12f, cardHeight - 12f), 24f, 24f, paint)
        paint.style = Paint.Style.FILL

        // Header banner
        paint.color = Color.parseColor("#0B1F51")
        canvas.drawRoundRect(RectF(24f, 24f, cardWidth - 24f, 108f), 16f, 16f, paint)

        textPaint.color = Color.WHITE
        textPaint.textSize = 26f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("SCGP • ซ่อมบำรุง TC KK", 44f, 62f, textPaint)

        textPaint.color = Color.parseColor("#38BDF8")
        textPaint.textSize = 20f
        canvas.drawText("SPARE PART QR TAG | รหัส: ${part.id}", 44f, 92f, textPaint)

        // Draw QR Matrix centered on exact integer pixel boundaries for razor-sharp scanning
        val quietZone = 4
        val totalModules = matrixSize + quietZone * 2
        val modulePx = (400 / totalModules).coerceAtLeast(4)
        val actualQrBoxSize = totalModules * modulePx
        val startX = (cardWidth - actualQrBoxSize) / 2
        val startY = 120 + (400 - actualQrBoxSize) / 2

        paint.color = Color.WHITE
        paint.style = Paint.Style.FILL
        canvas.drawRect(
            startX.toFloat(),
            startY.toFloat(),
            (startX + actualQrBoxSize).toFloat(),
            (startY + actualQrBoxSize).toFloat(),
            paint
        )

        paint.color = Color.BLACK
        for (r in 0 until matrixSize) {
            for (c in 0 until matrixSize) {
                if (matrix[r][c]) {
                    val left = startX + (c + quietZone) * modulePx
                    val top = startY + (r + quietZone) * modulePx
                    canvas.drawRect(
                        left.toFloat(),
                        top.toFloat(),
                        (left + modulePx).toFloat(),
                        (top + modulePx).toFloat(),
                        paint
                    )
                }
            }
        }

        // Info Footer Box (Dynamic height so multi-line part names stay 100% inside the box)
        val footerRect = RectF(footerBoxLeft, footerTop, footerBoxRight, footerBottom)
        paint.color = Color.parseColor("#F8FAFC")
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(footerRect, 16f, 16f, paint)
        paint.color = Color.parseColor("#CBD5E1")
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        canvas.drawRoundRect(footerRect, 16f, 16f, paint)
        paint.style = Paint.Style.FILL

        fun drawLayout(layout: StaticLayout, x: Float, y: Float) {
            canvas.save()
            canvas.translate(x, y)
            layout.draw(canvas)
            canvas.restore()
        }

        var currentTextY = footerTop + footerPaddingV
        drawLayout(nameLayout, textLeft, currentTextY)
        currentTextY += nameLayout.height + lineGap

        drawLayout(modelLayout, textLeft, currentTextY)
        currentTextY += modelLayout.height + lineGap

        drawLayout(locationLayout, textLeft, currentTextY)
        currentTextY += locationLayout.height + lineGap

        drawLayout(qtyLayout, textLeft, currentTextY)

        return bitmap
    }

    /**
     * Standard ISO/IEC 18004 QR Code encoder using ZXing QRCodeWriter (with custom encoder fallback).
     */
    fun encodeIsoQrMatrix(text: String): Array<BooleanArray> {
        try {
            val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
                put(EncodeHintType.CHARACTER_SET, "UTF-8")
                put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.L)
                put(EncodeHintType.MARGIN, 0)
            }
            val bitMatrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints)
            val w = bitMatrix.width
            val h = bitMatrix.height
            if (w > 0 && w == h) {
                return Array(h) { r ->
                    BooleanArray(w) { c -> bitMatrix.get(c, r) }
                }
            }
        } catch (_: Exception) {
        }
        return encodeIsoQrMatrixCustom(text)
    }

    private fun encodeIsoQrMatrixCustom(text: String): Array<BooleanArray> {
        val rawBytes = text.toByteArray(Charsets.UTF_8)
        val dataCapacitiesL = intArrayOf(0, 19, 34, 55, 80, 108, 136, 156, 194, 232, 274)
        val ecCodewordsPerBlockL = intArrayOf(0, 7, 10, 15, 20, 26, 18, 20, 24, 30, 18)
        val numBlocksL = intArrayOf(0, 1, 1, 1, 1, 1, 2, 2, 2, 2, 4)

        val maxBytes = 250
        val payload = if (rawBytes.size > maxBytes) rawBytes.copyOf(maxBytes) else rawBytes

        var version = 1
        while (version < 10) {
            val headerBits = if (version <= 9) 4 + 8 else 4 + 16
            val capacityBytes = (dataCapacitiesL[version] * 8 - headerBits) / 8
            if (payload.size <= capacityBytes) break
            version++
        }

        val totalDataCodewords = dataCapacitiesL[version]
        val bitStream = ArrayList<Int>(totalDataCodewords * 8)

        fun appendBits(value: Int, len: Int) {
            for (i in len - 1 downTo 0) {
                bitStream.add((value ushr i) and 1)
            }
        }

        appendBits(0b0100, 4)
        appendBits(payload.size, if (version <= 9) 8 else 16)
        for (b in payload) {
            appendBits(b.toInt() and 0xFF, 8)
        }
        val maxBits = totalDataCodewords * 8
        val termLen = minOf(4, maxBits - bitStream.size)
        appendBits(0, termLen)
        while (bitStream.size % 8 != 0) {
            bitStream.add(0)
        }
        var padToggle = true
        while (bitStream.size < maxBits) {
            appendBits(if (padToggle) 0xEC else 0x11, 8)
            padToggle = !padToggle
        }

        val dataCodewords = IntArray(totalDataCodewords)
        for (i in 0 until totalDataCodewords) {
            var b = 0
            for (bit in 0 until 8) {
                b = (b shl 1) or bitStream[i * 8 + bit]
            }
            dataCodewords[i] = b
        }

        val blocks = numBlocksL[version]
        val ecLen = ecCodewordsPerBlockL[version]
        val baseBlockSize = totalDataCodewords / blocks
        val extraBlocks = totalDataCodewords % blocks

        val dataBlocks = ArrayList<IntArray>()
        val ecBlocks = ArrayList<IntArray>()
        var offset = 0
        for (b in 0 until blocks) {
            val bSize = baseBlockSize + if (b >= blocks - extraBlocks) 1 else 0
            val blockData = dataCodewords.copyOfRange(offset, offset + bSize)
            offset += bSize
            dataBlocks.add(blockData)
            ecBlocks.add(reedSolomonComputeRemainder(blockData, ecLen))
        }

        val interleaved = ArrayList<Int>()
        val maxDataBlockLen = baseBlockSize + if (extraBlocks > 0) 1 else 0
        for (i in 0 until maxDataBlockLen) {
            for (b in 0 until blocks) {
                if (i < dataBlocks[b].size) interleaved.add(dataBlocks[b][i])
            }
        }
        for (i in 0 until ecLen) {
            for (b in 0 until blocks) {
                interleaved.add(ecBlocks[b][i])
            }
        }

        val size = version * 4 + 17
        val modules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        fun setFunctionModule(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until size && c in 0 until size) {
                modules[r][c] = dark
                isFunction[r][c] = true
            }
        }

        fun drawFinderPattern(centerR: Int, centerC: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    val r = centerR + dy
                    val c = centerC + dx
                    if (r in 0 until size && c in 0 until size) {
                        val dark = dist != 2 && dist != 4
                        setFunctionModule(r, c, dark)
                    }
                }
            }
        }

        drawFinderPattern(3, 3)
        drawFinderPattern(3, size - 4)
        drawFinderPattern(size - 4, 3)

        for (i in 0 until size) {
            if (!isFunction[6][i]) setFunctionModule(6, i, i % 2 == 0)
            if (!isFunction[i][6]) setFunctionModule(i, 6, i % 2 == 0)
        }

        val alignCenters = getAlignmentPatternPositions(version, size)
        for (ar in alignCenters) {
            for (ac in alignCenters) {
                if ((ar == 6 && ac == 6) || (ar == 6 && ac == size - 7) || (ar == size - 7 && ac == 6)) continue
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                        setFunctionModule(ar + dy, ac + dx, dist != 1)
                    }
                }
            }
        }

        setFunctionModule(size - 8, 8, true)

        for (i in 0..5) {
            setFunctionModule(8, i, false)
            setFunctionModule(i, 8, false)
        }
        setFunctionModule(8, 7, false)
        setFunctionModule(8, 8, false)
        setFunctionModule(7, 8, false)
        for (i in 0..7) {
            setFunctionModule(8, size - 1 - i, false)
        }
        for (i in 0..6) {
            setFunctionModule(size - 1 - i, 8, false)
        }

        if (version >= 7) {
            var rem = version
            for (i in 0 until 12) rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
            val bits = (version shl 12) or rem
            for (i in 0 until 18) {
                val dark = ((bits ushr i) and 1) != 0
                val a = size - 11 + (i % 3)
                val b = i / 3
                setFunctionModule(a, b, dark)
                setFunctionModule(b, a, dark)
            }
        }

        var bitIdx = 0
        val totalCodewordBits = interleaved.size * 8
        var right = size - 1
        var upward = true
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) {
                val r = if (upward) size - 1 - vert else vert
                for (j in 0..1) {
                    val c = right - j
                    if (!isFunction[r][c]) {
                        val dark = if (bitIdx < totalCodewordBits) {
                            ((interleaved[bitIdx ushr 3] ushr (7 - (bitIdx and 7))) and 1) != 0
                        } else false
                        val mask = (r + c) % 2 == 0
                        modules[r][c] = dark xor mask
                        bitIdx++
                    }
                }
            }
            upward = !upward
            right -= 2
        }

        val formatData = 0b01000
        var fRem = formatData
        for (i in 0 until 10) fRem = (fRem shl 1) xor ((fRem ushr 9) * 0x537)
        val formatBits = ((formatData shl 10) or fRem) xor 0x5412

        fun getFormatBit(k: Int): Boolean = ((formatBits ushr k) and 1) != 0

        for (i in 0..5) modules[i][8] = getFormatBit(i)
        modules[7][8] = getFormatBit(6)
        modules[8][8] = getFormatBit(7)
        modules[8][7] = getFormatBit(8)
        for (i in 9..14) modules[8][14 - i] = getFormatBit(i)

        for (i in 0..7) modules[8][size - 1 - i] = getFormatBit(i)
        for (i in 8..14) modules[size - 15 + i][8] = getFormatBit(i)
        modules[size - 8][8] = true

        return modules
    }

    private fun getAlignmentPatternPositions(version: Int, size: Int): IntArray {
        if (version == 1) return intArrayOf()
        val numAlign = version / 7 + 2
        val step = if (version == 32) 26 else ((version * 4 + numAlign * 2 + 1) / (numAlign * 2 - 2)) * 2
        val result = IntArray(numAlign)
        result[0] = 6
        var pos = size - 7
        for (i in numAlign - 1 downTo 1) {
            result[i] = pos
            pos -= step
        }
        return result
    }

    private fun reedSolomonComputeRemainder(data: IntArray, degree: Int): IntArray {
        val generator = IntArray(degree)
        generator[degree - 1] = 1
        var root = 1
        for (i in 0 until degree) {
            for (j in 0 until degree) {
                generator[j] = gfMultiply(generator[j], root)
                if (j + 1 < degree) generator[j] = generator[j] xor generator[j + 1]
            }
            root = gfMultiply(root, 0x02)
        }

        val result = IntArray(degree)
        for (b in data) {
            val factor = b xor result[0]
            System.arraycopy(result, 1, result, 0, degree - 1)
            result[degree - 1] = 0
            for (i in 0 until degree) {
                result[i] = result[i] xor gfMultiply(generator[i], factor)
            }
        }
        return result
    }

    private fun gfMultiply(x: Int, y: Int): Int {
        var z = 0
        var i = 7
        while (i >= 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((y ushr i) and 1) * x)
            i--
        }
        return z
    }

    /**
     * Parses a scanned QR payload (either raw ID like "SP-015" or legacy "SCGP-TCKK|ID:...|NAME:...")
     * into the matching spare part ID or name for instant search.
     */
    fun parseQrPayloadToSearchQuery(payload: String, knownParts: List<SparePart>): String {
        val clean = payload.trim()
        if (clean.isEmpty()) return ""

        // Check legacy structured SCGP-TCKK QR format if any old QR tag is scanned
        if (clean.contains("ID:") || clean.contains("NAME:")) {
            val tokens = clean.split("|")
            val idVal = tokens.firstOrNull { it.startsWith("ID:", ignoreCase = true) }
                ?.substringAfter(":")?.trim().orEmpty()
            val nameVal = tokens.firstOrNull { it.startsWith("NAME:", ignoreCase = true) }
                ?.substringAfter(":")?.trim().orEmpty()

            val byId = knownParts.firstOrNull { it.id.equals(idVal, ignoreCase = true) }
            if (byId != null) return byId.id

            val byName = knownParts.firstOrNull { it.name.equals(nameVal, ignoreCase = true) }
            if (byName != null) return byName.id

            if (idVal.isNotEmpty()) return idVal
            if (nameVal.isNotEmpty()) return nameVal
        }

        // Check if payload contains a Spare Part ID pattern like SP-015
        val spMatch = Regex("SP-\\d+", RegexOption.IGNORE_CASE).find(clean)?.value?.uppercase()
        if (spMatch != null) {
            val bySpId = knownParts.firstOrNull { it.id.equals(spMatch, ignoreCase = true) }
            return bySpId?.id ?: spMatch
        }

        // Direct match against known parts by ID, Name, or Model Number
        val matched = knownParts.firstOrNull { part ->
            part.id.equals(clean, ignoreCase = true) ||
                part.name.equals(clean, ignoreCase = true) ||
                (part.modelNumber.isNotBlank() && part.modelNumber.equals(clean, ignoreCase = true)) ||
                clean.contains(part.id, ignoreCase = true)
        }
        return matched?.id ?: clean
    }

    /**
     * Decodes a QR Code from a captured, live camera, or gallery Bitmap.
     * Combines ZXing QRCodeReader, ZXing Finder-Pattern Detector + Custom Matrix Decoder
     * (supporting legacy tags and angled camera views), and adaptive center-crop detection.
     */
    fun decodeQrFromBitmap(bitmap: Bitmap, knownParts: List<SparePart>): String? {
        if (bitmap.width < 32 || bitmap.height < 32) return null

        val candidateBitmaps = buildCandidateBitmaps(bitmap)
        val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
            put(DecodeHintType.TRY_HARDER, true)
            put(DecodeHintType.CHARACTER_SET, "UTF-8")
            put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
        }

        val qrReader = QRCodeReader()
        val multiReader = MultiFormatReader().apply { setHints(hints) }

        // Pass 1: Standard ZXing QRCodeReader + MultiFormatReader across candidate crops & binarizers
        for (candidate in candidateBitmaps) {
            val source = bitmapToLuminanceSource(candidate) ?: continue
            val binarizers = listOf(
                HybridBinarizer(source),
                GlobalHistogramBinarizer(source)
            )
            for (binarizer in binarizers) {
                val binaryBitmap = BinaryBitmap(binarizer)
                try {
                    val result = qrReader.decode(binaryBitmap, hints)
                    if (!result.text.isNullOrBlank()) {
                        return parseQrPayloadToSearchQuery(result.text, knownParts)
                    }
                } catch (_: Exception) {
                } finally {
                    qrReader.reset()
                }

                try {
                    val result = multiReader.decodeWithState(binaryBitmap)
                    if (!result.text.isNullOrBlank()) {
                        return parseQrPayloadToSearchQuery(result.text, knownParts)
                    }
                } catch (_: Exception) {
                } finally {
                    multiReader.reset()
                }
            }
        }

        // Pass 2: Use ZXing's Finder-Pattern Detector to perspective-extract the exact N x N BitMatrix
        // and decode with our custom multi-mask Byte-mode decoder (handles tags generated before Format-Info MSB fix)
        for (candidate in candidateBitmaps) {
            val source = bitmapToLuminanceSource(candidate) ?: continue
            val binarizers = listOf(
                HybridBinarizer(source),
                GlobalHistogramBinarizer(source)
            )
            for (binarizer in binarizers) {
                try {
                    val blackMatrix = BinaryBitmap(binarizer).blackMatrix
                    val detectorResult = Detector(blackMatrix).detect(hints)
                    val detectedGrid = bitMatrixToBooleanGrid(detectorResult.bits)
                    val decodedFromDetector = decodeBooleanGridWithRotations(detectedGrid, knownParts)
                    if (!decodedFromDetector.isNullOrBlank()) {
                        return decodedFromDetector
                    }
                } catch (_: Exception) {
                }
            }
        }

        // Pass 3: Custom adaptive-threshold QR bounding-box finder (strips dark header banner & card borders)
        for (candidate in candidateBitmaps) {
            val decodedCustom = tryCustomBoundingBoxDecode(candidate, knownParts)
            if (!decodedCustom.isNullOrBlank()) {
                return decodedCustom
            }
        }

        return null
    }

    private fun buildCandidateBitmaps(source: Bitmap): List<Bitmap> {
        val result = ArrayList<Bitmap>(8)
        val w = source.width
        val h = source.height

        // Scale down oversized camera frames to max 960px for fast, sharp processing
        val base = if (w > 960 || h > 960) {
            val scale = 960f / maxOf(w, h).toFloat()
            Bitmap.createScaledBitmap(
                source,
                (w * scale).toInt().coerceAtLeast(64),
                (h * scale).toInt().coerceAtLeast(64),
                true
            )
        } else {
            source
        }

        val bw = base.width
        val bh = base.height

        // 1. Center target square crop (matches the blue target box in SparePartQrScannerDialog)
        cropRelative(base, 0.16f, 0.16f, 0.84f, 0.84f)?.let { result.add(it) }
        // 2. Tighter center crop (isolates QR code from dark navy header banner & outer card border)
        cropRelative(base, 0.22f, 0.22f, 0.78f, 0.78f)?.let { result.add(it) }
        // 3. Lower-shifted center crop (when navy header banner is inside the top of the target frame)
        cropRelative(base, 0.18f, 0.24f, 0.82f, 0.86f)?.let { result.add(it) }
        // 4. Full frame
        result.add(base)

        // 5. Rotated variants (90, 270, 180) in case camera sensor or photo is rotated
        val centerCrop = result.firstOrNull() ?: base
        rotateBitmap(centerCrop, 90f)?.let { result.add(it) }
        rotateBitmap(centerCrop, 270f)?.let { result.add(it) }
        rotateBitmap(centerCrop, 180f)?.let { result.add(it) }
        if (bw != bh) {
            rotateBitmap(base, 90f)?.let { result.add(it) }
        }

        return result
    }

    private fun cropRelative(
        bmp: Bitmap,
        leftRatio: Float,
        topRatio: Float,
        rightRatio: Float,
        bottomRatio: Float
    ): Bitmap? {
        return try {
            val x = (bmp.width * leftRatio).toInt().coerceIn(0, bmp.width - 1)
            val y = (bmp.height * topRatio).toInt().coerceIn(0, bmp.height - 1)
            val right = (bmp.width * rightRatio).toInt().coerceIn(x + 1, bmp.width)
            val bottom = (bmp.height * bottomRatio).toInt().coerceIn(y + 1, bmp.height)
            val cw = right - x
            val ch = bottom - y
            if (cw >= 40 && ch >= 40) Bitmap.createBitmap(bmp, x, y, cw, ch) else null
        } catch (_: Exception) {
            null
        }
    }

    fun rotateBitmap(bmp: Bitmap, degrees: Float): Bitmap? {
        if (degrees % 360f == 0f) return bmp
        return try {
            val matrix = Matrix().apply { postRotate(degrees) }
            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
        } catch (_: Exception) {
            null
        }
    }

    private fun bitmapToLuminanceSource(bitmap: Bitmap): RGBLuminanceSource? {
        return try {
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            RGBLuminanceSource(w, h, pixels)
        } catch (_: Exception) {
            null
        }
    }

    private fun bitMatrixToBooleanGrid(bitMatrix: BitMatrix): Array<BooleanArray> {
        val h = bitMatrix.height
        val w = bitMatrix.width
        return Array(h) { r ->
            BooleanArray(w) { c -> bitMatrix.get(c, r) }
        }
    }

    private fun rotateBooleanGrid90(grid: Array<BooleanArray>): Array<BooleanArray> {
        val n = grid.size
        if (n == 0 || grid[0].size != n) return grid
        return Array(n) { r ->
            BooleanArray(n) { c -> grid[n - 1 - c][r] }
        }
    }

    private fun decodeBooleanGridWithRotations(
        initialGrid: Array<BooleanArray>,
        knownParts: List<SparePart>
    ): String? {
        val size = initialGrid.size
        if (size < 21 || initialGrid[0].size != size) return null
        val version = (size - 17) / 4
        if (version !in 1..10 || version * 4 + 17 != size) return null

        val dataCapacitiesL = intArrayOf(0, 19, 34, 55, 80, 108, 136, 156, 194, 232, 274)
        val ecCodewordsPerBlockL = intArrayOf(0, 7, 10, 15, 20, 26, 18, 20, 24, 30, 18)
        val numBlocksL = intArrayOf(0, 1, 1, 1, 1, 1, 2, 2, 2, 2, 4)

        var current = initialGrid
        for (rot in 0..3) {
            for (maskId in 0..7) {
                val decoded = tryDecodeSampledMatrix(
                    current,
                    version,
                    size,
                    dataCapacitiesL[version],
                    ecCodewordsPerBlockL[version],
                    numBlocksL[version],
                    maskId
                )
                if (!decoded.isNullOrBlank() && decoded.length >= 2) {
                    return parseQrPayloadToSearchQuery(decoded, knownParts)
                }
            }
            val matchedByCorrelation = matchGridAgainstKnownParts(current, knownParts)
            if (matchedByCorrelation != null) return matchedByCorrelation

            if (rot < 3) current = rotateBooleanGrid90(current)
        }
        return null
    }

    private fun tryCustomBoundingBoxDecode(bitmap: Bitmap, knownParts: List<SparePart>): String? {
        try {
            val threshold = computeAdaptiveThreshold(bitmap)
            val qrBoundsList = findCandidateQrMatrixBounds(bitmap, threshold)
            val dataCapacitiesL = intArrayOf(0, 19, 34, 55, 80, 108, 136, 156, 194, 232, 274)
            val ecCodewordsPerBlockL = intArrayOf(0, 7, 10, 15, 20, 26, 18, 20, 24, 30, 18)
            val numBlocksL = intArrayOf(0, 1, 1, 1, 1, 1, 2, 2, 2, 2, 4)

            for (qrBounds in qrBoundsList) {
                for (version in 1..6) {
                    val size = version * 4 + 17
                    val sampled = sampleQrGrid(bitmap, qrBounds, size, threshold)
                    var rotated = sampled
                    for (rot in 0..3) {
                        for (maskId in 0..7) {
                            val decoded = tryDecodeSampledMatrix(
                                rotated,
                                version,
                                size,
                                dataCapacitiesL[version],
                                ecCodewordsPerBlockL[version],
                                numBlocksL[version],
                                maskId
                            )
                            if (!decoded.isNullOrBlank() && decoded.length >= 2) {
                                return parseQrPayloadToSearchQuery(decoded, knownParts)
                            }
                        }
                        if (version == 1) {
                            val matchedId = matchGridAgainstKnownParts(rotated, knownParts)
                            if (matchedId != null) return matchedId
                        }
                        if (rot < 3) rotated = rotateBooleanGrid90(rotated)
                    }
                }
            }
        } catch (_: Exception) {
        }
        return null
    }

    private fun matchGridAgainstKnownParts(
        sampled: Array<BooleanArray>,
        knownParts: List<SparePart>
    ): String? {
        if (knownParts.isEmpty()) return null
        val mSize = sampled.size
        // Verify all 3 finder patterns exist on sampled grid before correlating
        if (!hasValidFinderCorners(sampled, mSize)) return null

        var bestPart: SparePart? = null
        var bestScore = 0.0
        for (part in knownParts) {
            val payload = buildQrPayload(part)
            val matricesToTest = listOf(
                encodeIsoQrMatrix(payload),
                encodeIsoQrMatrixCustom(payload)
            )
            for (expectedMatrix in matricesToTest) {
                if (expectedMatrix.size != mSize) continue
                var matches = 0
                val total = mSize * mSize
                for (r in 0 until mSize) {
                    for (c in 0 until mSize) {
                        if (sampled[r][c] == expectedMatrix[r][c]) matches++
                    }
                }
                val score = matches.toDouble() / total.toDouble()
                if (score > bestScore) {
                    bestScore = score
                    bestPart = part
                }
            }
        }
        return if (bestPart != null && bestScore >= 0.84) bestPart.id else null
    }

    private fun hasValidFinderCorners(modules: Array<BooleanArray>, size: Int): Boolean {
        if (size < 21) return false
        fun checkFinderCenter(cr: Int, cc: Int): Boolean {
            // Center 3x3 dark, ring at distance 2 light, ring at distance 3 dark
            if (!modules[cr][cc]) return false
            if (modules[cr - 2][cc] || modules[cr + 2][cc] || modules[cr][cc - 2] || modules[cr][cc + 2]) return false
            if (!modules[cr - 3][cc] || !modules[cr + 3][cc] || !modules[cr][cc - 3] || !modules[cr][cc + 3]) return false
            return true
        }
        return checkFinderCenter(3, 3) &&
            checkFinderCenter(3, size - 4) &&
            checkFinderCenter(size - 4, 3)
    }

    private fun computeAdaptiveThreshold(bitmap: Bitmap): Int {
        val w = bitmap.width
        val h = bitmap.height
        var minLum = 255
        var maxLum = 0
        var sum = 0L
        var count = 0
        val startX = (w * 0.15f).toInt()
        val endX = (w * 0.85f).toInt()
        val startY = (h * 0.15f).toInt()
        val endY = (h * 0.85f).toInt()
        for (y in startY until endY step 3) {
            for (x in startX until endX step 3) {
                val lum = getLuminance(bitmap.getPixel(x, y))
                if (lum < minLum) minLum = lum
                if (lum > maxLum) maxLum = lum
                sum += lum
                count++
            }
        }
        if (count == 0) return 128
        val mean = (sum / count).toInt()
        val midRange = (minLum + maxLum) / 2
        return ((mean * 0.85f + midRange * 1.15f) / 2f).toInt().coerceIn(75, 175)
    }

    private fun findCandidateQrMatrixBounds(bitmap: Bitmap, threshold: Int): List<RectF> {
        val results = ArrayList<RectF>(3)
        val w = bitmap.width
        val h = bitmap.height
        if (w < 40 || h < 40) return results

        // 1. Exact TCKK QR Card layout detection
        val aspect = w.toFloat() / h.toFloat()
        if (aspect in 0.62f..0.88f) {
            val bannerPixel = bitmap.getPixel(w / 2, (h * 50) / 760)
            if (getLuminance(bannerPixel) < threshold) {
                val searchLeft = (w * 85) / 600
                val searchRight = (w * 515) / 600
                val refH = cardReferenceHeight(h)
                val cardBounds = findTightDarkBounds(
                    bitmap,
                    searchLeft,
                    ((115f / refH) * h).toInt(),
                    searchRight,
                    ((530f / refH) * h).toInt(),
                    threshold
                )
                if (cardBounds != null) results.add(cardBounds)
            }
        }

        // 2. Smart row/col density bounds that excludes wide solid header banners and outer borders
        findBannerCleanedQrBounds(bitmap, threshold)?.let { results.add(it) }

        // 3. Standard tight dark bounds inside 10% margin
        val marginX = (w * 0.10f).toInt()
        val marginY = (h * 0.10f).toInt()
        findTightDarkBounds(bitmap, marginX, marginY, w - marginX, h - marginY, threshold)?.let {
            results.add(it)
        }

        return results
    }

    /**
     * Finds the square QR code matrix even when the dark navy header banner
     * ("SCGP • ซ่อมบำรุง TC KK") or footer box is inside the camera frame.
     */
    private fun findBannerCleanedQrBounds(bitmap: Bitmap, threshold: Int): RectF? {
        val w = bitmap.width
        val h = bitmap.height
        val marginX = (w * 0.08f).toInt()
        val marginY = (h * 0.06f).toInt()
        val searchLeft = marginX
        val searchRight = w - marginX
        val searchWidth = (searchRight - searchLeft).coerceAtLeast(1)

        // Measure dark pixel ratio and transition counts per row
        // A QR code row has many dark-light transitions (>= 6) and moderate dark ratio (0.15..0.75),
        // whereas a solid navy header banner has high dark ratio (> 0.65) or very few transitions,
        // separated from the QR code by a white quiet-zone gap (dark ratio < 0.06).
        val rowIsQrCandidate = BooleanArray(h)
        for (y in marginY until (h - marginY)) {
            var darkCount = 0
            var transitions = 0
            var prevDark = false
            var totalSamples = 0
            for (x in searchLeft until searchRight step 2) {
                val isDark = getLuminance(bitmap.getPixel(x, y)) < threshold
                if (isDark) darkCount++
                if (totalSamples > 0 && isDark != prevDark) transitions++
                prevDark = isDark
                totalSamples++
            }
            val darkRatio = darkCount.toFloat() / totalSamples.coerceAtLeast(1).toFloat()
            rowIsQrCandidate[y] = darkRatio in 0.10f..0.72f && transitions >= 6
        }

        // Find the longest contiguous vertical run of QR candidate rows (allowing up to 3px gaps)
        var bestRunStart = -1
        var bestRunEnd = -1
        var curStart = -1
        var gapCount = 0
        for (y in marginY until (h - marginY)) {
            if (rowIsQrCandidate[y]) {
                if (curStart == -1) curStart = y
                gapCount = 0
                if (y - curStart > bestRunEnd - bestRunStart) {
                    bestRunStart = curStart
                    bestRunEnd = y
                }
            } else if (curStart != -1) {
                gapCount++
                if (gapCount > 4) {
                    curStart = -1
                    gapCount = 0
                }
            }
        }

        if (bestRunStart == -1 || bestRunEnd - bestRunStart < 30) return null

        // Within [bestRunStart..bestRunEnd], find horizontal columns that belong to the central QR block
        val runHeight = bestRunEnd - bestRunStart
        val colIsDark = BooleanArray(w)
        for (x in searchLeft until searchRight) {
            var darkInCol = 0
            var samples = 0
            for (y in bestRunStart..bestRunEnd step 2) {
                if (getLuminance(bitmap.getPixel(x, y)) < threshold) darkInCol++
                samples++
            }
            val ratio = darkInCol.toFloat() / samples.coerceAtLeast(1).toFloat()
            // Exclude thin vertical card border lines (which are isolated 2-6px dark lines separated by white space)
            colIsDark[x] = ratio >= 0.12f
        }

        // Find the horizontal run closest to center X with width roughly similar to runHeight
        var bestColStart = -1
        var bestColEnd = -1
        var cStart = -1
        var cGap = 0
        for (x in searchLeft until searchRight) {
            if (colIsDark[x]) {
                if (cStart == -1) cStart = x
                cGap = 0
                val curW = x - cStart
                if (curW > bestColEnd - bestColStart) {
                    bestColStart = cStart
                    bestColEnd = x
                }
            } else if (cStart != -1) {
                cGap++
                if (cGap > 5) {
                    cStart = -1
                    cGap = 0
                }
            }
        }

        if (bestColStart == -1 || bestColEnd - bestColStart < 30) return null
        return findTightDarkBounds(
            bitmap,
            bestColStart,
            bestRunStart,
            bestColEnd + 1,
            bestRunEnd + 1,
            threshold
        )
    }

    private fun cardReferenceHeight(actualH: Int): Float {
        return if (actualH > 760) actualH.toFloat() else 760f
    }

    private fun findTightDarkBounds(
        bitmap: Bitmap,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        threshold: Int = 128
    ): RectF? {
        val safeLeft = left.coerceIn(0, bitmap.width - 1)
        val safeRight = right.coerceIn(safeLeft + 1, bitmap.width)
        val safeTop = top.coerceIn(0, bitmap.height - 1)
        val safeBottom = bottom.coerceIn(safeTop + 1, bitmap.height)

        var minX = safeRight
        var maxX = safeLeft
        var minY = safeBottom
        var maxY = safeTop
        var darkCount = 0

        for (y in safeTop until safeBottom) {
            for (x in safeLeft until safeRight) {
                if (getLuminance(bitmap.getPixel(x, y)) < threshold) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                    darkCount++
                }
            }
        }
        if (darkCount < 25 || maxX <= minX + 20 || maxY <= minY + 20) return null
        return RectF(minX.toFloat(), minY.toFloat(), (maxX + 1).toFloat(), (maxY + 1).toFloat())
    }

    private fun sampleQrGrid(
        bitmap: Bitmap,
        bounds: RectF,
        matrixSize: Int,
        threshold: Int = 135
    ): Array<BooleanArray> {
        val grid = Array(matrixSize) { BooleanArray(matrixSize) }
        val cellW = bounds.width() / matrixSize.toFloat()
        val cellH = bounds.height() / matrixSize.toFloat()
        val maxW = bitmap.width - 1
        val maxH = bitmap.height - 1

        for (r in 0 until matrixSize) {
            val cy = (bounds.top + (r + 0.5f) * cellH).toInt().coerceIn(0, maxH)
            for (c in 0 until matrixSize) {
                val cx = (bounds.left + (c + 0.5f) * cellW).toInt().coerceIn(0, maxW)
                grid[r][c] = getLuminance(bitmap.getPixel(cx, cy)) < threshold
            }
        }
        return grid
    }

    private fun evaluateMask(maskId: Int, r: Int, c: Int): Boolean {
        return when (maskId) {
            0 -> (r + c) % 2 == 0
            1 -> r % 2 == 0
            2 -> c % 3 == 0
            3 -> (r + c) % 3 == 0
            4 -> ((r / 2) + (c / 3)) % 2 == 0
            5 -> ((r * c) % 2) + ((r * c) % 3) == 0
            6 -> (((r * c) % 2) + ((r * c) % 3)) % 2 == 0
            7 -> (((r + c) % 2) + ((r * c) % 3)) % 2 == 0
            else -> (r + c) % 2 == 0
        }
    }

    private fun tryDecodeSampledMatrix(
        modules: Array<BooleanArray>,
        version: Int,
        size: Int,
        totalDataCodewords: Int,
        ecLen: Int,
        blocks: Int,
        maskId: Int = 0
    ): String? {
        if (!hasValidFinderCorners(modules, size)) return null

        val isFunction = Array(size) { BooleanArray(size) }
        fun markFunction(r: Int, c: Int) {
            if (r in 0 until size && c in 0 until size) isFunction[r][c] = true
        }
        fun markFinder(cr: Int, cc: Int) {
            for (dy in -4..4) for (dx in -4..4) markFunction(cr + dy, cc + dx)
        }
        markFinder(3, 3)
        markFinder(3, size - 4)
        markFinder(size - 4, 3)

        for (i in 0 until size) {
            markFunction(6, i)
            markFunction(i, 6)
        }
        val alignCenters = getAlignmentPatternPositions(version, size)
        for (ar in alignCenters) {
            for (ac in alignCenters) {
                if ((ar == 6 && ac == 6) || (ar == 6 && ac == size - 7) || (ar == size - 7 && ac == 6)) continue
                for (dy in -2..2) for (dx in -2..2) markFunction(ar + dy, ac + dx)
            }
        }
        markFunction(size - 8, 8)
        for (i in 0..5) {
            markFunction(8, i)
            markFunction(i, 8)
        }
        markFunction(8, 7)
        markFunction(8, 8)
        markFunction(7, 8)
        for (i in 0..7) markFunction(8, size - 1 - i)
        for (i in 0..6) markFunction(size - 1 - i, 8)

        if (version >= 7) {
            for (i in 0 until 18) {
                val a = size - 11 + (i % 3)
                val b = i / 3
                markFunction(a, b)
                markFunction(b, a)
            }
        }

        val totalCodewords = totalDataCodewords + ecLen * blocks
        val bits = ArrayList<Int>(totalCodewords * 8)
        var right = size - 1
        var upward = true
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) {
                val r = if (upward) size - 1 - vert else vert
                for (j in 0..1) {
                    val c = right - j
                    if (!isFunction[r][c]) {
                        val mask = evaluateMask(maskId, r, c)
                        val unmasked = modules[r][c] xor mask
                        bits.add(if (unmasked) 1 else 0)
                    }
                }
            }
            upward = !upward
            right -= 2
        }

        val interleaved = IntArray(totalCodewords)
        for (i in 0 until totalCodewords) {
            if (i * 8 + 7 >= bits.size) break
            var b = 0
            for (bit in 0 until 8) {
                b = (b shl 1) or bits[i * 8 + bit]
            }
            interleaved[i] = b
        }

        val baseBlockSize = totalDataCodewords / blocks
        val extraBlocks = totalDataCodewords % blocks
        val dataBlocks = Array(blocks) { b ->
            IntArray(baseBlockSize + if (b >= blocks - extraBlocks) 1 else 0)
        }
        val maxDataBlockLen = baseBlockSize + if (extraBlocks > 0) 1 else 0
        var idx = 0
        for (i in 0 until maxDataBlockLen) {
            for (b in 0 until blocks) {
                if (i < dataBlocks[b].size && idx < interleaved.size) {
                    dataBlocks[b][i] = interleaved[idx++]
                }
            }
        }

        val dataCodewords = IntArray(totalDataCodewords)
        var outOffset = 0
        for (b in 0 until blocks) {
            System.arraycopy(dataBlocks[b], 0, dataCodewords, outOffset, dataBlocks[b].size)
            outOffset += dataBlocks[b].size
        }

        val dataBits = ArrayList<Int>(totalDataCodewords * 8)
        for (cw in dataCodewords) {
            for (bit in 7 downTo 0) dataBits.add((cw ushr bit) and 1)
        }
        fun readBits(start: Int, len: Int): Int {
            var v = 0
            for (i in 0 until len) {
                if (start + i < dataBits.size) v = (v shl 1) or dataBits[start + i]
            }
            return v
        }

        val mode = readBits(0, 4)
        if (mode != 0b0100) return null
        val countBits = if (version <= 9) 8 else 16
        val byteLen = readBits(4, countBits)
        val payloadStartBit = 4 + countBits
        if (byteLen <= 0 || byteLen > 120 || payloadStartBit + byteLen * 8 > dataBits.size) return null

        // Verify padding bytes (0xEC, 0x11) after terminator when space remains
        val afterPayloadBit = payloadStartBit + byteLen * 8
        val nextPadByteIdx = (afterPayloadBit + 4 + 7) / 8
        if (nextPadByteIdx < totalDataCodewords) {
            val firstPadByte = dataCodewords[nextPadByteIdx]
            if (firstPadByte != 0xEC && firstPadByte != 0x11 && firstPadByte != 0x00) return null
        }

        val outBytes = ByteArray(byteLen)
        for (i in 0 until byteLen) {
            outBytes[i] = readBits(payloadStartBit + i * 8, 8).toByte()
        }
        val str = String(outBytes, Charsets.UTF_8)
        if (str.any { it.code < 9 || it == '\uFFFD' }) return null
        return str
    }

    private fun getLuminance(pixel: Int): Int {
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF
        return (r * 299 + g * 587 + b * 114) / 1000
    }
}
