package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.ui.AttendanceDashboardData
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PdfExportResult(
    val uri: Uri,
    val fileName: String
)

object AttendancePdfGenerator {

    private const val PAGE_WIDTH = 842 // A4 Landscape points
    private const val PAGE_HEIGHT = 595
    private const val MARGIN_X = 24f
    private const val MARGIN_TOP = 24f
    private const val MARGIN_BOTTOM = 24f

    fun buildSuggestedFileName(data: AttendanceDashboardData): String {
        val rawGroup = data.activeBatch?.name.orEmpty().ifBlank { "Group" }
        val safeGroup = rawGroup.replace(Regex("[^a-zA-Z0-9_-]+"), "_").trim('_').ifBlank { "Group" }
        val safeMonth = data.monthInfo.monthKey.replace(Regex("[^0-9-]+"), "_")
        return "Hello_E_Attendance_${safeGroup}_${safeMonth}.pdf"
    }

    suspend fun generatePdfBytes(data: AttendanceDashboardData): ByteArray = withContext(Dispatchers.Default) {
        val document = PdfDocument()
        try {
            renderDocument(document, data)
            val out = ByteArrayOutputStream()
            document.writeTo(out)
            out.toByteArray()
        } finally {
            document.close()
        }
    }

    suspend fun savePdfToDownloads(
        context: Context,
        data: AttendanceDashboardData,
        pdfBytes: ByteArray
    ): Result<PdfExportResult> = withContext(Dispatchers.IO) {
        val fileName = buildSuggestedFileName(data)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return@withContext Result.failure(
                UnsupportedOperationException("Use document picker on Android 9 and below")
            )
        }
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Hello E-Attendance")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext Result.failure(IllegalStateException("Could not create file in Downloads"))

