package com.scrapmetal.pro.presentation.transaction

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.scrapmetal.pro.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.scrapmetal.pro.utils.toRupiah

class ReceiptGenerator(private val context: Context) {

    private val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))

    // Lebar diubah dari 384 ke 450 pixel untuk mencegah teks terpotong ke kanan (padding lebih lebar)
    private val width = 450
    private val padding = 28f

    private val paintTextNormal = Paint().apply {
        color = Color.BLACK
        textSize = 21f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        isAntiAlias = true
    }

    private val paintTextBold = Paint().apply {
        color = Color.BLACK
        textSize = 21f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        isAntiAlias = true
    }

    private val paintHeader = Paint().apply {
        color = Color.BLACK
        textSize = 32f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
    }

    private val paintSubHeader = Paint().apply {
        color = Color.BLACK
        textSize = 20f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
    }

    fun generateReceipt(
        receiptNumber: String,
        supplierName: String,
        items: List<String>, // format: "Nama Material\n10 kg x Rp 5.000\nSubtotal: Rp 50.000"
        totalWeight: Double,
        totalPrice: Long,
        cashierName: String = "Admin",
        paymentMethod: String = "TUNAI",
        transactionType: String = "PURCHASE"
    ): Bitmap {
        // Load logo
        val logoSrc = BitmapFactory.decodeResource(context.resources, R.drawable.logo_resarean)
        val logoWidth = 140
        val logoHeight = if (logoSrc != null && logoSrc.width > 0) {
            (logoSrc.height.toFloat() / logoSrc.width.toFloat() * logoWidth).toInt()
        } else {
            0
        }

        // Calculate dynamic height based on content
        var currentY = padding
        
        // Logo height
        if (logoSrc != null && logoHeight > 0) {
            currentY += logoHeight + 20f // logo + spacing
        }

        // Header
        currentY += 40f // Title
        currentY += 30f // Address line 1
        currentY += 25f // Address line 2
        currentY += 30f // Phone
        currentY += 20f // Margin
        
        currentY += 30f // Divider
        currentY += 30f // Receipt Number
        currentY += 30f // Date
        currentY += 30f // Cashier
        currentY += 30f // Divider
        currentY += 30f // Supplier Name
        currentY += 30f // Divider

        // Items
        for (item in items) {
            val lines = item.split("\n")
            currentY += (lines.size * 30f) + 10f
        }

        currentY += 30f // Divider
        currentY += 30f // Total Weight
        currentY += 30f // Payment Method
        currentY += 40f // Total Price
        currentY += 30f // Divider
        currentY += 30f // Thank you
        currentY += 30f // WA
        
        currentY += padding

        val height = currentY.toInt()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        currentY = padding
        val centerX = width / 2f

        // Draw Logo at the top
        if (logoSrc != null && logoHeight > 0) {
            val scaledLogo = Bitmap.createScaledBitmap(logoSrc, logoWidth, logoHeight, true)
            val left = centerX - (logoWidth / 2f)
            canvas.drawBitmap(scaledLogo, left, currentY, null)
            currentY += logoHeight + 25f
        } else {
            currentY += 30f
        }

        // Draw Header Text
        canvas.drawText("RESAREAN LOGAM", centerX, currentY, paintHeader)
        currentY += 30f
        canvas.drawText("Kantor Resarean Logam,", centerX, currentY, paintSubHeader)
        currentY += 25f
        canvas.drawText("Sidotopo Kidul no.03, Surabaya", centerX, currentY, paintSubHeader)
        currentY += 30f
        canvas.drawText("Telp: 081803223311", centerX, currentY, paintSubHeader)
        currentY += 20f

        drawDivider(canvas, currentY)
        currentY += 30f

        // Info
        canvas.drawText("No. Struk: $receiptNumber", padding, currentY, paintTextNormal)
        currentY += 30f
        canvas.drawText("Tanggal  : ${dateFormat.format(Date())}", padding, currentY, paintTextNormal)
        currentY += 30f
        canvas.drawText("Kasir    : $cashierName", padding, currentY, paintTextNormal)
        currentY += 10f

        drawDivider(canvas, currentY)
        currentY += 30f

        val partyLabel = if (transactionType == "SALE") "Pembeli  : $supplierName" else "Penjual  : $supplierName"
        canvas.drawText(partyLabel, padding, currentY, paintTextBold)
        currentY += 10f

        drawDivider(canvas, currentY)
        currentY += 30f

        // Items
        for (item in items) {
            val lines = item.split("\n")
            for (i in lines.indices) {
                if (i == 0) {
                    canvas.drawText(lines[i], padding, currentY, paintTextBold)
                } else if (i == lines.size - 1) { // Subtotal line
                    // Align subtotal to right
                    paintTextNormal.textAlign = Paint.Align.RIGHT
                    canvas.drawText(lines[i], width - padding, currentY, paintTextNormal)
                    paintTextNormal.textAlign = Paint.Align.LEFT
                } else {
                    canvas.drawText("  " + lines[i], padding, currentY, paintTextNormal)
                }
                currentY += 30f
            }
            currentY += 10f
        }

        drawDivider(canvas, currentY)
        currentY += 30f

        canvas.drawText("Total Berat : $totalWeight kg", padding, currentY, paintTextNormal)
        currentY += 30f

        // Metode Pembayaran
        val payLabel = if (paymentMethod == "TRANSFER") "Transfer Bank" else "Tunai"
        canvas.drawText("Pembayaran  : $payLabel", padding, currentY, paintTextNormal)
        currentY += 40f

        paintTextBold.textSize = 25f
        canvas.drawText("TOTAL       :", padding, currentY, paintTextBold)
        paintTextBold.textAlign = Paint.Align.RIGHT
        canvas.drawText(totalPrice.toRupiah(), width - padding, currentY, paintTextBold)
        paintTextBold.textAlign = Paint.Align.LEFT
        paintTextBold.textSize = 21f // Reset
        currentY += 10f

        drawDivider(canvas, currentY)
        currentY += 30f

        paintSubHeader.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        val closingText = if (transactionType == "SALE") "Terima kasih sudah berbisnis dengan kami!" else "Terima kasih sudah menjual ke kami!"
        canvas.drawText(closingText, centerX, currentY, paintSubHeader)
        currentY += 30f
        paintSubHeader.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("WA: 081803223311", centerX, currentY, paintSubHeader)

        return bitmap
    }

    private fun drawDivider(canvas: Canvas, y: Float) {
        val dashWidth = 10f
        val spaceWidth = 6f
        var x = padding
        while (x < width - padding) {
            canvas.drawLine(x, y, x + dashWidth, y, paintTextNormal)
            x += dashWidth + spaceWidth
        }
    }
}
