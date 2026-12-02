package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

object QrCodeBitmap {

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        val trimmed = content.trim()
        if (trimmed.isEmpty() || sizePx <= 0) return null
        return try {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 1
            )
            val bitMatrix = QRCodeWriter().encode(trimmed, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = bitMatrix.width
            val height = bitMatrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (bitMatrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            createBitmap(width, height).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun buildSuggestedQrFileName(studentName: String, qrCode: String): String {
        val safeName = studentName.trim().replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_').ifEmpty { "Student" }
        val safeId = qrCode.trim().replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_').ifEmpty { "QR" }
        return "Hello_E_Attendance_${safeName}_$safeId.png"
    }

    fun generateQrCardPngBytes(
        studentName: String,
        groupName: String,
        qrCode: String
    ): ByteArray? {
        val qrBitmap = generateQrBitmap(qrCode, 520) ?: return null
        val cardW = 720
        val cardH = 920
        val bitmap = createBitmap(cardW, cardH)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = "#1D4ED8".toColorInt()
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRoundRect(RectF(20f, 20f, cardW - 20f, cardH - 20f), 32f, 32f, borderPaint)

        val headerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = "#EFF6FF".toColorInt()
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(24f, 24f, cardW - 24f, 152f), 28f, 28f, headerFill)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = "#1E3A8A".toColorInt()
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Hello E-Attendance", cardW / 2f, 84f, brandPaint)

        val groupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = "#475569".toColorInt()
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(groupName.ifBlank { "Student QR Pass" }.take(38), cardW / 2f, 128f, groupPaint)

        val qrLeft = (cardW - qrBitmap.width) / 2f
        val qrTop = 190f
        canvas.drawBitmap(qrBitmap, qrLeft, qrTop, null)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = "#0F172A".toColorInt()
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(studentName.ifBlank { "Student" }.take(32), cardW / 2f, 778f, namePaint)

        val idBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = "#1D4ED8".toColorInt()
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(140f, 804f, cardW - 140f, 872f), 20f, 20f, idBadgePaint)

        val idTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 30f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("ID: ${qrCode.trim().take(28)}", cardW / 2f, 848f, idTextPaint)

        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }
    }

    data class SavedQrResult(
        val fileName: String,
        val uri: Uri
    )

    @RequiresApi(Build.VERSION_CODES.Q)
    suspend fun saveQrCardToDownloads(
        context: Context,
        studentName: String,
        qrCode: String,
        pngBytes: ByteArray
    ): Result<SavedQrResult> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = buildSuggestedQrFileName(studentName, qrCode)
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "image/png")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create QR image in Downloads")
            resolver.openOutputStream(uri)?.use { stream ->
                stream.write(pngBytes)
                stream.flush()
            } ?: error("Could not write QR image to Downloads")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            SavedQrResult(fileName = fileName, uri = uri)
        }
    }
}
