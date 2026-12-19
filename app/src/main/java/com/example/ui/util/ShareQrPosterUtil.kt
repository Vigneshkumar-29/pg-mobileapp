package com.example.ui.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.data.model.TenantEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object ShareQrPosterUtil {

    private const val POSTER_WIDTH = 1080
    private const val POSTER_HEIGHT = 1380

    fun renderUpiQrPosterBitmap(
        propertyName: String,
        upiId: String,
        managerPhone: String = "",
        address: String = ""
    ): Bitmap? {
        val cleanUpi = upiId.trim()
        if (cleanUpi.isEmpty()) return null

        val cleanName = propertyName.trim().ifEmpty { "My PG Residence" }
        val upiUri = UpiQrUtil.buildUpiPayUri(
            upiId = cleanUpi,
            payeeName = cleanName,
            amountInr = 0,
            note = "$cleanName Rent"
        ).toString()

        val qrBitmap = UpiQrUtil.generateQrBitmap(upiUri, sizePx = 680) ?: return null

        val bitmap = Bitmap.createBitmap(POSTER_WIDTH, POSTER_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Colors matching NestPG Pine & Alabaster palette
        val bgColor = Color.parseColor("#F6F5F0")
        val pineColor = Color.parseColor("#0F5C58")
        val pineDark = Color.parseColor("#0B3F3D")
        val terracotta = Color.parseColor("#C85C3A")
        val inkColor = Color.parseColor("#182120")
        val mutedColor = Color.parseColor("#546260")
        val borderColor = Color.parseColor("#D8DDD9")

        // Background
        canvas.drawColor(bgColor)

        // Top Deep Pine Header Band
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pineColor }
        canvas.drawRect(0f, 0f, POSTER_WIDTH.toFloat(), 320f, headerPaint)

        // Accent pill strip
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = terracotta }
        val badgeRect = RectF(POSTER_WIDTH / 2f - 170f, 64f, POSTER_WIDTH / 2f + 170f, 118f)
        canvas.drawRoundRect(badgeRect, 27f, 27f, accentPaint)

        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        canvas.drawText("SCAN TO PAY RENT", POSTER_WIDTH / 2f, 100f, badgeTextPaint)

        // Property Name
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 54f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val ellipsizedName = TextUtils.ellipsize(
            cleanName,
            titlePaint,
            POSTER_WIDTH - 120f,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(ellipsizedName, POSTER_WIDTH / 2f, 198f, titlePaint)

        // Optional address / subtitle
        val subtitleText = address.trim().ifEmpty { "Official PG Rent Payment QR" }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D7ECE9")
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val ellipsizedAddress = TextUtils.ellipsize(
            subtitleText,
            subtitlePaint,
            POSTER_WIDTH - 140f,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(ellipsizedAddress, POSTER_WIDTH / 2f, 252f, subtitlePaint)

        // Elevated white QR card
        val cardLeft = 110f
        val cardTop = 290f
        val cardRight = POSTER_WIDTH - 110f
        val cardBottom = 1190f
        val cardRect = RectF(cardLeft, cardTop, cardRight, cardBottom)

        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(cardRect, 44f, 44f, cardFillPaint)
        canvas.drawRoundRect(cardRect, 44f, 44f, cardBorderPaint)

        // QR Code centered inside card without blurring
        val qrDestSize = 680f
        val qrLeft = (POSTER_WIDTH - qrDestSize) / 2f
        val qrTop = cardTop + 68f
        val qrDestRect = RectF(qrLeft, qrTop, qrLeft + qrDestSize, qrTop + qrDestSize)
        val qrPaint = Paint().apply { isFilterBitmap = false }
        canvas.drawBitmap(qrBitmap, null, qrDestRect, qrPaint)

        // Thin divider
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E8ECE9")
            strokeWidth = 2f
        }
        canvas.drawLine(cardLeft + 70f, qrTop + qrDestSize + 36f, cardRight - 70f, qrTop + qrDestSize + 36f, divPaint)

        // UPI label + value
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        canvas.drawText("UPI ID", POSTER_WIDTH / 2f, qrTop + qrDestSize + 78f, labelPaint)

        val upiPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pineDark
            textSize = 36f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val ellipsizedUpi = TextUtils.ellipsize(
            cleanUpi,
            upiPaint,
            cardRect.width() - 90f,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(ellipsizedUpi, POSTER_WIDTH / 2f, qrTop + qrDestSize + 126f, upiPaint)

        // Footer instructions
        val appsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Works with GPay, PhonePe, Paytm & any UPI app", POSTER_WIDTH / 2f, 1265f, appsPaint)

        val contactLine = buildString {
            if (managerPhone.isNotBlank()) {
                append("Questions? Call ${managerPhone.trim()}  ·  ")
            }
            append("Share UTR after payment")
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(contactLine, POSTER_WIDTH / 2f, 1316f, footerPaint)

        return bitmap
    }

    suspend fun shareUpiQrPoster(
        context: Context,
        propertyName: String,
        upiId: String,
        managerPhone: String = "",
        address: String = ""
    ): Result<Unit> = runCatching {
        val uri = withContext(Dispatchers.IO) {
            val bitmap = renderUpiQrPosterBitmap(
                propertyName = propertyName,
                upiId = upiId,
                managerPhone = managerPhone,
                address = address
            ) ?: throw IllegalStateException("Add a valid UPI ID to generate a poster")

            val dir = File(context.cacheDir, "qr_posters").apply { mkdirs() }
            val outFile = File(dir, "nestpg_upi_qr.png")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            bitmap.recycle()

            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_TEXT,
                "Scan to pay monthly rent for ${propertyName.ifBlank { "My PG Residence" }}\nUPI ID: ${upiId.trim()}"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share PG UPI QR Poster"))
    }

    fun buildResidentPassText(
        propertyName: String,
        tenant: TenantEntity,
        roomNumber: String
    ): String {
        return buildString {
            appendLine("NestPG Resident Pass")
            appendLine("Property: ${propertyName.ifBlank { "My PG Residence" }}")
            appendLine("Resident: ${tenant.fullName}")
            appendLine("Room / Bed: Room $roomNumber · ${tenant.bedLabel}")
            appendLine("Phone: ${tenant.phone}")
            appendLine("Check-In: ${BillingMonthUtil.formatDate(tenant.checkInDateMillis)}")
            append("Status: ${if (tenant.isActive) "Active Resident" else "Vacated"}")
        }
    }

    fun shareResidentPass(
        context: Context,
        propertyName: String,
        tenant: TenantEntity,
        roomNumber: String
    ) {
        val text = buildResidentPassText(propertyName, tenant, roomNumber)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share Resident Stay Pass"))
    }
}