        try {
            resolver.openOutputStream(uri)?.use { stream ->
                stream.write(pdfBytes)
                stream.flush()
            } ?: throw IllegalStateException("Could not open Downloads output stream")

            val doneValues = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(uri, doneValues, null, null)
            Result.success(PdfExportResult(uri = uri, fileName = fileName))
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            Result.failure(e)
        }
    }

    suspend fun writePdfToUri(
        context: Context,
        uri: Uri,
        pdfBytes: ByteArray
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val stream: OutputStream = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to open destination file"))
            stream.use {
                it.write(pdfBytes)
                it.flush()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun renderDocument(document: PdfDocument, data: AttendanceDashboardData) {
        val monthInfo = data.monthInfo
        val workingDays = monthInfo.workingDaysCount()
        val customColumns = data.activeBatch?.customColumns.orEmpty().take(3)

        val contentWidth = PAGE_WIDTH - (MARGIN_X * 2f)
        val bannerHeight = 48f
        val tableHeaderHeight = 32f
        val footerHeight = 20f
        val rowHeight = 21f
        val availableBodyHeight = PAGE_HEIGHT - MARGIN_TOP - MARGIN_BOTTOM - bannerHeight - tableHeaderHeight - footerHeight - 10f
        val rowsPerPage = (availableBodyHeight / rowHeight).toInt().coerceAtLeast(10)

        // Ensure at least 12 rows on page 1 like the register sheet
        val totalRows = maxOf(data.students.size, 12)
        val totalPages = ((totalRows + rowsPerPage - 1) / rowsPerPage).coerceAtLeast(1)

        // Column widths calculation
        val indexW = 22f
        val totalW = 28f
        val pctW = 30f
        val daysCount = monthInfo.daysInMonth.coerceAtLeast(28)
        val extraColW = if (customColumns.isEmpty()) 0f else 54f
        val totalExtraW = extraColW * customColumns.size
        val nameW = if (customColumns.isEmpty()) 128f else 104f
        val dayColW = ((contentWidth - indexW - nameW - totalExtraW - totalW - pctW) / daysCount)
            .coerceAtLeast(14f)

        // Paints
        val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            strokeWidth = 0.9f
            style = Paint.Style.STROKE
        }
        val strongBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            strokeWidth = 1.4f
            style = Paint.Style.STROKE
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val dayNumTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val dowTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 6.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val cellTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val centerCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val holTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(190, 18, 60)
            textSize = 5.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(4, 120, 87)
            strokeWidth = 1.6f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            style = Paint.Style.STROKE
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val checkPath = Path()

        for (pageIdx in 0 until totalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIdx + 1).create()
            val page = document.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            // White sheet background
            fillPaint.color = Color.WHITE
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), fillPaint)

            var y = MARGIN_TOP

            // 1. Top Header Banner
            fillPaint.color = Color.rgb(10, 88, 114) // TealPrimary
            canvas.drawRoundRect(
                MARGIN_X,
                y,
                MARGIN_X + contentWidth,
                y + bannerHeight,
                6f,
                6f,
                fillPaint
            )
            canvas.drawRoundRect(
                MARGIN_X,
                y,
                MARGIN_X + contentWidth,
                y + bannerHeight,
                6f,
                6f,
                strongBorderPaint
            )

            val groupName = data.activeBatch?.name ?: "Hello E-Attendance"
            canvas.drawText(
                "HELLO E-ATTENDANCE · CONTROL SHEET",
                MARGIN_X + 12f,
                y + 19f,
                titlePaint
            )
            val satRuleLabel = if (monthInfo.saturdayHolidayEnabled) "Sat = Holiday" else "Sat = Working"
            canvas.drawText(
                "Group: $groupName   |   ${monthInfo.displayTitle} ($workingDays Working Days · $satRuleLabel)",
                MARGIN_X + 12f,
                y + 35f,
                subTitlePaint
            )

            val rightSummaryPaint = Paint(subTitlePaint).apply {
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(
                "Students: ${data.students.size}",
                MARGIN_X + contentWidth - 12f,
                y + 26f,
                rightSummaryPaint
            )

            y += bannerHeight + 8f

            // 2. Table Header Row
            val headerTop = y
            val headerBottom = y + tableHeaderHeight
            var x = MARGIN_X

            // # Column
            fillPaint.color = Color.rgb(10, 88, 114)
            canvas.drawRect(x, headerTop, x + indexW, headerBottom, fillPaint)
            canvas.drawRect(x, headerTop, x + indexW, headerBottom, inkPaint)
            canvas.drawText("#", x + indexW / 2f, headerTop + 19f, headerTextPaint)
            x += indexW

            // Student Name Header
            fillPaint.color = Color.rgb(10, 88, 114)
            canvas.drawRect(x, headerTop, x + nameW, headerBottom, fillPaint)
            canvas.drawRect(x, headerTop, x + nameW, headerBottom, inkPaint)
            canvas.drawText("STUDENT NAME", x + nameW / 2f, headerTop + 19f, headerTextPaint)
            x += nameW

            // Custom Column Headers
            customColumns.forEach { col ->
                fillPaint.color = Color.rgb(10, 88, 114)
                canvas.drawRect(x, headerTop, x + extraColW, headerBottom, fillPaint)
                canvas.drawRect(x, headerTop, x + extraColW, headerBottom, inkPaint)
                val fittedCol = ellipsizeToWidth(col.uppercase(), headerTextPaint, extraColW - 6f)
                canvas.drawText(fittedCol, x + extraColW / 2f, headerTop + 19f, headerTextPaint)
                x += extraColW
            }

            // Day 1..N Headers
            monthInfo.days.forEachIndexed { dIdx, dayMeta ->
                fillPaint.color = when {
                    dayMeta.isHoliday -> Color.rgb(255, 228, 230)
                    dayMeta.isToday -> Color.rgb(214, 240, 248)
                    dIdx % 2 == 1 -> Color.rgb(241, 245, 249)
                    else -> Color.WHITE
                }
                canvas.drawRect(x, headerTop, x + dayColW, headerBottom, fillPaint)
                canvas.drawRect(x, headerTop, x + dayColW, headerBottom, inkPaint)

                dayNumTextPaint.color = when {
                    dayMeta.isHoliday -> Color.rgb(159, 18, 57)
                    dayMeta.isToday -> Color.rgb(10, 88, 114)
                    else -> Color.rgb(15, 23, 42)
                }
                dowTextPaint.color = when {
                    dayMeta.isHoliday -> Color.rgb(159, 18, 57)
                    else -> Color.rgb(71, 85, 105)
                }
                canvas.drawText(dayMeta.day.toString(), x + dayColW / 2f, headerTop + 13f, dayNumTextPaint)
                canvas.drawText(dayMeta.dayOfWeekShort.uppercase(), x + dayColW / 2f, headerTop + 24f, dowTextPaint)
                x += dayColW
            }

            // TOT Header
            fillPaint.color = Color.rgb(5, 150, 105) // EmeraldSecondary
            canvas.drawRect(x, headerTop, x + totalW, headerBottom, fillPaint)
            canvas.drawRect(x, headerTop, x + totalW, headerBottom, inkPaint)
            canvas.drawText("TOT", x + totalW / 2f, headerTop + 19f, headerTextPaint)
            x += totalW

            // % Header
            fillPaint.color = Color.rgb(10, 88, 114)
            canvas.drawRect(x, headerTop, x + pctW, headerBottom, fillPaint)
            canvas.drawRect(x, headerTop, x + pctW, headerBottom, inkPaint)
            canvas.drawText("%", x + pctW / 2f, headerTop + 19f, headerTextPaint)

            y = headerBottom

            // 3. Body Rows
            val startRow = pageIdx * rowsPerPage
            val endRow = (startRow + rowsPerPage).coerceAtMost(totalRows)

            for (rowIdx in startRow until endRow) {
                val rowTop = y
                val rowBottom = y + rowHeight
                val isOddRow = rowIdx % 2 == 1
                val rowBg = if (isOddRow) Color.rgb(248, 250, 252) else Color.WHITE
                val student = data.students.getOrNull(rowIdx)

                val record = student?.let { data.recordsByStudentId[it.id] }
                val presentDays = record?.presentDays
                    ?.map { it.toInt() }
                    ?.filter { it in 1..monthInfo.daysInMonth }
                    ?.toSet()
                    ?: emptySet()
                val lockedDays = record?.lockedDays
                    ?.map { it.toInt() }
                    ?.filter { it in 1..monthInfo.daysInMonth }
                    ?.toSet()
                    ?: emptySet()
                val effectivePresentDays = presentDays + lockedDays

                x = MARGIN_X

                // Row # cell
                fillPaint.color = rowBg
                canvas.drawRect(x, rowTop, x + indexW, rowBottom, fillPaint)
                canvas.drawRect(x, rowTop, x + indexW, rowBottom, inkPaint)
                centerCellPaint.color = Color.rgb(71, 85, 105)
                canvas.drawText((rowIdx + 1).toString(), x + indexW / 2f, rowTop + 14f, centerCellPaint)
                x += indexW

                // Student Name cell
                fillPaint.color = rowBg
                canvas.drawRect(x, rowTop, x + nameW, rowBottom, fillPaint)
                canvas.drawRect(x, rowTop, x + nameW, rowBottom, inkPaint)
                if (student != null) {
                    val displayLabel = if (student.qrCode.isNotBlank()) {
                        "${student.name} (${student.qrCode})"
                    } else {
                        student.name
                    }
                    val fittedName = ellipsizeToWidth(displayLabel, cellTextPaint, nameW - 8f)
                    canvas.drawText(fittedName, x + 4f, rowTop + 14f, cellTextPaint)
                }
                x += nameW

                // Custom columns
                customColumns.forEach { col ->
                    fillPaint.color = rowBg
                    canvas.drawRect(x, rowTop, x + extraColW, rowBottom, fillPaint)
                    canvas.drawRect(x, rowTop, x + extraColW, rowBottom, inkPaint)
                    val colVal = student?.columnValues?.get(col).orEmpty()
                    if (colVal.isNotEmpty()) {
                        val fittedVal = ellipsizeToWidth(colVal, cellTextPaint, extraColW - 6f)
                        canvas.drawText(fittedVal, x + 3f, rowTop + 14f, cellTextPaint)
                    }
                    x += extraColW
                }

                // Day cells
                monthInfo.days.forEach { dayMeta ->
                    val isLocked = student != null && (dayMeta.day in lockedDays)
                    val isPresent = student != null && (dayMeta.day in effectivePresentDays)
                    fillPaint.color = when {
                        isLocked -> Color.rgb(167, 243, 208)
                        isPresent -> Color.rgb(209, 250, 229)
                        dayMeta.isHoliday -> Color.rgb(255, 241, 242)
                        dayMeta.isToday -> Color.rgb(239, 248, 252)
                        else -> rowBg
                    }
                    canvas.drawRect(x, rowTop, x + dayColW, rowBottom, fillPaint)
                    canvas.drawRect(x, rowTop, x + dayColW, rowBottom, inkPaint)

                    if (isPresent) {
                        val cx = x + dayColW / 2f
                        val cy = rowTop + rowHeight / 2f
                        checkPath.reset()
                        checkPath.moveTo(cx - 3.6f, cy + 0.2f)
                        checkPath.lineTo(cx - 1.0f, cy + 3.0f)
                        checkPath.lineTo(cx + 4.0f, cy - 3.2f)
                        checkPaint.color = if (isLocked) Color.rgb(4, 90, 65) else Color.rgb(5, 150, 105)
                        canvas.drawPath(checkPath, checkPaint)
                    } else if (dayMeta.isHoliday) {
                        canvas.drawText("HOL", x + dayColW / 2f, rowTop + 13f, holTextPaint)
                    }
                    x += dayColW
                }

                // TOTAL cell
                fillPaint.color = Color.rgb(240, 253, 250)
                canvas.drawRect(x, rowTop, x + totalW, rowBottom, fillPaint)
                canvas.drawRect(x, rowTop, x + totalW, rowBottom, inkPaint)
                if (student != null) {
                    centerCellPaint.color = Color.rgb(10, 88, 114)
                    canvas.drawText(
                        effectivePresentDays.size.toString(),
                        x + totalW / 2f,
                        rowTop + 14f,
                        centerCellPaint
                    )
                }
                x += totalW

                // % cell
                val pct = if (student != null) monthInfo.calculateAttendancePercent(effectivePresentDays.size) else null
                fillPaint.color = when {
                    pct == null -> rowBg
                    pct >= 75 -> Color.rgb(209, 250, 229)
                    pct >= 50 -> Color.rgb(254, 243, 199)
                    else -> Color.rgb(255, 228, 230)
                }
                canvas.drawRect(x, rowTop, x + pctW, rowBottom, fillPaint)
                canvas.drawRect(x, rowTop, x + pctW, rowBottom, inkPaint)
                if (pct != null) {
                    centerCellPaint.color = when {
                        pct >= 75 -> Color.rgb(4, 78, 54)
                        pct >= 50 -> Color.rgb(120, 53, 15)
                        else -> Color.rgb(159, 18, 57)
                    }
                    canvas.drawText("$pct%", x + pctW / 2f, rowTop + 14f, centerCellPaint)
                }

                y = rowBottom
            }

            // Outer table border
            val tableEndX = x + pctW
            canvas.drawRect(MARGIN_X, headerTop, tableEndX, y, strongBorderPaint)

            // 4. Footer
            val footerY = PAGE_HEIGHT - MARGIN_BOTTOM + 6f
            canvas.drawText(
                "@License: Hello EPS Education Institute  ·  Developer: Andy Scope",
                MARGIN_X,
                footerY,
                footerPaint
            )
            val pageRightPaint = Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(
                "Page ${pageIdx + 1} of $totalPages",
                MARGIN_X + contentWidth,
                footerY,
                pageRightPaint
            )

            document.finishPage(page)
        }
    }

    private fun ellipsizeToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end) + ellipsis
    }
}
